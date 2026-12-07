package com.sulaymoniy.soalarm.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.util.Log
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.sound.songs.Catalog
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors

/**
 * SoAlarm's own sounds on the phone. They're synthesized here (no audio files ship with the
 * app) into device-protected storage, so they can ring before the first unlock, and made
 * again if a file goes missing. If a file is missing at ring time, the alarm synthesizes it
 * straight into an AudioTrack: an alarm is never silent.
 */
object SoAlarmSounds {
    private const val TAG = "SoAlarmSounds"
    private const val PREFIX = "soalarm:sound/"

    /** Mono 22.05 kHz is plenty for a phone speaker and keeps files small and quick to make. */
    const val SAMPLE_RATE = 22050

    private val worker = Executors.newSingleThreadExecutor { Thread(it, "soalarm-sounds").apply { priority = Thread.MIN_PRIORITY } }

    /** The value stored in Alarm.soundUri. The default (Dawn) is stored as null. */
    fun uri(song: Song): String? = if (song == Catalog.DEFAULT) null else PREFIX + song.id

    /** The SoAlarm sound for a stored value: null means the default. Null for phone sounds and songs. */
    fun songFor(uri: String?): Song? = when {
        uri.isNullOrEmpty() -> Catalog.DEFAULT
        uri.startsWith(PREFIX) -> Catalog.byId(uri.removePrefix(PREFIX)) ?: Catalog.DEFAULT
        else -> null
    }

    fun isBuiltIn(uri: String?): Boolean = uri.isNullOrEmpty() || uri.startsWith(PREFIX)

    fun title(song: Song): String = str(
        when (song.id) {
            "dawn" -> R.string.sound_dawn
            "ripple" -> R.string.sound_ripple
            "soap_bubbles" -> R.string.sound_soap_bubbles
            "morning_mist" -> R.string.sound_morning_mist
            "first_light" -> R.string.sound_first_light
            "still_water" -> R.string.sound_still_water
            "breeze" -> R.string.sound_breeze
            "bubo_bounce" -> R.string.sound_bubo_bounce
            "rubber_duck" -> R.string.sound_rubber_duck
            "soap_disco" -> R.string.sound_soap_disco
            "rooster_remix" -> R.string.sound_rooster_remix
            "wake_siren" -> R.string.sound_wake_siren
            "fire_drill" -> R.string.sound_fire_drill
            "alarm_pulse" -> R.string.sound_alarm_pulse
            else -> R.string.sound_roger_that
        },
    )

    fun sectionTitle(section: Section): String = str(
        when (section) {
            Section.DEFAULT -> R.string.sound_section_default
            Section.CALM -> R.string.sound_section_calm
            Section.FUN -> R.string.sound_section_fun
            Section.LOUD -> R.string.sound_section_loud
        },
    )

    // ---- Files ------------------------------------------------------------------------------

    private fun dir(context: Context): File {
        val dp = if (context.isDeviceProtectedStorage) context else context.createDeviceProtectedStorageContext()
        return File(dp.filesDir, "sounds").apply { mkdirs() }
    }

    private fun file(context: Context, song: Song) = File(dir(context), "${song.id}-v${song.version}.wav")

    /** The rendered file, or null if it isn't there (yet). */
    fun readyFile(context: Context, song: Song): File? = file(context, song).takeIf { it.length() > 44 }

    /** Renders [song] to its file if missing. Returns the file, or null if that failed. */
    fun ensure(context: Context, song: Song): File? = synchronized(song) {
        readyFile(context, song)?.let { return it }
        return runCatching {
            val pcm = song.render(SAMPLE_RATE, stereo = false).pcm16()
            val target = file(context, song)
            val tmp = File(target.parentFile, target.name + ".part")
            writeWav(tmp, pcm, SAMPLE_RATE)
            if (!tmp.renameTo(target)) error("rename failed")
            target
        }.onFailure { Log.w(TAG, "Could not render ${song.id}", it) }.getOrNull()
    }

    /** Makes every missing sound in the background and removes old versions. */
    fun ensureAllAsync(context: Context) {
        val app = context.applicationContext
        worker.execute {
            // The default first: it's the fallback for every alarm.
            for (song in listOf(Catalog.DEFAULT) + Catalog.ALL) ensure(app, song)
            val keep = Catalog.ALL.map { "${it.id}-v${it.version}.wav" }.toSet()
            dir(app).listFiles()?.filter { it.name !in keep }?.forEach { it.delete() }
        }
    }

    private fun writeWav(f: File, pcm: ShortArray, sr: Int) {
        val data = pcm.size * 2
        val b = ByteBuffer.allocate(44 + data).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + data).put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(sr).putInt(sr * 2).putShort(2).putShort(16)
        b.put("data".toByteArray()).putInt(data)
        for (s in pcm) b.putShort(s)
        FileOutputStream(f).use { it.write(b.array()); it.fd.sync() }
    }

    // ---- Direct synthesis (a file is missing at ring time) ------------------------------------

    /**
     * Synthesizes [song] and loops it through an AudioTrack. [onReady] runs on a background
     * thread once sound is playing (or with null if that failed). The file is saved for next time.
     */
    fun startSynth(context: Context, song: Song, attributes: AudioAttributes, onReady: (LiveSynth?) -> Unit) {
        val app = context.applicationContext
        Thread({
            val live = runCatching {
                val pcm = song.render(SAMPLE_RATE, stereo = false).pcm16()
                LiveSynth(pcm, attributes).also { it.start() }
            }.onFailure { Log.w(TAG, "Live synthesis failed", it) }.getOrNull()
            onReady(live)
            worker.execute { ensure(app, song) }
        }, "soalarm-live-synth").apply { priority = Thread.MAX_PRIORITY }.start()
    }

    /** A looping AudioTrack fed from memory by its own thread. */
    class LiveSynth(private val pcm: ShortArray, attributes: AudioAttributes) {
        @Volatile private var running = true
        private val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(
                AudioFormat.Builder().setSampleRate(SAMPLE_RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(SAMPLE_RATE) // half a second
            .build()

        fun start() {
            track.play()
            Thread({
                var pos = 0
                while (running) {
                    val n = minOf(4096, pcm.size - pos)
                    val wrote = track.write(pcm, pos, n)
                    if (wrote < 0) break
                    pos = (pos + wrote) % pcm.size
                }
            }, "soalarm-live-synth-feed").start()
        }

        fun setVolume(v: Float) { runCatching { track.setVolume(v) } }

        /** For Extra loud's gain effect. */
        val sessionId: Int get() = runCatching { track.audioSessionId }.getOrDefault(0)

        fun release() {
            running = false
            runCatching { track.pause(); track.flush(); track.release() }
        }
    }

    // ---- Celebration jingle -------------------------------------------------------------------

    /** Plays the 2-second "ROGER THAT" jingle (streak, level up) at media/notification volume. */
    fun playJingle(context: Context) {
        val app = context.applicationContext
        worker.execute {
            val f = ensure(app, Catalog.JINGLE) ?: return@execute
            runCatching {
                MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                    )
                    setDataSource(f.path)
                    setOnCompletionListener { it.release() }
                    prepare()
                    start()
                }
            }
        }
    }
}
