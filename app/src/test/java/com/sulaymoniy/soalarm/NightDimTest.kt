package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.sleep.NightDim
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class NightDimTest {
    private val zone = ZoneId.of("Asia/Tashkent")
    private fun at(day: Int, h: Int, m: Int = 0) = ZonedDateTime.of(2026, 12, day, h, m, 0, 0, zone)

    @Test
    fun dimFromBedtimeUntilTheAlarm() {
        val alarm = at(2, 7)
        assertFalse(NightDim.isNight(at(1, 22, 30), alarm, 8 * 60)) // bedtime is 23:00
        assertTrue(NightDim.isNight(at(1, 23, 5), alarm, 8 * 60))
        assertTrue(NightDim.isNight(at(2, 3), alarm, 8 * 60))
        assertTrue(NightDim.isNight(at(2, 6, 59), alarm, 8 * 60))
    }

    @Test
    fun noAlarmUsesTheUsualNight() {
        assertTrue(NightDim.isNight(at(1, 23), null, 480))
        assertTrue(NightDim.isNight(at(2, 5, 30), null, 480))
        assertFalse(NightDim.isNight(at(1, 21), null, 480))
        assertFalse(NightDim.isNight(at(2, 6, 30), null, 480))
    }

    @Test
    fun aDaytimeNapAlarmDoesNotDim() {
        assertFalse(NightDim.isNight(at(1, 13), at(1, 14), 480))
        assertFalse(NightDim.isNight(at(1, 15), null, 480))
    }
}
