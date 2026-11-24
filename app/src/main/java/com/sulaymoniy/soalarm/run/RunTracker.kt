package com.sulaymoniy.soalarm.run

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.plural
import com.sulaymoniy.soalarm.i18n.str

/**
 * Distance, moving time, pace, auto-pause and km splits for one run. Pure Kotlin, unit tested.
 *
 * Outdoor: fixes worse than [MAX_ACCURACY_M] are ignored; one implying more than
 * [MAX_SPEED_MPS] is a GPS jump (after [MAX_REJECTS] in a row the tracker re-anchors there).
 * Positions go through a small Kalman filter, and distance only counts once the smoothed
 * position has moved at least the fix accuracy from the last counted point (unless the phone
 * reports real movement), so standing-still jitter adds nothing.
 *
 * Auto-pause comes only from real low speed over consecutive fixes, never from missing fixes:
 * a gap (screen off, tunnel) is bridged with the straight line across it when plausible.
 * Indoor (treadmill): distance = steps x [strideM].
 */
class RunTracker(indoor: Boolean, val strideM: Double = DEFAULT_STRIDE_M) {
    /** Counting steps (true) or following GPS (false); can change during the run. */
    var indoor = indoor
        private set

    /** Steps were used at some point (stored with the run as "indoor"). */
    var usedSteps = indoor
        private set

    /**
     * Switch between GPS and steps without losing anything: distance and time carry on; the
     * first GPS fix after switching only sets the starting point.
     */
    fun switchTo(indoor: Boolean) {
        if (indoor == this.indoor) return
        this.indoor = indoor
        if (indoor) usedSteps = true
        autoPaused = false
        slowSince = -1L
        lastStepMs = -1L
        recentSteps.clear()
        kVar = -1.0
    }

    data class Point(val lat: Double, val lon: Double, val speedMps: Double, val timeMs: Long)

    /** Everything needed to continue a run after the service restarts. */
    data class Snapshot(
        val distanceM: Double,
        val movingMs: Long,
        val splitsMs: List<Long>,
        val route: List<Point>,
        val autoPaused: Boolean,
        val manualPaused: Boolean,
        val usedSteps: Boolean = false,
        /** The last counted position (distance from it to the route's end isn't counted yet). */
        val anchorLat: Double = Double.NaN,
        val anchorLon: Double = Double.NaN,
    )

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
        set(value) {
            field = value
            if (!value) autoPaused = false
        }

    /** Moving time (ms) at which each full kilometre was reached. */
    val splitsMs = mutableListOf<Long>()

    /** Called with the kilometre number each time one is completed. */
    var onKilometre: ((Int) -> Unit)? = null

    val paused: Boolean get() = autoPaused || manualPaused

    // Kalman state (degrees) and its variance (m²); < 0 = no estimate yet.
    private var kLat = 0.0
    private var kLon = 0.0
    private var kVar = -1.0
    private var vLat = 0.0
    private var vLon = 0.0
    private var anchorLat = 0.0
    private var anchorLon = 0.0
    private var lastFixMs = -1L
    private var rejects = 0
    private val history = ArrayDeque<Point>()

    private var lastTickMs = -1L
    private var slowSince = -1L
    private var lastStepMs = -1L
    private val recentSteps = ArrayDeque<Long>()
    // (moving ms, distance) samples for the current pace.
    private val paceWindow = ArrayDeque<Pair<Long, Double>>()

    /**
     * A location fix. [speedMps] is the phone's own (Doppler) speed when it has one.
     * Returns true if the fix was used (then exactly one route point was added).
     */
    fun onFix(lat: Double, lon: Double, accuracyM: Float, timeMs: Long, speedMps: Double? = null): Boolean {
        if (indoor || accuracyM > MAX_ACCURACY_M) return false
        val acc = maxOf(accuracyM.toDouble(), 1.0)
        if (kVar < 0) {
            reset(lat, lon, acc, timeMs)
            return true
        }
        val dt = (timeMs - lastFixMs) / 1000.0
        if (dt <= 0) return false
        val fromLast = Geo.distanceM(kLat, kLon, lat, lon)
        if (fromLast / dt > MAX_SPEED_MPS && fromLast > acc) {
            // A jump. If it keeps happening, the old position was the wrong one.
            if (++rejects < MAX_REJECTS) return false
            reset(lat, lon, acc, timeMs)
            return true
        }
        rejects = 0

        if (timeMs - lastFixMs > GAP_MS) {
            // No fixes for a while is not a pause: bridge the gap with a straight line.
            val d = Geo.distanceM(anchorLat, anchorLon, lat, lon)
            if (!paused && d >= acc) addDistance(d)
            val fromLat = kLat
            val fromLon = kLon
            reset(lat, lon, acc, timeMs, speedMps ?: (d / dt))
            vLat = (lat - fromLat) / dt
            vLon = (lon - fromLon) / dt
            return true
        }

        // Kalman gain (uncertainty grows with time, each fix pulls by its accuracy), used in
        // an alpha-beta step with a velocity term so a steady runner isn't trailed by lag.
        kVar += dt * PROCESS_MPS * PROCESS_MPS
        val k = kVar / (kVar + acc * acc)
        kVar *= 1 - k
        val predLat = kLat + vLat * dt
        val predLon = kLon + vLon * dt
        val rLat = lat - predLat
        val rLon = lon - predLon
        val beta = k * k / (2 - k) / 2
        kLat = predLat + k * rLat
        kLon = predLon + k * rLon
        vLat += beta * rLat / dt
        vLon += beta * rLon / dt
        lastFixMs = timeMs

        history.addLast(Point(kLat, kLon, 0.0, timeMs))
        while (history.size > 2 && timeMs - history[1].timeMs >= SPEED_WINDOW_MS) history.removeFirst()
        val speed = speedMps ?: windowSpeed()
        if (!speed.isNaN()) updateMoving(speed >= MIN_MOVING_MPS, timeMs)
        if (!speed.isNaN() && speed < MIN_MOVING_MPS) {
            // Standing: don't let jitter build up a velocity.
            vLat = 0.0
            vLon = 0.0
        }

        val reallyMoving = speedMps != null && speedMps >= MIN_MOVING_MPS
        val threshold = if (reallyMoving) MIN_STEP_M else maxOf(acc * STILL_FACTOR, MIN_STEP_M)
        val d = Geo.distanceM(anchorLat, anchorLon, kLat, kLon)
        if (paused) {
            anchorLat = kLat
            anchorLon = kLon
        } else if (d >= threshold) {
            addDistance(d)
            anchorLat = kLat
            anchorLon = kLon
        }
        route += Point(kLat, kLon, if (speed.isNaN()) 0.0 else speed, timeMs)
        return true
    }

    private fun reset(lat: Double, lon: Double, acc: Double, timeMs: Long, speed: Double = 0.0) {
        kLat = lat
        kLon = lon
        kVar = acc * acc
        vLat = 0.0
        vLon = 0.0
        anchorLat = lat
        anchorLon = lon
        lastFixMs = timeMs
        rejects = 0
        history.clear()
        history.addLast(Point(lat, lon, 0.0, timeMs))
        route += Point(lat, lon, speed, timeMs)
    }

    /** Speed of the smoothed position over the last few seconds, NaN until there's enough. */
    private fun windowSpeed(): Double {
        val a = history.first()
        val b = history.last()
        val dt = (b.timeMs - a.timeMs) / 1000.0
        return if (dt < 3) Double.NaN else Geo.distanceM(a.lat, a.lon, b.lat, b.lon) / dt
    }

    /** At the end of a run: count the last bit still below the step threshold. */
    fun flush() {
        if (indoor || kVar < 0 || paused) return
        val d = Geo.distanceM(anchorLat, anchorLon, kLat, kLon)
        if (d >= MIN_STEP_M) addDistance(d)
        anchorLat = kLat
        anchorLon = kLon
    }

    fun snapshot() = Snapshot(distanceM, movingMs, splitsMs.toList(), route.toList(), autoPaused, manualPaused, usedSteps, anchorLat, anchorLon)

    /** Continue from [s]; [awayMs] of untracked time counts as moving unless paused. */
    fun restore(s: Snapshot, awayMs: Long = 0) {
        distanceM = s.distanceM
        movingMs = s.movingMs + if (!s.autoPaused && !s.manualPaused) awayMs.coerceIn(0, MAX_AWAY_MS) else 0
        splitsMs.clear()
        splitsMs += s.splitsMs
        route.clear()
        route += s.route
        autoPaused = s.autoPaused && autoPauseEnabled
        manualPaused = s.manualPaused
        usedSteps = usedSteps || s.usedSteps
        s.route.lastOrNull()?.let { p ->
            kLat = p.lat
            kLon = p.lon
            kVar = 25.0
            vLat = 0.0
            vLon = 0.0
            anchorLat = if (s.anchorLat.isNaN()) p.lat else s.anchorLat
            anchorLon = if (s.anchorLon.isNaN()) p.lon else s.anchorLon
            lastFixMs = p.timeMs
            history.clear()
            history.addLast(p)
            s.route.getOrNull(s.route.size - 2)?.let { q ->
                val dt = (p.timeMs - q.timeMs) / 1000.0
                if (dt > 0) {
                    vLat = (p.lat - q.lat) / dt
                    vLon = (p.lon - q.lon) / dt
                }
            }
        }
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

    private fun updateMoving(moving: Boolean, timeMs: Long) {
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
        const val MIN_MOVING_MPS = 0.5
        const val MIN_STEP_M = 2.0
        const val STILL_FACTOR = 1.5
        const val PROCESS_MPS = 4.0
        const val SPEED_WINDOW_MS = 5_000L
        const val GAP_MS = 5_000L
        const val MAX_REJECTS = 4
        const val MAX_AWAY_MS = 30 * 60_000L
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
                if (s >= 3600) append(plural(R.plurals.pl_hours, (s / 3600).toInt(), s / 3600) + " ")
                append(plural(R.plurals.pl_minutes_and, (s / 60 % 60).toInt(), s / 60 % 60, s % 60))
            }
            val pace = avgPaceSecPerKm?.let { str(R.string.pace_x_minutes_x_per_kilometre, (it / 60).toInt(), (it % 60).toInt()) } ?: ""
            return (plural(R.plurals.pl_kilometres, km, km) + ". $time. $pace").trim()
        }
    }
}
