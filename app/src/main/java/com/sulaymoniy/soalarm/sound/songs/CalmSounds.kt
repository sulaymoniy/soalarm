package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.FmKeys
import com.sulaymoniy.soalarm.sound.synth.Pluck
import com.sulaymoniy.soalarm.sound.synth.SawVoice
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.Struck
import com.sulaymoniy.soalarm.sound.synth.Whistle
import com.sulaymoniy.soalarm.sound.synth.bubo

/* Calm: slow and soft, for people who like to be woken gently. */

/** "Soft Light": slowly rolled electric-piano chords; the motif floats in once on a kalimba. */
object SoftLight : Song("soft_light", Section.CALM) {
    override val version = 1
    override val bpm = 66.0
    override val bars = 8
    override val transpose = 5 // F major
    override val reverb = 0.45f

    private val keys = FmKeys(gain = 0.42f, send = 0.35f, index = 0.9, decay = 2.0)
    private val kalimba = Struck.kalimba(gain = 0.4f, send = 0.5f)

    private val VOICINGS = listOf("c3 g3 b3 e4 g4", "a2 e3 g3 c4 e4", "f2 c3 e3 a3 c4", "g2 d3 f3 a3 e4")

    override fun Score.compose() {
        for (b in 0 until bars) {
            val v = VOICINGS[b % 4].split(' ')
            // Rolled upward, then a softer roll back down on beat 3.
            for ((i, n) in v.withIndex()) note(keys, b * 4.0 + i * 0.12, Score.midi(n), 2.0, 0.55f, -0.3f + i * 0.15f)
            for ((i, n) in v.reversed().drop(1).withIndex()) note(keys, b * 4.0 + 2 + i * 0.15, Score.midi(n), 1.8, 0.4f)
        }
        bubo(kalimba, 16.0, 76, unit = 1.0, vel = 0.6f)
        bubo(kalimba, 24.0, 79, unit = 1.0, vel = 0.55f)
    }
}

/** "Feather": a light kalimba arpeggio in 3/4 drifting over a low plucked note. */
object Feather : Song("feather", Section.CALM) {
    override val version = 1
    override val bpm = 84.0
    override val bars = 12
    override val beatsPerBar = 3
    override val transpose = 2 // D major
    override val reverb = 0.4f

    private val kalimba = Struck.kalimba(gain = 0.45f, send = 0.4f)
    private val low = Pluck(gain = 0.35f, send = 0.2f, brightness = 0.2f, sustain = 0.998)

    private val CHORDS = listOf("C", "Am", "F", "G", "C", "Em", "F", "G", "Am", "F", "Dm", "G")

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b], 4)
            val arp = intArrayOf(ch[0], ch[2], ch[0] + 14, ch[1] + 12, ch[0] + 14, ch[2])
            for (k in 0..5) note(kalimba, b * bar + k * 0.5, arp[k], 0.5, if (k == 2) 0.7f else 0.5f, if (k % 2 == 0) -0.2f else 0.2f)
            note(low, b * bar, ch[0] - 24, 2.8, 0.7f)
        }
    }
}

/** "Slow Sunrise": a warm pad that slowly opens while a chime repeats the motif, a little brighter each time. */
object SlowSunrise : Song("slow_sunrise", Section.CALM) {
    override val version = 1
    override val bpm = 56.0
    override val bars = 7
    override val transpose = 4 // E major
    override val reverb = 0.5f

    private val pad = SawVoice.pad(gain = 0.32f)
    private val chime = Struck.chime(gain = 0.35f)

    private val VOICINGS = listOf("c3 g3 c4 e4", "a2 e3 a3 c4", "f2 c3 a3 c4", "f2 c3 f3 a3", "g2 d3 g3 b3", "c3 g3 c4 e4", "g2 d3 g3 d4")

    override fun Score.compose() {
        for ((b, v) in VOICINGS.withIndex()) for (n in v.split(' ')) note(pad, b * 4.0, Score.midi(n), 4.0, 0.7f)
        for (k in 0 until 4) bubo(chime, k * 7.0, 72 + if (k >= 2) 12 else 0, unit = 0.75, vel = 0.4f + k * 0.12f)
    }
}

/** "Warm Tea": fingerpicked guitar, bass on the beat, melody notes on top, a whistle at the end. */
object WarmTea : Song("warm_tea", Section.CALM) {
    override val version = 1
    override val bpm = 80.0
    override val bars = 10
    override val reverb = 0.3f

    private val guitar = Pluck(gain = 0.4f, send = 0.2f, brightness = 0.45f)
    private val whistle = Whistle(gain = 0.25f, send = 0.4f)

    private val CHORDS = listOf("C", "Am", "Dm", "G", "C", "Em", "F", "G", "C", "C")
    /** The top note of each half bar: the tune hidden in the picking. */
    private const val TOP = "e5 g5 | e5 c5 | f5 a5 | g5 d5 | e5 g5 | g5 b5 | a5 c6 | b5 d5 | c5 e5 | c5 c5"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        val tops = TOP.replace("|", " ").trim().split(Regex("\\s+")).map { Score.midi(it) }
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b], 3)
            for (k in 0..3) note(guitar, b * bar + k, if (k % 2 == 0) ch[0] - 12 else ch[2] - 12, 0.9, 0.75f, -0.2f)
            for (k in 0..3) note(guitar, b * bar + k + 0.5, ch[1] + if (k % 2 == 0) 0 else 12, 0.4, 0.5f, 0.2f)
            note(guitar, b * bar, tops[b * 2], 1.8, 0.7f, 0.1f)
            note(guitar, b * bar + 2, tops[b * 2 + 1], 1.8, 0.65f, 0.1f)
        }
        bubo(whistle, 8 * bar, 72, unit = 1.0, vel = 0.7f)
    }
}
