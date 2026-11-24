package com.sulaymoniy.soalarm.run

/**
 * Distance, moving time, pace, auto-pause and km splits for one run. Pure Kotlin, unit tested.
 *
 * Outdoor: GPS fixes worse than [MAX_ACCURACY_M] or implying more than [MAX_SPEED_MPS]
 * (an impossible running speed) are ignored. Indoor (treadmill): distance = steps × [strideM].
 * Auto-pause after [AUTO_PAUSE_MS] below [MIN_MOVING_MPS]; resumes on movement.
 */
class RunTracker(val indoor: Boolean, val strideM: Double = DEFAULT_STRIDE_M) {
    data class Point(val lat: Double, val lon: Double, val speedMps: Double, val timeMs: Long)

    val route = mutableListOf<Point>()
    var distanceM = 0.0
        private set
    var movingMs = 0L
        private set
    var autoPaused = false
        private set
    var manualPaused = false

    /** Auto-pause can be turned off in Settings. */
    var autoPauseEnabled = true

    /** Moving time (ms) at which each full kilometre was reached. */
    val splitsMs = mutableListOf<Long>()

    /** Called with the kilometre number each time one is completed. */
    var onKilometre: ((Int) -> Unit)? = null

    val paused: Boolean get() = autoPaused || manualPaused

    private var last: Point? = null
    private var lastTickMs = -1L
    private var slowSince = -1L
    private var lastStepMs = -1L
    private val recentSteps = ArrayDeque<Long>()
    // (moving ms, distance) samples for the current pace.
    private val paceWindow = ArrayDeque<Pair<Long, Double>>()

    /** Returns true if the fix was used. */
    fun onFix(lat: Double, lon: Double, accuracyM: Float, timeMs: Long): Boolean {
        if (indoor || accuracyM > MAX_ACCURACY_M) return false
        val prev = last
        if (prev == null) {
            last = Point(lat, lon, 0.0, timeMs)
            route += last!!
            return true
        }
        val dt = (timeMs - prev.timeMs) / 1000.0
        if (dt <= 0) return false
        val d = Geo.distanceM(prev.lat, prev.lon, lat, lon)
        val speed = d / dt
        if (speed > MAX_SPEED_MPS) return false // a GPS jump, not a runner
        updateMoving(speed >= MIN_MOVING_MPS, timeMs)
        if (!manualPaused && !autoPaused) addDistance(d)
        val p = Point(lat, lon, speed, timeMs)
        last = p
        route += p
        return true
    }

    fun onStep(timeMs: Long) {
        if (!indoor) return
        lastStepMs = timeMs
        recentSteps.addLast(timeMs)
        while (recentSteps.isNotEmpty() && timeMs - recentSteps.first() > 5_000) recentSteps.removeFirst()
        updateMoving(true, timeMs)
        if (!manualPaused) addDistance(strideM)
    }

    /** Call about once a second: advances moving time and checks auto-pause. */
    fun tick(timeMs: Long) {
        if (autoPauseEnabled && indoor && lastStepMs >= 0 && timeMs - lastStepMs > AUTO_PAUSE_MS) autoPaused = true
        if (!indoor) updateMoving(currentSpeedIsMoving(timeMs), timeMs, fromTick = true)
        if (lastTickMs >= 0 && !paused) movingMs += timeMs - lastTickMs
        lastTickMs = timeMs
        paceWindow.addLast(movingMs to distanceM)
        while (paceWindow.size > 1 && movingMs - paceWindow.first().first > PACE_WINDOW_MS) paceWindow.removeFirst()
    }

    /** Seconds per km over the last ~30 s of moving, or null when not enough data. */
    fun currentPaceSecPerKm(): Double? {
        if (paceWindow.size < 2) return null
        val (t0, d0) = paceWindow.first()
        val (t1, d1) = paceWindow.last()
        val d = d1 - d0
        if (d < 20 || t1 - t0 < 10_000) return null
        return (t1 - t0) / 1000.0 / (d / 1000.0)
    }

    fun averagePaceSecPerKm(): Double? =
        if (distanceM < 50) null else movingMs / 1000.0 / (distanceM / 1000.0)

    private fun currentSpeedIsMoving(timeMs: Long): Boolean {
        val p = last ?: return false
        // No fix for a while counts as standing still.
        return timeMs - p.timeMs < 5_000 && p.speedMps >= MIN_MOVING_MPS
    }

    private fun updateMoving(moving: Boolean, timeMs: Long, fromTick: Boolean = false) {
        if (!autoPauseEnabled) {
            autoPaused = false
            return
        }
        if (moving) {
            slowSince = -1L
            autoPaused = false
        } else {
            if (slowSince < 0) slowSince = timeMs
            if (timeMs - slowSince >= AUTO_PAUSE_MS) autoPaused = true
        }
        if (fromTick) Unit
    }

    private fun addDistance(d: Double) {
        val before = distanceM
        distanceM += d
        val kmBefore = (before / 1000).toInt()
        val kmAfter = (distanceM / 1000).toInt()
        for (km in kmBefore + 1..kmAfter) {
            splitsMs += movingMs
            onKilometre?.invoke(km)
        }
    }

    companion object {
        const val MAX_ACCURACY_M = 25f
        const val MAX_SPEED_MPS = 25.0 / 3.6
        const val MIN_MOVING_MPS = 1.0 / 3.6
        const val AUTO_PAUSE_MS = 10_000L
        const val PACE_WINDOW_MS = 30_000L
        const val DEFAULT_STRIDE_M = 0.75

        /** A common rule of thumb: running stride ≈ 0.415 × height (only an estimate). */
        fun strideFromHeightCm(heightCm: Int): Double = (heightCm / 100.0 * 0.415).coerceIn(0.4, 1.4)

        /** "5:50" for 350 s/km. */
        fun formatPace(secPerKm: Double?): String =
            secPerKm?.takeIf { it.isFinite() && it < 60 * 60 }?.let { "%d:%02d".format((it / 60).toInt(), (it % 60).toInt()) } ?: "–:––"

        fun formatDuration(ms: Long): String {
            val s = ms / 1000
            return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
        }

        /** Spoken every km: "2 kilometres. 11 minutes 40. Pace 5 minutes 50 per kilometre." */
        fun announcement(km: Int, movingMs: Long, avgPaceSecPerKm: Double?): String {
            val s = movingMs / 1000
            val time = buildString {
                if (s >= 3600) append("${s / 3600} hours ")
                append("${s / 60 % 60} minutes ${s % 60}")
            }
            val pace = avgPaceSecPerKm?.let { "Pace ${(it / 60).toInt()} minutes ${(it % 60).toInt()} per kilometre." } ?: ""
            return "$km ${if (km == 1) "kilometre" else "kilometres"}. $time. $pace".trim()
        }
    }
}
