package com.sulaymoniy.soalarm.alarm

import android.content.Context
import androidx.core.content.edit

/** A soap's look. */
enum class SoapShape { BAR, OVAL, PEBBLE, ROUND }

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
        Soap("Ocean Mint", 0xFF7FD6C8, SoapShape.BAR),
        Soap("Lavender Discipline", 0xFFB8A3E3, SoapShape.OVAL),
        Soap("Citrus Monk Mode", 0xFFFFC857, SoapShape.PEBBLE),
        Soap("Rose Grit", 0xFFF7B2C1, SoapShape.ROUND),
        Soap("Cedar Early Bird", 0xFFC89F7A, SoapShape.BAR),
        Soap("Charcoal Focus", 0xFF6B7280, SoapShape.PEBBLE),
        Soap("Honey Momentum", 0xFFF2B25C, SoapShape.OVAL),
        Soap("Eucalyptus Clear Head", 0xFF9ED3B0, SoapShape.ROUND),
        Soap("Sea Salt Resolve", 0xFFCFE3F0, SoapShape.BAR),
        Soap("Matcha Calm Fire", 0xFFA3C46B, SoapShape.PEBBLE),
        Soap("Coconut Comeback", 0xFFF3EDE2, SoapShape.OVAL),
        Soap("Peppermint Pace", 0xFFA8E6E2, SoapShape.ROUND),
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
