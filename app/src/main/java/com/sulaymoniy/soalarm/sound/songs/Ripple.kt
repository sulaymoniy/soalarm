package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Blip
import com.sulaymoniy.soalarm.sound.synth.Pluck
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.Struck

/** "Ripple": a playful kalimba tune with hops and little rests, water drops answering it. */
object Ripple : Song("ripple", Section.DEFAULT) {
    override val version = 1
    override val bpm = 120.0
    override val bars = 16
    override val transpose = 5 // F major
    override val reverb = 0.3f

    private val kalimba = Struck.kalimba(gain = 0.6f)
    private val drops = Blip.drop(gain = 0.32f)
    private val bass = Pluck(gain = 0.42f, send = 0.1f, brightness = 0.35f)

    private val CHORDS = listOf("C", "Dm", "F", "G", "C", "Dm", "F", "G")

    private const val TUNE =
        "g4 c5 r e5 d5.2 c5.2 | a4 d5 r f5 e5.2 d5.2 | c5 f5 e5 d5 c5 a4 c5.2 | b4 d5 g5.2 f5 d5 b4.2 | " +
            "e5 g5 r e5 d5 c5 d5.2 | f5 a5 r f5 e5 d5 e5.2 | c5 d5 e5 f5 g5 a5 g5.2 | f5 e5 d5 b4 c5.4"

    /** Drops pick from the pentatonic scale, in this order. */
    private val DROPS = listOf("g6", "c7", "e6", "a6", "d7", "g6", "e7", "c7", "a6", "d6", "g6", "e6")

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        play(kalimba, TUNE, 0.0, vel = 0.75f, pan = -0.1f)
        play(kalimba, TUNE, 8 * bar, vel = 0.82f, pan = -0.1f)

        var d = 0
        for (b in 0 until bars) {
            // Two drops per bar at first, then one after every beat.
            val offs = if (b < 8) listOf(1.5, 3.5) else listOf(0.5, 1.5, 2.5, 3.5)
            for (o in offs) {
                note(drops, b * bar + o, Score.midi(DROPS[d % DROPS.size]), 0.2, 0.55f + 0.2f * (d % 3) / 2f, if (d % 2 == 0) 0.45f else -0.35f)
                d++
            }
            if (b >= 4) {
                val c = CHORDS[b % 8]
                note(bass, b * bar, Chord.root(c, 2), 1.4, 0.8f)
                note(bass, b * bar + 2, Chord.tones(c, 2)[2], 1.4, 0.65f)
            }
        }
    }
}
