package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.ring.BodyRepCounter
import com.sulaymoniy.soalarm.ring.PosePoint
import com.sulaymoniy.soalarm.ring.RepSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Synthetic side-view poses (1000×1000 frame, 30 fps) for the anti-cheat rep counter. */
class BodyRepCounterTest {

    private val w = 1000
    private val h = 1000
    private val frameMs = 33L

    private class Pose {
        val pts = MutableList(33) { PosePoint(0.5f, 0.5f, 0.1f) }
        /** Sets the left landmark [i] and its right twin (i + 1) with visibility [rightSeen]. */
        fun set(i: Int, x: Double, y: Double, seen: Float = 0.9f, rightSeen: Float = seen) {
            pts[i] = PosePoint(x.toFloat(), y.toFloat(), seen)
            if (i != 0) pts[i + 1] = PosePoint(x.toFloat(), y.toFloat(), rightSeen)
        }
        fun moved(dx: Double, dy: Double) = pts.map { PosePoint(it.x + dx.toFloat(), it.y + dy.toFloat(), it.seen) }
    }

    private fun rad(deg: Double) = deg * PI / 180

    /** Push-up from the side: wrist on the floor, elbow at [elbowDeg]; [elbowOverride] fakes a bad elbow point. */
    private fun pushup(elbowDeg: Double, headOnly: Boolean = false, fakeElbowDeg: Double? = null): Pose {
        val l = 0.12
        val wrist = 0.3 to 0.8
        val d = 2 * l * sin(rad(elbowDeg) / 2)
        val shoulderY = 0.8 - d
        val p = Pose()
        p.set(15, wrist.first, wrist.second, rightSeen = 0.4f)
        p.set(11, 0.3, shoulderY, rightSeen = 0.4f)
        val e = fakeElbowDeg ?: elbowDeg
        // Elbow on the isosceles triangle; a fake elbow keeps the shoulder still (no real travel).
        val dd = 2 * l * sin(rad(e) / 2)
        p.set(13, 0.3 - l * cos(rad(e) / 2), 0.8 - d / 2 + (d - dd) * 0.0, rightSeen = 0.4f)
        p.set(0, 0.24, shoulderY - 0.03)
        if (headOnly) {
            // A close-up face: the model guesses the rest of the body outside the picture, unsure.
            p.set(23, 0.55, 1.3, seen = 0.2f)
            p.set(25, 0.70, 1.5, seen = 0.15f)
            p.set(27, 0.85, 1.7, seen = 0.1f)
        } else {
            p.set(23, 0.55, shoulderY + (0.8 - shoulderY) * 0.3, rightSeen = 0.4f)
            p.set(25, 0.70, shoulderY + (0.8 - shoulderY) * 0.65, rightSeen = 0.4f)
            p.set(27, 0.85, 0.8, rightSeen = 0.4f)
        }
        return p
    }

    /** Squat facing the camera's side: ankle on the floor, knee at [kneeDeg]. */
    private fun squat(kneeDeg: Double, headOnly: Boolean = false): Pose {
        val l = 0.18
        val d = 2 * l * sin(rad(kneeDeg) / 2)
        val hipY = 0.9 - d
        val p = Pose()
        p.set(27, 0.5, 0.9, seen = if (headOnly) 0.1f else 0.9f)
        p.set(25, 0.5 + l * cos(rad(kneeDeg) / 2), 0.9 - d / 2, seen = if (headOnly) 0.15f else 0.9f)
        p.set(23, 0.5, hipY, seen = if (headOnly) 0.2f else 0.9f)
        p.set(11, 0.5, hipY - 0.25)
        p.set(13, 0.55, hipY - 0.15)
        p.set(15, 0.6, hipY - 0.05)
        p.set(0, 0.5, hipY - 0.33)
        return p
    }

    /** Feeds [reps] smooth reps (top → bottom → top, 1.5 s each) after a short pause at the top. */
    private fun run(
        counter: BodyRepCounter,
        reps: Int,
        top: Double,
        bottom: Double,
        pose: (Double) -> Pose,
        shake: (Int) -> Pair<Double, Double> = { 0.0 to 0.0 },
    ) {
        var t = 0L
        var frame = 0
        repeat(10) {
            val (dx, dy) = shake(frame++)
            counter.onFrame(pose(top).moved(dx, dy), w, h, t); t += frameMs
        }
        val perRep = (1500 / frameMs).toInt()
        repeat(reps) {
            for (i in 0 until perRep) {
                val phase = (1 - cos(2 * PI * i / perRep)) / 2 // 0 → 1 → 0
                val (dx, dy) = shake(frame++)
                counter.onFrame(pose(top + (bottom - top) * phase).moved(dx, dy), w, h, t); t += frameMs
            }
        }
        repeat(10) {
            val (dx, dy) = shake(frame++)
            counter.onFrame(pose(top).moved(dx, dy), w, h, t); t += frameMs
        }
    }

    @Test
    fun realPushupsCount() {
        val c = BodyRepCounter(RepSpec.PUSH_UPS)
        run(c, reps = 5, top = 170.0, bottom = 70.0, pose = { pushup(it) })
        assertTrue(c.bodySeen)
        assertEquals(5, c.count)
    }

    @Test
    fun realPushupsWithSmallHandShakeStillCount() {
        val rnd = Random(7)
        val c = BodyRepCounter(RepSpec.PUSH_UPS)
        run(c, 5, 170.0, 70.0, { pushup(it) }) { rnd.nextDouble(-0.01, 0.01) to rnd.nextDouble(-0.01, 0.01) }
        assertEquals(5, c.count)
    }

    @Test
    fun headOnlyNeverCounts() {
        val c = BodyRepCounter(RepSpec.PUSH_UPS)
        run(c, reps = 8, top = 170.0, bottom = 70.0, pose = { pushup(it, headOnly = true) })
        assertFalse(c.bodySeen)
        assertEquals(0, c.count)
    }

    @Test
    fun headOnlyWithShakingNeverCounts() {
        val rnd = Random(1)
        val c = BodyRepCounter(RepSpec.PUSH_UPS)
        run(c, 8, 170.0, 70.0, { pushup(it, headOnly = true) }) { rnd.nextDouble(-0.1, 0.1) to rnd.nextDouble(-0.1, 0.1) }
        assertEquals(0, c.count)
    }

    @Test
    fun shakingPhoneNeverCounts() {
        // The whole body was seen, then the phone shakes: the skeleton jumps around and the elbow
        // point wobbles between straight and bent, but the body itself never goes down.
        val rnd = Random(3)
        val c = BodyRepCounter(RepSpec.PUSH_UPS)
        run(c, 8, 170.0, 70.0, { fake -> pushup(170.0, fakeElbowDeg = fake) }) {
            rnd.nextDouble(-0.05, 0.05) to rnd.nextDouble(-0.05, 0.05)
        }
        assertTrue(c.bodySeen)
        assertEquals(0, c.count)
    }

    @Test
    fun violentShakeDropsFrames() {
        // Big jumps every frame: no frame is trusted, so real-looking angles still don't count.
        val c = BodyRepCounter(RepSpec.PUSH_UPS)
        run(c, 5, 170.0, 70.0, { pushup(it) }) { f -> (if (f % 2 == 0) 0.1 else -0.1) to 0.0 }
        assertEquals(0, c.count)
    }

    @Test
    fun realSquatsCount() {
        val c = BodyRepCounter(RepSpec.SQUATS)
        run(c, reps = 5, top = 175.0, bottom = 95.0, pose = { squat(it) })
        assertTrue(c.bodySeen)
        assertEquals(5, c.count)
    }

    @Test
    fun squatsHeadOnlyNeverCount() {
        val c = BodyRepCounter(RepSpec.SQUATS)
        run(c, reps = 6, top = 175.0, bottom = 95.0, pose = { squat(it, headOnly = true) })
        assertFalse(c.bodySeen)
        assertEquals(0, c.count)
    }

    @Test
    fun shallowSquatsDontCount() {
        val c = BodyRepCounter(RepSpec.SQUATS)
        run(c, reps = 5, top = 175.0, bottom = 140.0, pose = { squat(it) })
        assertEquals(0, c.count)
    }
}
