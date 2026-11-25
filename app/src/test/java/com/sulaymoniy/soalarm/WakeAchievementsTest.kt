package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.data.Achievements
import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.data.Earned
import com.sulaymoniy.soalarm.data.WakeLog
import com.sulaymoniy.soalarm.ring.MathLevel
import com.sulaymoniy.soalarm.ui.BadgeFamily
import com.sulaymoniy.soalarm.ui.designFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** Every wake achievement against its description, and progress by the same rules. */
class WakeAchievementsTest {
    private val utc = ZoneOffset.UTC
    private val day = LocalDate.of(2026, 11, 2) // a Monday
    private val today = LocalDate.of(2027, 6, 1)
    private fun ms(d: LocalDate, h: Int, m: Int = 0) = d.atTime(h, m).toInstant(utc).toEpochMilli()

    private fun log(
        d: LocalDate, hour: Int = 7, snoozes: Int = 0, challenges: String = "WASH_HANDS:0",
        type: String = Challenge.WASH, completed: Boolean = true, minute: Int = 0,
    ) = WakeLog(
        date = d.toString(), alarmId = 1, ringAt = ms(d, hour, minute), dismissedAt = ms(d, hour, minute + 2), snoozesUsed = snoozes,
        challengeSeconds = 20, challengeType = type, completed = completed, challenges = challenges,
    )

    /** An old log (before the challenge list): decodes to ChallengeStep(type, -1). */
    private fun oldLog(d: LocalDate, type: String) = log(d, challenges = "", type = type)

    private fun wake(logs: List<WakeLog>) = Achievements.wake(logs, utc, today)
    private fun date(logs: List<WakeLog>, id: String): LocalDate? = wake(logs).first { it.def.id == id }.date
    private fun progress(logs: List<WakeLog>, id: String) = Achievements.wakeProgress(logs, utc, today).getValue(id)
    private fun days(n: Int, from: LocalDate = day) = (0 until n).map { from.plusDays(it.toLong()) }

    @Test
    fun firstMorningCountsOnlyTheDaysFirstAlarm() {
        // Day 1: first alarm snoozed, a later one clean (not a clean morning). Day 2: clean.
        val logs = listOf(log(day, 6, snoozes = 1), log(day, 8), log(day.plusDays(1)))
        assertEquals(day.plusDays(1), date(logs, "first_morning"))
        assertNull(date(logs.take(2), "first_morning"))
        assertEquals(0.0, progress(logs.take(2), "first_morning").current, 0.0)
    }

    @Test
    fun streaksSkipDaysWithoutAlarmsAndBreakOnSnoozeOrMiss() {
        val logs = listOf(log(day), log(day.plusDays(1)), log(day.plusDays(5))) // days 2-4: no alarm
        assertEquals(day.plusDays(5), date(logs, "streak_3"))
        val broken = listOf(log(day), log(day.plusDays(1), snoozes = 1), log(day.plusDays(2)), log(day.plusDays(3), completed = false), log(day.plusDays(4)))
        assertNull(date(broken, "streak_3"))
        assertEquals(1.0, progress(broken, "streak_3").current, 0.0)
    }

    @Test
    fun snoozeFreeWeekFollowsTheStreakRule() {
        // 7 clean mornings over 8 calendar days: day 3 has no alarm (doesn't break it), and
        // day 1 has a second, snoozed alarm (only the first alarm of the day counts).
        val d = days(8).filter { it != day.plusDays(3) }
        val logs = d.map { log(it) } + log(day.plusDays(1), hour = 9, snoozes = 2)
        assertEquals(day.plusDays(7), date(logs, "snooze_free_week"))
        // Six of them: 6 / 7 mornings.
        val six = logs.filter { it.date != day.plusDays(7).toString() }
        assertNull(date(six, "snooze_free_week"))
        assertEquals(6.0, progress(six, "snooze_free_week").current, 0.0)
        // A day whose FIRST alarm was snoozed breaks the run.
        val brokenFirst = d.map { log(it, snoozes = if (it == day.plusDays(4)) 1 else 0) }
        assertNull(date(brokenFirst, "snooze_free_week"))
    }

    @Test
    fun ironWillNeedsTheHolyMolyLevel() {
        assertEquals(MathLevel.HOLY_MOLY.ordinal, Achievements.HOLY_MOLY_LEVEL)
        // Easy math (level 0), whatever the number of problems, is not Iron will.
        assertNull(date(listOf(log(day, challenges = "MATH:0")), "iron_will"))
        assertNull(date(listOf(log(day, challenges = "MATH:3")), "iron_will"))
        assertNull(date(listOf(log(day, challenges = "MATH:9")), "iron_will")) // not a real level
        assertNull(date(listOf(log(day, challenges = "MATH:4", completed = false)), "iron_will"))
        assertEquals(day, date(listOf(log(day, challenges = "WASH_HANDS:0,MATH:4")), "iron_will"))
        assertEquals(1.0, progress(listOf(log(day, challenges = "MATH:4")), "iron_will").fraction.toDouble(), 0.0)
    }

    @Test
    fun oldLogsWithAmountMinusOne() {
        val old = days(50).map { oldLog(it, Challenge.MATH) }
        // The level of an old math log is unknown, so it never earns Iron will...
        assertNull(date(old, "iron_will"))
        assertEquals(0.0, progress(old, "iron_will").current, 0.0)
        // ...but old logs still count by their one challenge type, and every badge still works.
        val wash = days(50).map { oldLog(it, Challenge.WASH) }
        assertEquals(day.plusDays(49), date(wash, "clean_hands"))
        assertEquals(day.plusDays(6), date(wash, "streak_7"))
        assertEquals(Achievements.WAKE.size, wake(old + wash).size)
    }

    @Test
    fun dawnPatrolCountsMorningsWithAFinishedAlarmThatRangBefore6() {
        val ten = days(10).map { log(it, hour = 5, minute = 30, snoozes = 1) } // snoozing is allowed
        assertEquals(day.plusDays(9), date(ten, "dawn_patrol"))
        // Two early alarms on one morning count once; 6:00 and unfinished ones don't count.
        val nine = days(9).map { log(it, hour = 5) } + log(day, hour = 4) +
            log(day.plusDays(9), hour = 6) + log(day.plusDays(10), hour = 5, completed = false)
        assertNull(date(nine, "dawn_patrol"))
        assertEquals(9.0, progress(nine, "dawn_patrol").current, 0.0)
    }

    @Test
    fun countBadgesCountFinishedWakeUpsWithThatChallenge() {
        for ((id, type, n) in listOf(
            Triple("clean_hands", Challenge.WASH, 50), Triple("promise_keeper", Challenge.PROMISE, 30),
            Triple("fresh_air", Challenge.RUN_START, 10), Triple("full_glass", Challenge.WATER, 30),
            Triple("stair_climber", Challenge.STAIRS, 20),
        )) {
            val logs = days(n).map { log(it, challenges = "MATH:1,$type:0", snoozes = 1) }
            assertEquals(id, day.plusDays(n - 1L), date(logs, id))
            val short = logs.dropLast(1) + log(day.plusDays(n.toLong()), challenges = "$type:0", completed = false)
            assertNull(id, date(short, id))
            assertEquals(id, n - 1.0, progress(short, id).current, 0.0)
        }
    }

    @Test
    fun weekendWarriorNeedsFourWeekendsInARow() {
        val sat = day.plusDays(5)
        // Saturday, Sunday, Saturday, Sunday of four weekends in a row (snoozed is fine).
        val logs = (0 until 4).map { w -> log(sat.plusWeeks(w.toLong()).plusDays((w % 2).toLong()), snoozes = 1) }
        assertEquals(sat.plusWeeks(3).plusDays(1), date(logs, "weekend_warrior"))
        val gap = logs.take(2) + logs.drop(2).map { it.copy(date = LocalDate.parse(it.date).plusWeeks(1).toString()) }
        assertNull(date(gap, "weekend_warrior"))
        assertEquals(2.0, progress(gap, "weekend_warrior").current, 0.0)
        assertNull(date(days(5).map { log(it) }, "weekend_warrior")) // weekdays only
    }

    @Test
    fun monthlyMorningsUseCleanMornings() {
        val sep = LocalDate.of(2026, 9, 1)
        val logs = days(22, sep).map { log(it) } + log(sep.plusDays(3), hour = 9, snoozes = 1) // a second, snoozed alarm
        val got = wake(logs)
        assertEquals(sep.plusDays(9), got.first { it.def.id == "month_mornings_10" }.date)
        assertEquals(1, got.first { it.def.id == "month_mornings_0" }.times)
        // One snoozed first alarm and "every morning" is gone for that month.
        val oneSnoozed = days(22, sep).map { log(it, snoozes = if (it == sep.plusDays(5)) 1 else 0) }
        assertEquals(0, wake(oneSnoozed).first { it.def.id == "month_mornings_0" }.times)
        // Progress is this month's clean mornings.
        val now = days(12, LocalDate.of(2027, 6, 1)).map { log(it) }
        val p = Achievements.wakeProgress(now, utc, LocalDate.of(2027, 6, 12))
        assertEquals(12.0, p.getValue("month_mornings_20").current, 0.0)
    }

    @Test
    fun progressIsFullExactlyWhenEarned() {
        val sets = listOf(
            emptyList(),
            days(8).map { log(it, hour = 5, challenges = "MATH:4,PROMISE:0") },
            days(60).map { log(it, challenges = "WASH_HANDS:0,WATER:0,STAIRS:15,RUN_START:0,PROMISE:0", snoozes = it.dayOfMonth % 9 / 8) },
            days(40).map { oldLog(it, Challenge.MATH) },
        )
        for (logs in sets) {
            val p = Achievements.wakeProgress(logs, utc, today)
            for (e: Earned in wake(logs)) {
                if (e.def.repeatable) continue // monthly: progress is this month, earned is any month
                assertEquals(e.def.id, e.earned, p.getValue(e.def.id).fraction == 1f)
            }
        }
    }

    @Test
    fun everyBadgeHasItsOwnDesignWithoutCrashing() {
        (Achievements.WAKE + Achievements.RUN).forEach { designFor(it) }
        assertEquals(BadgeFamily.TWO_SUNS, designFor(Achievements.WAKE.first { it.id == "weekend_warrior" }).family)
        assertEquals(BadgeFamily.SUN_MOON, designFor(Achievements.RUN.first { it.id == "weekend_5" }).family)
    }
}
