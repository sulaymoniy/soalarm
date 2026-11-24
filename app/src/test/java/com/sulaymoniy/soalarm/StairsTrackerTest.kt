package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.ring.StairsTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class StairsTrackerTest {
    private val start = 1013.0

    /** Pressure at [heightM] above the start (inverse of the barometric formula). */
    private fun pressureAt(heightM: Double): Double {
        val base = StairsTracker.altitude(start)
        return 1013.25 * (1 - (base + heightM) / 44330.0).pow(1 / 0.190295)
    }

    private var t = 0L

    private fun StairsTracker.hold(heightM: Double, ms: Long) {
        val end = t + ms
        while (t < end) {
            onPressure(pressureAt(heightM), t)
            t += 100
        }
    }

    private fun StairsTracker.climb(from: Double, to: Double, steps: Int) {
        for (i in 1..steps) {
            onStep()
            hold(from + (to - from) * i / steps, 600)
        }
    }

    @Test
    fun upThenDownCompletes() {
        val s = StairsTracker(15, hasBarometer = true)
        s.hold(0.0, 2500)
        assertTrue(s.calibrated)
        s.climb(0.0, 15 * 0.17, 15)
        s.hold(15 * 0.17, 3000)
        assertEquals(StairsTracker.Phase.DOWN, s.phase)
        s.climb(15 * 0.17, 0.0, 15)
        s.hold(0.0, 4000)
        assertTrue(s.done)
    }

    @Test
    fun walkingOnFlatGroundIsNotEnough() {
        val s = StairsTracker(15, hasBarometer = true)
        s.hold(0.0, 2500)
        s.climb(0.0, 0.0, 40)
        assertFalse(s.done)
        assertEquals(StairsTracker.Phase.UP, s.phase)
    }

    @Test
    fun stayingUpstairsIsNotEnough() {
        val s = StairsTracker(10, hasBarometer = true)
        s.hold(0.0, 2500)
        s.climb(0.0, 1.7, 10)
        s.hold(1.7, 3000)
        s.climb(1.7, 1.7, 10) // steps, but no descent
        assertFalse(s.done)
        assertEquals(StairsTracker.Phase.DOWN, s.phase)
    }

    @Test
    fun noisyBarometerStillWorks() {
        val s = StairsTracker(20, hasBarometer = true)
        val rnd = java.util.Random(1)
        fun noisyHold(h: Double, ms: Long) {
            val end = t + ms
            while (t < end) {
                s.onPressure(pressureAt(h) + rnd.nextGaussian() * 0.01, t)
                t += 100
            }
        }
        noisyHold(0.0, 2500)
        for (i in 1..20) { s.onStep(); noisyHold(i * 0.17, 600) }
        noisyHold(20 * 0.17, 3000)
        for (i in 19 downTo 0) { s.onStep(); noisyHold(i * 0.17, 600) }
        noisyHold(0.0, 4000)
        assertTrue(s.done)
    }

    @Test
    fun withoutBarometerStepsOnly() {
        val s = StairsTracker(10, hasBarometer = false)
        repeat(10) { s.onStep() }
        assertEquals(StairsTracker.Phase.DOWN, s.phase)
        repeat(9) { s.onStep() }
        assertFalse(s.done)
        s.onStep()
        assertTrue(s.done)
    }
}
