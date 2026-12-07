package com.sulaymoniy.soalarm.alarm

import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.net.toUri
import com.sulaymoniy.soalarm.R

/**
 * One choice in the sound picker, and helpers to name a saved choice.
 * A null [uri] means SoAlarm's default sound, "Dawn". [section] is set for SoAlarm's own
 * sounds (null for the phone's sounds and picked songs).
 */
data class AlarmSoundOption(
    val title: String,
    val uri: String?,
    val section: com.sulaymoniy.soalarm.sound.synth.Section? = null,
) {
    /** Stable id for selection/preview state (the real uri, or a marker for the default). */
    val key: String get() = uri ?: DEFAULT_KEY

    companion object {
        const val DEFAULT_KEY = "__default__"
    }
}

object AlarmSound {

    /** The name to show for a saved choice. [uri] null = Dawn (the default). Never throws. */
    fun name(context: Context, uri: String?): String {
        com.sulaymoniy.soalarm.sound.SoundChoice.randomGroup(uri)?.let {
            return com.sulaymoniy.soalarm.i18n.str(R.string.sound_random) + " · " + groupTitle(it)
        }
        if (com.sulaymoniy.soalarm.sound.UserSounds.isUser(uri)) {
            return com.sulaymoniy.soalarm.sound.UserSounds.byUri(context, uri)?.name
                ?: com.sulaymoniy.soalarm.sound.SoAlarmSounds.title(com.sulaymoniy.soalarm.sound.songs.Catalog.DEFAULT)
        }
        com.sulaymoniy.soalarm.sound.SoAlarmSounds.songFor(uri)?.let { return com.sulaymoniy.soalarm.sound.SoAlarmSounds.title(it) }
        if (uri == null) return context.getString(R.string.sound_unknown_name)
        if (isPickedSong(uri)) return songName(context, uri) ?: context.getString(R.string.sound_unknown_name)
        return try {
            RingtoneManager.getRingtone(context, uri.toUri())?.getTitle(context)
                ?: context.getString(R.string.sound_unknown_name)
        } catch (e: Exception) {
            context.getString(R.string.sound_unknown_name)
        }
    }

    fun groupTitle(g: com.sulaymoniy.soalarm.sound.SoundGroup): String = com.sulaymoniy.soalarm.i18n.str(
        when (g) {
            com.sulaymoniy.soalarm.sound.SoundGroup.DEFAULT -> R.string.sound_section_default
            com.sulaymoniy.soalarm.sound.SoundGroup.CALM -> R.string.sound_section_calm
            com.sulaymoniy.soalarm.sound.SoundGroup.FUN -> R.string.sound_section_fun
            com.sulaymoniy.soalarm.sound.SoundGroup.LOUD -> R.string.sound_section_loud
            com.sulaymoniy.soalarm.sound.SoundGroup.CLASSIC -> R.string.sound_section_classic
            com.sulaymoniy.soalarm.sound.SoundGroup.NATURE -> R.string.sound_section_nature
            com.sulaymoniy.soalarm.sound.SoundGroup.CHEERFUL -> R.string.sound_section_cheerful
            com.sulaymoniy.soalarm.sound.SoundGroup.MOTIVATION -> R.string.sound_section_motivation
            com.sulaymoniy.soalarm.sound.SoundGroup.MINE -> R.string.sound_section_mine
            com.sulaymoniy.soalarm.sound.SoundGroup.DEVICE -> R.string.sound_section_device
        },
    )

    /** A song the user picked with the system file picker (not a ringtone). */
    fun isPickedSong(uri: String): Boolean =
        runCatching { DocumentsContract.isDocumentUri(null, uri.toUri()) }.getOrDefault(false) ||
            uri.startsWith("content://com.android.providers.downloads") ||
            uri.startsWith("content://com.android.externalstorage")

    /**
     * Whether [uri] may be playable before the first unlock after a reboot. Picked songs
     * and files on shared storage can't be read then; built-in ringtones are worth a try
     * (a failure still falls back to Dawn). SoAlarm's own sounds live in device-protected storage.
     */
    fun readableWhileLocked(uri: String): Boolean =
        uri.startsWith("soalarm:") ||
            (!isPickedSong(uri) && !uri.startsWith("content://media/external"))

    /** The file name of a picked song, without its extension. */
    fun songName(context: Context, uri: String): String? = try {
        context.contentResolver.query(uri.toUri(), arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            ?.substringBeforeLast('.')
    } catch (e: Exception) {
        null
    }

    /**
     * Keeps read access to a picked song across reboots. Returns false if the
     * provider doesn't allow it (then the song only works until the phone restarts).
     */
    fun keepAccess(context: Context, uri: Uri): Boolean = try {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        true
    } catch (e: SecurityException) {
        false
    }

    /**
     * SoAlarm's own sounds by section (Default, Calm, Fun, Loud), then the phone's alarm
     * sounds. Reads a cursor, so call it off the main thread.
     */
    fun options(context: Context): List<AlarmSoundOption> {
        val sounds = com.sulaymoniy.soalarm.sound.SoAlarmSounds
        val list = com.sulaymoniy.soalarm.sound.songs.Catalog.ALARMS.map {
            AlarmSoundOption(sounds.title(it), sounds.uri(it), it.section)
        }.toMutableList()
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
            // A phone with no alarm sounds, or a locked cursor: SoAlarm's own are enough.
        }
        return list
    }
}
