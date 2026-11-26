package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Drum
import com.sulaymoniy.soalarm.sound.synth.SawVoice
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.Whistle

/** "Bubo Bounce": a bouncing octave bass, claps, and a whistled tune with a hop in it. */
object BuboBounce : Song("bubo_bounce", Section.FUN) {
    override val version = 1
    override val bpm = 118.0
    override val bars = 16
    override val transpose = 7 // G major
    override val reverb = 0.2f

    private val whistle = Whistle(gain = 0.34f, send = 0.25f)
    private val bass = SawVoice.bass(gain = 0.42f)
    private val clap = Drum(Drum.Kind.CLAP, gain = 0.5f, send = 0.12f)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.55f)
    private val shaker = Drum(Drum.Kind.SHAKER, gain = 0.22f)

    private val CHORDS = listOf("C", "F", "G", "C", "C", "Am", "F", "G")

    // Eighths. The "r" after two notes is the hop.
    private const val TUNE =
        "g4 c5 r c5 d5 e5 d5 c5 | a4 c5 r c5 f5.2 e5 d5 | b4 d5 r d5 g5 f5 e5 d5 | e5.2 c5.2 g4.4 | " +
            "g4 c5 r c5 d5 e5 g5.2 | a5.2 g5 e5 c5.2 a4.2 | f5 e5 d5 c5 a4 c5 d5.2 | g5.3 f5 e5.2 d5.2"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        play(whistle, TUNE, 0.0, vel = 0.8f, pan = 0.1f)
        play(whistle, TUNE, 8 * bar, vel = 0.85f, pan = 0.1f)
        for (b in 0 until bars) {
            val root = Chord.root(CHORDS[b % 8], 2)
            // Octave bounce, short and springy.
            for (k in 0..7) note(bass, b * bar + k * 0.5, root + if (k % 2 == 1) 12 else 0, 0.22, if (k % 2 == 0) 0.85f else 0.6f)
            hit(kick, b * bar, 0.8f)
            hit(kick, b * bar + 2, 0.6f)
            hit(clap, b * bar + 1, 0.75f, -0.1f)
            hit(clap, b * bar + 3, 0.8f, 0.1f)
            if (b >= 8) for (k in 0..3) hit(shaker, b * bar + k + 0.5, 0.7f, 0.4f)
        }
    }
}
