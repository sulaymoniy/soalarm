package com.sulaymoniy.soalarm.account

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.sulaymoniy.soalarm.alarm.AlarmScheduler
import com.sulaymoniy.soalarm.alarm.DirectBoot
import com.sulaymoniy.soalarm.backup.LocalBackup
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.settings.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** A cloud backup found after signing in. */
class CloudSummary(val lastBackupAt: Long, val alarms: Int, val runs: Int, val wakeUps: Int)

/**
 * Cloud backup in Firestore, under /users/{uid} only:
 *  - /users/{uid}                 lastBackupAt and counts (for "Restore your data")
 *  - /users/{uid}/rows/{docId}    one record each: table, data (the row as JSON), updatedAt
 *  - /users/{uid}/prefs/{name}    one settings file each: data, updatedAt
 * Room stays the source of truth; this only copies it. Night-sound clips are never sent,
 * run routes only when "Back up run routes" is on.
 */
object CloudBackup {
    private const val ROWS = "rows"
    private const val PREFS = "prefs"
    private const val BATCH = 400

    private val mutex = Mutex()
    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running
    private val _lastBackup = MutableStateFlow(0L)
    val lastBackup: StateFlow<Long> = _lastBackup
    /** Why the last backup failed (null = it didn't), for "Backup failed: …". */
    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError

    private fun db() = FirebaseFirestore.getInstance()
    private fun user(uid: String) = db().collection("users").document(uid)

    // ---- what was synced last (per account, on this phone only) ----

    private class State(val uid: String, val synced: MutableMap<String, Synced>, var lastBackupAt: Long, var decided: Boolean, var lastError: String? = null, var offered: Boolean = false)

    private fun stateFile(context: Context) = File(context.filesDir, "cloud_sync.json")

    private fun load(context: Context, uid: String): State {
        val o = runCatching { JSONObject(stateFile(context).readText()) }.getOrNull()
        if (o == null || o.optString("uid") != uid) return State(uid, mutableMapOf(), 0L, false)
        val m = mutableMapOf<String, Synced>()
        o.optJSONObject("synced")?.let { s -> for (k in s.keys()) s.getJSONArray(k).let { m[k] = Synced(it.getString(0), it.getLong(1)) } }
        return State(uid, m, o.optLong("lastBackupAt"), o.optBoolean("decided"), o.optString("lastError").takeIf { it.isNotEmpty() }, o.optBoolean("offered"))
    }

    private fun save(context: Context, s: State) {
        val synced = JSONObject()
        s.synced.forEach { (k, v) -> synced.put(k, JSONArray().put(v.hash).put(v.updatedAt)) }
        val o = JSONObject().put("uid", s.uid).put("lastBackupAt", s.lastBackupAt).put("decided", s.decided).put("lastError", s.lastError ?: "").put("offered", s.offered).put("synced", synced)
        val f = stateFile(context)
        File(f.parentFile, f.name + ".tmp").apply { writeText(o.toString()) }.renameTo(f)
    }

    /** Forget this phone's sync state (sign-out / account deleted). */
    fun forget(context: Context) {
        stateFile(context).delete()
        _lastBackup.value = 0L
        _lastError.value = null
    }

    /** Last successful backup for the signed-in account on this phone (0 = never). */
    fun refresh(context: Context) {
        val uid = Account.current()?.uid ?: return run { _lastBackup.value = 0L; _lastError.value = null }
        val s = load(context, uid)
        _lastBackup.value = s.lastBackupAt
        _lastError.value = s.lastError
    }

    /** The user has answered "Restore your data" (or there was nothing to restore): backups may start. */
    fun isDecided(context: Context, uid: String) = load(context, uid).decided

    /** "Restore your data" was already offered automatically for this account on this phone. */
    fun wasOffered(context: Context, uid: String) = load(context, uid).offered

    fun markOffered(context: Context, uid: String) {
        val s = load(context, uid)
        s.offered = true
        save(context, s)
    }

    /**
     * True when the cloud backup is worth offering: this phone has no alarms, wake-ups or runs
     * yet, or its newest wake-up / run is older than the backup.
     */
    suspend fun cloudIsNewer(context: Context, summary: CloudSummary): Boolean = withContext(Dispatchers.IO) {
        val db = AlarmDatabase.get(context).openHelper.readableDatabase
        fun long(sql: String) = db.query(sql).use { if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else 0L }
        val items = long("SELECT COUNT(*) FROM alarms") + long("SELECT COUNT(*) FROM wake_log") + long("SELECT COUNT(*) FROM runs")
        if (items == 0L) return@withContext true
        val newest = maxOf(long("SELECT MAX(dismissedAt) FROM wake_log"), long("SELECT MAX(endedAt) FROM runs"), long("SELECT MAX(startedAt) FROM runs"))
        summary.lastBackupAt > newest
    }

    fun markDecided(context: Context, uid: String) {
        val s = load(context, uid)
        s.decided = true
        save(context, s)
    }

    // ---- local snapshot ----

    private class Doc(val table: String, val data: String, val hash: String)

    /** Every record and settings file on this phone, by document id. */
    private fun snapshot(context: Context): Pair<Map<String, Doc>, Map<String, Doc>> {
        val routes = Prefs.get(context).backupRoutes
        val json = LocalBackup.build(context)
        val tables = json.getJSONObject("tables")
        val rows = mutableMapOf<String, Doc>()
        for ((t, keys) in LocalBackup.TABLES) {
            val arr = tables.optJSONArray(t) ?: continue
            val drop = CloudMerge.excludedColumns(t, routes)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                drop.forEach { o.remove(it) }
                val data = o.toString()
                rows[CloudMerge.docId(t, keys.map { k -> o.opt(k)?.takeIf { it != JSONObject.NULL } })] = Doc(t, data, CloudMerge.sha1(data))
            }
        }
        val prefs = mutableMapOf<String, Doc>()
        val p = json.getJSONObject("prefs")
        for (name in p.keys()) {
            val data = p.getJSONObject(name).toString()
            prefs[prefDocId(name)] = Doc(name, data, CloudMerge.sha1(data))
        }
        return rows to prefs
    }

    private fun prefDocId(name: String) = name.replace(':', '_')

    // ---- backup ----

    /** Uploads what changed since last time and removes what was deleted here. */
    suspend fun backup(context: Context) = mutex.withLock {
        val uid = Account.current()?.uid ?: return
        val state = load(context, uid)
        if (!state.decided) return
        _running.value = true
        _lastError.value = null
        try {
            val (rows, prefs) = withContext(Dispatchers.IO) { snapshot(context) }
            val now = System.currentTimeMillis()
            val all = rows.mapKeys { "r/" + it.key } + prefs.mapKeys { "p/" + it.key }
            val plan = CloudMerge.plan(all.mapValues { it.value.hash }, state.synced)
            val ops = plan.write.map { id -> { b: com.google.firebase.firestore.WriteBatch ->
                val d = all.getValue(id)
                b.set(ref(uid, id), mapOf("table" to d.table, "data" to d.data, "updatedAt" to now))
            } } + plan.delete.map { id -> { b: com.google.firebase.firestore.WriteBatch -> b.delete(ref(uid, id)) } }
            for (chunk in ops.chunked(BATCH)) {
                val b = db().batch()
                chunk.forEach { it(b) }
                b.commit().await()
            }
            plan.write.forEach { state.synced[it] = Synced(all.getValue(it).hash, now) }
            plan.delete.forEach { state.synced.remove(it) }
            val tables = LocalBackup.build(context).getJSONObject("tables")
            user(uid).set(
                mapOf(
                    "lastBackupAt" to now,
                    "alarms" to (tables.optJSONArray("alarms")?.length() ?: 0),
                    "runs" to (tables.optJSONArray("runs")?.length() ?: 0),
                    "wakeUps" to (tables.optJSONArray("wake_log")?.length() ?: 0),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
                SetOptions.merge(),
            ).await()
            state.lastBackupAt = now
            state.lastError = null
            save(context, state)
            _lastBackup.value = now
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Keep the real reason for the status line ("Backup failed: …").
            val why = AccountErrors.message(e) ?: e.javaClass.simpleName
            state.lastError = why
            save(context, state)
            _lastError.value = why
            throw e
        } finally {
            _running.value = false
        }
    }

    private fun ref(uid: String, id: String) =
        if (id.startsWith("r/")) user(uid).collection(ROWS).document(id.removePrefix("r/"))
        else user(uid).collection(PREFS).document(id.removePrefix("p/"))

    // ---- restore ----

    /** The backup in the account, if there is one (null = none; throws when offline). */
    suspend fun summary(uid: String): CloudSummary? {
        val d = user(uid).get(Source.SERVER).await() // throws when offline
        val at = d.getLong("lastBackupAt") ?: return null
        return CloudSummary(at, (d.getLong("alarms") ?: 0).toInt(), (d.getLong("runs") ?: 0).toInt(), (d.getLong("wakeUps") ?: 0).toInt())
    }

    /**
     * Merges the cloud backup into this phone: records missing here are added; a record on
     * both sides takes the cloud version only when it's newer. Nothing here is deleted.
     */
    suspend fun restore(context: Context) = mutex.withLock {
        val uid = Account.current()?.uid ?: return
        val state = load(context, uid)
        val rows = user(uid).collection(ROWS).get(Source.SERVER).await()
        val prefs = user(uid).collection(PREFS).get(Source.SERVER).await()
        withContext(Dispatchers.IO) {
            val sql = AlarmDatabase.get(context).openHelper.writableDatabase
            sql.beginTransaction()
            try {
                for (doc in rows.documents) {
                    val table = doc.getString("table") ?: continue
                    val keys = LocalBackup.TABLES[table] ?: continue
                    val data = doc.getString("data") ?: continue
                    val updatedAt = doc.getLong("updatedAt") ?: 0L
                    val id = "r/" + doc.id
                    if (!CloudMerge.cloudWins(state.synced[id]?.updatedAt, updatedAt)) continue
                    val o = JSONObject(data)
                    val columns = LocalBackup.columnsOf(sql, table)
                    val values = ContentValues()
                    for (k in o.keys()) if (k in columns) LocalBackup.put(values, k, o.get(k))
                    if (LocalBackup.exists(sql, table, keys, values)) {
                        values.remove("id")
                        val where = keys.joinToString(" AND ") { k -> if (values.get(k) == null) "`$k` IS NULL" else "`$k` = ?" }
                        sql.update(table, SQLiteDatabase.CONFLICT_IGNORE, values, where, keys.mapNotNull { values.get(it)?.toString() }.toTypedArray())
                    } else {
                        if (values.containsKey("id") && LocalBackup.exists(sql, table, listOf("id"), values)) values.remove("id")
                        sql.insert(table, SQLiteDatabase.CONFLICT_IGNORE, values)
                    }
                    state.synced[id] = Synced(CloudMerge.sha1(data), updatedAt)
                }
                sql.setTransactionSuccessful()
            } finally {
                sql.endTransaction()
            }
            for (doc in prefs.documents) {
                val data = doc.getString("data") ?: continue
                val updatedAt = doc.getLong("updatedAt") ?: 0L
                val id = "p/" + doc.id
                if (!CloudMerge.cloudWins(state.synced[id]?.updatedAt, updatedAt)) continue
                val name = doc.id
                val target = when {
                    name == LocalBackup.SETTINGS -> context.getSharedPreferences(LocalBackup.SETTINGS, Context.MODE_PRIVATE)
                    name.startsWith("dp_") && name.removePrefix("dp_") in LocalBackup.DP_PREFS -> DirectBoot.prefs(context, name.removePrefix("dp_"))
                    else -> null
                } ?: continue
                LocalBackup.restorePrefs(target, JSONObject(data), replace = false, overwrite = true)
                state.synced[id] = Synced(CloudMerge.sha1(data), updatedAt)
            }
        }
        state.decided = true
        save(context, state)
        AlarmScheduler.rescheduleAll(context)
    }

    // ---- delete ----

    /** Deletes everything this account has in Firestore. */
    suspend fun deleteAll(uid: String) {
        for (c in listOf(ROWS, PREFS)) {
            while (true) {
                val page = user(uid).collection(c).limit(BATCH.toLong()).get(Source.SERVER).await()
                if (page.isEmpty) break
                val b = db().batch()
                page.documents.forEach { b.delete(it.reference) }
                b.commit().await()
            }
        }
        user(uid).delete().await()
    }
}
