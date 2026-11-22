package com.sulaymoniy.soalarm.alarm

import android.content.Context
import android.media.RingtoneManager
import androidx.core.net.toUri
import com.sulaymoniy.soalarm.R

/**
 * One choice in the sound picker, and helpers to name a saved choice.
 * A null [uri] means the bundled "Orkney" song (R.raw.orkney).
 */
data class AlarmSoundOption(val title: String, val uri: String?) {
    /** Stable id for selection/preview state (the real uri, or a marker for Orkney). */
    val key: String get() = uri ?: ORKNEY_KEY

    companion object {
        const val ORKNEY_KEY = "__orkney__"
    }
}

object AlarmSound {

    /** The name to show for a saved choice. [uri] null = Orkney. Never throws. */
    fun name(context: Context, uri: String?): String {
        if (uri.isNullOrEmpty()) return context.getString(R.string.sound_default_name)
        return try {
            RingtoneManager.getRingtone(context, uri.toUri())?.getTitle(context)
                ?: context.getString(R.string.sound_unknown_name)
        } catch (e: Exception) {
            context.getString(R.string.sound_unknown_name)
        }
    }

    /**
     * Orkney first, then the phone's alarm sounds. Reads a cursor, so call it off the
     * main thread.
     */
    fun options(context: Context): List<AlarmSoundOption> {
        val list = mutableListOf(
            AlarmSoundOption(context.getString(R.string.sound_default_name), null),
        )
        try {
            val manager = RingtoneManager(context).apply { setType(RingtoneManager.TYPE_ALARM) }
            // Read the title straight from the cursor column; building a Ringtone per row
            // just to call getTitle() is far too slow on some phones.
            val cursor = manager.cursor
            while (cursor.moveToNext()) {
                val pos = cursor.position
                val title = cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX) ?: continue
                list += AlarmSoundOption(title, manager.getRingtoneUri(pos).toString())
            }
        } catch (e: Exception) {
            // A phone with no alarm sounds, or a locked cursor: Orkney alone is fine.
        }
        return list
    }
}
