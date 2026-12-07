package com.sulaymoniy.soalarm.ring

import kotlin.math.abs
import kotlin.math.hypot

/** One pose landmark: x/y normalised to the frame (0..1), [seen] = the model's visibility (0..1). */
data class PosePoint(val x: Float, val y: Float, val seen: Float)

/**
 * What one exercise counts. Indices are MediaPipe pose landmarks on the LEFT side; the right side is
 * always index + 1. The rep angle is a-b-c; [mover] must really rise and fall against [anchor]
 * (push-ups: shoulder against the wrist on the floor; squats: hip against the ankle).
 */
data class RepSpec(
    val a: Int,
    val b: Int,
    val c: Int,
    val mover: Int,
    val anchor: Int,
    val straightDeg: Double,
    val bentDeg: Double,
) {
    companion object {
        val PUSH_UPS = RepSpec(11, 13, 15, mover = 11, anchor = 15, PushupCounter.STRAIGHT_DEG, PushupCounter.BENT_DEG)
        val SQUATS = RepSpec(23, 25, 27, mover = 23, anchor = 27, PushupCounter.SQUAT_STRAIGHT_DEG, PushupCounter.SQUAT_BENT_DEG)
    }
}

/**
 * Counts push-ups / squats from whole pose frames, with three guards against cheating:
 *  1. Nothing counts until the whole body (head, shoulders, hips, knees, ankles) was clearly seen,
 *     inside the frame, for [FULL_BODY_FRAMES] frames in a row. A face alone never starts it.
 *  2. A frame where the whole skeleton jumps (the phone shaking) is dropped, and so is the angle
 *     history, so shake can't walk the angle across the thresholds.
 *  3. A rep needs a real joint bend (median-smoothed angle: straight → bent → straight) AND the body
 *     really travelling: the mover rises/falls against the anchor by [MIN_TRAVEL] torso lengths.
 *     Phone shake moves everything together, so it never adds travel.
 * Pure Kotlin, unit tested.
 */
class BodyRepCounter(private val spec: RepSpec, private val minRepMs: Long = PushupCounter.MIN_REP_MS) {
    var count = 0
        private set
    /** True once the whole body was seen; until then the screen says "Show your whole body". */
    var bodySeen = false
        private set
    var lastAngle: Double? = null
        private set
    var state = PushupCounter.State.UNKNOWN
        private set

    private var fullFrames = 0
    private var lastCenter: PosePoint? = null
    private val angles = ArrayDeque<Double>()
    private var topLift = 0.0
    private var bottomLift = 0.0
    private var lastRepAt = Long.MIN_VALUE / 2

    fun onFrame(pose: List<PosePoint>, w: Int, h: Int, timeMs: Long) {
        if (pose.size <= ANKLE + 1) {
            fullFrames = 0
            lastCenter = null
            angles.clear()
            return
        }
        // 2. Shake: the visible skeleton's centre jumped since the last frame.
        val visible = pose.filter { it.seen >= MIN_SEEN }
        if (visible.isEmpty()) {
            fullFrames = 0
            lastCenter = null
            angles.clear()
            return
        }
        val center = PosePoint(visible.map { it.x }.average().toFloat(), visible.map { it.y }.average().toFloat(), 1f)
        val prev = lastCenter
        lastCenter = center
        if (prev != null && hypot((center.x - prev.x).toDouble(), (center.y - prev.y).toDouble()) > SHAKE_JUMP) {
            angles.clear()
            return
        }
        // 1. Whole body first.
        if (!bodySeen) {
            fullFrames = if (wholeBody(pose)) fullFrames + 1 else 0
            if (fullFrames < FULL_BODY_FRAMES) return
            bodySeen = true
        }
        // 3. The side the camera sees best; its angle and how high the mover is over the anchor.
        val side = listOf(0, 1).maxByOrNull { s -> sideConfidence(pose, s) } ?: return
        if (sideConfidence(pose, side) < MIN_SEEN) return
        fun p(i: Int) = pose[i + side]
        val pa = p(spec.a); val pb = p(spec.b); val pc = p(spec.c)
        val raw = PushupCounter.angle(pa.x * w, pa.y * h, pb.x * w, pb.y * h, pc.x * w, pc.y * h)
        val torso = hypot(((p(SHOULDER).x - p(HIP).x) * w).toDouble(), ((p(SHOULDER).y - p(HIP).y) * h).toDouble())
        if (torso < 1.0) return
        val lift = ((p(spec.anchor).y - p(spec.mover).y) * h) / torso

        angles.addLast(raw)
        while (angles.size > SMOOTH) angles.removeFirst()
        if (angles.size < SMOOTH) return
        val angle = angles.sorted()[SMOOTH / 2]
        lastAngle = angle

        when (state) {
            PushupCounter.State.UNKNOWN -> if (angle > spec.straightDeg) {
                state = PushupCounter.State.UP
                topLift = lift
            }
            PushupCounter.State.UP -> {
                topLift = maxOf(topLift, lift)
                if (angle < spec.bentDeg) {
                    state = PushupCounter.State.DOWN
                    bottomLift = lift
                }
            }
            PushupCounter.State.DOWN -> {
                bottomLift = minOf(bottomLift, lift)
                if (angle > spec.straightDeg) {
                    state = PushupCounter.State.UP
                    if (topLift - bottomLift >= MIN_TRAVEL && timeMs - lastRepAt >= minRepMs) {
                        count++
                        lastRepAt = timeMs
                    }
                    topLift = lift
                }
            }
        }
    }

    private fun sideConfidence(pose: List<PosePoint>, side: Int): Float =
        listOf(spec.a, spec.b, spec.c, spec.mover, spec.anchor, SHOULDER, HIP).minOf { pose[it + side].seen }

    companion object {
        const val NOSE = 0
        const val SHOULDER = 11
        const val HIP = 23
        const val KNEE = 25
        const val ANKLE = 27
        val BODY_GROUPS = listOf(SHOULDER, HIP, KNEE, ANKLE)

        const val MIN_SEEN = 0.5f
        /** "Clearly seen": every body group this sure, for this many frames in a row (~0.3 s). */
        const val CLEAR_SEEN = 0.65f
        const val FULL_BODY_FRAMES = 5
        /** Skeleton centre moving more than this (frame fraction) in one frame = the phone moved. */
        const val SHAKE_JUMP = 0.06
        /** Median of this many frames before the angle is trusted. */
        const val SMOOTH = 5
        /** Mover must rise/fall by this many torso lengths between the top and bottom of a rep. */
        const val MIN_TRAVEL = 0.2

        private fun inFrame(p: PosePoint) = p.x in -0.02f..1.02f && p.y in -0.02f..1.02f

        /** Head plus one clear side of each body group, all inside the picture. */
        fun wholeBody(pose: List<PosePoint>): Boolean {
            if (pose.size <= ANKLE + 1) return false
            val nose = pose[NOSE]
            if (nose.seen < CLEAR_SEEN || !inFrame(nose)) return false
            return BODY_GROUPS.all { g ->
                listOf(pose[g], pose[g + 1]).any { it.seen >= CLEAR_SEEN && inFrame(it) }
            } && run {
                // A real body is tall or long in the picture, not a face-sized cluster.
                val pts = listOf(NOSE, SHOULDER, HIP, KNEE, ANKLE).map { pose[it] } + BODY_GROUPS.map { pose[it + 1] }
                val spanX = pts.maxOf { it.x } - pts.minOf { it.x }
                val spanY = pts.maxOf { it.y } - pts.minOf { it.y }
                maxOf(abs(spanX), abs(spanY)) >= 0.3f
            }
        }
    }
}
