package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.data.DayStatus
import com.sulaymoniy.soalarm.data.StreakRules
import com.sulaymoniy.soalarm.data.Streaks
import com.sulaymoniy.soalarm.data.WakeLog
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreaksTest {
    private val today = LocalDate.of(2026, 11, 24)

    private fun log(daysAgo: Long, snoozes: Int = 0, completed: Boolean = true, ringAt: Long = 0) = WakeLog(
        date = today.minusDays(daysAgo).toString(),
        alarmId = 1, ringAt = ringAt, dismissedAt = 0, snoozesUsed = snoozes, challengeSeconds = 10,
        completed = completed,
    )

    @Test
    fun emptyLogHasNoStreak() {
        val s = Streaks.summarize(emptyList(), today)
        assertEquals(0, s.current)
        assertEquals(0, s.best)
        assertEquals(DayStatus.NONE, s.days[today])
    }

    @Test
    fun countsCleanDays() {
        val s = Streaks.summarize(listOf(log(0), log(1), log(2)), today)
        assertEquals(3, s.current)
        assertEquals(3, s.best)
    }

    @Test
    fun daysWithoutAnAlarmDontBreakTheStreak() {
        // Weekend off: Fri, then Mon and Tue.
        val s = Streaks.summarize(listOf(log(0), log(1), log(4)), today)
        assertEquals(3, s.current)
        assertEquals(DayStatus.NONE, s.days[today.minusDays(2)])
    }

    @Test
    fun snoozeResetsTheStreak() {
        val s = Streaks.summarize(listOf(log(0), log(1, snoozes = 1), log(2), log(3), log(4)), today)
        assertEquals(1, s.current)
        assertEquals(3, s.best)
        assertEquals(DayStatus.SNOOZED, s.days[today.minusDays(1)])
    }

    @Test
    fun notCompletedResetsTheStreak() {
        val s = Streaks.summarize(listOf(log(0, completed = false), log(1), log(2)), today)
        assertEquals(0, s.current)
        assertEquals(2, s.best)
        assertEquals(DayStatus.MISSED, s.days[today])
    }

    @Test
    fun onlyTheFirstAlarmOfTheDayCounts() {
        // 6:00 snoozed, 7:00 clean: the day is snoozed.
        val snoozedFirst = Streaks.summarize(listOf(log(0, snoozes = 1, ringAt = 6), log(0, ringAt = 7)), today)
        assertEquals(0, snoozedFirst.current)
        // 6:00 clean, 9:00 snoozed nap alarm: the day still counts.
        val cleanFirst = Streaks.summarize(listOf(log(0, ringAt = 6), log(0, snoozes = 2, ringAt = 9)), today)
        assertEquals(1, cleanFirst.current)
    }

    @Test
    fun heatmapCoversTwelveWeeksEndingToday() {
        val s = Streaks.summarize(listOf(log(0)), today)
        assertEquals(84, s.days.size)
        assertEquals(today, s.days.keys.max())
        assertEquals(today.minusDays(83), s.days.keys.min())
    }

    // --- One streak day per date: the day's first real alarm decides ---

    @Test
    fun twoAlarmsOnOneDayAddOnlyOneDay() {
        val s = Streaks.summarize(listOf(log(1), log(0, ringAt = 6), log(0, ringAt = 9)), today)
        assertEquals(2, s.current)
    }

    @Test
    fun firstSnoozedThenSecondCompletedResets() {
        val s = Streaks.summarize(listOf(log(1), log(0, snoozes = 1, ringAt = 6), log(0, ringAt = 7)), today)
        assertEquals(0, s.current)
    }

    @Test
    fun aSkippedDayLeavesTheStreakUnchanged() {
        // Yesterday's alarm was skipped, so there is no log for it.
        val s = Streaks.summarize(listOf(log(2), log(0)), today)
        assertEquals(2, s.current)
    }

    @Test
    fun liveRuleTwoAlarmsOnOneDay() {
        val (afterFirst, counted1) = StreakRules.next(4, today.minusDays(1), today, clean = true, firstRingOfDay = true)
        assertEquals(5, afterFirst)
        assertEquals(true, counted1)
        val (afterSecond, counted2) = StreakRules.next(afterFirst, today, today, clean = true, firstRingOfDay = false)
        assertEquals(5, afterSecond)
        assertEquals(false, counted2)
    }

    @Test
    fun liveRuleFirstSnoozedThenSecondCompleted() {
        val (afterFirst, _) = StreakRules.next(4, today.minusDays(1), today, clean = false, firstRingOfDay = true)
        assertEquals(0, afterFirst)
        val (afterSecond, counted) = StreakRules.next(afterFirst, today, today, clean = true, firstRingOfDay = false)
        assertEquals(0, afterSecond)
        assertEquals(false, counted)
    }

    @Test
    fun liveRuleSkipDayUnchanged() {
        // Day before yesterday counted, yesterday skipped (nothing recorded), today counts.
        val (n, _) = StreakRules.next(3, today.minusDays(2), today, clean = true, firstRingOfDay = true)
        assertEquals(4, n)
    }
}
