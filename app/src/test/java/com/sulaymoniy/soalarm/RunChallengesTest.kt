package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.data.ChallengePeriod
import com.sulaymoniy.soalarm.data.CustomChallenge
import com.sulaymoniy.soalarm.data.Run
import com.sulaymoniy.soalarm.data.RunChallenges
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

class RunChallengesTest {
    private val utc = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 11, 24) // a Tuesday

    private fun run(d: LocalDate, hour: Int, km: Double) = Run(
        startedAt = d.atTime(hour, 0).toInstant(utc).toEpochMilli(), endedAt = 0, distanceM = km * 1000,
        movingMs = 0, indoor = false, goalKm = 0.0, calories = 0, splits = "", route = "",
    )

    @Test
    fun renewsEveryWeekAndMonth() {
        val now = RunChallenges.current(today, emptyList())
        val week = now.filter { it.period == ChallengePeriod.WEEK }
        assertEquals(3, week.size)
        assertEquals(LocalDate.of(2026, 11, 23), week.first().start)
        assertEquals(LocalDate.of(2026, 11, 29), week.first().end)
        val month = now.filter { it.period == ChallengePeriod.MONTH }
        assertEquals(4, month.size)
        assertEquals(1, month.count { it.featured })
        assertEquals(7L, RunChallenges.daysLeft(month.first(), today))
        // The monthly theme changes from month to month.
        val nextTheme = RunChallenges.monthly(YearMonth.of(2026, 12)).first { it.featured }.title
        assertFalse(nextTheme == month.first { it.featured }.title)
    }

    @Test
    fun progressAndCompletion() {
        val c = RunChallenges.monthly(YearMonth.of(2026, 11)).first { it.templateId == "month_25" }
        val runs = listOf(run(today.minusDays(20), 9, 10.0), run(today.minusDays(5), 9, 16.0), run(LocalDate.of(2026, 10, 30), 9, 50.0))
        val p = RunChallenges.progress(c, runs, emptyList(), utc)
        assertEquals(26.0, p.value, 1e-9)
        assertEquals(today.minusDays(5), p.completedOn)
        assertTrue(p.done)
        val c100 = RunChallenges.monthly(YearMonth.of(2026, 11)).first { it.templateId == "month_100" }
        assertNull(RunChallenges.progress(c100, runs, emptyList(), utc).completedOn)
    }

    @Test
    fun customAndHistory() {
        val custom = CustomChallenge(id = 4, name = "", metric = "RUNS", target = 2.0, startDate = "2026-11-01", endDate = "2026-11-10", createdAt = 0)
        val c = RunChallenges.custom(custom)
        assertEquals("2 runs", c.title)
        assertFalse(RunChallenges.current(today, listOf(custom)).any { it.customId == 4L })
        val past = RunChallenges.past(today, LocalDate.of(2026, 9, 15), listOf(custom))
        assertTrue(past.any { it.customId == 4L })
        assertEquals(8, past.count { it.period == ChallengePeriod.MONTH }) // October and September
        assertTrue(past.none { it.end >= today })
    }
}
