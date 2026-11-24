package com.sulaymoniy.soalarm.ring

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow

/**
 * Checks "go up [targetSteps] stair steps, then come back down".
 *
 * Steps come from the step detector. With a barometer, the height (from smoothed pressure,
 * calibrated against the first [CALIBRATION_MS] of readings) must first rise by roughly the
 * expected stair height, then fall back close to the start. Without a barometer only the
 * step count is checked (up = first half, down = second half). Pure Kotlin, unit tested.
 */
class StairsTracker(val targetSteps: Int, val hasBarometer: Boolean) {

    enum class Phase { UP, DOWN, DONE }

    var steps = 0
        private set
    var phase = Phase.UP
        private set

    /** Height above the calibrated start, metres (0 until calibrated). */
    var heightM = 0.0
        private set
    var peakM = 0.0
        private set
    var calibrated = false
        private set

    /** Total steps needed: up and back down. */
    val stepsNeeded: Int get() = targetSteps * 2

    /** Expected climb, metres. */
    val expectedHeightM: Double get() = targetSteps * STEP_HEIGHT_M

    private var firstSampleAt = -1L
    private var calibrationSum = 0.0
    private var calibrationCount = 0
    private var baselineAltitude = 0.0
    private var smoothedHPa = Double.NaN
    private val trend = ArrayDeque<Pair<Long, Double>>()

    fun onStep() {
        if (phase == Phase.DONE) return
        steps++
        update()
    }

    fun onPressure(hPa: Double, timeMs: Long) {
        if (phase == Phase.DONE) return
        smoothedHPa = if (smoothedHPa.isNaN()) hPa else smoothedHPa + SMOOTHING * (hPa - smoothedHPa)
        if (!calibrated) {
            if (firstSampleAt < 0) firstSampleAt = timeMs
            calibrationSum += hPa
            calibrationCount++
            if (timeMs - firstSampleAt >= CALIBRATION_MS && calibrationCount >= 3) {
                baselineAltitude = altitude(calibrationSum / calibrationCount)
                smoothedHPa = calibrationSum / calibrationCount
                calibrated = true
            }
            return
        }
        heightM = altitude(smoothedHPa) - baselineAltitude
        peakM = max(peakM, heightM)
        trend.addLast(timeMs to heightM)
        while (trend.isNotEmpty() && timeMs - trend.first().first > TREND_WINDOW_MS) trend.removeFirst()
        update()
    }

    /** +1 going up, -1 going down, 0 level/unknown (from the last few seconds of height). */
    val direction: Int
        get() {
            if (!calibrated || trend.size < 2) return 0
            val change = trend.last().second - trend.first().second
            return when {
                change > TREND_THRESHOLD_M -> 1
                change < -TREND_THRESHOLD_M -> -1
                else -> 0
            }
        }

    val done: Boolean get() = phase == Phase.DONE

    private fun update() {
        if (!hasBarometer) {
            phase = when {
                steps >= stepsNeeded -> Phase.DONE
                steps >= targetSteps -> Phase.DOWN
                else -> Phase.UP
            }
            return
        }
        if (phase == Phase.UP && calibrated && heightM >= expectedHeightM * (1 - HEIGHT_TOLERANCE)) {
            phase = Phase.DOWN
        }
        if (phase == Phase.DOWN && steps >= stepsNeeded && abs(heightM) <= returnToleranceM()) {
            phase = Phase.DONE
        }
    }

    /** How close to the start "back down" must get. */
    fun returnToleranceM(): Double = max(MIN_RETURN_TOLERANCE_M, peakM * RETURN_TOLERANCE)

    companion object {
        const val STEP_HEIGHT_M = 0.17
        const val CALIBRATION_MS = 2_000L
        /** Exponential smoothing factor for pressure (lower = smoother). */
        const val SMOOTHING = 0.15
        /** Accept a climb of at least 60 % of the expected height (barometers drift). */
        const val HEIGHT_TOLERANCE = 0.4
        const val RETURN_TOLERANCE = 0.3
        const val MIN_RETURN_TOLERANCE_M = 0.6
        const val TREND_WINDOW_MS = 3_000L
        const val TREND_THRESHOLD_M = 0.15

        /** International barometric formula, metres above the standard sea-level pressure. */
        fun altitude(hPa: Double): Double = 44330.0 * (1.0 - (hPa / 1013.25).pow(0.190295))
    }
}
