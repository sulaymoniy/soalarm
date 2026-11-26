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

/** "Morning Mist": a slow, warm pad with a few bells drifting over it. */
object MorningMist : Song("morning_mist", Section.CALM) {
    override val version = 1
    override val bpm = 60.0
    override val bars = 8
    override val transpose = 3 // E-flat major
    override val reverb = 0.45f

    private val pad = SawVoice.pad(gain = 0.3f)
    private val bell = Struck.bell(gain = 0.3f, send = 0.6f)

    /** One chord per bar, voiced low and close. */
    private val VOICINGS = listOf(
        "c3 g3 b3 e4", "a2 e3 g3 c4", "f2 c3 e3 a3", "g2 d3 g3 c4",
        "c3 g3 b3 e4", "e3 g3 b3 d4", "f2 a3 c4 e4", "g2 d3 e3 b3",
    )

    // Quarter notes (unit = 1 beat), 4 per bar.
    private const val BELLS = "e5.2 r.1.5 g5.0.5 | c6.4 | a5.2 e5.2 | r d5.3 | e5.2 g5.2 | b5.2.5 g5.1.5 | c6.1.5 a5.2.5 | b5.2 d6.2"

    override fun Score.compose() {
        for ((b, v) in VOICINGS.withIndex()) {
            for (n in v.split(' ')) note(pad, b * 4.0, Score.midi(n), 4.0, 0.7f, if (n.last() == '4') 0.3f else -0.2f)
        }
        play(bell, BELLS, 0.0, unit = 1.0, vel = 0.6f)
    }
}
