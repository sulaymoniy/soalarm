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

/** "Still Water": slow kalimba arpeggios, a quiet melody on top, single drops in the stillness. */
object StillWater : Song("still_water", Section.CALM) {
    override val version = 1
    override val bpm = 64.0
    override val bars = 8
    override val reverb = 0.45f

    private val kalimba = Struck.kalimba(gain = 0.45f, send = 0.35f)
    private val top = Struck.kalimba(gain = 0.55f, send = 0.4f)
    private val drop = Blip.drop(gain = 0.25f, send = 0.6f)

    private val ARP = listOf("a4 e5 c5 e5", "f4 c5 a4 c5", "g4 e5 c5 g5", "g4 d5 b4 d5")
    private const val MELODY = "e6.2 d6.2 | c6.2 a5.2 | g5.2 c6.2 | b5.4 | e6.2 g6.2 | f6.2 c6.2 | e6.2 d6.2 | b5.2 d6.2"
    private val DROPS = listOf(2.5 to "e6", 7.75 to "a6", 13.5 to "c7", 15.5 to "g6", 22.75 to "d7", 26.5 to "e6", 29.5 to "a6", 31.25 to "c7")

    override fun Score.compose() {
        for (b in 0 until bars) play(kalimba, ARP[b % 4], b * 4.0, unit = 1.0, vel = 0.55f, pan = -0.2f)
        play(top, MELODY, 0.0, unit = 1.0, vel = 0.7f, pan = 0.15f)
        for ((i, d) in DROPS.withIndex()) note(drop, d.first, Score.midi(d.second), 0.2, 0.5f, if (i % 2 == 0) 0.5f else -0.5f)
    }
}
