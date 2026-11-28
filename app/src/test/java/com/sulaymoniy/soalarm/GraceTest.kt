package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.alarm.Grace
import com.sulaymoniy.soalarm.alarm.GraceState
import com.sulaymoniy.soalarm.alarm.RingPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GraceTest {
    private val w = Grace.WINDOW_MS

    @Test
    fun rogerSilencesAndActivityResetsTheTimer() {
        var s = Grace.roger(GraceState(), now = 0, rounds = 2)
        assertEquals(RingPhase.GRACE, s.phase)
        assertEquals(0f, Grace.volume(s, 0))
        assertFalse(Grace.vibrates(s, 0))
        // Activity at 25 s pushes the deadline to 55 s: still silent at 50 s.
        s = Grace.activity(s, now = 25_000)
        s = Grace.tick(s, now = 50_000)
        assertEquals(RingPhase.GRACE, s.phase)
        assertEquals(0, s.timeouts)
    }

    @Test
    fun timeoutRingsAgainAtFullVolume() {
        var s = Grace.roger(GraceState(), now = 0, rounds = 2)
        s = Grace.tick(s, now = w)
        assertEquals(RingPhase.RINGING, s.phase)
        assertEquals(1, s.timeouts)
        assertEquals(1f, Grace.volume(s, w))
        assertTrue(Grace.vibrates(s, w))
    }

    @Test
    fun afterNTimeoutsItStaysQuietButNeverSilent() {
        val rounds = 2
        var s = GraceState()
        var t = 0L
        repeat(rounds) {
            s = Grace.roger(s, t, rounds)
            t += w
            s = Grace.tick(s, t)
        }
        assertEquals(rounds, s.timeouts)
        assertTrue(Grace.noMoreBreaks(s, rounds))
        // "Roger that!" no longer silences: quiet, continuous.
        s = Grace.roger(s, t, rounds)
        assertEquals(RingPhase.QUIET, s.phase)
        assertEquals(Grace.QUIET_LEVEL, Grace.volume(s, t + 1_000))
        // 30 s without activity: back to full, but it stays in QUIET (never silent, never a break).
        assertEquals(1f, Grace.volume(s, t + w))
        assertEquals(RingPhase.QUIET, Grace.tick(s, t + 10 * w).phase)
        // Activity brings it back down to the quiet level.
        s = Grace.activity(s, t + w + 5_000)
        assertEquals(Grace.QUIET_LEVEL, Grace.volume(s, t + w + 6_000))
    }

    @Test
    fun oneBreakWhenSnoozeIsOff() {
        assertEquals(1, Grace.rounds(0))
        assertEquals(3, Grace.rounds(3))
        var s = Grace.roger(GraceState(), 0, Grace.rounds(0))
        assertEquals(RingPhase.GRACE, s.phase)
        s = Grace.tick(s, w)
        s = Grace.roger(s, w, Grace.rounds(0))
        assertEquals(RingPhase.QUIET, s.phase)
    }

    @Test
    fun activityWhileRingingChangesNothing() {
        val s = GraceState(RingPhase.RINGING, timeouts = 1)
        assertEquals(s, Grace.activity(s, 1234))
        assertEquals(s, Grace.tick(s, 999_999))
    }
}
