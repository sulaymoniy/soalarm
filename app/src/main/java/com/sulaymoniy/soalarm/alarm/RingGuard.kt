package com.sulaymoniy.soalarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.util.Log
import androidx.core.content.edit

/**
 * Keeps a ringing alarm ringing.
 *
 * 1. Crash rescue: if the app crashes while an alarm rings (the whole process dies, sound
 *    included), it is rung again ~2 seconds later, and the ring screen switches to a
 *    math-only "safe mode" so whatever crashed isn't hit again.
 * 2. Volume lock: while a real alarm rings, the alarm volume is held at maximum (the alarm's
 *    own Volume setting still applies on top), and the user's volume is put back afterwards.
 */
object RingGuard {
    private const val TAG = "RingGuard"
    private const val PREFS = "ring_guard"
    private const val KEY_SAFE = "safe_mode"
    private const val KEY_RESCUES = "rescues"
    private const val KEY_VOLUME = "volume_before"

    /** A crash that keeps coming back isn't retried forever. */
    private const val MAX_RESCUES = 10
    private const val RESCUE_DELAY_MS = 2_000L

    private fun prefs(context: Context) = DirectBoot.prefs(context, PREFS)

    /** Installs the crash rescue. Call once, early in Application.onCreate. */
    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { onCrash(app) }
            runCatching { com.sulaymoniy.soalarm.stats.ReviewPrompt.noteCrash(app) }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun onCrash(context: Context) {
        val id = RingState.current(context) ?: return
        if (id == RingExtras.PREVIEW_ID) return
        val p = prefs(context)
        val rescues = p.getInt(KEY_RESCUES, 0)
        if (rescues >= MAX_RESCUES) return
        // commit, not apply: the process is about to die.
        p.edit(commit = true) {
            putBoolean(KEY_SAFE, true)
            putInt(KEY_RESCUES, rescues + 1)
        }
        val am = context.getSystemService(AlarmManager::class.java)
        val at = System.currentTimeMillis() + RESCUE_DELAY_MS
        val op = PendingIntent.getBroadcast(
            context, 7_311, Intent(context, RescueReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching {
            if (AlarmScheduler.canScheduleExact(context)) {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, null), op)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op)
            }
        }.onFailure { Log.e(TAG, "Could not schedule the rescue ring", it) }
    }

    /** The ring screen offers only math (set after a crash during this ring). */
    fun safeMode(context: Context): Boolean = RingState.current(context) != null && prefs(context).getBoolean(KEY_SAFE, false)

    /** The challenges for this ring: the alarm's own, or math alone in safe mode (screen and notification agree). */
    fun steps(context: Context, extras: RingExtras): List<com.sulaymoniy.soalarm.data.ChallengeStep> =
        if (safeMode(context)) listOf(com.sulaymoniy.soalarm.data.ChallengeStep(com.sulaymoniy.soalarm.data.Challenge.MATH, 1))
        // Free plan: the first free challenge (math if there is none); never a locked screen.
        else com.sulaymoniy.soalarm.pro.ProFeatures.allowedSteps(extras.steps(), com.sulaymoniy.soalarm.pro.ProStatus.isPro(context)).let {
            // "Surprise me": one of them, picked for today.
            if (extras.surpriseMe) Surprise.pick(it, RingState.current(context) ?: 0L, java.time.LocalDate.now()) else it
        }

    /** A new ring starts without safe mode; the same ring coming back keeps it. */
    fun onRingStart(context: Context, resumed: Boolean) {
        if (!resumed) prefs(context).edit { remove(KEY_SAFE); remove(KEY_RESCUES) }
    }

    // ---- Volume lock ----------------------------------------------------------------------

    /** Remembers the user's alarm volume (once per ring) and turns it up to the maximum. */
    fun lockVolume(context: Context) {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        val p = prefs(context)
        if (!p.contains(KEY_VOLUME)) p.edit(commit = true) { putInt(KEY_VOLUME, audio.getStreamVolume(AudioManager.STREAM_ALARM)) }
        enforce(audio)
    }

    /** Undoes a lowered volume (volume keys, quick panel). Called a few times a second while ringing. */
    fun enforce(audio: AudioManager) {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        if (audio.getStreamVolume(AudioManager.STREAM_ALARM) < max) {
            runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, max, 0) }
        }
    }

    /** Puts the user's own alarm volume back (end of the ring, or left over after a crash). */
    fun restoreVolume(context: Context) {
        val p = prefs(context)
        if (!p.contains(KEY_VOLUME)) return
        val before = p.getInt(KEY_VOLUME, -1)
        val audio = context.getSystemService(AudioManager::class.java)
        if (before >= 0 && audio != null) runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, before, 0) }
        p.edit { remove(KEY_VOLUME) }
    }

    /** End of a ring: back to normal. */
    fun onRingEnd(context: Context) {
        restoreVolume(context)
        prefs(context).edit { remove(KEY_SAFE); remove(KEY_RESCUES) }
    }

    /** Fired ~2 s after a crash mid-ring: ring again. */
    class RescueReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            RingState.resumeIfInterrupted(context)
        }
    }
}
