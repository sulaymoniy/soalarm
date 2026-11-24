package com.sulaymoniy.soalarm.alarm

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.content.Context
import androidx.core.content.edit

/** Every soap has its own shape, matching its name (drawn in ui/SoapArt.kt). */
enum class SoapShape { WAVE, CAPSULE, CITRUS, ROSE, LOG, CHARCOAL, HONEY, LEAF, SHELL, CUBE, DOME, TEARDROP }

data class Soap(val name: String, val color: Long, val shape: SoapShape)

/**
 * The soap on the alarm list wears down with every real alarm completed through its
 * challenge. It counts the total (a missed day doesn't reset it); every [USES_PER_SOAP]
 * completions the bar is used up and the next soap is unlocked. Kept in device-protected
 * storage because completions can happen before the first unlock.
 */
object SoapStore {
    const val USES_PER_SOAP = 30
    private const val PREFS = "soap"

    val CATALOG = listOf(
        Soap(str(R.string.ocean_mint), 0xFF7FD6C8, SoapShape.WAVE),
        Soap(str(R.string.lavender_discipline), 0xFFB8A3E3, SoapShape.CAPSULE),
        Soap(str(R.string.citrus_monk_mode), 0xFFFFC857, SoapShape.CITRUS),
        Soap(str(R.string.rose_grit), 0xFFF7B2C1, SoapShape.ROSE),
        Soap(str(R.string.cedar_early_bird), 0xFFC89F7A, SoapShape.LOG),
        Soap(str(R.string.charcoal_focus), 0xFF6B7280, SoapShape.CHARCOAL),
        Soap(str(R.string.honey_momentum), 0xFFF2B25C, SoapShape.HONEY),
        Soap(str(R.string.eucalyptus_clear_head), 0xFF9ED3B0, SoapShape.LEAF),
        Soap(str(R.string.sea_salt_resolve), 0xFFCFE3F0, SoapShape.SHELL),
        Soap(str(R.string.matcha_calm_fire), 0xFFA3C46B, SoapShape.CUBE),
        Soap(str(R.string.coconut_comeback), 0xFFF3EDE2, SoapShape.DOME),
        Soap(str(R.string.peppermint_pace), 0xFFA8E6E2, SoapShape.TEARDROP),
    )

    fun total(context: Context): Int = prefs(context).getInt("total", 0)

    /** Index into [CATALOG] of the soap in use (after the last one, the catalogue repeats). */
    fun currentIndex(total: Int): Int = (total / USES_PER_SOAP) % CATALOG.size

    fun current(total: Int): Soap = CATALOG[currentIndex(total)]

    /** 0 = brand new bar, close to 1 = almost used up. */
    fun wear(total: Int): Float = (total % USES_PER_SOAP) / USES_PER_SOAP.toFloat()

    /** Soaps unlocked so far (the first one is there from the start). */
    fun unlockedCount(total: Int): Int = minOf(CATALOG.size, total / USES_PER_SOAP + 1)

    /** One more completed alarm. Returns the newly unlocked soap when a bar was just used up. */
    fun record(context: Context): Soap? {
        val total = total(context) + 1
        prefs(context).edit { putInt("total", total) }
        return if (total % USES_PER_SOAP == 0) current(total) else null
    }

    private fun prefs(context: Context) = DirectBoot.prefs(context, PREFS)
}
