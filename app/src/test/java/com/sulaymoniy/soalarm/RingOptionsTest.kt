package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.alarm.RingOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RingOptionsTest {
    @Test
    fun extraLoudNeverLowersTheLevel() {
        for (v in listOf(-5, 0, 10, 35, 70, 100, 150)) {
            assertTrue(RingOptions.level(v, extraLoud = true) >= RingOptions.level(v, extraLoud = false))
            assertTrue(RingOptions.level(v, extraLoud = true) > 0f)
        }
    }

    @Test
    fun extraLoudIsFullLevel() {
        assertEquals(1f, RingOptions.level(30, extraLoud = true), 0f)
        assertEquals(0.3f, RingOptions.level(30, extraLoud = false), 0.0001f)
    }

    @Test
    fun boostIsPositive() {
        assertTrue(RingOptions.EXTRA_LOUD_GAIN_MB > 0)
    }
}

class SpokenTextTest {
    @Test
    fun timeAndLabel() {
        assertEquals("It's 7:00. Gym", RingOptions.spokenText("7:00", " Gym ", sayTime = true, sayLabel = true))
        assertEquals("It's 7:00.", RingOptions.spokenText("7:00", "Gym", sayTime = true, sayLabel = false))
        assertEquals("Gym", RingOptions.spokenText("7:00", "Gym", sayTime = false, sayLabel = true))
    }

    @Test
    fun nothingToSay() {
        org.junit.Assert.assertNull(RingOptions.spokenText("7:00", "", sayTime = false, sayLabel = true))
        org.junit.Assert.assertNull(RingOptions.spokenText("7:00", "Gym", sayTime = false, sayLabel = false))
    }
}
