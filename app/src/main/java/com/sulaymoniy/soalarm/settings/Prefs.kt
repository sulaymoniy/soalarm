package com.sulaymoniy.soalarm.settings

import android.content.Context
import androidx.core.content.edit

/**
 * The user's choices for the opt-in alarm-protection features. Stored on the phone;
 * nothing leaves the device.
 *
 * A toggle being "on" here is the user's intent. Whether the feature can actually act
 * also depends on the matching system permission (accessibility service enabled, or
 * device admin active), which is checked separately in [Protection].
 */
class Prefs private constructor(private val sp: android.content.SharedPreferences) {

    /** Close the power menu while an alarm is ringing (needs the accessibility service). */
    var preventPowerOff: Boolean
        get() = sp.getBoolean(KEY_POWER_OFF, false)
        set(value) = sp.edit { putBoolean(KEY_POWER_OFF, value) }

    /** Keep SoAlarm from being uninstalled (needs device admin to be active). */
    var preventUninstall: Boolean
        get() = sp.getBoolean(KEY_UNINSTALL, false)
        set(value) = sp.edit { putBoolean(KEY_UNINSTALL, value) }

    /** The user ticked the manual "Never sleeping apps" step (Samsung only). */
    var samsungNeverSleepDone: Boolean
        get() = sp.getBoolean(KEY_SAMSUNG_SLEEP, false)
        set(value) = sp.edit { putBoolean(KEY_SAMSUNG_SLEEP, value) }

    /** Show the fogged-mirror time in previews too (always on for real alarms). */
    var fogInPreview: Boolean
        get() = sp.getBoolean(KEY_FOG_PREVIEW, false)
        set(value) = sp.edit { putBoolean(KEY_FOG_PREVIEW, value) }

    /** Classic card list instead of soap bubbles on the alarm list. */
    var simpleList: Boolean
        get() = sp.getBoolean(KEY_SIMPLE_LIST, false)
        set(value) = sp.edit { putBoolean(KEY_SIMPLE_LIST, value) }

    /** The optional water-glass time picker in the alarm editor (off by default). */
    var waterClock: Boolean
        get() = sp.getBoolean(KEY_WATER_CLOCK, false)
        set(value) = sp.edit { putBoolean(KEY_WATER_CLOCK, value) }

    /** Treadmill stride length in metres. */
    var strideM: Double
        get() = sp.getFloat(KEY_STRIDE, 0.75f).toDouble()
        set(value) = sp.edit { putFloat(KEY_STRIDE, value.toFloat()) }

    /** Weekly run streak target: runs per week. */
    var runsPerWeek: Int
        get() = sp.getInt(KEY_RUNS_PER_WEEK, 3)
        set(value) = sp.edit { putInt(KEY_RUNS_PER_WEEK, value) }

    /** The sleep-tracking explanation was shown once. */
    var sleepExplained: Boolean
        get() = sp.getBoolean(KEY_SLEEP_EXPLAINED, false)
        set(value) = sp.edit { putBoolean(KEY_SLEEP_EXPLAINED, value) }

    /** Optional night sounds diary (off by default; needs the microphone). */
    var nightSounds: Boolean
        get() = sp.getBoolean(KEY_NIGHT_SOUNDS, false)
        set(value) = sp.edit { putBoolean(KEY_NIGHT_SOUNDS, value) }

    companion object {
        private const val KEY_NIGHT_SOUNDS = "night_sounds"
        private const val KEY_SLEEP_EXPLAINED = "sleep_explained"
        private const val KEY_RUNS_PER_WEEK = "runs_per_week"
        private const val KEY_STRIDE = "stride_m"
        private const val KEY_WATER_CLOCK = "water_clock"
        private const val KEY_FOG_PREVIEW = "fog_in_preview"
        private const val KEY_SIMPLE_LIST = "simple_list"
        private const val KEY_POWER_OFF = "prevent_power_off"
        private const val KEY_UNINSTALL = "prevent_uninstall"
        private const val KEY_SAMSUNG_SLEEP = "samsung_never_sleep_done"

        fun get(context: Context): Prefs =
            Prefs(context.applicationContext.getSharedPreferences("soalarm_settings", Context.MODE_PRIVATE))
    }
}
