package com.sulaymoniy.soalarm.backup

import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.sulaymoniy.soalarm.alarm.AlarmScheduler
import com.sulaymoniy.soalarm.alarm.DirectBoot
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.data.Streaks
import com.sulaymoniy.soalarm.data.WakeLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * A single-file backup that works without an account: every table (except night-sound clips)
 * and the settings, as JSON. Importing either merges (adds what's missing, keeps what's here)
 * or replaces everything. Older files import too: missing columns take their defaults.
 */
object LocalBackup {
    /** File format; bump when the layout of the file changes (not for new columns). */
    const val FORMAT = 1

    /** Tables in the backup, with the columns that identify "the same record" across phones. */
    internal val TABLES = linkedMapOf(
        "alarms" to listOf("hour", "minute", "days", "label"),
        "wake_log" to listOf("date", "ringAt"),
        "runs" to listOf("startedAt"),
        "shoes" to listOf("name", "addedAt"),
        "sleep_sessions" to listOf("startedAt"),
        "promises" to listOf("date"),
        "custom_challenges" to listOf("name", "startDate", "endDate", "createdAt"),
    )

    /** Normal settings file. */
    internal const val SETTINGS = "soalarm_settings"

    /** Device-protected files worth keeping (streak, soap, promise texts, reminder). */
    internal val DP_PREFS = listOf("streak", "soap", "promise", "promise_reminder")

    class Preview(val alarms: Int, val runs: Int, val wakeUps: Int, val streakDays: Int, val exportedAt: Long, val newer: Boolean)

    // ---- export ----

    suspend fun export(context: Context, out: Uri) = withContext(Dispatchers.IO) {
        val json = build(context)
        context.contentResolver.openOutputStream(out, "wt")!!.use { it.write(json.toString().toByteArray()) }
    }

    fun build(context: Context): JSONObject {
        val db = AlarmDatabase.get(context).openHelper.readableDatabase
        val tables = JSONObject()
        for (t in TABLES.keys) {
            val rows = JSONArray()
            db.query("SELECT * FROM `$t`").use { c -> while (c.moveToNext()) rows.put(row(c)) }
            tables.put(t, rows)
        }
        val prefs = JSONObject()
        prefs.put(SETTINGS, prefsJson(context.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE)))
        for (name in DP_PREFS) prefs.put("dp:$name", prefsJson(DirectBoot.prefs(context, name)))
        return JSONObject()
            .put("app", "SoAlarm")
            .put("format", FORMAT)
            .put("dbVersion", db.version)
            .put("exportedAt", System.currentTimeMillis())
            .put("tables", tables)
            .put("prefs", prefs)
    }

    private fun row(c: Cursor): JSONObject {
        val o = JSONObject()
        for (i in 0 until c.columnCount) {
            val name = c.getColumnName(i)
            when (c.getType(i)) {
                Cursor.FIELD_TYPE_NULL -> o.put(name, JSONObject.NULL)
                Cursor.FIELD_TYPE_INTEGER -> o.put(name, c.getLong(i))
                Cursor.FIELD_TYPE_FLOAT -> o.put(name, c.getDouble(i))
                Cursor.FIELD_TYPE_STRING -> o.put(name, c.getString(i))
                else -> Unit // no blobs in these tables
            }
        }
        return o
    }

    internal fun prefsJson(p: SharedPreferences): JSONObject {
        val o = JSONObject()
        for ((k, v) in p.all) {
            val (type, value) = when (v) {
                is Boolean -> "b" to v
                is Int -> "i" to v
                is Long -> "l" to v
                is Float -> "f" to v.toDouble()
                is String -> "s" to v
                is Set<*> -> "set" to JSONArray(v.map { it.toString() })
                else -> continue
            }
            o.put(k, JSONObject().put("t", type).put("v", value))
        }
        return o
    }

    // ---- import ----

    suspend fun read(context: Context, uri: Uri): JSONObject = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
        val json = JSONObject(text)
        require(json.optString("app") == "SoAlarm" && json.has("tables")) { "not a SoAlarm backup" }
        json
    }

    fun preview(json: JSONObject): Preview {
        val t = json.getJSONObject("tables")
        val logs = t.optJSONArray("wake_log") ?: JSONArray()
        val wake = (0 until logs.length()).mapNotNull { i ->
            val o = logs.getJSONObject(i)
            runCatching {
                WakeLog(
                    date = o.getString("date"), alarmId = o.optLong("alarmId"), ringAt = o.optLong("ringAt"),
                    dismissedAt = o.optLong("dismissedAt"), snoozesUsed = o.optInt("snoozesUsed"),
                    challengeSeconds = o.optInt("challengeSeconds"), completed = o.optLong("completed", 1) != 0L,
                )
            }.getOrNull()
        }
        return Preview(
            alarms = t.optJSONArray("alarms")?.length() ?: 0,
            runs = t.optJSONArray("runs")?.length() ?: 0,
            wakeUps = wake.size,
            streakDays = Streaks.summarize(wake, LocalDate.now()).current,
            exportedAt = json.optLong("exportedAt"),
            newer = json.optInt("format", 1) > FORMAT,
        )
    }

    /** [replace] = wipe and restore; otherwise merge: add what's missing, keep what's here. */
    suspend fun apply(context: Context, json: JSONObject, replace: Boolean) = withContext(Dispatchers.IO) {
        val db = AlarmDatabase.get(context).openHelper.writableDatabase
        val tables = json.getJSONObject("tables")
        db.beginTransaction()
        try {
            for ((t, natural) in TABLES) {
                val rows = tables.optJSONArray(t) ?: continue
                val columns = columnsOf(db, t)
                if (replace) db.delete(t, null, null)
                for (i in 0 until rows.length()) {
                    val o = rows.getJSONObject(i)
                    val values = ContentValues()
                    for (k in o.keys()) if (k in columns) put(values, k, o.get(k))
                    if (replace) {
                        db.insert(t, SQLiteDatabase.CONFLICT_REPLACE, values)
                    } else if (!exists(db, t, natural, values)) {
                        // New here: keep its id if free, otherwise take a new one.
                        val idFree = !values.containsKey("id") || !exists(db, t, listOf("id"), values)
                        if (!idFree) values.remove("id")
                        db.insert(t, SQLiteDatabase.CONFLICT_IGNORE, values)
                    }
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        val prefs = json.optJSONObject("prefs") ?: JSONObject()
        prefs.optJSONObject(SETTINGS)?.let { restorePrefs(context.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE), it, replace) }
        for (name in DP_PREFS) prefs.optJSONObject("dp:$name")?.let { restorePrefs(DirectBoot.prefs(context, name), it, replace) }
        // Alarms from the file ring from now on.
        AlarmScheduler.rescheduleAll(context)
    }

    internal fun columnsOf(db: androidx.sqlite.db.SupportSQLiteDatabase, table: String): Set<String> =
        db.query("PRAGMA table_info(`$table`)").use { c ->
            val name = c.getColumnIndex("name")
            buildSet { while (c.moveToNext()) add(c.getString(name)) }
        }

    internal fun exists(db: androidx.sqlite.db.SupportSQLiteDatabase, table: String, keys: List<String>, v: ContentValues): Boolean {
        if (keys.any { !v.containsKey(it) }) return false
        val where = keys.joinToString(" AND ") { k -> if (v.get(k) == null) "`$k` IS NULL" else "`$k` = ?" }
        val args = keys.mapNotNull { v.get(it)?.toString() }.toTypedArray()
        return db.query("SELECT 1 FROM `$table` WHERE $where LIMIT 1", args).use { it.moveToFirst() }
    }

    internal fun put(v: ContentValues, k: String, x: Any?) {
        when (x) {
            null, JSONObject.NULL -> v.putNull(k)
            is Int -> v.put(k, x.toLong())
            is Long -> v.put(k, x)
            is Double -> v.put(k, x)
            is Boolean -> v.put(k, if (x) 1L else 0L)
            else -> v.put(k, x.toString())
        }
    }

    /** [overwrite] = take the file's value for every key in it (without clearing the others). */
    internal fun restorePrefs(p: SharedPreferences, o: JSONObject, replace: Boolean, overwrite: Boolean = false) {
        val e = p.edit()
        if (replace) e.clear()
        for (k in o.keys()) {
            if (!replace && !overwrite && p.contains(k)) continue
            val item = o.getJSONObject(k)
            when (item.getString("t")) {
                "b" -> e.putBoolean(k, item.getBoolean("v"))
                "i" -> e.putInt(k, item.getInt("v"))
                "l" -> e.putLong(k, item.getLong("v"))
                "f" -> e.putFloat(k, item.getDouble("v").toFloat())
                "s" -> e.putString(k, item.getString("v"))
                "set" -> e.putStringSet(k, item.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() })
            }
        }
        e.apply()
    }

    fun fileName(): String = "soalarm-backup-${LocalDate.now()}.json"
}
