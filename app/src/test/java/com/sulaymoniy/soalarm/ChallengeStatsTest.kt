package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.stats.ChallengeStats
import org.junit.Assert.assertEquals
import org.junit.Test

class ChallengeStatsTest {
    private fun stats(recent: List<Long>, passed: Int = recent.size, fallback: Int = 0, abandoned: Int = 0) =
        ChallengeStats.Stats(
            type = "MATH", tries = passed + fallback + abandoned, passed = passed, fallback = fallback, abandoned = abandoned,
            recentMs = recent, fastestMs = recent.minOrNull() ?: 0, slowestMs = recent.maxOrNull() ?: 0,
            totalMs = recent.sum(), recentOutcomes = "",
        )

    @Test
    fun typicalIsTheMedianOfRecentTimes() {
        assertEquals(60_000L, stats(listOf(30_000, 60_000, 400_000)).typicalMs)
        // One very slow morning doesn't move the typical time much.
        assertEquals(50_000L, stats(listOf(40_000, 45_000, 50_000, 600_000)).typicalMs)
    }

    @Test
    fun noCompletionsMeansNoTypicalTime() {
        assertEquals(0L, stats(emptyList(), passed = 0, abandoned = 2).typicalMs)
        assertEquals(0L, stats(emptyList(), passed = 0, abandoned = 2).averageMs)
    }

    @Test
    fun ratesCountEveryTry() {
        val s = stats(listOf(60_000, 60_000, 60_000), passed = 2, fallback = 1, abandoned = 1)
        assertEquals(0.25f, s.fallbackRate, 0.001f)
        assertEquals(0.25f, s.abandonRate, 0.001f)
        assertEquals(3, s.completed)
    }

    @Test
    fun overBudgetNeedsThreeSlowMornings() {
        assertEquals(false, ChallengeStats.overBudget(stats(listOf(240_000, 240_000))))
        assertEquals(true, ChallengeStats.overBudget(stats(listOf(240_000, 200_000, 250_000))))
        // One slow morning among quick ones isn't "usually".
        assertEquals(false, ChallengeStats.overBudget(stats(listOf(60_000, 70_000, 400_000))))
    }
}
