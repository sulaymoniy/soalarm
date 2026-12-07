package com.sulaymoniy.soalarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.edit
import com.sulaymoniy.soalarm.MainActivity
import com.sulaymoniy.soalarm.data.Alarm
import com.sulaymoniy.soalarm.data.AlarmDatabase
import java.time.ZonedDateTime

/** Talks to Android's AlarmManager. */
object AlarmScheduler {
    private const val TAG = "AlarmScheduler"
    const val ACTION_FIRE = "com.sulaymoniy.soalarm.action.FIRE"
    const val EXTRA_ALARM_ID = "alarm_id"

    /**
     * Schedules (or cancels, if disabled) [alarm].
     * Returns the trigger time, or null when nothing was scheduled.
     */
    fun schedule(context: Context, alarm: Alarm, from: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime? {
        com.sulaymoniy.soalarm.widget.Widgets.refresh(context)
        com.sulaymoniy.soalarm.sleep.WindDown.reschedule(context)
        // Keep the ring-screen settings readable before the first unlock.
        RingExtras.save(context, alarm.id, RingExtras.from(alarm))
        if (!alarm.enabled) {
            cancel(context, alarm.id)
            return null
        }
        // SoAlarm's sounds are made on the phone; make this alarm's now, well before it rings.
        com.sulaymoniy.soalarm.sound.SoAlarmSounds.prepareAsync(context, alarm.soundUri)
        val trigger = AlarmTime.nextTrigger(alarm, from)
        val triggerMillis = trigger.toInstant().toEpochMilli()
        scheduleAt(context, alarm.id, triggerMillis)
        rememberTrigger(context, alarm, triggerMillis)
        SmartWake.schedule(context, alarm, triggerMillis)
        return trigger
    }

    fun cancel(context: Context, alarmId: Long) {
        com.sulaymoniy.soalarm.widget.Widgets.refresh(context)
        com.sulaymoniy.soalarm.sleep.WindDown.reschedule(context)
        alarmManager(context).cancel(firePendingIntent(context, alarmId))
        forgetTrigger(context, alarmId)
        SmartWake.cancel(context, alarmId)
    }

    // ---- "Test it now" ----------------------------------------------------------------------

    /** How far ahead "Test it now" rings: time to lock the phone. */
    const val TEST_DELAY_MS = 60_000L
    private const val TEST_SOUND = "test_sound"

    /**
     * Rings [alarm] for real in about a minute (lock screen, sound, challenge) under the preview
     * id, so nothing is logged and the streak is untouched. Returns when it will ring.
     */
    fun scheduleTest(context: Context, alarm: Alarm, inMs: Long = TEST_DELAY_MS): Long {
        val at = System.currentTimeMillis() + inMs
        RingExtras.save(context, RingExtras.PREVIEW_ID, RingExtras.from(alarm, preview = true))
        schedulePrefs(context).edit { putString(TEST_SOUND, alarm.soundUri) }
        scheduleAt(context, RingExtras.PREVIEW_ID, at)
        return at
    }

    /** The test's time came (see [scheduleTest]). */
    fun fireTest(context: Context) {
        AlarmService.start(context, RingExtras.PREVIEW_ID, schedulePrefs(context).getString(TEST_SOUND, null), com.sulaymoniy.soalarm.i18n.str(com.sulaymoniy.soalarm.R.string.test_ring_label))
    }

    // ---- Next-trigger store (device-protected, so missed alarms can ring before unlock) ----

    data class Stored(val id: Long, val soundUri: String?, val label: String)

    private const val SCHEDULE_PREFS = "schedule"

    private fun schedulePrefs(context: Context) = DirectBoot.prefs(context, SCHEDULE_PREFS)

    private fun rememberTrigger(context: Context, alarm: Alarm, triggerMillis: Long) {
        schedulePrefs(context).edit {
            putLong("trigger_${alarm.id}", triggerMillis)
            putString("sound_${alarm.id}", alarm.soundUri)
            putString("label_${alarm.id}", alarm.label)
        }
    }

    private fun forgetTrigger(context: Context, alarmId: Long) {
        schedulePrefs(context).edit {
            remove("trigger_$alarmId")
            remove("sound_$alarmId")
            remove("label_$alarmId")
        }
    }

    /** When the soonest scheduled alarm rings (epoch ms), or null; cheap enough for the UI thread. */
    fun nextStoredTrigger(context: Context, nowWall: Long = System.currentTimeMillis()): Long? =
        schedulePrefs(context).all.entries
            .filter { it.key.startsWith("trigger_") && it.key != "trigger_${RingExtras.PREVIEW_ID}" }
            .mapNotNull { it.value as? Long }
            .filter { it > nowWall }
            .minOrNull()

    /** The stored sound/label for [alarmId], for ringing before the database can be read. */
    fun storedFor(context: Context, alarmId: Long): Stored? {
        val p = schedulePrefs(context)
        if (!p.contains("trigger_$alarmId")) return null
        return Stored(alarmId, p.getString("sound_$alarmId", null), p.getString("label_$alarmId", "").orEmpty())
    }

    /**
     * The most recent alarm whose time passed while the phone was off (within [maxAgeMs]),
     * so it can ring right after boot. Older misses are ignored.
     */
    fun mostRecentMissed(context: Context, maxAgeMs: Long, nowWall: Long = System.currentTimeMillis()): Stored? {
        val p = schedulePrefs(context)
        var best: Stored? = null
        var bestTrigger = Long.MIN_VALUE
        for ((key, value) in p.all) {
            if (!key.startsWith("trigger_")) continue
            val trigger = value as? Long ?: continue
            if (trigger in (nowWall - maxAgeMs)..nowWall && trigger > bestTrigger) {
                val id = key.removePrefix("trigger_").toLongOrNull() ?: continue
                bestTrigger = trigger
                best = Stored(id, p.getString("sound_$id", null), p.getString("label_$id", "").orEmpty())
            }
        }
        return best
    }

    /**
     * [alarmId] rang without the database being updated (before the first unlock, or a missed
     * alarm replayed at boot). Its stored time is forgotten, so a later boot event (the unlock's
     * BOOT_COMPLETED after LOCKED_BOOT_COMPLETED, or another reboot) doesn't ring it again, and
     * it is remembered so [rescheduleAll] switches a one-time alarm off instead of setting it
     * for tomorrow.
     */
    fun markRangUnsynced(context: Context, alarmId: Long) {
        schedulePrefs(context).edit {
            remove("trigger_$alarmId")
            remove("sound_$alarmId")
            remove("label_$alarmId")
            putBoolean("$RANG_PREFIX$alarmId", true)
        }
    }

    private const val RANG_PREFIX = "rang_"

    /** Switches off one-time alarms recorded by [markRangUnsynced]. Needs the database. */
    private suspend fun disableRungOneTimeAlarms(context: Context) {
        val p = schedulePrefs(context)
        val ids = p.all.keys.filter { it.startsWith(RANG_PREFIX) }
            .mapNotNull { it.removePrefix(RANG_PREFIX).toLongOrNull() }
        if (ids.isEmpty()) return
        val dao = AlarmDatabase.get(context).alarmDao()
        for (id in ids) {
            dao.get(id)?.takeIf { it.enabled && !it.repeats }?.let { dao.update(it.copy(enabled = false)) }
            p.edit { remove("$RANG_PREFIX$id") }
        }
    }

    /** Re-creates every enabled alarm. Used after reboot, app update and clock changes. */
    suspend fun rescheduleAll(context: Context) {
        QuickAlarm.cleanUp(context)
        disableRungOneTimeAlarms(context)
        AlarmDatabase.get(context).alarmDao().getAll().forEach { schedule(context, it) }
        com.sulaymoniy.soalarm.buddy.Buddy.scheduleHonesty(context)
    }

    fun canScheduleExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager(context).canScheduleExactAlarms()

    private fun scheduleAt(context: Context, alarmId: Long, triggerAtMillis: Long) {
        val am = alarmManager(context)
        val operation = firePendingIntent(context, alarmId)
        if (canScheduleExact(context)) {
            try {
                // setAlarmClock = exact, works in Doze, and shows the alarm icon in the status bar.
                val showIntent = PendingIntent.getActivity(
                    context, 0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE,
                )
                am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent), operation)
                return
            } catch (e: SecurityException) {
                Log.w(TAG, "Exact alarm not allowed, using fallback", e)
            }
        }
        // Fallback when the user switched off "Alarms & reminders": still rings, maybe a bit late.
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
    }

    private fun firePendingIntent(context: Context, alarmId: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            alarmId.toInt(),
            Intent(context, AlarmReceiver::class.java)
                .setAction(ACTION_FIRE)
                .putExtra(EXTRA_ALARM_ID, alarmId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun alarmManager(context: Context): AlarmManager =
        context.getSystemService(AlarmManager::class.java)
}
