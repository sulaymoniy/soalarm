package com.sulaymoniy.soalarm.alarm

import android.content.Context
import android.content.SharedPreferences

/**
 * Device-protected storage: readable before the phone's first unlock after a reboot, so an
 * alarm can ring on the lock screen. Regular app storage is locked until the user unlocks.
 *
 * The first time each prefs file is opened we move any old (credential-protected) copy over,
 * so alarms set before this version keep working.
 */
object DirectBoot {
    private val migrated = HashSet<String>()

    fun prefs(context: Context, name: String): SharedPreferences {
        val dp = if (context.isDeviceProtectedStorage) context else context.createDeviceProtectedStorageContext()
        synchronized(migrated) {
            if (migrated.add(name)) {
                runCatching { dp.moveSharedPreferencesFrom(context.applicationContext, name) }
            }
        }
        return dp.getSharedPreferences(name, Context.MODE_PRIVATE)
    }
}
