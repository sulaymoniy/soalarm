package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.data.Levels
import com.sulaymoniy.soalarm.data.WakeLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class LevelsTest {
    @Test
    fun runLevelBoundaries() {
        assertEquals("Drop", Levels.progress(Levels.RUN, 0.0).level.name)
        assertEquals("Drop", Levels.progress(Levels.RUN, 24.9).level.name)
        assertEquals("Stream", Levels.progress(Levels.RUN, 25.0).level.name)
        assertEquals("River", Levels.progress(Levels.RUN, 242.0).level.name)
        assertEquals("Deep Blue", Levels.progress(Levels.RUN, 9000.0).level.name)
        assertNull(Levels.progress(Levels.RUN, 9000.0).next)
    }

    @Test
    fun remainingToNext() {
        val p = Levels.progress(Levels.RUN, 92.1)
        assertEquals("Stream", p.level.name)
        assertEquals("River", p.next!!.name)
        assertEquals(7.9, p.remaining, 1e-9)
        assertEquals(1f, Levels.progress(Levels.RUN, 7000.0).fraction, 1e-6f)
    }

    @Test
    fun wakeLevelBoundaries() {
        assertEquals("Night Owl", Levels.progress(Levels.WAKE, 6.0).level.name)
        assertEquals("Twilight", Levels.progress(Levels.WAKE, 7.0).level.name)
        assertEquals("Morning Star", Levels.progress(Levels.WAKE, 730.0).level.name)
        assertEquals(12.0, Levels.progress(Levels.WAKE, 78.0).remaining, 1e-9) // 12 mornings to Daybreak
    }

    private val day = LocalDate.of(2026, 11, 1)
    private fun log(d: Int, snoozes: Int = 0, ringAt: Long = 0, completed: Boolean = true) = WakeLog(
        date = day.plusDays(d.toLong()).toString(), alarmId = 1, ringAt = ringAt, dismissedAt = 0,
        snoozesUsed = snoozes, challengeSeconds = 10, completed = completed,
    )

    @Test
    fun mornings() {
        val logs = listOf(
            log(0), log(0, ringAt = 9), // two alarms one day: one morning
            log(1, snoozes = 1), // snoozed: not a successful morning
            log(2, completed = false), // not finished
            log(3), log(5),
        )
        assertEquals(3, Levels.successfulMornings(logs))
        assertEquals(3, Levels.successfulDays(logs).size)
    }

    @Test
    fun badgeTextHasEnoughContrast() {
        (Levels.RUN + Levels.WAKE).forEach { l ->
            val c = Levels.contrast(l.color, Levels.textOn(l.color))
            org.junit.Assert.assertTrue("${l.name}: $c", c >= 4.5)
        }
    }
}
