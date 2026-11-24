package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.data.Run
import com.sulaymoniy.soalarm.run.RunStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class RunStatsTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 11, 25) // a Wednesday

    private var nextId = 1L

    private fun run(date: LocalDate, km: Double, kmMs: List<Long> = emptyList()): Run {
        var acc = 0L
        val splits = kmMs.map { acc += it; acc }
        return Run(
            id = nextId++,
            startedAt = date.atTime(7, 0).toInstant(zone).toEpochMilli(),
            endedAt = 0, distanceM = km * 1000, movingMs = splits.lastOrNull() ?: 0, indoor = false,
            goalKm = 0.0, calories = 0, splits = splits.joinToString(","), route = "",
        )
    }

    @Test
    fun recordsAcrossRuns() {
        val runs = listOf(
            run(today.minusDays(3), 5.2, listOf(300_000, 310_000, 305_000, 320_000, 330_000)),
            run(today.minusDays(1), 2.1, listOf(280_000, 290_000)),
        )
        val r = RunStats.records(runs)
        assertEquals(280_000L, r.fastest1kMs)
        assertEquals(1_565_000L, r.fastest5kMs)
        assertEquals(5200.0, r.longestM!!, 0.01)
    }

    @Test
    fun detectsNewRecords() {
        val old = run(today.minusDays(5), 3.0, listOf(330_000, 330_000, 330_000))
        val faster = run(today, 2.0, listOf(300_000, 340_000))
        assertEquals(listOf(RunStats.Record.FASTEST_1K), RunStats.newRecords(faster, listOf(old, faster)))
        // The first run ever isn't a "new record".
        assertTrue(RunStats.newRecords(old, listOf(old)).isEmpty())
    }

    @Test
    fun weeklyStreakCountsWeeksNotDays() {
        val runs = listOf(
            // last week: 3 runs
            run(today.minusDays(7), 3.0), run(today.minusDays(8), 3.0), run(today.minusDays(9), 3.0),
            // the week before: 3 runs
            run(today.minusDays(14), 3.0), run(today.minusDays(15), 3.0), run(today.minusDays(16), 3.0),
            // this week so far: 1 run (not yet at target, doesn't break)
            run(today, 3.0),
        )
        assertEquals(2, RunStats.weeklyStreak(runs, perWeek = 3, today = today, zone = zone))
        assertEquals(3, RunStats.weeklyStreak(runs, perWeek = 1, today = today, zone = zone))
    }

    @Test
    fun aWeekBelowTargetBreaksTheStreak() {
        val runs = listOf(run(today.minusDays(7), 3.0), run(today.minusDays(14), 3.0), run(today.minusDays(15), 3.0))
        assertEquals(0, RunStats.weeklyStreak(runs, perWeek = 2, today = today, zone = zone))
    }

    @Test
    fun totals() {
        val runs = listOf(run(today, 3.0), run(today, 2.0), run(today.minusDays(2), 5.0))
        val daily = RunStats.dailyDistance(runs, today, 30, zone)
        assertEquals(30, daily.size)
        assertEquals(5000.0, daily.last().second, 0.01)
        assertEquals(10_000.0, RunStats.weeklyTotals(runs, today, 8, zone).last().second, 0.01)
        assertEquals(10_000.0, RunStats.monthlyTotals(runs, today, 6, zone).last().second, 0.01)
    }
}
