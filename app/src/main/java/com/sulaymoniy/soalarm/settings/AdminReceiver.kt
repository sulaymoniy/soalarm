package com.sulaymoniy.soalarm.settings

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import com.sulaymoniy.soalarm.R

/**
 * Device admin for the opt-in "Prevent app uninstall" option. Android won't uninstall an
 * app while it is an active device admin, so turning this on (from SoAlarm's Settings)
 * stops you deleting the app to skip an alarm.
 *
 * It holds no policies (see res/xml/device_admin.xml) — it only exists so the app can't be
 * removed until the user turns it off again, which they can do any time in SoAlarm or in
 * Android's "Device admin apps" settings. Nothing is collected.
 */
class AdminReceiver : DeviceAdminReceiver() {

    /** Shown by Android when the user tries to turn device admin off in system settings. */
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence =
        context.getString(R.string.admin_warning)
}
