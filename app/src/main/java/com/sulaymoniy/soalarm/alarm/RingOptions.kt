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
    private const val KEY_SAY_TIME = "say_time"
    private const val KEY_SAY_LABEL = "say_label"

    /** How often the voice repeats while the alarm rings. */
    const val SPEAK_EVERY_MS = 30_000L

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

    fun sayTime(context: Context): Boolean = prefs(context).getBoolean(KEY_SAY_TIME, false)
    fun setSayTime(context: Context, on: Boolean) = prefs(context).edit { putBoolean(KEY_SAY_TIME, on) }
    fun sayLabel(context: Context): Boolean = prefs(context).getBoolean(KEY_SAY_LABEL, false)
    fun setSayLabel(context: Context, on: Boolean) = prefs(context).edit { putBoolean(KEY_SAY_LABEL, on) }

    /**
     * What the voice says while ringing ("It's 7:00. Gym"), or null for nothing. Pure, unit
     * tested; Pro is checked by the caller.
     */
    fun spokenText(time: String, label: String, sayTime: Boolean, sayLabel: Boolean): String? {
        val parts = listOfNotNull(
            if (sayTime) com.sulaymoniy.soalarm.i18n.str(com.sulaymoniy.soalarm.R.string.spoken_time, time) else null,
            label.trim().takeIf { sayLabel && it.isNotEmpty() },
        )
        return parts.joinToString(" ").ifEmpty { null }
    }
}
