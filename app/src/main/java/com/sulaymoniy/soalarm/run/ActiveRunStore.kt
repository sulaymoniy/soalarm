package com.sulaymoniy.soalarm.run

import android.content.Context
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The run in progress, saved to the phone every few seconds so a killed service can pick it
 * up again (START_STICKY, or the next time the app opens). Deleted when the run is finished.
 */
object ActiveRunStore {
    class Saved(
        val indoor: Boolean,
        val strideM: Double,
        val plan: RunPlan,
        val startedAtWall: Long,
        val elevationGainM: Double,
        val altitudes: List<Double>,
        val snapshot: RunTracker.Snapshot,
        /** Time away since the save, in this boot's elapsed-realtime clock. */
        val awayMs: Long,
    )

    private fun file(context: Context) = File(context.noBackupFilesDir, "active_run.json")

    fun exists(context: Context) = file(context).exists()

    fun clear(context: Context) {
        file(context).delete()
    }

    fun save(context: Context, indoor: Boolean, strideM: Double, plan: RunPlan, startedAtWall: Long, elevationGainM: Double, altitudes: List<Double>, s: RunTracker.Snapshot) {
        val json = JSONObject()
            .put("indoor", indoor).put("stride", strideM).put("startedAt", startedAtWall).put("elevation", elevationGainM)
            .put("savedWall", System.currentTimeMillis()).put("savedElapsed", SystemClock.elapsedRealtime())
            .put("mode", plan.mode.name).put("km", plan.distanceKm).put("min", plan.minutes).put("pace", plan.paceSecPerKm)
            .put("fast", plan.fastSec).put("easy", plan.easySec).put("reps", plan.reps)
            .put("distance", s.distanceM).put("moving", s.movingMs).put("auto", s.autoPaused).put("manual", s.manualPaused).put("steps", s.usedSteps)
            .put("aLat", if (s.anchorLat.isNaN()) JSONObject.NULL else s.anchorLat)
            .put("aLon", if (s.anchorLon.isNaN()) JSONObject.NULL else s.anchorLon)
            .put("splits", JSONArray(s.splitsMs))
            .put("alt", JSONArray(altitudes.map { if (it.isNaN()) JSONObject.NULL else it }))
            .put("route", JSONArray(s.route.map { JSONArray(listOf(it.lat, it.lon, it.speedMps, it.timeMs)) }))
        val f = file(context)
        val tmp = File(f.parentFile, f.name + ".tmp")
        runCatching {
            tmp.writeText(json.toString())
            tmp.renameTo(f)
        }
    }

    fun load(context: Context): Saved? = runCatching {
        val j = JSONObject(file(context).readText())
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val awayWall = (nowWall - j.getLong("savedWall")).coerceAtLeast(0)
        // Route times are elapsed-realtime; shift them into this boot's clock (0 if same boot).
        val shift = nowElapsed - j.getLong("savedElapsed") - awayWall
        val route = j.getJSONArray("route").let { a ->
            (0 until a.length()).map { i ->
                val p = a.getJSONArray(i)
                RunTracker.Point(p.getDouble(0), p.getDouble(1), p.getDouble(2), p.getLong(3) + shift)
            }
        }
        val splits = j.getJSONArray("splits").let { a -> (0 until a.length()).map { a.getLong(it) } }
        val alt = j.getJSONArray("alt").let { a -> (0 until a.length()).map { if (a.isNull(it)) Double.NaN else a.getDouble(it) } }
        Saved(
            indoor = j.getBoolean("indoor"),
            strideM = j.getDouble("stride"),
            plan = RunPlan(
                mode = runCatching { RunMode.valueOf(j.getString("mode")) }.getOrDefault(RunMode.FREE),
                distanceKm = j.getDouble("km"), minutes = j.getInt("min"), paceSecPerKm = j.getInt("pace"),
                fastSec = j.getInt("fast"), easySec = j.getInt("easy"), reps = j.getInt("reps"),
            ),
            startedAtWall = j.getLong("startedAt"),
            elevationGainM = j.getDouble("elevation"),
            altitudes = alt,
            snapshot = RunTracker.Snapshot(
                distanceM = j.getDouble("distance"),
                movingMs = j.getLong("moving"),
                splitsMs = splits,
                route = route,
                autoPaused = j.getBoolean("auto"),
                manualPaused = j.getBoolean("manual"),
                usedSteps = j.optBoolean("steps", false),
                anchorLat = if (j.isNull("aLat")) Double.NaN else j.getDouble("aLat"),
                anchorLon = if (j.isNull("aLon")) Double.NaN else j.getDouble("aLon"),
            ),
            awayMs = awayWall,
        )
    }.getOrNull()
}
