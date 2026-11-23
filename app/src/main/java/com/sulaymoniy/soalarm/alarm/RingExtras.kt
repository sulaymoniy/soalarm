package com.sulaymoniy.soalarm.alarm

import android.content.Context
import androidx.core.content.edit
import com.sulaymoniy.soalarm.data.Alarm
import com.sulaymoniy.soalarm.data.Challenge

/**
 * Per-alarm settings the ring screen needs (challenge, wallpaper, quick flag), copied to
 * device-protected storage so the right screen shows even before the first unlock, when the
 * database can't be read. Written every time an alarm is scheduled.
 */
data class RingExtras(
    val challengeType: String = Challenge.WASH,
    val mathLevel: Int = 1,
    val mathCount: Int = 3,
    val wallpaperType: String = "NONE",
    val wallpaperId: String? = null,
    val wallpaperUri: String? = null,
    val quick: Boolean = false,
    val preview: Boolean = false,
) {
    companion object {
        private const val PREFS = "ring_extras"

        /** Fake alarm id used by "Preview": never in the database, so nothing is changed. */
        const val PREVIEW_ID = 2_000_000_000L

        fun from(alarm: Alarm, preview: Boolean = false) = RingExtras(
            challengeType = alarm.challengeType,
            mathLevel = alarm.mathLevel,
            mathCount = alarm.mathCount,
            wallpaperType = alarm.wallpaperType,
            wallpaperId = alarm.wallpaperId,
            wallpaperUri = alarm.wallpaperUri,
            quick = alarm.quick,
            preview = preview,
        )

        fun save(context: Context, id: Long, extras: RingExtras) {
            prefs(context).edit {
                putString("${id}_challenge", extras.challengeType)
                putInt("${id}_level", extras.mathLevel)
                putInt("${id}_count", extras.mathCount)
                putString("${id}_wp_type", extras.wallpaperType)
                putString("${id}_wp_id", extras.wallpaperId)
                putString("${id}_wp_uri", extras.wallpaperUri)
                putBoolean("${id}_quick", extras.quick)
                putBoolean("${id}_preview", extras.preview)
            }
        }

        /** Settings for [id], or the defaults (wash, no wallpaper) if none were saved. */
        fun load(context: Context, id: Long): RingExtras {
            val p = prefs(context)
            if (!p.contains("${id}_challenge")) return RingExtras()
            return RingExtras(
                challengeType = p.getString("${id}_challenge", null) ?: Challenge.WASH,
                mathLevel = p.getInt("${id}_level", 1),
                mathCount = p.getInt("${id}_count", 3),
                wallpaperType = p.getString("${id}_wp_type", null) ?: "NONE",
                wallpaperId = p.getString("${id}_wp_id", null),
                wallpaperUri = p.getString("${id}_wp_uri", null),
                quick = p.getBoolean("${id}_quick", false),
                preview = p.getBoolean("${id}_preview", false),
            )
        }

        fun remove(context: Context, id: Long) {
            val prefix = "${id}_"
            val p = prefs(context)
            p.edit { p.all.keys.filter { it.startsWith(prefix) }.forEach { remove(it) } }
        }

        private fun prefs(context: Context) = DirectBoot.prefs(context, PREFS)
    }
}
