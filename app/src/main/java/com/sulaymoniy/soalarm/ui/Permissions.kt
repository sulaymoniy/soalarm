package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.sulaymoniy.soalarm.alarm.AlarmScheduler
import com.sulaymoniy.soalarm.ring.WashConfig

/** One thing the app needs from the user, with a plain-language reason. */
enum class Need(val title: String, val why: String) {
    Notifications(
        str(R.string.notifications),
        str(R.string.needed_to_show_the_alarm_screen),
    ),
    ExactAlarms(
        str(R.string.alarms_and_reminders),
        str(R.string.lets_soalarm_ring_at_the_exact),
    ),
    FullScreen(
        str(R.string.full_screen_alarms),
        str(R.string.lets_the_alarm_screen_open_over),
    ),
    Camera(
        str(R.string.camera),
        str(R.string.used_only_while_an_alarm_rings) +
            str(R.string.x_seconds_pictures_never_leave_your, WashConfig.WASH_SECONDS_REQUIRED.toInt()),
    ),
    Battery(
        str(R.string.battery_unrestricted),
        str(R.string.stops_android_from_putting_soalarm_to),
    ),
}

object Permissions {

    /** Challenges that use the camera. */
    private val CAMERA_TYPES = setOf(
        com.sulaymoniy.soalarm.data.Challenge.WASH,
        com.sulaymoniy.soalarm.data.Challenge.SCAN,
        com.sulaymoniy.soalarm.data.Challenge.PUSHUPS,
        com.sulaymoniy.soalarm.data.Challenge.SQUATS,
        com.sulaymoniy.soalarm.data.Challenge.WATER,
    )

    /** True if any switched-on alarm in [alarms] runs a camera challenge. */
    fun needsCamera(alarms: List<com.sulaymoniy.soalarm.data.Alarm>): Boolean =
        alarms.any { a -> a.enabled && com.sulaymoniy.soalarm.data.ChallengeSteps.of(a).any { it.type in CAMERA_TYPES } }

    /**
     * What's still missing. The camera is only asked for when an alarm actually uses a camera
     * challenge ([needsCamera]); its card explains why before the system pop-up.
     */
    fun missing(context: Context, needsCamera: Boolean = true): List<Need> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !granted(context, Manifest.permission.POST_NOTIFICATIONS)) {
            add(Need.Notifications)
        }
        if (!AlarmScheduler.canScheduleExact(context)) add(Need.ExactAlarms)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            !context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
        ) {
            add(Need.FullScreen)
        }
        if (needsCamera && !granted(context, Manifest.permission.CAMERA)) add(Need.Camera)
        if (!context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)) {
            add(Need.Battery)
        }
    }

    fun granted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** Settings screen for needs that can't use the normal permission pop-up. */
    @SuppressLint("BatteryLife") // An alarm clock is an accepted use case for this request.
    fun settingsIntent(context: Context, need: Need): Intent? {
        val pkg = "package:${context.packageName}".toUri()
        return when (need) {
            Need.ExactAlarms -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg)
            } else {
                null
            }
            Need.FullScreen -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg)
            } else {
                null
            }
            Need.Battery -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg)
            Need.Notifications, Need.Camera -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)
        }
    }
}
