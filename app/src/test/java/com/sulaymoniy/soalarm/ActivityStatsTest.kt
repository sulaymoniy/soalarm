package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.data.Run
import com.sulaymoniy.soalarm.run.ActivityPeriod
import com.sulaymoniy.soalarm.run.ActivityStats
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

class ActivityStatsTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 11, 25) // Wednesday

    private fun run(d: LocalDate, km: Double, min: Long, hour: Int = 7) = Run(
        startedAt = d.atTime(hour, 0).toInstant(zone).toEpochMilli(), endedAt = 0, distanceM = km * 1000,
        movingMs = min * 60_000, indoor = false, goalKm = 0.0, calories = 0, splits = "", route = "",
    )

    @Test
    fun names() {
        val monday = LocalDate.of(2026, 11, 23)
        assertEquals("Monday Evening Run", ActivityStats.generatedName(run(monday, 1.0, 5, hour = 18).startedAt, zone))
        assertEquals("Monday Morning Run", ActivityStats.generatedName(run(monday, 1.0, 5, hour = 6).startedAt, zone))
        assertEquals("Monday Night Run", ActivityStats.generatedName(run(monday, 1.0, 5, hour = 23).startedAt, zone))
    }

    @Test
    fun formats() {
        assertEquals("5'37\"", ActivityStats.paceQuote(337.0))
        assertEquals("5:12:05", ActivityStats.hms((5 * 3600 + 12 * 60 + 5) * 1000L))
    }

    @Test
    fun weekBarsAndTotals() {
        val runs = listOf(run(today, 5.0, 30), run(today.minusDays(1), 3.0, 18), run(today.minusDays(10), 9.0, 60))
        val s = ActivityStats.summarize(runs, ActivityPeriod.Week, today, zone, Locale.ENGLISH)
        assertEquals(7, s.bars.size)
        assertEquals(8.0, s.totalKm, 1e-9)
        assertEquals(2, s.runs)
        assertEquals(360.0, s.avgPaceSec!!, 1e-6) // 48 min / 8 km = 6:00
        assertEquals(5.0, s.bars[2].km, 1e-9) // Wednesday
    }

    @Test
    fun monthYearAll() {
        val runs = listOf(run(today, 5.0, 30), run(today.minusMonths(2), 4.0, 24), run(today.minusYears(1), 10.0, 60))
        assertEquals(30, ActivityStats.summarize(runs, ActivityPeriod.Month, today, zone).bars.size)
        val y = ActivityStats.summarize(runs, ActivityPeriod.Year, today, zone, Locale.ENGLISH)
        assertEquals(12, y.bars.size)
        assertEquals(9.0, y.totalKm, 1e-9)
        val all = ActivityStats.summarize(runs, ActivityPeriod.All, today, zone)
        assertEquals(2, all.bars.size)
        assertEquals(19.0, all.totalKm, 1e-9)
    }

    @Test
    fun labels() {
        assertEquals("November 2026", ActivityStats.periodLabel(ActivityPeriod.Month, today, Locale.ENGLISH))
        assertEquals("Nov 23 – Nov 29", ActivityStats.periodLabel(ActivityPeriod.Week, today, Locale.ENGLISH))
    }
}
