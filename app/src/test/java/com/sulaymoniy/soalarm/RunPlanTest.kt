package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.run.ElevationGain
import com.sulaymoniy.soalarm.run.RunMode
import com.sulaymoniy.soalarm.run.RunPlan
import com.sulaymoniy.soalarm.run.RunUnits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RunPlanTest {
    private val plan = RunPlan(mode = RunMode.INTERVALS, fastSec = 60, easySec = 120, reps = 6)

    @Test
    fun intervalsAlternate() {
        assertTrue(plan.intervalAt(0).fast)
        assertEquals(1, plan.intervalAt(30_000).rep)
        assertFalse(plan.intervalAt(61_000).fast)
        assertEquals(119_000L, plan.intervalAt(61_000).msLeft)
        assertTrue(plan.intervalAt(180_000).fast)
        assertEquals(2, plan.intervalAt(180_000).rep)
        assertTrue(plan.intervalAt(18 * 60_000L).finished)
    }

    @Test
    fun goals() {
        assertTrue(RunPlan(mode = RunMode.DISTANCE, distanceKm = 3.0).goalReached(3000.0, 0))
        assertFalse(RunPlan(mode = RunMode.TIME, minutes = 30).goalReached(0.0, 29 * 60_000L))
        assertFalse(RunPlan(mode = RunMode.FREE).goalReached(99_999.0, 99_999_999))
    }

    @Test
    fun elevationIgnoresNoiseButCountsClimbs() {
        val e = ElevationGain()
        repeat(100) { e.onAltitude(100.0 + if (it % 2 == 0) 0.4 else -0.4) }
        assertTrue(e.gainM < 1.0)
        (0..200).forEach { e.onAltitude(100.0 + it * 0.1) } // a 20 m hill
        assertEquals(20.0, e.gainM, 4.0)
    }

    @Test
    fun units() {
        assertEquals("5.00 km", RunUnits.distance(5000.0, miles = false))
        assertEquals("3.11 mi", RunUnits.distance(5000.0, miles = true))
        assertEquals("9:39 /mi", RunUnits.pace(360.0, miles = true))
    }
}
