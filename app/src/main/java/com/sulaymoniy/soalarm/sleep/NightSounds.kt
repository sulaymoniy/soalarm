package com.sulaymoniy.soalarm.sleep

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.data.SoundEvent
import com.sulaymoniy.soalarm.settings.Prefs
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Decides, frame by frame (100 ms of loudness in dBFS), when a sound stands out from the
 * room's own background noise. Pure Kotlin, unit tested.
 */
class SoundDetector {
    var baselineDb = Double.NaN
        private set

    /** Frames of the event in progress (0 = none). */
    private var eventFrames = 0
    private var quietFrames = 0
    private var loudFrames = 0
    private var peakDb = -120.0

    data class Event(val peakDb: Double, val label: String, val frames: Int)

    /** Feed one frame. Returns true while an event is in progress. Finished events via [finished]. */
    var finished: Event? = null
        private set

    fun onFrame(db: Double): Boolean {
        finished = null
        if (baselineDb.isNaN()) baselineDb = db
        val trigger = baselineDb + MARGIN_DB
        val loud = db > trigger && db > MIN_EVENT_DB
        if (eventFrames == 0) {
            if (loud) {
                eventFrames = 1
                loudFrames = 1
                quietFrames = 0
                peakDb = db
                return true
            }
            // Learn the room only from non-events, slowly.
            baselineDb += BASELINE_ALPHA * (db - baselineDb)
            return false
        }
        eventFrames++
        peakDb = max(peakDb, db)
        if (loud) {
            loudFrames++
            quietFrames = 0
        } else {
            quietFrames++
        }
        if (quietFrames >= END_QUIET_FRAMES || eventFrames >= MAX_EVENT_FRAMES) {
            finished = Event(peakDb, label(peakDb, loudFrames), eventFrames)
            eventFrames = 0
            return false
        }
        return true
    }

    private fun label(peak: Double, loudFrames: Int): String = when {
        loudFrames >= ONGOING_FRAMES -> "ongoing"
        peak >= baselineDb + LOUD_MARGIN_DB -> "loud"
        else -> "short"
    }

    companion object {
        const val MARGIN_DB = 15.0
        const val LOUD_MARGIN_DB = 25.0
        /** Ignore anything quieter than this, however quiet the room. */
        const val MIN_EVENT_DB = -50.0
        const val BASELINE_ALPHA = 0.01
        const val END_QUIET_FRAMES = 20 // 2 s
        const val MAX_EVENT_FRAMES = 70 // 7 s after the start
        const val ONGOING_FRAMES = 30 // loud for 3 s or more

        fun dbfs(samples: ShortArray, count: Int): Double {
            if (count <= 0) return -120.0
            var sum = 0.0
            for (i in 0 until count) sum += samples[i].toDouble() * samples[i]
            val rms = sqrt(sum / count)
            return if (rms < 1) -120.0 else 20 * log10(rms / 32768.0)
        }
    }
}

/**
 * The optional night sounds diary: while a sleep session runs, listens for sounds that
 * stand out and keeps a short clip (≈3 s before + up to 7 s after, ≤ 10 s) on the phone.
 * Clips are deleted after 7 days. Nothing is uploaded.
 */
object NightSounds {
    val EXPLANATION: String get() = str(R.string.night_sounds_explanation)
    private const val RATE = 8000
    private const val FRAME = RATE / 10 // 100 ms
    private const val PRE_FRAMES = 30 // 3 s before the sound
    private const val MAX_PER_NIGHT = 20
    private const val MIN_GAP_MS = 20_000L
    private const val KEEP_MS = 7L * 24 * 60 * 60 * 1000

    @Volatile private var thread: Thread? = null

    fun enabled(context: Context): Boolean =
        Prefs.get(context).nightSounds && com.sulaymoniy.soalarm.pro.ProStatus.isPro(context) &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Hook into the sleep service. Called once from the Application. */
    fun install() {
        SleepService.wantsMicrophone = { runCatching { enabled(it) }.getOrDefault(false) }
        SleepService.extraStarters += { service, _ -> start(service) }
        SleepService.extraStoppers += { stop() }
    }

    fun dir(context: Context) = File(context.noBackupFilesDir, "night_sounds").apply { mkdirs() }

    @SuppressLint("MissingPermission")
    private fun start(context: Context) {
        if (thread != null || !enabled(context)) return
        val app = context.applicationContext
        val t = Thread {
            val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val rec = runCatching {
                AudioRecord(MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, max(min, FRAME * 4))
            }.getOrNull() ?: return@Thread
            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                rec.release()
                return@Thread
            }
            val detector = SoundDetector()
            val history = ArrayDeque<ShortArray>() // last 3 s
            var clip: MutableList<ShortArray>? = null
            var clipStart = 0L
            var saved = 0
            var lastSaved = 0L
            val frame = ShortArray(FRAME)
            rec.startRecording()
            try {
                while (!Thread.currentThread().isInterrupted) {
                    val n = rec.read(frame, 0, FRAME)
                    if (n <= 0) continue
                    val copy = frame.copyOf(n)
                    val inEvent = detector.onFrame(SoundDetector.dbfs(copy, n))
                    val now = System.currentTimeMillis()
                    if (inEvent && clip == null && saved < MAX_PER_NIGHT && now - lastSaved > MIN_GAP_MS) {
                        clip = history.toMutableList()
                        clipStart = now
                    }
                    clip?.add(copy)
                    val done = detector.finished
                    if (clip != null && (done != null || !inEvent)) {
                        save(app, clipStart, clip, done ?: SoundDetector.Event(-30.0, "short", 0))
                        saved++
                        lastSaved = now
                        clip = null
                    }
                    history.addLast(copy)
                    while (history.size > PRE_FRAMES) history.removeFirst()
                }
            } finally {
                runCatching { rec.stop() }
                rec.release()
            }
        }
        thread = t
        t.start()
    }

    private fun stop() {
        thread?.interrupt()
        thread = null
    }

    private fun save(context: Context, at: Long, frames: List<ShortArray>, event: SoundDetector.Event) {
        val sessionId = SleepStore.activeId(context) ?: return
        val name = "sound_$at.wav"
        writeWav(File(dir(context), name), frames)
        SleepStore.recordSound(context, at)
        runCatching {
            runBlocking {
                AlarmDatabase.get(context).sleepDao().insertSound(
                    SoundEvent(sessionId = sessionId, at = at, label = event.label, file = name, peakDb = event.peakDb),
                )
            }
        }
    }

    private fun writeWav(file: File, frames: List<ShortArray>) {
        val samples = frames.sumOf { it.size }
        RandomAccessFile(file, "rw").use { f ->
            f.setLength(0)
            fun i32(v: Int) = f.write(byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte()))
            fun i16(v: Int) = f.write(byteArrayOf(v.toByte(), (v shr 8).toByte()))
            f.writeBytes("RIFF"); i32(36 + samples * 2); f.writeBytes("WAVEfmt ")
            i32(16); i16(1); i16(1); i32(RATE); i32(RATE * 2); i16(2); i16(16)
            f.writeBytes("data"); i32(samples * 2)
            val bytes = ByteArray(samples * 2)
            var k = 0
            frames.forEach { fr -> fr.forEach { s -> bytes[k++] = s.toInt().toByte(); bytes[k++] = (s.toInt() shr 8).toByte() } }
            f.write(bytes)
        }
    }

    /** Deletes clips older than 7 days (files and rows). */
    suspend fun prune(context: Context, now: Long = System.currentTimeMillis()) {
        val dao = AlarmDatabase.get(context).sleepDao()
        dao.soundsBefore(now - KEEP_MS).forEach {
            File(dir(context), it.file).delete()
            dao.deleteSound(it.id)
        }
    }

    /** Removes the rows now and returns them, so Undo can put them back; files stay until [purgeFiles]. */
    suspend fun removeAll(context: Context): List<com.sulaymoniy.soalarm.data.SoundEvent> {
        val dao = AlarmDatabase.get(context).sleepDao()
        return dao.allSounds().onEach { dao.deleteSound(it.id) }
    }

    suspend fun restore(context: Context, events: List<com.sulaymoniy.soalarm.data.SoundEvent>) {
        val dao = AlarmDatabase.get(context).sleepDao()
        events.forEach { dao.insertSound(it) }
    }

    /** Deletes clip files that no row points to any more. */
    suspend fun purgeFiles(context: Context) {
        val keep = AlarmDatabase.get(context).sleepDao().allSounds().map { it.file }.toSet()
        dir(context).listFiles()?.filter { it.name !in keep }?.forEach { it.delete() }
    }

    suspend fun deleteAll(context: Context) {
        val dao = AlarmDatabase.get(context).sleepDao()
        dao.allSounds().forEach { dao.deleteSound(it.id) }
        dir(context).listFiles()?.forEach { it.delete() }
    }
}
