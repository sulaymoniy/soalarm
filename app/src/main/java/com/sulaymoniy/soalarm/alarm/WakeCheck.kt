package com.sulaymoniy.soalarm.alarm

import com.sulaymoniy.soalarm.i18n.str
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import com.sulaymoniy.soalarm.MainActivity
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.SoAlarmApp
import com.sulaymoniy.soalarm.ring.WakeCheckActivity

/**
 * Wake-up check: a few minutes after a real alarm is dismissed, a full-screen "Still awake?"
 * asks for a tap within [ANSWER_MS]. No tap → the same alarm rings again (no snooze this
 * time) and its challenges must be done again. Exact alarms + device-protected storage, so it
 * works with the screen off and before the first unlock. Never used in previews.
 */
object WakeCheck {
    const val ANSWER_MS = 60_000L
    private const val PREFS = "wake_check"
    private const val ACTION_ASK = "com.sulaymoniy.soalarm.action.WAKE_CHECK"
    private const val ACTION_TIMEOUT = "com.sulaymoniy.soalarm.action.WAKE_CHECK_TIMEOUT"
    private const val NOTIFICATION_ID = 1002
    private const val REQUEST_ASK = 0x5A01
    private const val REQUEST_TIMEOUT = 0x5A02

    /** After a real dismissal: ask in [minutes] minutes. A re-ring caused by a check doesn't schedule another. */
    fun schedule(context: Context, alarmId: Long, minutes: Int, soundUri: String?, label: String) {
        if (minutes <= 0) return
        prefs(context).edit {
            putLong("id", alarmId)
            putString("sound", soundUri)
            putString("label", label)
            putBoolean("answered", false)
        }
        setExact(context, System.currentTimeMillis() + minutes * 60_000L, pending(context, ACTION_ASK, REQUEST_ASK))
    }

    /** The user tapped "I'm awake". */
    fun confirm(context: Context) {
        prefs(context).edit { putBoolean("answered", true) }
        context.getSystemService(AlarmManager::class.java).cancel(pending(context, ACTION_TIMEOUT, REQUEST_TIMEOUT))
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    /** True while the current ring was caused by an unanswered check (no snooze, no new check). */
    fun isReRing(context: Context, alarmId: Long): Boolean = prefs(context).getLong("rering", -1L) == alarmId

    fun clearReRing(context: Context) = prefs(context).edit { remove("rering") }

    /** Time left to answer, for the check screen. */
    fun answerDeadline(context: Context): Long = prefs(context).getLong("deadline", 0L)

    internal fun onAsk(context: Context) {
        val p = prefs(context)
        if (p.getLong("id", -1L) < 0 || RingState.current(context) != null) return
        val deadline = System.currentTimeMillis() + ANSWER_MS
        p.edit { putLong("deadline", deadline); putBoolean("answered", false) }
        setExact(context, deadline, pending(context, ACTION_TIMEOUT, REQUEST_TIMEOUT))
        // Full-screen, like the alarm itself, so it shows over the lock screen with the screen off.
        val screen = PendingIntent.getActivity(
            context, REQUEST_ASK, WakeCheckActivity.intent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, SoAlarmApp.CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(str(R.string.still_awake))
            .setContentText(str(R.string.tap_within_60_s_or_your))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(screen)
            .setFullScreenIntent(screen, true)
            .setAutoCancel(true)
            .setTimeoutAfter(ANSWER_MS)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n) }
        runCatching { context.startActivity(WakeCheckActivity.intent(context)) }
    }

    internal fun onTimeout(context: Context) {
        val p = prefs(context)
        val id = p.getLong("id", -1L)
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        if (id < 0 || p.getBoolean("answered", false) || RingState.current(context) != null) return
        // Not answered: ring the same alarm again. No snooze, and no further check after it.
        p.edit {
            putLong("rering", id)
            remove("id")
        }
        AlarmService.start(context, id, p.getString("sound", null), p.getString("label", null).orEmpty())
    }

    /** Cancels a planned "Still awake?" and its timeout (used when all data on the phone is erased). */
    fun cancel(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java)
        am.cancel(pending(context, ACTION_ASK, REQUEST_ASK))
        am.cancel(pending(context, ACTION_TIMEOUT, REQUEST_TIMEOUT))
    }

    private fun setExact(context: Context, at: Long, pi: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java)
        if (AlarmScheduler.canScheduleExact(context)) {
            val show = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            runCatching { am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi) }.onSuccess { return }
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    private fun pending(context: Context, action: String, code: Int): PendingIntent = PendingIntent.getBroadcast(
        context, code, Intent(context, WakeCheckReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun prefs(context: Context) = DirectBoot.prefs(context, PREFS)

    internal const val ASK = ACTION_ASK
    internal const val TIMEOUT = ACTION_TIMEOUT
}

class WakeCheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            WakeCheck.ASK -> WakeCheck.onAsk(context)
            WakeCheck.TIMEOUT -> WakeCheck.onTimeout(context)
        }
    }
}
