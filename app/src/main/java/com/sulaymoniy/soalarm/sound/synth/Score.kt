package com.sulaymoniy.soalarm.sound.synth

import kotlin.math.roundToInt

/** The sections of the sound picker, in picker order. */
enum class Section(val loudness: Loudness) {
    DEFAULT(Loudness.DEFAULT),
    LOUD(Loudness.LOUD),
    CLASSIC(Loudness.CLASSIC),
    NATURE(Loudness.NATURE),
    CHEERFUL(Loudness.CHEERFUL),
    CALM(Loudness.CALM),
    MOTIVATION(Loudness.MOTIVATION),
    FUN(Loudness.FUN),
}

/**
 * One SoAlarm sound. Each lives in its own file under sound/songs with its tempo, key,
 * instruments and melody at the top, so it can be tweaked quickly.
 * Raise [version] whenever a sound changes, so phones render the new one.
 */
abstract class Song(val id: String, val section: Section) {
    abstract val version: Int
    abstract val bpm: Double
    /** Bars in the loop (the loop is bars x beats long; keep it 20-40 s). */
    abstract val bars: Int
    open val beatsPerBar: Int = 4
    /** Semitones to move everything by: the key. */
    open val transpose: Int = 0
    /** Reverb amount for the whole sound. */
    open val reverb: Float = 0.25f
    /** A loop, or a one-shot (the celebration jingle). */
    open val loops: Boolean = true

    abstract fun Score.compose()

    /** Renders the sound: one FloatArray per channel, loudness-matched and loop-ready. */
    fun render(sampleRate: Int, stereo: Boolean): Rendered {
        val s = Score(sampleRate, stereo, bpm, bars, beatsPerBar, transpose, if (loops) 4.0 else 0.0)
        s.compose()
        Reverb(sampleRate).apply(s.mix.send, s.mix.left, s.mix.right, reverb)
        val chans = if (stereo) listOf(s.mix.left, s.mix.right) else listOf(s.mix.left)
        val out = if (loops) chans.map { Master.wrap(it, s.loopFrames) } else chans.map { it.copyOf() }
        if (!loops) for (c in out) fadeOut(c, sampleRate, 0.15)
        Master.finish(section.loudness, *out.toTypedArray())
        return Rendered(sampleRate, out)
    }

    /** The notes this sound plays (beat, MIDI, instrument), in time order; for tests. */
    fun notes(): List<Triple<Double, Int, Instrument>> =
        Score(8000, false, bpm, bars, beatsPerBar, transpose, 0.0).apply { compose() }.events.sortedWith(compareBy({ it.first }, { it.second }))

    private fun fadeOut(c: FloatArray, sr: Int, sec: Double) {
        val n = (sr * sec).toInt().coerceAtMost(c.size)
        for (i in 0 until n) c[c.size - 1 - i] *= i / n.toFloat()
    }
}

class Rendered(val sampleRate: Int, val channels: List<FloatArray>) {
    val frames: Int get() = channels[0].size
    val seconds: Double get() = frames / sampleRate.toDouble()

    /** Interleaved 16-bit samples. */
    fun pcm16(): ShortArray {
        val c = channels.size
        val out = ShortArray(frames * c)
        for (i in 0 until frames) for (ch in 0 until c) {
            out[i * c + ch] = (channels[ch][i].coerceIn(-1f, 1f) * 32767f).roundToInt().toShort()
        }
        return out
    }
}

/**
 * Writing music: times are in beats from the loop start. Melodies are written as text:
 *
 *   "f#5 a5 d6.2 r a5 e5.2"   notes with an optional length in [unit]s after a dot (default 1),
 *                             "r" = rest, "c4+e4+g4.4" = a chord, "!" before a note = accent.
 *
 * Note names: c d e f g a b, then # or b (flat), then the octave (a4 = 440 Hz).
 */
class Score(
    val sr: Int,
    val stereo: Boolean,
    val bpm: Double,
    val bars: Int,
    val beatsPerBar: Int,
    private val transpose: Int,
    tailSeconds: Double,
) {
    val beatSec = 60.0 / bpm
    val loopBeats = (bars * beatsPerBar).toDouble()
    val loopFrames = (loopBeats * beatSec * sr).roundToInt()
    val mix = Mix(sr, loopFrames + (tailSeconds * sr).roundToInt(), stereo)

    fun frame(beat: Double): Int = (beat * beatSec * sr).roundToInt()

    /** Every pitched note played (beat, MIDI, instrument), so tests can tell sounds' melodies and rhythms apart. */
    val events = ArrayList<Triple<Double, Int, Instrument>>()

    /** One note by MIDI number. */
    fun note(inst: Instrument, beat: Double, midi: Int, beats: Double, vel: Float = 0.8f, pan: Float = 0f, cents: Double = 0.0) {
        events += Triple(beat, midi, inst)
        inst.play(mix, frame(beat), hz(midi + transpose + cents / 100.0), beats * beatSec, vel, pan)
    }

    /** A hit that ignores the key (drums). */
    fun hit(inst: Instrument, beat: Double, vel: Float = 0.8f, pan: Float = 0f, freq: Double = 100.0) {
        inst.play(mix, frame(beat), freq, 0.1, vel, pan)
    }

    /**
     * Plays a written melody from [start] (beats); [unit] is the length of "1" in beats
     * (0.5 = eighth notes). [octave] moves it by octaves. Returns where it ended.
     */
    fun play(
        inst: Instrument, text: String, start: Double, unit: Double = 0.5, vel: Float = 0.8f,
        pan: Float = 0f, octave: Int = 0, legato: Double = 1.0,
    ): Double {
        var t = start
        for (token in text.trim().split(Regex("\\s+"))) {
            if (token.isEmpty() || token == "|") continue
            val accent = token.startsWith("!")
            val body = token.removePrefix("!")
            // The first dot ends the note name, so lengths like "2.5" work.
            val dot = body.indexOf('.')
            val len = if (dot > 0) body.substring(dot + 1).toDouble() else 1.0
            val names = if (dot > 0) body.substring(0, dot) else body
            if (names != "r") {
                for (n in names.split('+')) {
                    note(inst, t, midi(n) + 12 * octave, len * unit * legato, if (accent) (vel * 1.25f).coerceAtMost(1f) else vel, pan)
                }
            }
            t += len * unit
        }
        return t
    }

    /** The same melody several times in a row. */
    fun repeat(times: Int, start: Double, everyBeats: Double, block: (Double) -> Unit) {
        for (k in 0 until times) block(start + k * everyBeats)
    }

    companion object {
        private val PC = mapOf('c' to 0, 'd' to 2, 'e' to 4, 'f' to 5, 'g' to 7, 'a' to 9, 'b' to 11)

        /** "f#5" -> 78. */
        fun midi(name: String): Int {
            val s = name.lowercase()
            var pc = PC[s[0]] ?: error("Bad note $name")
            var i = 1
            if (i < s.length && s[i] == '#') { pc++; i++ } else if (i < s.length && s[i] == 'b' && i + 1 < s.length) { pc--; i++ }
            val oct = s.substring(i).toInt()
            return 12 * (oct + 1) + pc
        }
    }
}
