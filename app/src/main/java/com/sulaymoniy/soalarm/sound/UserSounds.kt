package com.sulaymoniy.soalarm.sound

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.RingtoneManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.edit
import com.sulaymoniy.soalarm.alarm.DirectBoot
import com.sulaymoniy.soalarm.sound.songs.Catalog
import com.sulaymoniy.soalarm.sound.synth.Section
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Where a sound is listed in the picker. */
enum class SoundGroup { DEFAULT, CALM, FUN, LOUD, MINE, DEVICE }

/**
 * Sounds the user added with "Add sound". Each file is COPIED into device-protected storage
 * (so it rings before the first unlock after a reboot); the list lives in device-protected
 * prefs. Nothing here is ever bundled with the app.
 */
object UserSounds {
    private const val PREFIX = "soalarm:user/"
    private const val PREFS = "user_sounds"
    const val MAX_BYTES = 50L * 1024 * 1024
    const val MAX_START_MS = 60_000

    data class Item(val id: String, val name: String, val group: SoundGroup, val file: String, val startMs: Int)

    sealed class AddResult {
        class Added(val item: Item, val durationMs: Long) : AddResult()
        object TooBig : AddResult()
        object Unsupported : AddResult()
    }

    fun uri(item: Item) = PREFIX + item.id
    fun isUser(uri: String?) = uri?.startsWith(PREFIX) == true

    private fun dir(context: Context): File {
        val dp = if (context.isDeviceProtectedStorage) context else context.createDeviceProtectedStorageContext()
        return File(dp.filesDir, "user_sounds").apply { mkdirs() }
    }

    fun file(context: Context, item: Item) = File(dir(context), item.file)

    fun all(context: Context): List<Item> {
        val raw = DirectBoot.prefs(context, PREFS).getString("items", null) ?: return emptyList()
        return runCatching {
            val a = JSONArray(raw)
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                Item(o.getString("id"), o.getString("name"), runCatching { SoundGroup.valueOf(o.getString("group")) }.getOrDefault(SoundGroup.MINE),
                    o.getString("file"), o.optInt("start", 0))
            }
        }.getOrDefault(emptyList())
    }

    private fun save(context: Context, items: List<Item>) {
        val a = JSONArray()
        for (it in items) a.put(JSONObject().put("id", it.id).put("name", it.name).put("group", it.group.name).put("file", it.file).put("start", it.startMs))
        DirectBoot.prefs(context, PREFS).edit { putString("items", a.toString()) }
    }

    fun byUri(context: Context, uri: String?): Item? =
        if (!isUser(uri)) null else all(context).firstOrNull { it.id == uri!!.removePrefix(PREFIX) }

    /** Copies the picked file in, checks Android can play it, and adds it to "My sounds". */
    fun add(context: Context, source: Uri): AddResult {
        val cr = context.contentResolver
        var name = "Sound"
        var size = -1L
        runCatching {
            cr.query(source, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    name = c.getString(0)?.substringBeforeLast('.') ?: name
                    if (!c.isNull(1)) size = c.getLong(1)
                }
            }
        }
        if (size > MAX_BYTES) return AddResult.TooBig
        val ext = (cr.getType(source)?.substringAfter('/') ?: "audio").replace(Regex("[^a-z0-9]"), "").take(5).ifEmpty { "audio" }
        val id = UUID.randomUUID().toString().take(12)
        val target = File(dir(context), "$id.$ext")
        val copied = runCatching {
            cr.openInputStream(source)?.use { input ->
                target.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) error("too big")
                        out.write(buf, 0, n)
                    }
                }
            } ?: error("no stream")
        }
        if (copied.isFailure) {
            target.delete()
            return if (copied.exceptionOrNull()?.message == "too big") AddResult.TooBig else AddResult.Unsupported
        }
        val duration = durationMs(target)
        if (duration <= 0) {
            target.delete()
            return AddResult.Unsupported
        }
        val item = Item(id, name.take(40), SoundGroup.MINE, target.name, 0)
        save(context, all(context) + item)
        return AddResult.Added(item, duration)
    }

    fun durationMs(f: File): Long = runCatching {
        MediaMetadataRetriever().run {
            try {
                setDataSource(f.path)
                val hasAudio = extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
                val d = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                if (hasAudio == null || hasAudio == "yes") d else 0L
            } finally {
                release()
            }
        }
    }.getOrDefault(0L)

    fun update(context: Context, item: Item) = save(context, all(context).map { if (it.id == item.id) item else it })

    /** Deletes the sound; a default that pointed to it goes back to Dawn (alarms fall back at ring time). */
    fun delete(context: Context, item: Item) {
        file(context, item).delete()
        save(context, all(context).filter { it.id != item.id })
        val prefs = com.sulaymoniy.soalarm.settings.Prefs.get(context)
        if (prefs.defaultSoundUri == uri(item)) prefs.defaultSoundUri = null
    }
}

/**
 * "Random" choices, and turning any stored sound choice into something playable at ring time.
 */
object SoundChoice {
    private const val RANDOM = "soalarm:random/"

    fun randomUri(group: SoundGroup) = RANDOM + group.name
    fun randomGroup(uri: String?): SoundGroup? =
        if (uri?.startsWith(RANDOM) == true) runCatching { SoundGroup.valueOf(uri.removePrefix(RANDOM)) }.getOrNull() else null

    fun groupOf(section: Section) = when (section) {
        Section.DEFAULT -> SoundGroup.DEFAULT
        Section.CALM -> SoundGroup.CALM
        Section.FUN -> SoundGroup.FUN
        Section.LOUD -> SoundGroup.LOUD
    }

    /** Every concrete choice in [group] (what Random picks from). */
    fun candidates(context: Context, group: SoundGroup): List<String?> = when (group) {
        SoundGroup.DEVICE -> runCatching {
            val m = RingtoneManager(context).apply { setType(RingtoneManager.TYPE_ALARM) }
            val c = m.cursor
            buildList { while (c.moveToNext()) add(m.getRingtoneUri(c.position).toString()) }
        }.getOrDefault(emptyList())
        else -> Catalog.ALARMS.filter { groupOf(it.section) == group }.map { SoAlarmSounds.uri(it) } +
            UserSounds.all(context).filter { it.group == group }.map { UserSounds.uri(it) }
    }

    /** A Random choice becomes one sound from its section (Dawn if the section is empty). */
    fun resolve(context: Context, uri: String?): String? {
        val g = randomGroup(uri) ?: return uri
        return candidates(context, g).randomOrNull()
    }
}
