package com.sulaymoniy.soalarm.settings

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.provider.Settings

/**
 * Reads the real system state behind the two protection features, so the Settings screen
 * can show what is actually on (the user can revoke either one in system Settings at any
 * time, so the stored toggle is not enough on its own).
 */
object Protection {

    /** The accessibility service that closes the power menu while an alarm rings (Step 3). */
    fun powerGuardComponent(context: Context): ComponentName =
        ComponentName(context.packageName, "com.sulaymoniy.soalarm.alarm.PowerGuardService")

    /** The device-admin receiver that blocks uninstall while active (Step 4). */
    fun adminComponent(context: Context): ComponentName =
        ComponentName(context.packageName, "com.sulaymoniy.soalarm.settings.AdminReceiver")

    /** True if the user has turned SoAlarm's accessibility service on in system Settings. */
    fun isPowerGuardServiceEnabled(context: Context): Boolean {
        val expected = powerGuardComponent(context).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    /** True if SoAlarm is currently an active device admin (so it can't be uninstalled). */
    fun isAdminActive(context: Context): Boolean =
        context.getSystemService(DevicePolicyManager::class.java).isAdminActive(adminComponent(context))
}
