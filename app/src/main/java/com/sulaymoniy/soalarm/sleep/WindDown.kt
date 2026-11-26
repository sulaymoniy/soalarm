package com.sulaymoniy.soalarm.sleep

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.AlarmTime
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.settings.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime

/**
 * Wind-down: a gentle evening nudge before bed. Bedtime = next alarm − sleep goal; the
 * nudge comes [Prefs.windDownLeadMin] before that. From then until the alarm the app looks
 * dimmer. Off by default, and nothing about it touches how alarms ring.
 */
object WindDown {
    const val CHANNEL = "wind_down"
    private const val REQUEST = 4401
    private const val NOTIFICATION_ID = 4402
    const val EXTRA_WIND_DOWN = "wind_down"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // ---- pure timing (unit tested) ----

    fun bedtime(nextAlarm: ZonedDateTime, goalMin: Int): ZonedDateTime = nextAlarm.minusMinutes(goalMin.toLong())

    fun startAt(nextAlarm: ZonedDateTime, goalMin: Int, leadMin: Int): ZonedDateTime = bedtime(nextAlarm, goalMin).minusMinutes(leadMin.toLong())

    /** Sleep you'd get by falling asleep now (never negative). */
    fun sleepIfNow(now: ZonedDateTime, nextAlarm: ZonedDateTime): Duration = Duration.between(now, nextAlarm).coerceAtLeast(Duration.ZERO)

    /** "7 h 20 min" */
    fun hm(d: Duration): String = str(R.string.x_h_x_min, d.toHours(), d.toMinutes() % 60)

    // ---- state ----

    /** In the wind-down period now (dim the app, offer the routine). */
    fun isActive(context: Context, now: Long = System.currentTimeMillis()): Boolean {
        val p = Prefs.get(context)
        return p.windDownOn && now >= p.windDownFrom && now < p.windDownUntil
    }

    suspend fun nextAlarm(context: Context, now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime? =
        AlarmDatabase.get(context).alarmDao().getAll().filter { it.enabled }.minOfOrNull { AlarmTime.nextTrigger(it, now) }

    /** Plans the next nudge from the next alarm (or cancels it when off / no alarm). */
    fun reschedule(context: Context) {
        val app = context.applicationContext
        scope.launch { runCatching { plan(app) } }
    }

    internal suspend fun plan(context: Context) {
        val p = Prefs.get(context)
        val am = context.getSystemService(AlarmManager::class.java)
        val op = PendingIntent.getBroadcast(context, REQUEST, Intent(context, WindDownReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val now = ZonedDateTime.now()
        val next = if (p.windDownOn) nextAlarm(context, now) else null
        if (next == null) {
            am.cancel(op)
            p.windDownFrom = 0
            p.windDownUntil = 0
            return
        }
        val start = startAt(next, p.windDownGoalMin, p.windDownLeadMin)
        p.windDownFrom = start.toInstant().toEpochMilli()
        p.windDownUntil = next.toInstant().toEpochMilli()
        if (start.isAfter(now)) {
            // Gentle: a few minutes' window is fine, so no exact-alarm permission is needed.
            am.setWindow(AlarmManager.RTC_WAKEUP, p.windDownFrom, 5 * 60 * 1000L, op)
        } else {
            am.cancel(op)
        }
    }

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, str(R.string.wind_down_title), NotificationManager.IMPORTANCE_LOW)
            .apply { description = str(R.string.wind_down_channel_desc) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    internal fun notify(context: Context) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val open = PendingIntent.getActivity(
            context, REQUEST,
            Intent(context, GoodNightActivity::class.java).putExtra(EXTRA_WIND_DOWN, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val until = Prefs.get(context).windDownUntil
        val text = if (until > 0) {
            str(R.string.wind_down_if_you_sleep_now, hm(sleepIfNow(ZonedDateTime.now(), Instant.ofEpochMilli(until).atZone(java.time.ZoneId.systemDefault()))))
        } else ""
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(str(R.string.wind_down_time))
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setSilent(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n) }
    }
}

/** Fires at wind-down time: the gentle notification, then plans tomorrow's. */
class WindDownReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Prefs.get(context).windDownOn) WindDown.notify(context)
        com.sulaymoniy.soalarm.widget.Widgets.refresh(context)
        WindDown.reschedule(context)
    }
}
