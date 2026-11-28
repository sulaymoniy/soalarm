package com.sulaymoniy.soalarm.alarm

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.edit
import com.sulaymoniy.soalarm.data.Alarm
import com.sulaymoniy.soalarm.sleep.SleepStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Smart wake: up to N minutes before the set time, if a sleep session is running and the
 * sleeper is moving (light sleep), ring early. The set time is ALWAYS the latest ring time:
 * without a session, or without movement, the alarm rings at the set time as usual.
 */
object SmartWake {
    const val ACTION_WINDOW = "com.sulaymoniy.soalarm.action.SMART_WINDOW"
    const val EXTRA_SMART = "smart_early"
    private const val EXTRA_ID = "alarm_id"
    private const val EXTRA_DEADLINE = "deadline"
    private const val PREFS = "smart_wake"
    private const val REQUEST_BIT = 0x20000000L

    /** Restlessness (0..100) that counts as light sleep / movement. */
    const val LIGHT_SLEEP_RESTLESSNESS = 35
    private const val CHECK_EVERY_MS = 30_000L

    val OPTIONS = listOf(0, 10, 20, 30)

    fun shouldRingNow(restlessness: Int?, now: Long, deadline: Long): Boolean =
        now < deadline && restlessness != null && restlessness >= LIGHT_SLEEP_RESTLESSNESS

    /** Arms the window start for [alarm]'s next ring at [triggerMillis] (or clears it). */
    fun schedule(context: Context, alarm: Alarm, triggerMillis: Long) {
        cancel(context, alarm.id)
        if (alarm.smartWakeMinutes <= 0) return
        // Smart wake is Pro; without it the alarm rings at its set time as usual.
        if (!com.sulaymoniy.soalarm.pro.ProStatus.isPro(context)) return
        val start = triggerMillis - alarm.smartWakeMinutes * 60_000L
        if (start <= System.currentTimeMillis()) return
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = windowIntent(context, alarm.id, triggerMillis)
        if (AlarmScheduler.canScheduleExact(context)) {
            runCatching { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, start, pi) }
                .onFailure { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, start, pi) }
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, start, pi)
        }
    }

    fun cancel(context: Context, alarmId: Long) {
        context.getSystemService(AlarmManager::class.java).cancel(windowIntent(context, alarmId, 0L))
    }

    private fun windowIntent(context: Context, alarmId: Long, deadline: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            (alarmId xor REQUEST_BIT).toInt(),
            Intent(context, SmartWakeReceiver::class.java).setAction(ACTION_WINDOW)
                .putExtra(EXTRA_ID, alarmId).putExtra(EXTRA_DEADLINE, deadline),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private var watcher: Job? = null

    /**
     * The window has started: if a sleep session is on, check movement every 30 s (holding a
     * wake lock for at most the window) and ring as soon as light sleep is detected.
     */
    internal fun onWindowStart(context: Context, alarmId: Long, deadline: Long) {
        if (!SleepStore.isActive(context)) return // no session: ring at the set time
        val app = context.applicationContext
        val lock = app.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SoAlarm:smartwake")
            .apply { acquire((deadline - System.currentTimeMillis()).coerceIn(60_000L, 31 * 60_000L)) }
        watcher?.cancel()
        watcher = CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                while (isActive && System.currentTimeMillis() < deadline - 15_000) {
                    if (!SleepStore.isActive(app)) break
                    if (shouldRingNow(SleepStore.recentRestlessness(app), System.currentTimeMillis(), deadline)) {
                        ringEarly(app, alarmId, deadline)
                        break
                    }
                    delay(CHECK_EVERY_MS)
                }
            } finally {
                if (lock.isHeld) lock.release()
            }
        }
    }

    /** Rings now through the normal alarm path, and remembers to skip the set-time ring. */
    private fun ringEarly(context: Context, alarmId: Long, deadline: Long) {
        DirectBoot.prefs(context, PREFS).edit { putLong("early_$alarmId", deadline) }
        context.sendBroadcast(
            Intent(context, AlarmReceiver::class.java)
                .setAction(AlarmScheduler.ACTION_FIRE)
                .putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                .putExtra(EXTRA_SMART, true),
        )
    }

    /**
     * At the set time: true if this alarm already rang early for it (so it shouldn't ring
     * twice). Clears the mark either way.
     */
    fun consumeEarly(context: Context, alarmId: Long, now: Long = System.currentTimeMillis()): Boolean {
        val p = DirectBoot.prefs(context, PREFS)
        val deadline = p.getLong("early_$alarmId", 0L)
        if (deadline == 0L) return false
        p.edit { remove("early_$alarmId") }
        return now <= deadline + 5 * 60_000L
    }

    /** "With a 20-min window, SoAlarm may ring between 6:40 and 7:00, but never after 7:00." */
    fun explanation(minutes: Int, from: String, to: String): String =
        str(R.string.waking_from_light_sleep_feels_easier, minutes, from, to, to)
}

class SmartWakeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SmartWake.ACTION_WINDOW) return
        val id = intent.getLongExtra("alarm_id", -1L)
        val deadline = intent.getLongExtra("deadline", 0L)
        if (id >= 0 && deadline > 0) SmartWake.onWindowStart(context, id, deadline)
    }
}
