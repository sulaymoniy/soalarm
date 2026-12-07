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

    /** The title of a SoAlarm sound: its string is named sound_<id>. */
    fun title(song: Song): String = str(TITLES[song.id] ?: R.string.sound_dawn)

    private val TITLES: Map<String, Int> = mapOf(
        "alarm_pulse" to R.string.sound_alarm_pulse,
        "balloon_day" to R.string.sound_balloon_day,
        "bedside_buzzer" to R.string.sound_bedside_buzzer,
        "breeze" to R.string.sound_breeze,
        "bright_side" to R.string.sound_bright_side,
        "bubble_pop" to R.string.sound_bubble_pop,
        "bubo_bounce" to R.string.sound_bubo_bounce,
        "bubo_bugle" to R.string.sound_bubo_bugle,
        "bubo_wakes" to R.string.sound_bubo_wakes,
        "champion_run" to R.string.sound_champion_run,
        "chime_clock" to R.string.sound_chime_clock,
        "cuckoo_clock" to R.string.sound_cuckoo_clock,
        "dawn" to R.string.sound_dawn,
        "digital_beep" to R.string.sound_digital_beep,
        "double_ring" to R.string.sound_double_ring,
        "feather" to R.string.sound_feather,
        "fire_drill" to R.string.sound_fire_drill,
        "first_light" to R.string.sound_first_light,
        "first_step" to R.string.sound_first_step,
        "forest_morning" to R.string.sound_forest_morning,
        "good_vibes" to R.string.sound_good_vibes,
        "happy_toast" to R.string.sound_happy_toast,
        "heartbeat_drive" to R.string.sound_heartbeat_drive,
        "hello_day" to R.string.sound_hello_day,
        "hop_scotch" to R.string.sound_hop_scotch,
        "kazoo_parade" to R.string.sound_kazoo_parade,
        "klaxon" to R.string.sound_klaxon,
        "lemonade" to R.string.sound_lemonade,
        "morning_glass" to R.string.sound_morning_glass,
        "morning_mist" to R.string.sound_morning_mist,
        "morning_run" to R.string.sound_morning_run,
        "mountain_brook" to R.string.sound_mountain_brook,
        "new_page" to R.string.sound_new_page,
        "no_snooze" to R.string.sound_no_snooze,
        "owl_dawn" to R.string.sound_owl_dawn,
        "picnic" to R.string.sound_picnic,
        "red_alert" to R.string.sound_red_alert,
        "ripple" to R.string.sound_ripple,
        "rise_up" to R.string.sound_rise_up,
        "robot_boogie" to R.string.sound_robot_boogie,
        "roger_that" to R.string.sound_roger_that,
        "rooster_remix" to R.string.sound_rooster_remix,
        "rubber_duck" to R.string.sound_rubber_duck,
        "sea_shore" to R.string.sound_sea_shore,
        "ships_bell" to R.string.sound_ships_bell,
        "skylark" to R.string.sound_skylark,
        "slow_sunrise" to R.string.sound_slow_sunrise,
        "snore_patrol" to R.string.sound_snore_patrol,
        "soap_bubbles" to R.string.sound_soap_bubbles,
        "soap_disco" to R.string.sound_soap_disco,
        "soft_light" to R.string.sound_soft_light,
        "spring_rain" to R.string.sound_spring_rain,
        "still_water" to R.string.sound_still_water,
        "summer_night" to R.string.sound_summer_night,
        "summit_push" to R.string.sound_summit_push,
        "sunny_steps" to R.string.sound_sunny_steps,
        "sunshine_skip" to R.string.sound_sunshine_skip,
        "thunder_horn" to R.string.sound_thunder_horn,
        "tick_tock" to R.string.sound_tick_tock,
        "twin_bell" to R.string.sound_twin_bell,
        "victory_lap" to R.string.sound_victory_lap,
        "wake_siren" to R.string.sound_wake_siren,
        "warm_tea" to R.string.sound_warm_tea,
        "windy_hills" to R.string.sound_windy_hills,
    )

    fun sectionTitle(section: Section): String = str(
        when (section) {
            Section.DEFAULT -> R.string.sound_section_default
            Section.CALM -> R.string.sound_section_calm
            Section.FUN -> R.string.sound_section_fun
            Section.LOUD -> R.string.sound_section_loud
            Section.CLASSIC -> R.string.sound_section_classic
            Section.NATURE -> R.string.sound_section_nature
            Section.CHEERFUL -> R.string.sound_section_cheerful
            Section.MOTIVATION -> R.string.sound_section_motivation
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

    /**
     * Makes, in the background, every sound an alarm can ring with: Dawn (the fallback), each
     * alarm's sound, and every sound of a section an alarm plays at random. The other sounds are
     * made the first time they're played (the picker does that), so 64 sounds don't fill the phone.
     * Old versions and files nothing needs are removed, but only when the alarms could be read
     * (before the first unlock after a reboot they can't; then nothing is removed).
     */
    fun ensureAllAsync(context: Context) {
        val app = context.applicationContext
        worker.execute {
            // The default first: it's the fallback for every alarm.
            ensure(app, Catalog.DEFAULT)
            val uris = runCatching {
                kotlinx.coroutines.runBlocking {
                    com.sulaymoniy.soalarm.data.AlarmDatabase.get(app).alarmDao().getAll().map { it.soundUri }
                }
            }.onFailure { Log.i(TAG, "Alarms not readable yet; keeping every sound file") }.getOrNull()
            val needed = if (uris == null) emptySet() else neededBy(uris)
            for (song in needed) ensure(app, song)
            val current = Catalog.ALL.map { "${it.id}-v${it.version}.wav" }.toSet()
            val keep = if (uris == null) current else (needed + Catalog.DEFAULT + Catalog.JINGLE).map { "${it.id}-v${it.version}.wav" }.toSet()
            dir(app).listFiles()?.filter { it.name !in keep && !it.name.endsWith(".part") }?.forEach { it.delete() }
        }
    }

    /** Makes the sound(s) [uri] can ring with now, in the background (called when an alarm is saved). */
    fun prepareAsync(context: Context, uri: String?) {
        val app = context.applicationContext
        worker.execute { for (song in neededBy(listOf(uri))) ensure(app, song) }
    }

    /** The SoAlarm sounds these stored sound choices can play: a "Random" section means all of it. */
    fun neededBy(uris: List<String?>): Set<Song> = buildSet {
        for (uri in uris) {
            val random = SoundChoice.randomGroup(uri)
            if (random != null) addAll(Catalog.ALARMS.filter { SoundChoice.groupOf(it.section) == random })
            else songFor(uri)?.let { add(it) }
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
