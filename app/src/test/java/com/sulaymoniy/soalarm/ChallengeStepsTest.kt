package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.data.Alarm
import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.data.ChallengeStep
import com.sulaymoniy.soalarm.data.ChallengeSteps
import org.junit.Assert.assertEquals
import org.junit.Test

class ChallengeStepsTest {
    @Test
    fun roundTrip() {
        val steps = listOf(ChallengeStep(Challenge.MATH, 2), ChallengeStep(Challenge.PUSHUPS, 10), ChallengeStep(Challenge.WASH, 0))
        assertEquals(steps, ChallengeSteps.decode(ChallengeSteps.encode(steps)))
    }

    @Test
    fun atMostFive() {
        val six = List(6) { ChallengeStep(Challenge.MATH, 1) }
        assertEquals(5, ChallengeSteps.decode(ChallengeSteps.encode(six)).size)
    }

    @Test
    fun olderAlarmsUseTheirSingleChallenge() {
        val a = Alarm(hour = 7, minute = 0, challengeType = Challenge.STAIRS, stairsSteps = 25)
        assertEquals(listOf(ChallengeStep(Challenge.STAIRS, 25)), ChallengeSteps.of(a))
    }

    @Test
    fun labels() {
        assertEquals("Math · Hard", ChallengeSteps.label(ChallengeStep(Challenge.MATH, 2)))
        assertEquals("Push-ups · 10", ChallengeSteps.label(ChallengeStep(Challenge.PUSHUPS, 10)))
        assertEquals("Wash hands", ChallengeSteps.label(ChallengeStep(Challenge.WASH, 0)))
    }
}
