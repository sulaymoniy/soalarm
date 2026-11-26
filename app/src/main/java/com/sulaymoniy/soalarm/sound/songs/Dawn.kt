package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.Struck

/**
 * "Dawn", the default. Bright marimba arpeggios with a 4-bar motif that rises, answers
 * itself, develops over minor chords and comes back stronger; a second marimba and soft
 * bells join as it builds. Written in C, played in D.
 */
object Dawn : Song("dawn", Section.DEFAULT) {
    override val version = 1
    override val bpm = 112.0
    override val bars = 16
    override val transpose = 2 // D major
    override val reverb = 0.28f

    private val lead = Struck.marimba(gain = 0.55f, send = 0.16f)
    private val low = Struck.marimba(gain = 0.42f, send = 0.12f)
    private val bells = Struck.bell(gain = 0.22f, send = 0.5f)

    /** One chord per bar. */
    private val CHORDS = listOf("C", "Em", "F", "G", "C", "Em", "F", "G", "Am", "F", "Dm", "G", "C", "Em", "F", "G")

    // Eighth notes; ".2" = a quarter. Bars 1-4 the motif, 5-8 its answer, 9-12 the development,
    // 13-16 the motif again, climbing back to the start.
    private const val MOTIF = "e5 g5 c6.2 g5 e5 d5.2 | b4 d5 g5.2 e5 d5 b4.2 | a4 c5 f5 a5 g5.2 f5 e5 | d5 e5 f5 g5.3 b5.2"
    private const val ANSWER = "e5 g5 c6.2 g5 e5 d5.2 | b4 d5 g5.2 e5 d5 b4.2 | a4 c5 f5 a5 c6.2 a5 g5 | g5 f5 e5 d5.3 r.2"
    private const val DEVELOP = "c6 a5 e5.2 a5 c6 b5.2 | a5 f5 c5.2 f5 a5 g5.2 | f5 d5 a4.2 d5 f5 e5 d5 | b4 d5 g5 b5 d6.4"
    private const val RETURN = "e5 g5 c6.2 g5 e5 d5.2 | b4 d5 g5.2 e5 d5 b4.2 | a4 c5 f5 a5 g5.2 f5 e5 | d5 e5 f5 g5 b5.2 d6.2"

    /** Bells from bar 9: two soft strikes per bar (beats 1 and 3). */
    private const val BELLS = "e6.2 c6.2 | f6.2 a5.2 | d6.2 f6.2 | b5.2 d6.2 | e6.2 g6.2 | b5.2 e6.2 | a5.2 f6.2 | b5.2 d6.2"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        play(lead, MOTIF, 0.0, vel = 0.72f, pan = -0.15f)
        play(lead, ANSWER, 4 * bar, vel = 0.78f, pan = -0.15f)
        play(lead, DEVELOP, 8 * bar, vel = 0.84f, pan = -0.15f)
        play(lead, RETURN, 12 * bar, vel = 0.9f, pan = -0.15f)

        // The second marimba: root-fifth-octave in quarters from bar 5, eighths in the last 4 bars.
        for (b in 4 until bars) {
            val (r, _, f) = Chord.tones(CHORDS[b], 3).let { Triple(it[0], it[1], it[2]) }
            val pattern = intArrayOf(r, f, r + 12, f)
            if (b < 12) {
                for (k in 0..3) note(low, b * bar + k, pattern[k], 0.9, 0.6f, 0.3f)
            } else {
                for (k in 0..7) note(low, b * bar + k * 0.5, pattern[k % 4] + if (k >= 4) 12 else 0, 0.45, 0.55f, 0.3f)
            }
        }
        play(bells, BELLS, 8 * bar, unit = 1.0, vel = 0.7f)
    }
}
