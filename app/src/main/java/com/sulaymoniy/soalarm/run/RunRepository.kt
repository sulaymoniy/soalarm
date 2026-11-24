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

    /** Route points are "lat,lon,speed[,altitude]" separated by ";". */
    suspend fun save(
        context: Context,
        t: RunTracker,
        startedAt: Long,
        plan: RunPlan,
        elevationGainM: Double,
        altitudes: List<Double>,
        shoeId: Long?,
    ): Long = withContext(Dispatchers.IO) {
        if (t.distanceM < 10 && t.movingMs < 30_000) return@withContext 0L // nothing worth keeping
        val route = t.route.mapIndexed { i, p ->
            val alt = altitudes.getOrNull(i)?.takeIf { !it.isNaN() }
            String.format(Locale.US, "%.6f,%.6f,%.2f", p.lat, p.lon, p.speedMps) + (alt?.let { String.format(Locale.US, ",%.1f", it) } ?: "")
        }.joinToString(";")
        com.sulaymoniy.soalarm.widget.Widgets.refresh(context)
        AlarmDatabase.get(context).runDao().insert(
            Run(
                startedAt = startedAt,
                endedAt = System.currentTimeMillis(),
                distanceM = t.distanceM,
                movingMs = t.movingMs,
                indoor = t.usedSteps,
                goalKm = if (plan.mode == RunMode.DISTANCE) plan.distanceKm else 0.0,
                calories = estimateCalories(t.distanceM),
                splits = t.splitsMs.joinToString(","),
                route = route,
                shoeId = shoeId,
                elevationGainM = elevationGainM,
                mode = plan.mode.name,
            ),
        )
    }
}
