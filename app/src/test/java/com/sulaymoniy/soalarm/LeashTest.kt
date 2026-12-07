package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.alarm.Leash
import com.sulaymoniy.soalarm.alarm.RingLeash
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LeashTest {
    private val t0 = 100_000L
    private val later = t0 + RingLeash.BACK_AFTER_MS

    @Test fun leavingForLongerThanTheDelayIsAway() =
        assertTrue(Leash.away(seen = true, here = false, awaySince = t0, now = later, inCall = false, allowUntil = 0L))

    @Test fun aQuickFlickerIsNotAway() =
        assertFalse(Leash.away(seen = true, here = false, awaySince = t0, now = later - 1, inCall = false, allowUntil = 0L))

    @Test fun onTheScreenIsNeverAway() =
        assertFalse(Leash.away(seen = true, here = true, awaySince = t0, now = later + 60_000, inCall = false, allowUntil = 0L))

    /** Before the ring screen first shows (heads-up while using the phone), nothing changes. */
    @Test fun notSeenYetIsNotAway() =
        assertFalse(Leash.away(seen = false, here = false, awaySince = t0, now = later + 60_000, inCall = false, allowUntil = 0L))

    @Test fun aCallAlwaysWins() =
        assertFalse(Leash.away(seen = true, here = false, awaySince = t0, now = later + 60_000, inCall = true, allowUntil = 0L))

    @Test fun theEmergencyButtonLetsGoForAWhile() {
        val until = later + RingLeash.EMERGENCY_MS
        assertFalse(Leash.away(seen = true, here = false, awaySince = t0, now = until - 1, inCall = false, allowUntil = until))
        assertTrue(Leash.away(seen = true, here = false, awaySince = t0, now = until, inCall = false, allowUntil = until))
    }
}
