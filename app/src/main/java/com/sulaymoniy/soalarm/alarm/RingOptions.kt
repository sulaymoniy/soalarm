package com.sulaymoniy.soalarm.alarm

import android.content.Context
import androidx.core.content.edit

/**
 * Pro sound options for every alarm, kept in device-protected storage so they work before
 * the first unlock after a reboot. They can only add to an alarm, never take sound away.
 */
object RingOptions {
    private const val PREFS = "ring_options"
    private const val KEY_EXTRA_LOUD = "extra_loud"

    /** Extra loud: the alarm's own level becomes 100 %, plus this boost (millibels) on top. */
    const val EXTRA_LOUD_GAIN_MB = 900

    private fun prefs(context: Context) = DirectBoot.prefs(context, PREFS)

    /** The user's switch (Pro decides separately, in [extraLoudOn]). */
    fun extraLoud(context: Context): Boolean = prefs(context).getBoolean(KEY_EXTRA_LOUD, false)
    fun setExtraLoud(context: Context, on: Boolean) = prefs(context).edit { putBoolean(KEY_EXTRA_LOUD, on) }

    /** Extra loud for this ring: switched on and Pro. */
    fun extraLoudOn(context: Context): Boolean =
        extraLoud(context) && com.sulaymoniy.soalarm.pro.ProStatus.isPro(context)

    /**
     * The alarm's level (0..1) from its Volume setting. Extra loud only raises it: never lower
     * than without it. Pure, unit tested.
     */
    fun level(volumePercent: Int, extraLoud: Boolean): Float {
        val set = volumePercent.coerceIn(10, 100) / 100f
        return if (extraLoud) maxOf(set, 1f) else set
    }
}
