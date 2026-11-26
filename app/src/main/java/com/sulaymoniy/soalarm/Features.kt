package com.sulaymoniy.soalarm

/**
 * What this build includes. The "store" flavor (Galaxy Store, Google Play) leaves out the two
 * protections (their service and receiver aren't even in its manifest) and, for now, the water
 * challenge; the "full" APK has everything.
 */
object Features {
    /** "Prevent power-off" and "Prevent app uninstall". */
    const val PROTECTIONS: Boolean = BuildConfig.PROTECTIONS

    /** The water challenge; when off, alarms that use it ring with "Wash hands" instead. */
    const val WATER_CHALLENGE: Boolean = BuildConfig.WATER_CHALLENGE

    /** Support address, shown in Settings → About and on the store pages. */
    const val SUPPORT_EMAIL = "soalarmofficial@gmail.com"
}
