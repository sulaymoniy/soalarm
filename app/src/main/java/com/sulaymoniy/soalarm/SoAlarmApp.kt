package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.i18n.str
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import com.sulaymoniy.soalarm.alarm.PromiseReminder

class SoAlarmApp : Application() {
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        com.sulaymoniy.soalarm.i18n.L.refresh(this)
    }

    override fun onCreate() {
        super.onCreate()
        // First: if the app ever crashes while an alarm rings, the alarm rings again.
        com.sulaymoniy.soalarm.alarm.RingGuard.install(this)
        // A crash mid-ring can leave the alarm volume turned up: put the user's back.
        if (com.sulaymoniy.soalarm.alarm.RingState.current(this) == null) {
            com.sulaymoniy.soalarm.alarm.RingGuard.restoreVolume(this)
        }
        com.sulaymoniy.soalarm.i18n.L.init(this)
        com.sulaymoniy.soalarm.pro.ProStatus.refresh(this)
        createNotificationChannel()
        createReminderChannel()
        com.sulaymoniy.soalarm.sleep.WindDown.createChannel(this)
        com.sulaymoniy.soalarm.buddy.Buddy.createChannel(this)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_RUN, str(R.string.channel_tracking), NotificationManager.IMPORTANCE_LOW).apply {
                description = str(R.string.shown_while_a_run_or_a)
            },
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ALARM_OPEN, str(R.string.channel_alarm_open), NotificationManager.IMPORTANCE_LOW).apply {
                description = str(R.string.channel_alarm_open_desc)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        PromiseReminder.schedule(this)
        com.sulaymoniy.soalarm.sleep.NightSounds.install()
        // SoAlarm's own alarm sounds are made on the phone; any missing one is made now.
        com.sulaymoniy.soalarm.sound.SoAlarmSounds.ensureAllAsync(this)
        // Optional account and crash reports; started after unlock, never needed by the alarm.
        com.sulaymoniy.soalarm.account.FirebaseBoot.start(this)
    }

    private fun createReminderChannel() {
        val channel = NotificationChannel(
            CHANNEL_REMINDER,
            str(R.string.evening_promise_reminder),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = str(R.string.asks_for_one_goal_for_tomorrow) }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ALARM,
            str(R.string.ringing_alarms),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = str(R.string.shows_the_alarm_screen_when_an)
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
        /** The same ring while its screen is open: low importance, so no banner over the challenge. */
        const val CHANNEL_ALARM_OPEN = "ringing_alarm_open"
        const val CHANNEL_REMINDER = "promise_reminder"
        const val CHANNEL_RUN = "tracking"
    }
}
