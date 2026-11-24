package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.alarm.SmartWake
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartWakeTest {
    private val deadline = 1_000_000L

    @Test
    fun ringsEarlyOnlyOnMovementBeforeTheSetTime() {
        assertTrue(SmartWake.shouldRingNow(60, deadline - 60_000, deadline))
        assertFalse(SmartWake.shouldRingNow(10, deadline - 60_000, deadline)) // still deeply calm
        assertFalse(SmartWake.shouldRingNow(null, deadline - 60_000, deadline)) // no data
        assertFalse(SmartWake.shouldRingNow(90, deadline, deadline)) // never after the set time
    }

    @Test
    fun explanationText() {
        assertEquals(
            "Waking from light sleep feels easier. With a 20-min window, SoAlarm may ring between 6:40 and 7:00, but never after 7:00.",
            SmartWake.explanation(20, "6:40", "7:00"),
        )
    }
}
