package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Drum
import com.sulaymoniy.soalarm.sound.synth.FmKeys
import com.sulaymoniy.soalarm.sound.synth.SawVoice
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song

/** "Soap Disco": four-on-the-floor kick, a busy octave bass, funky chord stabs, then a hook. */
object SoapDisco : Song("soap_disco", Section.FUN) {
    override val version = 1
    override val bpm = 122.0
    override val bars = 16
    override val reverb = 0.18f

    private val kick = Drum(Drum.Kind.KICK, gain = 0.7f)
    private val clap = Drum(Drum.Kind.CLAP, gain = 0.45f, send = 0.15f)
    private val hat = Drum(Drum.Kind.SHAKER, gain = 0.25f)
    private val bass = SawVoice.bass(gain = 0.45f)
    private val stab = SawVoice.stab(gain = 0.3f)
    private val lead = FmKeys(gain = 0.36f, send = 0.2f, ratio = 2.0, index = 2.2, decay = 0.5)

    private val CHORDS = listOf("Am7", "Am7", "D9", "D9", "Fmaj7", "Em7", "Dm7", "E7")

    /** Bass per bar as (semitones above the root, length in 16ths); null = rest. */
    private val BASS = listOf(0 to 2, 12 to 1, null to 1, 0 to 1, null to 1, 12 to 2, 10 to 1, null to 1, 0 to 2, 7 to 1, 10 to 1, 12 to 2)

    /** Stabs on these 16ths of each bar. */
    private val STABS = listOf(3, 6, 10, 14)

    // 16ths (unit 0.25). Two-bar hook, then a variation over the second half of the chords.
    private const val HOOK =
        "a5.2 c6 r e6.2 d6 c6 r.2 a5.2 g5.2 a5.2 | r.2 e6.2 g6.2 e6 d6 c6.2 a5.2 r.4 | " +
            "a5.2 c6 r e6.2 d6 c6 r.2 a5.2 g5.2 a5.2 | r.2 e6.2 g6.2 e6 d6 c6.2 a5.2 r.4 | " +
            "a5.2 c6 r e6.2 f6 e6 r.2 c6.2 a5.2 c6.2 | r.2 b5.2 g5.2 b5 d6 e6.2 d6.2 r.4 | " +
            "a5.2 d6 r f6.2 e6 d6 r.2 a5.2 f5.2 a5.2 | r.2 g#5.2 b5.2 d6 e6 g#6.2 e6.2 r.4"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            val c = CHORDS[b % 8]
            val t0 = b * bar
            for (k in 0..3) hit(kick, t0 + k, 0.85f)
            hit(clap, t0 + 1, 0.7f); hit(clap, t0 + 3, 0.75f)
            for (k in 0..3) hit(hat, t0 + k + 0.5, 0.7f, 0.3f)
            if (b >= 8) for (k in 0..3) hit(hat, t0 + k + 0.75, 0.35f, -0.3f)
            var s = 0.0
            val root = Chord.root(c, 2)
            for ((off, len) in BASS) {
                if (off != null) note(bass, t0 + s * 0.25, root + off, len * 0.25 * 0.8, 0.8f)
                s += len
            }
            for (pos in STABS) for (n in Chord.tones(c, 4)) note(stab, t0 + pos * 0.25, n, 0.12, 0.55f, 0.25f)
        }
        play(lead, HOOK, 8 * bar, unit = 0.25, vel = 0.75f, pan = -0.15f)
    }
}
