package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Beep
import com.sulaymoniy.soalarm.sound.synth.Drum
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song

/**
 * "Alarm Pulse": digital pulses that get more insistent every four bars: double pulses,
 * then eighths with a low thump, then fast sixteenths, then higher and harder.
 */
object AlarmPulse : Song("alarm_pulse", Section.LOUD) {
    override val version = 2 // 2: Loud is louder (-12.5 dB)
    override val bpm = 130.0
    override val bars = 16
    override val reverb = 0.08f

    private val pulse = Beep(gain = 0.3f, bright = 4)
    private val low = Beep(gain = 0.3f, bright = 2)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.7f)

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        val a5 = Score.midi("a5")
        for (b in 0 until bars) {
            val t0 = b * bar
            val stage = b / 4
            when (stage) {
                0 -> for (k in 0..3) {
                    note(pulse, t0 + k, a5, 0.1, 0.8f)
                    note(pulse, t0 + k + 0.25, a5, 0.1, 0.7f)
                }
                1 -> for (k in 0..7) {
                    note(pulse, t0 + k * 0.5, a5, 0.12, if (k % 2 == 0) 0.9f else 0.7f)
                    if (k % 2 == 0) note(low, t0 + k * 0.5, a5 - 24, 0.2, 0.8f)
                }
                2 -> for (k in 0..15) note(pulse, t0 + k * 0.25, if (k % 2 == 0) a5 else a5 + 7, 0.1, if (k % 4 == 0) 0.95f else 0.75f)
                else -> {
                    for (k in 0..15) note(pulse, t0 + k * 0.25, if (k % 2 == 0) a5 + 4 else a5 + 12, 0.1, if (k % 4 == 0) 1f else 0.85f)
                    for (k in 0..3) hit(kick, t0 + k, 0.9f)
                }
            }
        }
    }
}
