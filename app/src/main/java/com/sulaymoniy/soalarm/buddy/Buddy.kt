package com.sulaymoniy.soalarm.buddy

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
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
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Wake-up buddy, version 1: no servers. SoAlarm only opens the user's messaging app with a
 * ready message; nothing is ever sent unless they tap send there.
 *
 * Later, with accounts, real buddies will live in Firestore as
 * /users/{uid}/buddies/{buddyUid} = { name, since } (see [BuddyLink]); nothing is stored
 * there yet.
 */
object Buddy {
    enum class Channel { TELEGRAM, WHATSAPP, SMS, ANY }

    /** For later (accounts): a link to another SoAlarm user. Not used yet. */
    data class BuddyLink(val buddyUid: String, val name: String, val since: Long)

    const val CHANNEL_ID = "buddy"
    private const val REQUEST_HONESTY = 4501
    private const val NOTIFY_MORNING = 4502
    private const val NOTIFY_OVERSLEPT = 4503
    const val EXTRA_MESSAGE = "buddy_message"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun isSet(context: Context) = Prefs.get(context).buddyName.isNotBlank()

    /** "Up at 6:12 ✅ Day 21 🔥 — SoAlarm" */
    fun upMessage(context: Context, at: ZonedDateTime, streak: Int): String =
        str(R.string.buddy_message_up, AlarmTime.formatTime(context, at.hour, at.minute), streak)

    fun oversleptMessage(): String = str(R.string.buddy_message_overslept)

    /** Opens the chosen app with [message] filled in (the user sends it). */
    fun open(context: Context, message: String) {
        val p = Prefs.get(context)
        val phone = p.buddyPhone.filter { it.isDigit() || it == '+' }
        val channel = runCatching { Channel.valueOf(p.buddyChannel) }.getOrDefault(Channel.ANY)
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
        val intent = when (channel) {
            Channel.TELEGRAM -> Intent(send).setPackage("org.telegram.messenger")
            Channel.WHATSAPP -> if (phone.isNotEmpty()) {
                Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${phone.trimStart('+')}?text=" + URLEncoder.encode(message, "UTF-8")))
            } else {
                Intent(send).setPackage("com.whatsapp")
            }
            Channel.SMS -> Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).putExtra("sms_body", message)
            Channel.ANY -> Intent.createChooser(send, str(R.string.buddy_tell))
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // The app isn't installed: let the user pick another.
            context.startActivity(Intent.createChooser(send, str(R.string.buddy_tell)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, str(R.string.buddy_title), NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Auto-prompt after the first alarm of the day: a notification that opens the message. */
    fun promptMorning(context: Context, at: ZonedDateTime, streak: Int) {
        val p = Prefs.get(context)
        if (!isSet(context) || !p.buddyAutoPrompt) return
        notify(context, NOTIFY_MORNING, str(R.string.buddy_prompt_up, p.buddyName), upMessage(context, at, streak))
    }

    private fun notify(context: Context, id: Int, title: String, message: String) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val open = PendingIntent.getActivity(
            context, id,
            Intent(context, BuddyActivity::class.java).putExtra(EXTRA_MESSAGE, message).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, n) }
    }

    // ---- honesty mode ----

    /** Plans tomorrow's (or today's) honesty check at the chosen time. */
    fun scheduleHonesty(context: Context) {
        val p = Prefs.get(context)
        val am = context.getSystemService(AlarmManager::class.java)
        val op = PendingIntent.getBroadcast(context, REQUEST_HONESTY, Intent(context, BuddyHonestyReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (!isSet(context) || !p.buddyHonesty) {
            am.cancel(op)
            return
        }
        val now = ZonedDateTime.now()
        var at = now.with(LocalTime.of(p.buddyHonestyMinute / 60, p.buddyHonestyMinute % 60)).withSecond(0).withNano(0)
        if (!at.isAfter(now)) at = at.plusDays(1)
        am.setWindow(AlarmManager.RTC_WAKEUP, at.toInstant().toEpochMilli(), 10 * 60 * 1000L, op)
    }

    /**
     * True when an alarm was due today before [now] but today's first alarm wasn't finished
     * (no log, unfinished, or snoozed past). Pure apart from the inputs, so it's easy to test.
     */
    fun overslept(dueToday: Boolean, finishedToday: Boolean): Boolean = dueToday && !finishedToday

    internal fun checkHonesty(context: Context) {
        scope.launch {
            runCatching {
                val now = ZonedDateTime.now()
                val startOfDay = now.toLocalDate().atStartOfDay(now.zone)
                val db = AlarmDatabase.get(context)
                val due = db.alarmDao().getAll().filter { it.enabled }.any { AlarmTime.nextTrigger(it, startOfDay).isBefore(now) }
                val today = LocalDate.now().toString()
                val finished = db.wakeLogDao().getAll().any { it.date == today && it.completed }
                if (overslept(due, finished)) {
                    notify(context, NOTIFY_OVERSLEPT, str(R.string.buddy_prompt_overslept, Prefs.get(context).buddyName), oversleptMessage())
                }
            }
            scheduleHonesty(context)
        }
    }
}

class BuddyHonestyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Buddy.checkHonesty(context.applicationContext)
}

/** Opened from a buddy notification: hands the message to the messaging app, then closes. */
class BuddyActivity : androidx.activity.ComponentActivity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        intent.getStringExtra(Buddy.EXTRA_MESSAGE)?.let { Buddy.open(this, it) }
        finish()
    }
}
