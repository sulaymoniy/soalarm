package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.run.RunTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RunTrackerTest {
    private val lat0 = 41.3
    private val lon0 = 69.28
    private val mPerDegLat = 111_195.0

    /** Runs north at [mps] for [seconds], one fix per second, starting at metre [fromM]. */
    private fun RunTracker.runNorth(fromM: Double, mps: Double, seconds: Int, startMs: Long, accuracy: Float = 5f): Long {
        var t = startMs
        for (i in 0..seconds) {
            onFix(lat0 + (fromM + mps * i) / mPerDegLat, lon0, accuracy, t)
            tick(t)
            t += 1000
        }
        return t
    }

    @Test
    fun measuresDistanceAndTime() {
        val r = RunTracker(indoor = false)
        r.runNorth(0.0, 3.0, 100, 0)
        r.flush()
        assertEquals(300.0, r.distanceM, 3.0)
        assertEquals(100_000L, r.movingMs)
        assertEquals(333.3, r.averagePaceSecPerKm()!!, 5.0)
    }

    @Test
    fun ignoresInaccurateFixes() {
        val r = RunTracker(indoor = false)
        r.runNorth(0.0, 3.0, 10, 0)
        val before = r.distanceM
        assertFalse(r.onFix(lat0 + 500 / mPerDegLat, lon0, 40f, 11_000))
        assertEquals(before, r.distanceM, 0.001)
    }

    @Test
    fun ignoresImpossibleJumps() {
        val r = RunTracker(indoor = false)
        r.runNorth(0.0, 3.0, 10, 0)
        // 200 m in one second = 720 km/h.
        assertFalse(r.onFix(lat0 + 230 / mPerDegLat, lon0, 5f, 11_000))
        assertEquals(30.0, r.distanceM, 1.0)
    }

    @Test
    fun autoPausesAndResumes() {
        val r = RunTracker(indoor = false)
        var t = r.runNorth(0.0, 3.0, 20, 0)
        val moving = r.movingMs
        t = r.runNorth(60.0, 0.0, 25, t) // standing still
        assertTrue(r.autoPaused)
        // Only the first seconds of standing (speed window + 10 s) count as moving time.
        assertTrue(r.movingMs - moving <= 20_000)
        r.runNorth(60.0, 3.0, 10, t)
        assertFalse(r.autoPaused)
    }

    @Test
    fun recordsKilometreSplits() {
        val r = RunTracker(indoor = false)
        val kms = mutableListOf<Int>()
        r.onKilometre = { kms += it }
        r.runNorth(0.0, 4.0, 520, 0)
        assertEquals(listOf(1, 2), kms)
        assertEquals(2, r.splitsMs.size)
        assertEquals(250_000.0, r.splitsMs[0].toDouble(), 2_000.0)
    }

    @Test
    fun treadmillUsesSteps() {
        val r = RunTracker(indoor = true, strideM = 0.8)
        var t = 0L
        repeat(100) {
            r.onStep(t)
            r.tick(t)
            t += 400
        }
        assertEquals(80.0, r.distanceM, 0.001)
        r.tick(t + 11_000)
        assertTrue(r.autoPaused)
    }

    @Test
    fun formatsAndSpeaks() {
        assertEquals("5:50", RunTracker.formatPace(350.0))
        assertEquals("11:40", RunTracker.formatDuration(700_000))
        assertEquals(
            "2 kilometres. 11 minutes 40. Pace 5 minutes 50 per kilometre.",
            RunTracker.announcement(2, 700_000, 350.0),
        )
        assertEquals(0.75, RunTracker.strideFromHeightCm(181), 0.01)
    }

    @Test
    fun gapWithoutFixesIsNotAPause() {
        val r = RunTracker(indoor = false)
        var t = r.runNorth(0.0, 3.0, 60, 0)
        // Screen off: 30 s of ticks, no fixes, still running.
        repeat(30) { t += 1000; r.tick(t); assertFalse(r.autoPaused) }
        r.runNorth(3.0 * 91, 3.0, 30, t)
        assertFalse(r.autoPaused)
        assertEquals(3.0 * 121, r.distanceM, 3.0 * 121 * 0.03)
    }

    @Test
    fun standingStillJitterAddsLittle() {
        val rnd = java.util.Random(7)
        val r = RunTracker(indoor = false)
        for (i in 0..120) {
            val dn = (rnd.nextDouble() * 2 - 1) * 10
            val de = (rnd.nextDouble() * 2 - 1) * 10
            r.onFix(lat0 + dn / mPerDegLat, lon0 + de / (mPerDegLat * kotlin.math.cos(Math.toRadians(lat0))), 10f, i * 1000L)
            r.tick(i * 1000L)
        }
        assertTrue("added ${r.distanceM} m", r.distanceM < 20)
    }

    @Test
    fun straightKilometreWithNoise() {
        val rnd = java.util.Random(3)
        val r = RunTracker(indoor = false)
        val n = (1000 / 3.0).toInt() + 1
        for (i in 0..n) {
            val north = minOf(i * 3.0, 1000.0) + (rnd.nextDouble() * 2 - 1) * 3
            val east = (rnd.nextDouble() * 2 - 1) * 3
            r.onFix(lat0 + north / mPerDegLat, lon0 + east / (mPerDegLat * kotlin.math.cos(Math.toRadians(lat0))), 5f, i * 1000L)
            r.tick(i * 1000L)
        }
        assertEquals(1000.0, r.distanceM, 20.0)
    }

    @Test
    fun restoreContinuesTheRun() {
        val r = RunTracker(indoor = false)
        val t = r.runNorth(0.0, 3.0, 30, 0)
        val copy = RunTracker(indoor = false).apply { restore(r.snapshot(), awayMs = 5_000) }
        assertEquals(r.distanceM, copy.distanceM, 0.0)
        assertEquals(r.movingMs + 5_000, copy.movingMs)
        // Restarted 10 s later, still running: the gap is bridged.
        copy.runNorth(3.0 * 40, 3.0, 10, t + 9_000)
        copy.flush()
        assertEquals(3.0 * 50, copy.distanceM, 4.0)
    }

    @Test
    fun switchesBetweenGpsAndStepsWithoutLosingDistance() {
        val r = RunTracker(indoor = false, strideM = 0.8)
        var t = r.runNorth(0.0, 3.0, 40, 0)
        r.flush()
        val gps = r.distanceM
        r.switchTo(true)
        repeat(100) { t += 400; r.onStep(t); r.tick(t) }
        assertEquals(gps + 80.0, r.distanceM, 0.01)
        r.switchTo(false)
        // GPS comes back far away (another street): the first fix only sets the start point.
        r.runNorth(5_000.0, 3.0, 20, t + 1000)
        r.flush()
        assertEquals(gps + 80.0 + 60.0, r.distanceM, 6.0)
        assertTrue(r.usedSteps)
    }
}
