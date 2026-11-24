package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.data.Run
import com.sulaymoniy.soalarm.run.Achievement
import com.sulaymoniy.soalarm.run.ElevationGain
import com.sulaymoniy.soalarm.run.RunMode
import com.sulaymoniy.soalarm.run.RunPlan
import com.sulaymoniy.soalarm.run.RunUnits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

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

    private fun run(day: LocalDate, hour: Int, km: Double) = Run(
        startedAt = day.atTime(hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli(), endedAt = 0, distanceM = km * 1000,
        movingMs = 0, indoor = false, goalKm = 0.0, calories = 0, splits = "", route = "",
    )

    @Test
    fun achievements() {
        val today = LocalDate.of(2026, 11, 25)
        val runs = listOf(
            run(today, 6, 5.2), run(today.minusWeeks(1), 22, 3.0),
            run(today.minusWeeks(2), 12, 3.0), run(today.minusWeeks(3), 12, 3.0),
        )
        val got = Achievement.earned(runs, today, ZoneOffset.UTC)
        assertTrue(Achievement.FIRST_SPLASH in got)
        assertTrue(Achievement.FIVE_ALIVE in got)
        assertFalse(Achievement.DOUBLE_DIGITS in got)
        assertTrue(Achievement.FOUR_WEEK_FLOW in got)
        assertTrue(Achievement.DAWN_PATROL in got)
        assertTrue(Achievement.MOONLIGHT_MILES in got)
        assertFalse(Achievement.FIFTY_CLUB in got)
    }

    @Test
    fun units() {
        assertEquals("5.00 km", RunUnits.distance(5000.0, miles = false))
        assertEquals("3.11 mi", RunUnits.distance(5000.0, miles = true))
        assertEquals("9:39 /mi", RunUnits.pace(360.0, miles = true))
    }
}
