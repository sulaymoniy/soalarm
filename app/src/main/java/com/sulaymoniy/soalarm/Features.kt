package com.sulaymoniy.soalarm

/**
 * What this build includes. The "full" APK has everything. The "store" flavor (Google Play)
 * has Prevent power-off by default, Prevent app uninstall only when built with
 * -PstoreProtections=both, and no water challenge yet. A protection that's off isn't even in
 * the manifest.
 */
object Features {
    /** "Prevent power-off" (accessibility service). */
    const val POWER_GUARD: Boolean = BuildConfig.POWER_GUARD

    /** "Prevent app uninstall" (device admin). */
    const val UNINSTALL_GUARD: Boolean = BuildConfig.UNINSTALL_GUARD

    /** Either protection: the Settings card that holds them. */
    const val PROTECTIONS: Boolean = POWER_GUARD || UNINSTALL_GUARD

    /** The water challenge; when off, alarms that use it ring with "Wash hands" instead. */
    const val WATER_CHALLENGE: Boolean = BuildConfig.WATER_CHALLENGE

    /** Support address, shown in Settings → About and on the store pages. */
    const val SUPPORT_EMAIL = "soalarmofficial@gmail.com"
}
