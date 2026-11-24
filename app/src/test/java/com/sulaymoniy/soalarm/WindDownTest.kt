package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.sleep.WindDown
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.ZoneOffset
import java.time.ZonedDateTime

class WindDownTest {
    private val alarm = ZonedDateTime.of(2026, 11, 25, 7, 0, 0, 0, ZoneOffset.UTC)

    @Test
    fun startsBeforeBedtimeFromTheNextAlarm() {
        assertEquals(ZonedDateTime.of(2026, 11, 24, 23, 0, 0, 0, ZoneOffset.UTC), WindDown.bedtime(alarm, 8 * 60))
        assertEquals(ZonedDateTime.of(2026, 11, 24, 22, 30, 0, 0, ZoneOffset.UTC), WindDown.startAt(alarm, 8 * 60, 30))
    }

    @Test
    fun sleepIfYouSleepNow() {
        val now = ZonedDateTime.of(2026, 11, 24, 23, 40, 0, 0, ZoneOffset.UTC)
        assertEquals(Duration.ofMinutes(7 * 60 + 20), WindDown.sleepIfNow(now, alarm))
        assertEquals("7 h 20 min", WindDown.hm(WindDown.sleepIfNow(now, alarm)))
        assertEquals(Duration.ZERO, WindDown.sleepIfNow(alarm.plusMinutes(5), alarm))
    }
}
