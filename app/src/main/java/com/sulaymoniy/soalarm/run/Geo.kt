package com.sulaymoniy.soalarm.run

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Small geo helpers. Pure Kotlin, unit tested. */
object Geo {
    private const val EARTH_RADIUS_M = 6_371_000.0

    /** Great-circle distance in metres (haversine). */
    fun distanceM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * EARTH_RADIUS_M * atan2(sqrt(a), sqrt(1 - a))
    }
}

/**
 * The "step outside" check: a start point with accuracy ≤ [MAX_ACCURACY_M], then the alarm
 * may stop once the user is ≥ [TARGET_M] away in a straight line with good accuracy on
 * [READINGS_NEEDED] readings in a row, so a single GPS jump can't stop it.
 */
class RunStartChecker {
    var start: Pair<Double, Double>? = null
        private set
    var distanceM = 0.0
        private set
    var lastAccuracyM: Float? = null
        private set
    private var goodInARow = 0

    val done: Boolean get() = goodInARow >= READINGS_NEEDED

    fun onFix(lat: Double, lon: Double, accuracyM: Float) {
        lastAccuracyM = accuracyM
        val s = start
        if (s == null) {
            if (accuracyM <= MAX_ACCURACY_M) start = lat to lon
            return
        }
        distanceM = Geo.distanceM(s.first, s.second, lat, lon)
        goodInARow = if (distanceM >= TARGET_M && accuracyM <= MAX_ACCURACY_M) goodInARow + 1 else 0
    }

    companion object {
        const val TARGET_M = 50.0
        const val MAX_ACCURACY_M = 20f
        const val READINGS_NEEDED = 2
    }
}
