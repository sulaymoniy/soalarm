package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Blip
import com.sulaymoniy.soalarm.sound.synth.FmKeys
import com.sulaymoniy.soalarm.sound.synth.Rng
import com.sulaymoniy.soalarm.sound.synth.SawVoice
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.Struck
import com.sulaymoniy.soalarm.sound.synth.Svf
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

/** "First Light": soft piano-like keys, broken chords under a gently rising melody. */
object FirstLight : Song("first_light", Section.CALM) {
    override val version = 1
    override val bpm = 66.0
    override val bars = 8
    override val transpose = 7 // G major
    override val reverb = 0.35f

    private val keys = FmKeys(gain = 0.5f, send = 0.3f, index = 1.3, decay = 1.6)
    private val left = FmKeys(gain = 0.32f, send = 0.25f, index = 0.9, decay = 1.2)

    private val CHORDS = listOf("C", "Am", "F", "G", "C", "Em", "F", "G")

    // Eighths. It climbs a little higher in every phrase.
    private const val MELODY = "e4.2 g4.2 c5.4 | c5.2 b4.2 a4.2 e4.2 | f4.2 a4.2 d5.4 | d5.2 c5.2 b4.4 | " +
        "c5.2 e5.2 g5.4 | b5.2 g5.2 e5.4 | a5.2 g5.2 f5.2 c5.2 | d5.4 b4.2 g4.2"

    override fun Score.compose() {
        play(keys, MELODY, 0.0, vel = 0.75f, pan = 0.1f)
        for ((b, c) in CHORDS.withIndex()) {
            val t = Chord.tones(c, 3)
            val notes = intArrayOf(t[0], t[2], t[0] + 12, t[1] + 12, t[0] + 12, t[2], t[0] + 12, t[2])
            for (k in 0..7) note(left, b * 4.0 + k * 0.5, notes[k], 0.9, 0.5f, -0.25f)
        }
    }
}
