package com.sulaymoniy.soalarm.alarm

import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/**
 * Which alarm is ringing right now. Kept in memory for the UI and in device-protected
 * storage so a ring survives the app process being killed AND a reboot: a ring stays
 * active until the wash/math check is passed (which calls [AlarmService.stop] -> [clear]).
 *
 * The chosen sound and label are stored too, so the alarm can ring on the lock screen right
 * after a reboot, before the main database can be read.
 */
object RingState {
    private const val PREFS = "ring_state"
    private const val KEY_ID = "ringing_alarm_id"
    private const val KEY_BOOT = "boot_time"
    private const val KEY_START = "ring_started_at"
    private const val KEY_SOAPED = "soaped"
    private const val KEY_SOUND = "sound_uri"
    private const val KEY_LABEL = "label"
    private const val KEY_STEP = "step"
    private const val KEY_STEP_AT = "step_shown_at"

    /** Clock changes of less than this don't count as a reboot. */
    private const val BOOT_TOLERANCE_MS = 10 * 60 * 1000L

    private val _ringingId = MutableStateFlow<Long?>(null)
    val ringingId: StateFlow<Long?> = _ringingId.asStateFlow()

    /** Records that [alarmId] is ringing, with its sound and label for a possible reboot replay. */
    fun set(context: Context, alarmId: Long, soundUri: String?, label: String) {
        val p = prefs(context)
        // Same ring resumed after the process was killed? Keep its start time and soap status.
        val resumed = storedId(p) == alarmId
        val startedAt = if (resumed) p.getLong(KEY_START, now()) else now()
        val soaped = resumed && p.getBoolean(KEY_SOAPED, false)
        _ringingId.value = alarmId
        p.edit {
            putLong(KEY_ID, alarmId)
            putLong(KEY_BOOT, bootTime())
            putLong(KEY_START, startedAt)
            putBoolean(KEY_SOAPED, soaped)
            putString(KEY_SOUND, soundUri)
            putString(KEY_LABEL, label)
            if (!resumed) {
                putInt(KEY_STEP, 0)
                remove(KEY_STEP_AT)
            }
        }
    }

    /** Which of the alarm's challenges is being done now (0-based), for the notification. */
    fun step(context: Context): Int = prefs(context).getInt(KEY_STEP, 0)

    fun setStep(context: Context, index: Int) {
        prefs(context).edit { putInt(KEY_STEP, index); remove(KEY_STEP_AT) }
    }

    /**
     * When the current step's challenge was first shown in this ring (wall clock, set on the first
     * call). The "Can't do it right now?" countdowns run from here, so a "Roger that" break or a
     * rebuilt screen doesn't start them again from 3:00.
     */
    fun stepShownAt(context: Context): Long {
        val p = prefs(context)
        p.getLong(KEY_STEP_AT, 0L).takeIf { it > 0 }?.let { return it }
        val t = now()
        p.edit { putLong(KEY_STEP_AT, t) }
        return t
    }

    /** How long the current step has been going (0 when no alarm is ringing: test screens). */
    fun stepElapsedMs(context: Context): Long =
        if (current(context) == null) 0L else (now() - stepShownAt(context)).coerceAtLeast(0L)

    fun clear(context: Context) {
        _ringingId.value = null
        prefs(context).edit { clear() }
    }

    /** Soap has been confirmed on the hand for the current alarm: only rubbing is left. */
    fun markSoaped(context: Context) {
        prefs(context).edit { putBoolean(KEY_SOAPED, true) }
    }

    fun isSoaped(context: Context): Boolean =
        current(context) != null && prefs(context).getBoolean(KEY_SOAPED, false)

    fun soundUri(context: Context): String? = prefs(context).getString(KEY_SOUND, null)

    fun label(context: Context): String = prefs(context).getString(KEY_LABEL, "").orEmpty()

    /** How long the current alarm has been ringing, in milliseconds (0 if not ringing). */
    fun ringingForMs(context: Context): Long {
        if (current(context) == null) return 0L
        val start = prefs(context).getLong(KEY_START, now())
        return (now() - start).coerceAtLeast(0L)
    }

    /**
     * The ringing alarm id, from memory or disk. A ring saved in an earlier boot stays
     * active (so it rings again after a reboot), but its start time is reset because
     * elapsedRealtime restarts at 0 on boot.
     */
    fun current(context: Context): Long? {
        _ringingId.value?.let { return it }
        val p = prefs(context)
        val id = storedId(p) ?: return null
        if (abs(p.getLong(KEY_BOOT, 0L) - bootTime()) > BOOT_TOLERANCE_MS) {
            p.edit {
                putLong(KEY_START, now())
                putLong(KEY_BOOT, bootTime())
            }
        }
        return id
    }

    /**
     * If a ring is saved but nothing is playing (process killed mid-ring, or just rebooted),
     * start the ringing service again. Called when the app opens and from the boot receiver.
     */
    fun resumeIfInterrupted(context: Context): Boolean {
        val id = current(context) ?: return false
        if (_ringingId.value == null) AlarmService.start(context, id, soundUri(context), label(context))
        return true
    }

    private fun storedId(p: android.content.SharedPreferences): Long? =
        p.getLong(KEY_ID, -1L).takeIf { it >= 0 }

    /** Time since boot: not affected by the user changing the clock. */
    private fun now() = SystemClock.elapsedRealtime()

    /** Wall-clock time of the last boot. Stable within one boot; changes after a reboot. */
    private fun bootTime() = System.currentTimeMillis() - SystemClock.elapsedRealtime()

    private fun prefs(context: Context) = DirectBoot.prefs(context, PREFS)
}
