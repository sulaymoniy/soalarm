package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.data.DayStatus
import com.sulaymoniy.soalarm.data.Streaks
import com.sulaymoniy.soalarm.data.WakeLog
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreaksTest {
    private val today = LocalDate.of(2026, 11, 24)

    private fun log(daysAgo: Long, snoozes: Int = 0) = WakeLog(
        date = today.minusDays(daysAgo).toString(),
        alarmId = 1, ringAt = 0, dismissedAt = 0, snoozesUsed = snoozes, challengeSeconds = 10,
    )

    @Test
    fun emptyLogHasNoStreak() {
        val s = Streaks.summarize(emptyList(), today)
        assertEquals(0, s.current)
        assertEquals(0, s.best)
        assertEquals(DayStatus.NONE, s.days[today])
    }

    @Test
    fun countsCleanDaysEndingToday() {
        val s = Streaks.summarize(listOf(log(0), log(1), log(2)), today)
        assertEquals(3, s.current)
        assertEquals(3, s.best)
    }

    @Test
    fun todayNotLoggedYetKeepsYesterdaysStreak() {
        val s = Streaks.summarize(listOf(log(1), log(2)), today)
        assertEquals(2, s.current)
        assertEquals(DayStatus.MISSED, s.days[today])
    }

    @Test
    fun snoozeBreaksTheStreak() {
        val s = Streaks.summarize(listOf(log(0), log(1, snoozes = 1), log(2), log(3), log(4)), today)
        assertEquals(1, s.current)
        assertEquals(3, s.best)
        assertEquals(DayStatus.SNOOZED, s.days[today.minusDays(1)])
    }

    @Test
    fun anySnoozeOnADayMakesItSnoozed() {
        val s = Streaks.summarize(listOf(log(0), log(0, snoozes = 2)), today)
        assertEquals(0, s.current)
        assertEquals(DayStatus.SNOOZED, s.days[today])
    }

    @Test
    fun gapBreaksTheStreakAndShowsMissed() {
        val s = Streaks.summarize(listOf(log(0), log(2), log(3)), today)
        assertEquals(1, s.current)
        assertEquals(2, s.best)
        assertEquals(DayStatus.MISSED, s.days[today.minusDays(1)])
        assertEquals(DayStatus.NONE, s.days[today.minusDays(10)])
    }

    @Test
    fun heatmapCoversTwelveWeeksEndingToday() {
        val s = Streaks.summarize(listOf(log(0)), today)
        assertEquals(84, s.days.size)
        assertEquals(today, s.days.keys.max())
        assertEquals(today.minusDays(83), s.days.keys.min())
    }
}
