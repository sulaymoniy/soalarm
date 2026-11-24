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

    companion object {
        private const val KEY_POWER_OFF = "prevent_power_off"
        private const val KEY_UNINSTALL = "prevent_uninstall"
        private const val KEY_SAMSUNG_SLEEP = "samsung_never_sleep_done"

        fun get(context: Context): Prefs =
            Prefs(context.applicationContext.getSharedPreferences("soalarm_settings", Context.MODE_PRIVATE))
    }
}
