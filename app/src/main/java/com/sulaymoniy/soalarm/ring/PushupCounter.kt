package com.sulaymoniy.soalarm.ring

import kotlin.math.abs
import kotlin.math.atan2

/**
 * Counts reps from one joint angle: push-ups use the elbow, squats the knee. One rep is
 * straight (> [straightDeg]) → bent (< [bentDeg]) → straight again, with at least
 * [MIN_REP_MS] between reps. Frames without a pose (null angle) are ignored. Pure Kotlin, unit tested.
 */
class PushupCounter(
    private val minRepMs: Long = MIN_REP_MS,
    private val straightDeg: Double = STRAIGHT_DEG,
    private val bentDeg: Double = BENT_DEG,
) {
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
            State.UNKNOWN -> if (angle > straightDeg) state = State.UP
            State.UP -> if (angle < bentDeg) state = State.DOWN
            State.DOWN -> if (angle > straightDeg) {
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

        /** Squats: standing legs are nearly straight; a rep needs the knees bent past ~110°. */
        const val SQUAT_STRAIGHT_DEG = 155.0
        const val SQUAT_BENT_DEG = 110.0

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
