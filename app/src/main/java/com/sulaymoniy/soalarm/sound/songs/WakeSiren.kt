package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Beep
import com.sulaymoniy.soalarm.sound.synth.Drum
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Sine
import com.sulaymoniy.soalarm.sound.synth.Song
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToLong

/** "Wake Siren": a siren rising for a bar and falling for a bar, over a pulsing beat. */
object WakeSiren : Song("wake_siren", Section.LOUD) {
    override val version = 2 // 2: Loud is louder (-12.5 dB)
    override val bpm = 120.0
    override val bars = 16
    override val reverb = 0.12f

    private const val LOW_HZ = 560.0
    private const val HIGH_HZ = 1180.0
    /** Bars for one rise and fall. */
    private const val CYCLE_BARS = 2

    private val pulse = Beep(gain = 0.3f, bright = 3)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.75f)

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        val period = frame(CYCLE_BARS * bar).toDouble()
        val loop = loopFrames
        // Sweep, scaled so a whole number of cycles fits the loop (no jump at the seam).
        fun f(i: Int) = LOW_HZ + (HIGH_HZ - LOW_HZ) * (0.5 - 0.5 * cos(2 * PI * (i % period) / period))
        var total = 0.0
        for (i in 0 until loop) total += f(i) / sr
        val fit = total.roundToLong() / total
        var p = 0.0
        for (i in 0 until loop) {
            val v = Sine.at(p) + 0.35f * Sine.at(p * 3) + 0.12f * Sine.at(p * 5)
            p += f(i) * fit / sr
            mix.add(i, v * 0.32f, 0f, 0.15f)
        }
        for (b in 0 until bars) {
            for (k in 0..3) hit(kick, b * bar + k, 0.85f)
            for (k in 0..7) note(pulse, b * bar + k * 0.5, if (k % 2 == 0) 45 else 57, 0.18, 0.7f)
        }
    }
}
