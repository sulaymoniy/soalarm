package com.sulaymoniy.soalarm.ring

import kotlin.math.abs
import kotlin.math.atan2

/**
 * Counts push-ups from the elbow angle: one rep is straight arms (> [STRAIGHT_DEG]) → bent
 * (< [BENT_DEG]) → straight again, with at least [MIN_REP_MS] between reps. Frames without
 * a pose (null angle) are ignored. Pure Kotlin, unit tested.
 */
class PushupCounter(private val minRepMs: Long = MIN_REP_MS) {
    enum class State { UNKNOWN, UP, DOWN }

    var count = 0
        private set
    var state = State.UNKNOWN
        private set
    var lastAngle: Double? = null
        private set

    private var lastRepAt = Long.MIN_VALUE / 2

    fun onAngle(angle: Double?, timeMs: Long) {
        if (angle == null) return
        lastAngle = angle
        when (state) {
            State.UNKNOWN -> if (angle > STRAIGHT_DEG) state = State.UP
            State.UP -> if (angle < BENT_DEG) state = State.DOWN
            State.DOWN -> if (angle > STRAIGHT_DEG) {
                state = State.UP
                if (timeMs - lastRepAt >= minRepMs) {
                    count++
                    lastRepAt = timeMs
                }
            }
        }
    }

    companion object {
        const val STRAIGHT_DEG = 150.0
        const val BENT_DEG = 90.0
        const val MIN_REP_MS = 700L

        /** Angle at [b] (degrees, 0..180) formed by points a-b-c. */
        fun angle(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float): Double {
            val r = Math.toDegrees(
                atan2((cy - by).toDouble(), (cx - bx).toDouble()) - atan2((ay - by).toDouble(), (ax - bx).toDouble()),
            )
            val a = abs(r)
            return if (a > 180) 360 - a else a
        }
    }
}
