package com.sulaymoniy.soalarm.run


/** What kind of run: free, a distance, a time, a pace to hold, or intervals. */
enum class RunMode(val title: String) { FREE("Free run"), DISTANCE("Distance"), TIME("Time"), PACE("Pace goal"), INTERVALS("Intervals") }

/**
 * The plan chosen before a run. Pure Kotlin, unit tested.
 * Intervals: [fastSec] fast, then [easySec] easy, [reps] times.
 */
data class RunPlan(
    val mode: RunMode = RunMode.FREE,
    val distanceKm: Double = 5.0,
    val minutes: Int = 30,
    val paceSecPerKm: Int = 360,
    val fastSec: Int = 60,
    val easySec: Int = 120,
    val reps: Int = 6,
) {
    data class Interval(val fast: Boolean, val rep: Int, val msLeft: Long, val finished: Boolean)

    /** Where the intervals are after [movingMs] of running. */
    fun intervalAt(movingMs: Long): Interval {
        val cycle = (fastSec + easySec) * 1000L
        val total = cycle * reps
        if (movingMs >= total) return Interval(fast = false, rep = reps, msLeft = 0, finished = true)
        val rep = (movingMs / cycle).toInt() + 1
        val inCycle = movingMs % cycle
        return if (inCycle < fastSec * 1000L) {
            Interval(true, rep, fastSec * 1000L - inCycle, false)
        } else {
            Interval(false, rep, cycle - inCycle, false)
        }
    }

    /** True once the distance or time goal is reached (other modes have no end). */
    fun goalReached(distanceM: Double, movingMs: Long): Boolean = when (mode) {
        RunMode.DISTANCE -> distanceM >= distanceKm * 1000
        RunMode.TIME -> movingMs >= minutes * 60_000L
        RunMode.INTERVALS -> intervalAt(movingMs).finished
        else -> false
    }

    fun describe(): String = when (mode) {
        RunMode.FREE -> "Free run"
        RunMode.DISTANCE -> "%.1f km".format(distanceKm)
        RunMode.TIME -> "$minutes min"
        RunMode.PACE -> "Pace ${RunTracker.formatPace(paceSecPerKm.toDouble())} /km"
        RunMode.INTERVALS -> "${fastSec / 60.0}".removeSuffix(".0") + " min fast, " + "${easySec / 60.0}".removeSuffix(".0") + " min easy × $reps"
    }
}

/** Total climb from GPS altitude, smoothed so GPS noise doesn't add up. */
class ElevationGain(private val smoothing: Double = 0.2, private val minStepM: Double = 1.0) {
    var gainM = 0.0
        private set
    private var smooth = Double.NaN
    private var lastCounted = Double.NaN

    fun onAltitude(altM: Double) {
        smooth = if (smooth.isNaN()) altM else smooth + smoothing * (altM - smooth)
        if (lastCounted.isNaN()) lastCounted = smooth
        val d = smooth - lastCounted
        if (d >= minStepM) {
            gainM += d
            lastCounted = smooth
        } else if (d <= -minStepM) {
            lastCounted = smooth
        }
    }
}

/** Kilometres or miles, for display only (everything is stored in metres). */
object RunUnits {
    const val M_PER_MILE = 1609.344

    fun distance(m: Double, miles: Boolean): String =
        if (miles) "%.2f mi".format(m / M_PER_MILE) else "%.2f km".format(m / 1000)

    /** Pace per km or per mile. */
    fun pace(secPerKm: Double?, miles: Boolean): String =
        RunTracker.formatPace(secPerKm?.let { if (miles) it * M_PER_MILE / 1000 else it }) + if (miles) " /mi" else " /km"

    const val SHOE_REMINDER_KM = 600.0
}
