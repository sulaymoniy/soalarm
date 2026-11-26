package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.alarm.ChallengeText
import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.data.ChallengeStep
import com.sulaymoniy.soalarm.ui.DemoKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChallengeTextTest {
    private fun step(type: String, amount: Int = 0) = ChallengeStep(type, amount)

    @Test
    fun everyTypeHasItsOwnLine() {
        val lines = DemoKind.entries.map { ChallengeText.line(step(it.type, 10), 3) }
        assertEquals("each type needs its own text", lines.size, lines.toSet().size)
        val wash = ChallengeText.line(step(Challenge.WASH), 3)
        // Never the wash text for anything else (the old fallback).
        DemoKind.entries.filter { it != DemoKind.WASH }.forEach { assertFalse(ChallengeText.line(step(it.type, 10), 3) == wash) }
        assertEquals("Complete your challenge to stop the alarm", ChallengeText.line(step("SOMETHING_NEW"), 3))
    }

    @Test
    fun linesCarryTheSettings() {
        assertEquals("Do 10 push-ups", ChallengeText.line(step(Challenge.PUSHUPS, 10), 3))
        assertEquals("Climb 20 stairs up and down", ChallengeText.line(step(Challenge.STAIRS, 20), 3))
        assertTrue(ChallengeText.line(step(Challenge.MATH, 2), 3).startsWith("Solve 3 math problems"))
        assertEquals("Drink some water", ChallengeText.line(step(Challenge.WATER), 3))
    }

    @Test
    fun counterShowsTheChallengeBeingDone() {
        val steps = listOf(step(Challenge.WATER), step(Challenge.PUSHUPS, 10))
        assertEquals("Drink some water · 1 of 2", ChallengeText.notification(steps, 0, 3))
        assertEquals("Do 10 push-ups · 2 of 2", ChallengeText.notification(steps, 1, 3))
        // One challenge: no counter.
        assertEquals("Drink some water", ChallengeText.notification(steps.take(1), 0, 3))
    }
}
