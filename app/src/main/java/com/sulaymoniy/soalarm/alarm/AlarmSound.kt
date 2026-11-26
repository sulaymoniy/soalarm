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
        if (uri.isNullOrEmpty()) return com.sulaymoniy.soalarm.i18n.str(R.string.sound_default_name)
        if (isPickedSong(uri)) return songName(context, uri) ?: context.getString(R.string.sound_unknown_name)
        return try {
            RingtoneManager.getRingtone(context, uri.toUri())?.getTitle(context)
                ?: context.getString(R.string.sound_unknown_name)
        } catch (e: Exception) {
            context.getString(R.string.sound_unknown_name)
        }
    }

    /** A song the user picked with the system file picker (not a ringtone). */
    fun isPickedSong(uri: String): Boolean =
        runCatching { DocumentsContract.isDocumentUri(null, uri.toUri()) }.getOrDefault(false) ||
            uri.startsWith("content://com.android.providers.downloads") ||
            uri.startsWith("content://com.android.externalstorage")

    /**
     * Whether [uri] may be playable before the first unlock after a reboot. Picked songs
     * and files on shared storage can't be read then; built-in ringtones are worth a try
     * (a failure still falls back to Orkney).
     */
    fun readableWhileLocked(uri: String): Boolean =
        !isPickedSong(uri) && !uri.startsWith("content://media/external")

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
     * Orkney first, then the phone's alarm sounds. Reads a cursor, so call it off the
     * main thread.
     */
    fun options(context: Context): List<AlarmSoundOption> {
        val list = mutableListOf(
            AlarmSoundOption(com.sulaymoniy.soalarm.i18n.str(R.string.sound_default_name), null),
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
