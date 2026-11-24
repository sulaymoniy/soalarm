package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.data.Achievements
import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.data.RecordUnit
import com.sulaymoniy.soalarm.data.Run
import com.sulaymoniy.soalarm.data.WakeLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class AchievementsTest {
    private val utc = ZoneOffset.UTC
    private val day = LocalDate.of(2026, 11, 2) // a Monday
    private fun ms(d: LocalDate, h: Int, m: Int = 0) = d.atTime(h, m).toInstant(utc).toEpochMilli()

    private fun run(d: LocalDate, hour: Int, km: Double, splits: String = "", id: Long = 0) = Run(
        id = id, startedAt = ms(d, hour), endedAt = 0, distanceM = km * 1000, movingMs = (km * 360_000).toLong(),
        indoor = false, goalKm = 0.0, calories = 0, splits = splits, route = "",
    )

    private fun log(d: LocalDate, hour: Int = 7, snoozes: Int = 0, challenges: String = "", type: String = Challenge.WASH, secs: Int = 20) = WakeLog(
        date = d.toString(), alarmId = 1, ringAt = ms(d, hour), dismissedAt = ms(d, hour, 2), snoozesUsed = snoozes,
        challengeSeconds = secs, challengeType = type, challenges = challenges,
    )

    private fun earned(list: List<com.sulaymoniy.soalarm.data.Earned>, id: String) = list.first { it.def.id == id }

    @Test
    fun runAchievementsAreRetroactive() {
        val runs = listOf(
            run(day, 6, 5.2, id = 1),
            run(day.plusWeeks(1), 22, 10.5, id = 2),
            run(day.plusWeeks(2), 12, 21.2, id = 3),
            run(day.plusWeeks(3), 12, 15.0, id = 4),
        )
        val got = Achievements.run(runs, emptyList(), weeklyGoalKm = 5.0, zone = utc)
        assertEquals(day, earned(got, "first_run").date)
        assertEquals(1L, earned(got, "run_5k").runId)
        assertEquals(2L, earned(got, "run_10k").runId)
        assertEquals(3L, earned(got, "run_half").runId)
        assertEquals(1L, earned(got, "early_run").runId)
        assertEquals(2L, earned(got, "night_run").runId)
        assertEquals(4L, earned(got, "total_50").runId) // 5.2+10.5+21.2+15 = 51.9
        assertEquals(3L, earned(got, "wstreak_3").runId)
        assertEquals(1, earned(got, "wstreak_3").times)
        assertNull(earned(got, "wstreak_6").date)
        assertEquals("Best: 4 weeks", earned(got, "wstreak_3").note)
        assertNull(earned(got, "total_100").date)
    }

    @Test
    fun wakeAndRunAndNegativeSplit() {
        val runs = listOf(run(day, 7, 3.0, splits = "400000,750000,1080000", id = 9))
        val logs = listOf(log(day, hour = 6, secs = 30).copy(dismissedAt = ms(day, 6, 45)))
        val got = Achievements.run(runs, logs, 0.0, utc)
        assertEquals(9L, earned(got, "wake_and_run").runId)
        assertTrue(Achievements.negativeSplit(runs[0])) // 400 s then 330 s
        assertFalse(Achievements.negativeSplit(run(day, 7, 2.0, splits = "300000,700000")))
    }

    @Test
    fun wakeAchievements() {
        val logs = (0 until 8).map { log(day.plusDays(it.toLong()), hour = 5, challenges = "MATH:4,PROMISE:0") } +
            log(day.plusDays(9), snoozes = 1)
        val got = Achievements.wake(logs, utc)
        assertEquals(day, earned(got, "first_morning").date)
        assertEquals(day.plusDays(2), earned(got, "streak_3").date)
        assertEquals(day.plusDays(6), earned(got, "streak_7").date)
        assertNull(earned(got, "streak_30").date)
        assertEquals(day.plusDays(6), earned(got, "snooze_free_week").date)
        assertEquals(day, earned(got, "iron_will").date)
        assertNull(earned(got, "dawn_patrol").date) // only 8 before 6:00
        assertNotNull(earned(got, "weekend_warrior").def)
        assertNull(earned(got, "weekend_warrior").date)
        // Old logs without a challenge list still count by their one challenge type.
        val wash = (0 until 50).map { log(day.plusDays(it.toLong())) }
        assertEquals(day.plusDays(49), earned(Achievements.wake(wash, utc), "clean_hands").date)
    }

    @Test
    fun records() {
        val runs = listOf(
            run(day, 8, 5.0, splits = "300000,600000,900000,1200000,1500000", id = 1),
            run(day.plusDays(1), 8, 2.0, splits = "280000,600000", id = 2),
        )
        val rec = Achievements.runRecords(runs, utc).associateBy { it.title }
        assertEquals(5000.0, rec.getValue("Farthest run").value, 0.0)
        assertEquals(280_000.0, rec.getValue("Fastest 1K").value, 0.0)
        assertEquals(2L, rec.getValue("Fastest 1K").runId)
        assertEquals(1_500_000.0, rec.getValue("Fastest 5K").value, 0.0)
        assertNull(rec["Fastest 10K"])
        val wake = Achievements.wakeRecords(listOf(log(day, hour = 6, secs = 40), log(day.plusDays(1), hour = 5, secs = 12)), utc).associateBy { it.title }
        assertEquals(5 * 60 + 2.0, wake.getValue("Earliest wake-up").value, 0.0)
        assertEquals(RecordUnit.SECONDS, wake.getValue("Fastest challenge").unit)
        assertEquals(12.0, wake.getValue("Fastest challenge").value, 0.0)
        assertEquals(2.0, wake.getValue("Longest streak").value, 0.0)
    }

    @Test
    fun repeatableRunBadges() {
        val sat = day.plusDays(5)
        val runs = listOf(
            run(day, 8, 20.0, id = 1), run(day.plusDays(1), 8, 6.0, id = 2), // November: 26 km
            run(sat, 8, 5.5, id = 3), run(sat.plusDays(8), 8, 1.2, id = 4), // a Saturday and a Sunday
            run(day.plusMonths(1), 8, 30.0, id = 5), // December: 30 km
        )
        val got = Achievements.run(runs, emptyList(), 0.0, utc)
        val copper = earned(got, "month_25")
        assertEquals(2, copper.times)
        assertEquals(5L, copper.runId)
        assertEquals(0, earned(got, "month_50").times) // not reached
        assertEquals(2, earned(got, "weekend_1").times)
        assertEquals(1, earned(got, "weekend_5").times)
        assertNull(earned(got, "weekend_10").date)
    }

    @Test
    fun monthlyMornings() {
        val nov = LocalDate.of(2026, 9, 1)
        val logs = (0 until 22).map { log(nov.plusDays(it.toLong())) }
        val got = Achievements.wake(logs, utc, today = LocalDate.of(2026, 11, 1))
        assertEquals(nov.plusDays(9), earned(got, "month_mornings_10").date)
        assertEquals(1, earned(got, "month_mornings_20").times)
        assertNull(earned(got, "month_mornings_25").date)
        assertEquals(1, earned(got, "month_mornings_0").times) // all 22 logged mornings clean
    }

    @Test
    fun timeAtInterpolates() {
        val r = run(day, 8, 2.5, splits = "300000,600000").copy(movingMs = 750_000)
        assertEquals(300_000L, Achievements.timeAt(r, 1000.0))
        assertEquals(450_000L, Achievements.timeAt(r, 1500.0))
        assertEquals(750_000L, Achievements.timeAt(r, 2500.0))
        assertNull(Achievements.timeAt(r, 3000.0))
    }
}
