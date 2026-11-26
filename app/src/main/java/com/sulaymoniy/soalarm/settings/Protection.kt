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

    /** The accessibility service that closes the power menu while an alarm rings. */
    fun powerGuardComponent(context: Context): ComponentName =
        // By name: the service only exists in the "full" flavor.
        ComponentName(context.packageName, "com.sulaymoniy.soalarm.alarm.PowerGuardService")

    /** The device-admin receiver that blocks uninstall while active. */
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
        runCatching { context.getSystemService(DevicePolicyManager::class.java).isAdminActive(adminComponent(context)) }.getOrDefault(false)

    /**
     * Turns the device admin off if it is still on. Android throws a SecurityException
     * ("does not exist or is not owned by uid") when asked to remove an admin that is no longer
     * active, e.g. it was already turned off in system Settings or the switch was tapped twice.
     */
    fun removeAdmin(context: Context) {
        if (!isAdminActive(context)) return
        runCatching { context.getSystemService(DevicePolicyManager::class.java).removeActiveAdmin(adminComponent(context)) }
    }
}
