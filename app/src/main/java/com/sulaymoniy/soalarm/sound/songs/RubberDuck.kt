package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Blip
import com.sulaymoniy.soalarm.sound.synth.SawVoice
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.Squeak

/** "Rubber Duck": squeaky toy phrases asking and answering, over an oom-pah bass. */
object RubberDuck : Song("rubber_duck", Section.FUN) {
    override val version = 1
    override val bpm = 128.0
    override val bars = 16
    override val reverb = 0.15f

    private val squeak = Squeak(gain = 0.34f)
    private val tuba = SawVoice.bass(gain = 0.45f)
    private val bloop = Blip.bubble(gain = 0.22f, send = 0.1f)

    private val CHORDS = listOf("C", "G", "F", "G", "C", "C", "F", "G")

    // Eighths: short silly phrases with gaps for the answer.
    private const val PHRASES =
        "c6 c6 r g5 a5 r.3 | r.2 e6 d6 c6.2 r.2 | f6 f6 r d6 e6 r.3 | r.2 b5 c6 d6 g5 r.2 | " +
            "e6 e6 r c6 d6 r.3 | r.2 g6 f6 e6.2 r.2 | a6 g6 f6 e6 d6 c6 b5 r | c6.2 r.2 g5 c6.3"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        play(squeak, PHRASES, 0.0, vel = 0.8f)
        play(squeak, PHRASES, 8 * bar, vel = 0.85f)
        for (b in 0 until bars) {
            val c = CHORDS[b % 8]
            note(tuba, b * bar, Chord.root(c, 2), 0.5, 0.85f)
            note(tuba, b * bar + 2, Chord.tones(c, 2)[2], 0.5, 0.7f)
            note(bloop, b * bar + 1, Chord.tones(c, 5)[1], 0.2, 0.6f, -0.3f)
            note(bloop, b * bar + 3, Chord.tones(c, 5)[2], 0.2, 0.6f, 0.3f)
        }
    }
}
