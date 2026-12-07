package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Beep
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song

/** "Fire Drill": sharp, fast alternating beeps in bursts; every fourth burst climbs higher. */
object FireDrill : Song("fire_drill", Section.LOUD) {
    override val version = 2 // 2: Loud is louder (-12.5 dB)
    override val bpm = 150.0
    override val bars = 14
    override val reverb = 0.06f

    private val beep = Beep(gain = 0.32f, bright = 5)

    /** The two alternating notes, and the higher pair for every fourth bar. */
    private const val HIGH = "e6"
    private const val LOW = "b5"
    private const val HIGH_UP = "g6"
    private const val LOW_UP = "d6"

    /** 16ths per bar that beep; the rest of the bar is a breath. */
    private const val BEEPS = 12

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            val up = b % 4 == 3
            val hi = Score.midi(if (up) HIGH_UP else HIGH)
            val lo = Score.midi(if (up) LOW_UP else LOW)
            for (k in 0 until BEEPS) {
                note(beep, b * bar + k * 0.25, if (k % 2 == 0) hi else lo, 0.19, if (k % 4 == 0) 0.9f else 0.75f)
            }
        }
    }
}
