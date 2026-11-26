package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Blip
import com.sulaymoniy.soalarm.sound.synth.Pluck
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.Struck

/** "Soap Bubbles": a cheerful bell waltz (3/4) with bubbles popping on beats 2 and 3. */
object SoapBubbles : Song("soap_bubbles", Section.DEFAULT) {
    override val version = 1
    override val bpm = 132.0
    override val bars = 24
    override val beatsPerBar = 3
    override val reverb = 0.3f

    private val bell = Struck.bell(gain = 0.42f, send = 0.35f)
    private val pops = Blip.bubble(gain = 0.36f)
    private val bass = Pluck(gain = 0.4f, send = 0.08f, brightness = 0.3f)
    private val harmony = Struck.marimba(gain = 0.3f, send = 0.15f)

    private val CHORDS = listOf(
        "C", "C", "F", "C", "Am", "Dm", "G", "G",
        "C", "C", "F", "C", "Am", "Dm", "G", "C",
        "F", "G", "Em", "Am", "Dm", "G", "C", "G",
    )

    // Eighths, 6 per bar.
    private const val A = "e5.2 g5.2 c6.2 | b5.2 g5.4 | a5.2 c6.2 f6.2 | e6.4 c6.2 | c6.2 b5.2 a5.2 | f5.2 a5.2 d6.2 | c6.2 b5.2 a5.2 | g5.6"
    private const val A2 = "e5.2 g5.2 c6.2 | b5.2 g5.4 | a5.2 c6.2 f6.2 | e6.4 c6.2 | c6.2 b5.2 a5.2 | f5.2 a5.2 d6.2 | b5.2 d6.2 f6.2 | e6.6"
    private const val B = "a5 c6 f6.2 e6.2 | d6 b5 g5.2 b5.2 | g5 b5 e6.2 d6.2 | c6 a5 e5.2 a5.2 | f5.2 a5.2 d6.2 | b5.2 d6.2 g6.2 | e6.2 c6.2 g5.2 | d6.4 b5.2"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        play(bell, A, 0.0, vel = 0.75f)
        play(bell, A2, 8 * bar, vel = 0.8f)
        play(bell, B, 16 * bar, vel = 0.85f)
        for (b in 0 until bars) {
            val t = Chord.tones(CHORDS[b], 6)
            note(bass, b * bar, Chord.root(CHORDS[b], 2), 1.0, 0.75f)
            note(pops, b * bar + 1, t[1], 0.2, 0.6f, -0.4f)
            note(pops, b * bar + 2, t[2], 0.2, 0.5f, 0.4f)
            if (b >= 8) for (n in Chord.tones(CHORDS[b], 4)) note(harmony, b * bar, n, 0.8, 0.45f, 0.2f)
        }
    }
}
