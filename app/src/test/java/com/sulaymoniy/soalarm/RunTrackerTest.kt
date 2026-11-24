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
        t = r.runNorth(60.0, 0.0, 15, t) // standing still
        assertTrue(r.autoPaused)
        // Only the first ~10 s of standing count as moving time.
        assertTrue(r.movingMs - moving <= 11_000)
        r.runNorth(60.0, 3.0, 5, t)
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
}
