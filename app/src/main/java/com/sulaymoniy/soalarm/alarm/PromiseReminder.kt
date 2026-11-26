package com.sulaymoniy.soalarm.alarm

import com.sulaymoniy.soalarm.i18n.str
import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.sulaymoniy.soalarm.MainActivity
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.SoAlarmApp
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.data.Promise
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * The evening "morning promise" reminder: a notification at a set time (default 21:00,
 * can be turned off) asking for one goal for tomorrow. Settings live in device-protected
 * storage so the reminder can be re-armed right after boot.
 */
object PromiseReminder {
    private const val PREFS = "promise_reminder"
    private const val REQUEST_CODE = 0x7A11
    private const val NOTIFICATION_ID = 2001
    const val EXTRA_OPEN_PROMISE = "open_promise"

    fun enabled(context: Context): Boolean = prefs(context).getBoolean("enabled", true)

    /**
     * Only after onboarding: a fresh install (or a phone just erased) gets no evening nudge
     * before the person has set the app up. Kept in device-protected storage so the reminder
     * can still be re-armed before the first unlock; set for people who onboarded earlier the
     * first time it's checked after unlock.
     */
    private fun ready(context: Context): Boolean {
        if (prefs(context).getBoolean("ready", false)) return true
        val unlocked = context.getSystemService(android.os.UserManager::class.java)?.isUserUnlocked != false
        if (!unlocked || !com.sulaymoniy.soalarm.settings.Prefs.get(context).onboardingDone) return false
        prefs(context).edit { putBoolean("ready", true) }
        return true
    }

    /** Onboarding just finished: the reminder may start. */
    fun onOnboardingDone(context: Context) {
        prefs(context).edit { putBoolean("ready", true) }
        schedule(context)
    }

    fun time(context: Context): LocalTime =
        LocalTime.of(prefs(context).getInt("hour", 21), prefs(context).getInt("minute", 0))

    fun update(context: Context, enabled: Boolean, time: LocalTime) {
        prefs(context).edit {
            putBoolean("enabled", enabled)
            putInt("hour", time.hour)
            putInt("minute", time.minute)
        }
        schedule(context)
    }

    /** Arms (or cancels) the next reminder. Inexact on purpose: no special permission needed. */
    fun schedule(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java)
        val operation = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, PromiseReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.cancel(operation)
        if (!enabled(context) || !ready(context)) return
        val now = ZonedDateTime.now()
        var at = now.with(time(context)).withSecond(0).withNano(0)
        if (!at.isAfter(now)) at = at.plusDays(1)
        am.setWindow(AlarmManager.RTC_WAKEUP, at.toInstant().toEpochMilli(), 10 * 60 * 1000L, operation)
    }

    /** The day a promise written now is for: tomorrow, or today if it's still the small hours. */
    fun targetDate(now: ZonedDateTime = ZonedDateTime.now()): LocalDate =
        if (now.hour < 4) now.toLocalDate() else now.toLocalDate().plusDays(1)

    suspend fun savePromise(context: Context, text: String, date: LocalDate = targetDate()) {
        val clean = text.trim().take(PromiseStore.MAX_LENGTH)
        PromiseStore.save(context, date, clean)
        AlarmDatabase.get(context).promiseDao().upsert(Promise(date.toString(), clean))
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun current(context: Context): String? = PromiseStore.forDate(context, targetDate())

    internal fun notify(context: Context) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED && android.os.Build.VERSION.SDK_INT >= 33
        ) {
            return
        }
        val open = PendingIntent.getActivity(
            context,
            REQUEST_CODE,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_PROMISE, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, SoAlarmApp.CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(str(R.string.tomorrow_s_promise))
            .setContentText(str(R.string.what_s_one_thing_you_ll))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }

    private fun prefs(context: Context) = DirectBoot.prefs(context, PREFS)
}

/** Fires at the reminder time: shows the notification (unless already written) and re-arms. */
class PromiseReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (PromiseReminder.current(context) == null) PromiseReminder.notify(context)
        PromiseReminder.schedule(context)
    }
}
