package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.stats.LevelAdvice
import com.sulaymoniy.soalarm.stats.LevelAdvice.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LevelAdviceTest {
    private val quick = List(5) { 40_000L }

    @Test
    fun fiveQuickMorningsSuggestTheNextLevel() {
        val a = LevelAdvice.advise(Challenge.PUSHUPS, 10, "PPPPP", quick)!!
        assertEquals(15, a.to)
        assertEquals(Direction.HARDER, a.direction)
        assertEquals(2, LevelAdvice.advise(Challenge.MATH, 1, "PPPPP", quick)!!.to)
    }

    @Test
    fun oneSlowOrFailedMorningIsNotFiveInARow() {
        assertNull(LevelAdvice.advise(Challenge.MATH, 1, "PPPPP", listOf(40_000L, 40_000, 90_000, 40_000, 40_000)))
        assertNull(LevelAdvice.advise(Challenge.MATH, 1, "PPAPP", quick))
        assertNull(LevelAdvice.advise(Challenge.MATH, 1, "PPPP", quick.take(4)))
    }

    @Test
    fun frequentFallbackSuggestsAnEasierLevel() {
        val a = LevelAdvice.advise(Challenge.STAIRS, 20, "FPFAF", listOf(60_000L, 60_000))!!
        assertEquals(15, a.to)
        assertEquals(Direction.EASIER, a.direction)
    }

    @Test
    fun noLevelBeyondTheEnds() {
        assertNull(LevelAdvice.advise(Challenge.MATH, 4, "PPPPP", quick))
        assertNull(LevelAdvice.advise(Challenge.PUSHUPS, 5, "FFFFF", emptyList()))
        // Challenges without levels never get advice.
        assertNull(LevelAdvice.advise(Challenge.WASH, 0, "PPPPP", quick))
    }
}
