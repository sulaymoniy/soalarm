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

/**
 * "Breeze": three slow waves of soft wind (filtered noise), and wind chimes stirring at the
 * top of each wave. No beat.
 */
object Breeze : Song("breeze", Section.CALM) {
    override val version = 1
    override val bpm = 60.0
    override val bars = 8 // 32 s, three waves
    override val transpose = 2
    override val reverb = 0.5f

    private val chime = Struck.chime(gain = 0.32f)
    private val GUSTS = listOf(
        listOf("g6", "e6", "a6", "c7", "e6"),
        listOf("d6", "e6", "g6", "d7", "c7", "a6"),
        listOf("a6", "g6", "e6", "d6", "c6", "e6", "g6"),
    )

    override fun Score.compose() {
        val loop = loopFrames
        val period = loop / 3.0
        val cross = sr / 2
        for (ch in 0 until if (stereo) 2 else 1) {
            val rng = Rng(77 + ch)
            val f = Svf(sr)
            val wind = FloatArray(loop + cross)
            for (i in wind.indices) {
                val swell = sin(PI * (i % period) / period).let { it * it }
                f.process(rng.bi(), 250.0 + 900.0 * swell, 0.9)
                wind[i] = f.bandOut * (0.15f + 0.85f * swell.toFloat()) * 0.9f
            }
            // Fold the extra half second over the start so the wind loops without a seam.
            for (i in 0 until cross) {
                val k = i / cross.toFloat()
                wind[i] = wind[i] * sqrt(k) + wind[loop + i] * sqrt(1 - k)
            }
            val out = if (ch == 0) mix.left else mix.right
            for (i in 0 until loop) { out[i] += wind[i]; mix.send[i] += wind[i] * 0.2f }
        }
        val rng = Rng(5)
        for ((g, gust) in GUSTS.withIndex()) {
            var t = (g + 0.5) * loopBeats / 3 - 1.2
            for (n in gust) {
                note(chime, t, Score.midi(n), 2.0, 0.45f + 0.35f * rng.unit(), rng.bi() * 0.7f)
                t += 0.18 + 0.4 * rng.unit()
            }
        }
    }
}
