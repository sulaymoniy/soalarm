package com.sulaymoniy.soalarm

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import com.sulaymoniy.soalarm.alarm.PromiseReminder

class SoAlarmApp : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        createReminderChannel()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_RUN, "Run and sleep tracking", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while a run or a sleep session is active"
            },
        )
        PromiseReminder.schedule(this)
        com.sulaymoniy.soalarm.sleep.NightSounds.install()
    }

    private fun createReminderChannel() {
        val channel = NotificationChannel(
            CHANNEL_REMINDER,
            "Evening promise reminder",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = "Asks for one goal for tomorrow" }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ALARM,
            "Ringing alarms",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Shows the alarm screen when an alarm rings"
            // The service plays the song and vibrates itself, so the channel stays quiet.
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ALARM = "ringing_alarms"
        const val CHANNEL_REMINDER = "promise_reminder"
        const val CHANNEL_RUN = "tracking"
    }
}
