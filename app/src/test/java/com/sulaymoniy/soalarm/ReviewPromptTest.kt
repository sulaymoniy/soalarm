package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.stats.ReviewPrompt
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewPromptTest {
    private val day = 24 * 60 * 60 * 1000L
    private val now = 1_800_000_000_000L

    @Test
    fun onlyAfterACleanThreeOrSevenDayStreak() {
        assertTrue(ReviewPrompt.qualifies(3, clean = true, lastCrashAt = 0, lastAskedAt = 0, now = now))
        assertTrue(ReviewPrompt.qualifies(7, clean = true, lastCrashAt = 0, lastAskedAt = 0, now = now))
        assertFalse(ReviewPrompt.qualifies(4, clean = true, lastCrashAt = 0, lastAskedAt = 0, now = now))
        assertFalse(ReviewPrompt.qualifies(3, clean = false, lastCrashAt = 0, lastAskedAt = 0, now = now))
    }

    @Test
    fun notSoonAfterACrash() {
        assertFalse(ReviewPrompt.qualifies(3, true, lastCrashAt = now - 3 * day, lastAskedAt = 0, now = now))
        assertTrue(ReviewPrompt.qualifies(3, true, lastCrashAt = now - 15 * day, lastAskedAt = 0, now = now))
    }

    @Test
    fun atMostOnceInSixtyDays() {
        assertFalse(ReviewPrompt.qualifies(7, true, 0, lastAskedAt = now - 30 * day, now = now))
        assertTrue(ReviewPrompt.qualifies(7, true, 0, lastAskedAt = now - 61 * day, now = now))
    }
}
