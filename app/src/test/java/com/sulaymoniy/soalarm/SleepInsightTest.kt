package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.sleep.SleepInsight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SleepInsightTest {
    private fun nights(long: List<Int>, short: List<Int>) = long.map { 480 to it } + short.map { 360 to it }

    @Test
    fun showsAMeaningfulDifference() {
        // Long-sleep nights: 62 s average, short: 100 s → 38 % faster.
        assertEquals(
            "After 7+ hours of sleep, you finish your challenge 38% faster.",
            SleepInsight.insight(nights(listOf(60, 62, 64, 62), listOf(100, 95, 105))),
        )
    }

    @Test
    fun needsSevenNights() {
        assertNull(SleepInsight.insight(nights(listOf(60, 60, 60), listOf(100, 100, 100))))
    }

    @Test
    fun needsThreeNightsInEachGroup() {
        assertNull(SleepInsight.insight(nights(listOf(60, 60, 60, 60, 60), listOf(100, 100))))
    }

    @Test
    fun smallDifferencesShowNothing() {
        assertNull(SleepInsight.insight(nights(listOf(90, 92, 94, 90), listOf(100, 98, 102))))
    }

    @Test
    fun reportsTheOtherDirectionHonestly() {
        assertEquals(
            "After less than 7 hours of sleep, you finish your challenge 50% faster.",
            SleepInsight.insight(nights(listOf(100, 100, 100, 100), listOf(50, 50, 50))),
        )
    }
}
