package com.sulaymoniy.soalarm.sleep

import java.time.Duration
import java.time.ZonedDateTime

/**
 * Night-friendly: between bedtime (the next alarm minus the sleep goal) and that alarm, the app
 * opens dimmed, for setting alarms in bed. Without an alarm in the next 16 hours, 22:30–06:00.
 * Only ever in the evening/night hours (19:00–11:00), so a daytime nap alarm doesn't dim it.
 * Pure Kotlin, unit tested.
 */
object NightDim {
    private const val FALLBACK_START = 22 * 60 + 30
    private const val FALLBACK_END = 6 * 60
    private const val BAND_START = 19 * 60
    private const val BAND_END = 11 * 60
    private val LOOKAHEAD: Duration = Duration.ofHours(16)

    /** Bumped when the setting changes, so the app's dimming follows at once (not after a minute). */
    val changes = kotlinx.coroutines.flow.MutableStateFlow(0)

    fun isNight(now: ZonedDateTime, nextAlarm: ZonedDateTime?, goalMin: Int): Boolean {
        val m = now.hour * 60 + now.minute
        val inBand = m >= BAND_START || m < BAND_END
        if (!inBand) return false
        val ahead = nextAlarm?.let { Duration.between(now, it) }
        if (ahead != null && !ahead.isNegative && ahead <= LOOKAHEAD) {
            return !now.isBefore(nextAlarm.minusMinutes(goalMin.toLong()))
        }
        return m >= FALLBACK_START || m < FALLBACK_END
    }
}
