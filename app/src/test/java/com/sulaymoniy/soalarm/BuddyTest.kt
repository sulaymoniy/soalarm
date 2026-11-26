package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.buddy.Buddy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuddyTest {
    @Test
    fun honestyOnlyWhenAnAlarmWasDueAndNotFinished() {
        assertTrue(Buddy.overslept(dueToday = true, finishedToday = false))
        assertFalse(Buddy.overslept(dueToday = true, finishedToday = true))
        assertFalse(Buddy.overslept(dueToday = false, finishedToday = false))
    }

    @Test
    fun oversleptMessageIsReadyToSend() {
        assertEquals("Overslept today 😴 Back at it tomorrow. — SoAlarm", Buddy.oversleptMessage())
    }
}
