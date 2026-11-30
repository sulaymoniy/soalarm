package com.sulaymoniy.soalarm.stats

import android.content.Context
import androidx.core.content.edit
import com.sulaymoniy.soalarm.BuildConfig
import com.sulaymoniy.soalarm.alarm.DirectBoot
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * One try at a challenge: from its screen starting to PASSED (the challenge itself), FALLBACK
 * (finished with the fallback instead, e.g. math) or ABANDONED (the ring ended without either).
 * Kept on the phone only. Device-protected storage, so alarms before the first unlock count too.
 */
object Attempts {
    enum class Outcome { PASSED, FALLBACK, ABANDONED }

    /** Where the attempt happened: a real alarm, a preview from the editor, or the challenge lab. */
    object Source {
        const val RING = "ring"
        const val PREVIEW = "preview"
        const val TEST = "test"
    }

    private const val PREFS = "attempts"
    private const val CSV = "accuracy.csv"
    private const val HEADER = "time,challenge,source,outcome,seconds,values"

    /** An attempt left open longer than this belongs to an earlier ring. */
    private const val STALE_MS = 2 * 60 * 60_000L

    /** The accuracy test kit (6.1): the full flavor and debug builds only. */
    val kit: Boolean get() = BuildConfig.ACCURACY_KIT || BuildConfig.DEBUG

    // Detector readings for the open attempt: key → (max, sum, count). Kit only.
    private val values = LinkedHashMap<String, FloatArray>()

    /**
     * A challenge screen starts. [key] identifies the step (the same key again, e.g. after a
     * "Roger that" break or a recreated screen, continues the same attempt).
     */
    fun begin(context: Context, type: String, source: String, key: String, now: Long = System.currentTimeMillis()) {
        val p = DirectBoot.prefs(context, PREFS)
        val openKey = p.getString("key", null)
        if (openKey == key && now - p.getLong("start", now) < STALE_MS) return
        if (openKey != null) finish(context, Outcome.ABANDONED, now)
        p.edit(commit = true) {
            putString("key", key)
            putString("type", type)
            putString("source", source)
            putLong("start", now)
        }
        synchronized(values) { values.clear() }
    }

    /** The open attempt ends. Returns false when none was open. */
    fun finish(context: Context, outcome: Outcome, now: Long = System.currentTimeMillis()): Boolean {
        val p = DirectBoot.prefs(context, PREFS)
        val type = p.getString("type", null) ?: return false
        val source = p.getString("source", Source.RING) ?: Source.RING
        val start = p.getLong("start", now)
        p.edit(commit = true) { clear() }
        val ms = (now - start).coerceAtLeast(0)
        // On-device challenge stats (6.3): real alarms only, never previews or tests.
        if (source == Source.RING) ChallengeStats.record(context, type, outcome, ms)
        if (kit) appendCsv(context, now, type, source, outcome, ms)
        synchronized(values) { values.clear() }
        return true
    }

    /** The ring ended (stopped, snoozed) while a challenge was still open. */
    fun abandonOpen(context: Context) {
        finish(context, Outcome.ABANDONED)
    }

    /** A detector reading during the open attempt (kit builds only; free otherwise). */
    fun probe(key: String, value: Float) {
        if (!kit || value.isNaN()) return
        synchronized(values) {
            val v = values.getOrPut(key) { floatArrayOf(value, 0f, 0f) }
            if (value > v[0]) v[0] = value
            v[1] += value
            v[2] += 1f
        }
    }

    /** Average brightness (0..255) of a camera frame from a coarse 16×16 grid (cheap). */
    fun light(b: android.graphics.Bitmap): Float {
        var sum = 0f
        for (gy in 0 until 16) for (gx in 0 until 16) {
            val c = b.getPixel(gx * (b.width - 1) / 15, gy * (b.height - 1) / 15)
            sum += 0.299f * ((c shr 16) and 0xFF) + 0.587f * ((c shr 8) and 0xFF) + 0.114f * (c and 0xFF)
        }
        return sum / 256f
    }

    // ---- The kit's CSV file -----------------------------------------------------------------

    fun csvFile(context: Context): File {
        val dp = if (context.isDeviceProtectedStorage) context else context.createDeviceProtectedStorageContext()
        return File(dp.filesDir, CSV)
    }

    /** Every recorded attempt, newest first (kit builds). */
    fun rows(context: Context): List<List<String>> {
        val f = csvFile(context)
        if (!f.exists()) return emptyList()
        return f.readLines().drop(1).filter { it.isNotBlank() }.map { splitCsv(it) }.reversed()
    }

    fun clearCsv(context: Context) {
        csvFile(context).delete()
    }

    private fun appendCsv(context: Context, now: Long, type: String, source: String, outcome: Outcome, ms: Long) {
        val readings = synchronized(values) {
            // "key=max/average" for each reading.
            values.entries.joinToString(";") { (k, v) -> "$k=${fmt(v[0])}/${fmt(v[1] / v[2].coerceAtLeast(1f))}" }
        }
        val time = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)
            .format(Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()))
        val line = listOf(time, type, source, outcome.name.lowercase(), fmt(ms / 1000f), readings).joinToString(",") { quote(it) }
        runCatching {
            val f = csvFile(context)
            if (!f.exists()) f.writeText(HEADER + "\n")
            f.appendText(line + "\n")
        }
    }

    private fun fmt(v: Float) = String.format(Locale.US, "%.2f", v)

    private fun quote(s: String) = if (s.any { it == ',' || it == '"' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    private fun splitCsv(line: String): List<String> {
        val out = ArrayList<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> { cur.append('"'); i++ }
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> { out += cur.toString(); cur.clear() }
                else -> cur.append(c)
            }
            i++
        }
        out += cur.toString()
        return out
    }
}
