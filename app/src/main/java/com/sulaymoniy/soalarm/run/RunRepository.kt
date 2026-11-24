package com.sulaymoniy.soalarm.run

import android.content.Context
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.data.Run
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** Saves finished runs on the phone. */
object RunRepository {
    /** Assumed body weight for the calorie estimate (there's no weight setting). */
    const val ESTIMATE_WEIGHT_KG = 70.0

    /** Running costs roughly 1 kcal per kg per km; shown as an estimate only. */
    fun estimateCalories(distanceM: Double): Int = (ESTIMATE_WEIGHT_KG * distanceM / 1000.0 * 1.036).toInt()

    suspend fun save(context: Context, t: RunTracker, startedAt: Long, goalKm: Double): Long = withContext(Dispatchers.IO) {
        if (t.distanceM < 10 && t.movingMs < 30_000) return@withContext 0L // nothing worth keeping
        val route = t.route.joinToString(";") { String.format(Locale.US, "%.6f,%.6f,%.2f", it.lat, it.lon, it.speedMps) }
        AlarmDatabase.get(context).runDao().insert(
            Run(
                startedAt = startedAt,
                endedAt = System.currentTimeMillis(),
                distanceM = t.distanceM,
                movingMs = t.movingMs,
                indoor = t.indoor,
                goalKm = goalKm,
                calories = estimateCalories(t.distanceM),
                splits = t.splitsMs.joinToString(","),
                route = route,
            ),
        )
    }
}
