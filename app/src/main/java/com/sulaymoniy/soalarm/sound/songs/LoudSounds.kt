package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Buzzer
import com.sulaymoniy.soalarm.sound.synth.Chirp
import com.sulaymoniy.soalarm.sound.synth.Drum
import com.sulaymoniy.soalarm.sound.synth.SawVoice
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.bubo

/* Loud: for heavy sleepers. Dense, bright and mastered right up to the limiter. */

/** "Red Alert": a harsh two-tone buzzer, hi-lo on every beat, with a kick under it; climbs every 4th bar. */
object RedAlert : Song("red_alert", Section.LOUD) {
    override val version = 1
    override val bpm = 140.0
    override val bars = 16
    override val reverb = 0.04f

    private val buzz = Buzzer(gain = 0.32f, rough = 0.2f)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.8f)

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            val up = if (b % 4 == 3) 2 else 0
            for (k in 0..2) {
                note(buzz, b * bar + k, 81 + up, 0.45, 0.95f)
                note(buzz, b * bar + k + 0.5, 76 + up, 0.45, 0.9f)
            }
            for (k in 0..3) hit(kick, b * bar + k, 0.95f)
        }
    }
}

/** "Thunder Horn": huge low brass calling Bubo's motif over pounding toms. */
object ThunderHorn : Song("thunder_horn", Section.LOUD) {
    override val version = 1
    override val bpm = 92.0
    override val bars = 10
    override val reverb = 0.2f

    private val horn = SawVoice.brass(gain = 0.5f)
    private val horn2 = SawVoice.brass(gain = 0.4f)
    private val low = SawVoice.brass(gain = 0.4f, send = 0.15f)
    private val tom = Drum(Drum.Kind.TOM, gain = 0.75f, send = 0.15f)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.85f)

    private val ROOTS = listOf("C", "Ab", "Bb", "C", "C", "Ab", "Bb", "Eb", "F", "G")

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            val root = Chord.root(ROOTS[b], 3)
            bubo(horn, b * bar, root + 12, vel = 0.95f)
            bubo(horn2, b * bar, root + 7, vel = 0.8f) // a fifth below the call: power, not prettiness
            note(low, b * bar, root - 12, 3.8, 0.9f)
            hit(kick, b * bar, 1f); hit(kick, b * bar + 1.5, 0.85f)
            for (k in 0..2) hit(tom, b * bar + 3 + k / 3.0, 0.8f + k * 0.07f, freq = 70.0 + k * 25)
        }
    }
}

/** "Klaxon": a rising whoop, whoop, whoop that will not stop, with a stomping kick. */
object Klaxon : Song("klaxon", Section.LOUD) {
    override val version = 1
    override val bpm = 150.0
    override val bars = 18
    override val reverb = 0.05f

    private val whoop = Chirp(gain = 0.55f, send = 0.04f, from = 0.55, to = 1.3, curve = 0.7)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.85f)
    private val buzz = Buzzer(gain = 0.25f)

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            for (k in 0..2) note(whoop, b * bar + k, 79, 0.85, 0.95f)
            note(buzz, b * bar + 3, 55, 0.8, 0.9f)
            for (k in 0..3) hit(kick, b * bar + k, 0.95f)
        }
    }
}

/** "Bubo Bugle": a bright bugle call built on the motif, over a rattling snare. */
object BuboBugle : Song("bubo_bugle", Section.LOUD) {
    override val version = 1
    override val bpm = 126.0
    override val bars = 14
    override val transpose = 2 // D major
    override val reverb = 0.15f

    private val bugle = SawVoice.brass(gain = 0.5f)
    private val snare = Drum(Drum.Kind.CLAP, gain = 0.45f)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.8f)

    // Eighths. Bugle notes (g c e g) plus the motif's step down.
    private const val CALL = "g4 c5 e5 g5.2 e5 g5.2 | c6.2 g5.2 e5.2 c5.2"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (k in 0 until 3) {
            val s = k * 4 * bar
            play(bugle, CALL, s, vel = 0.9f)
            bubo(bugle, s + 2 * bar, 72, vel = 0.95f)
            play(bugle, "g5.2", s + 2 * bar + 3, vel = 0.9f)
            bubo(bugle, s + 3 * bar, 84, vel = 1f)
            play(bugle, "c6.2", s + 3 * bar + 3, vel = 0.95f)
        }
        play(bugle, "c6 c6 c6 g5 c6 c6 c6 g5 | c6.8", 12 * bar, vel = 1f)
        for (b in 0 until bars) {
            for (k in 0 until 16) hit(snare, b * bar + k * 0.25, if (k % 4 == 0) 0.85f else 0.45f)
            hit(kick, b * bar, 1f); hit(kick, b * bar + 2, 0.9f)
        }
    }
}
