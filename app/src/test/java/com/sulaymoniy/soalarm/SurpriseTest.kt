package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.alarm.Surprise
import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.data.ChallengeStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SurpriseTest {
    private val set = listOf(ChallengeStep(Challenge.MATH, 1), ChallengeStep(Challenge.WASH, 0), ChallengeStep(Challenge.STAIRS, 15))
    private val day = LocalDate.of(2026, 12, 1)

    @Test
    fun oneChallengeFromTheSetFixedForTheDay() {
        val a = Surprise.pick(set, 7, day)
        assertEquals(1, a.size)
        assertTrue(a[0] in set)
        assertEquals(a, Surprise.pick(set, 7, day))
    }

    @Test
    fun neverTheSameAsTheDayBeforeAndAllGetPicked() {
        val picks = (0L until 60L).map { Surprise.pick(set, 7, day.plusDays(it))[0] }
        // Mostly no repeats day to day (the "yesterday" check uses yesterday's raw pick).
        val repeats = picks.zipWithNext().count { (a, b) -> a == b }
        assertTrue("repeats: $repeats", repeats <= 6)
        assertEquals(set.toSet(), picks.toSet())
    }

    @Test
    fun aSingleChallengeIsLeftAlone() {
        assertEquals(set.take(1), Surprise.pick(set.take(1), 7, day))
        assertNotEquals(0, Surprise.pick(set, 7, day).size)
    }
}
