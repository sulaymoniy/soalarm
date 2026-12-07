package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Drum
import com.sulaymoniy.soalarm.sound.synth.SawVoice
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.Struck

/**
 * SoAlarm's own fanfare theme. [MOTIF] ("da-da-dah, da-da-DAAH") is shared by the loud alarm
 * "ROGER THAT!" and the 2-second celebration jingle. Written in C, played in B-flat.
 */
internal object Fanfare {
    /** Eighths: up the C chord, a breath, then up again from F to the high C. */
    const val MOTIF = "c5 e5 g5 r f5 a5 c6.2"
    const val KEY = -2 // B-flat major
}

/** "ROGER THAT!": a bold brass fanfare on the SoAlarm motif, with timpani and snare. */
object RogerThat : Song("roger_that", Section.LOUD) {
    override val version = 2 // 2: Loud is louder (-12.5 dB)
    override val bpm = 120.0
    override val bars = 12
    override val transpose = Fanfare.KEY
    override val reverb = 0.25f

    private val lead = SawVoice.brass(gain = 0.45f)
    private val second = SawVoice.brass(gain = 0.32f)
    private val low = SawVoice.brass(gain = 0.32f, send = 0.2f)
    private val timpani = Drum(Drum.Kind.TOM, gain = 0.6f, send = 0.2f)
    private val snare = Drum(Drum.Kind.CLAP, gain = 0.45f)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.5f)

    private val CHORDS = listOf("C", "C", "C", "G", "F", "G", "Am", "G", "C", "C", "F", "C")

    private const val THEME =
        Fanfare.MOTIF + " | b5 a5 g5.2 e5.2 g5.2 | " +
            Fanfare.MOTIF + " | d6.3 c6 b5.2 g5.2 | " +
            "a5.2 f5 a5 c6.2 a5.2 | b5.2 g5 b5 d6.4 | c6.2 a5 c6 e6.2 c6.2 | d6.2 b5.2 g5.4 | " +
            Fanfare.MOTIF + " | e6.2 d6 c6 g5.2 e5.2 | a5.2 c6.2 b5.2 d6.2 | c6.6 r.2"

    /** A third below the theme in the last four bars. */
    private const val HARMONY = "a4 c5 e5 r d5 f5 a5.2 | c6.2 b5 a5 e5.2 c5.2 | f5.2 a5.2 g5.2 b5.2 | e5.6 r.2"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        play(lead, THEME, 0.0, vel = 0.85f, legato = 0.92)
        play(second, HARMONY, 8 * bar, vel = 0.75f, pan = 0.3f, legato = 0.92)
        for ((b, c) in CHORDS.withIndex()) {
            val t0 = b * bar
            val tones = Chord.tones(c, 3)
            note(low, t0, tones[0], 1.8, 0.6f, -0.3f)
            note(low, t0, tones[2], 1.8, 0.55f, -0.3f)
            note(low, t0 + 2, tones[0], 1.8, 0.55f, -0.3f)
            note(low, t0 + 2, tones[1], 1.8, 0.5f, -0.3f)
            hit(timpani, t0, 0.85f, freq = com.sulaymoniy.soalarm.sound.synth.hz(Chord.root(c, 2) + Fanfare.KEY.toDouble()))
            hit(kick, t0, 0.6f)
            if (b >= 4) { hit(snare, t0 + 1, 0.6f); hit(snare, t0 + 3, 0.65f) }
            // Timpani rolls into bars 9 and 1.
            if (b == 7 || b == 11) for (k in 0..7) hit(timpani, t0 + 2 + k * 0.25, 0.4f + 0.06f * k, freq = 58.0)
        }
    }
}
