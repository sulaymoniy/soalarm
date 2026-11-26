package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Drum
import com.sulaymoniy.soalarm.sound.synth.Instrument
import com.sulaymoniy.soalarm.sound.synth.Mix
import com.sulaymoniy.soalarm.sound.synth.Rng
import com.sulaymoniy.soalarm.sound.synth.SawVoice
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Sine
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.Svf
import kotlin.math.min
import kotlin.math.pow

/** "Rooster Remix": a synthesized rooster call every four bars, a brass riff answering it, a fun beat. */
object RoosterRemix : Song("rooster_remix", Section.FUN) {
    override val version = 1
    override val bpm = 116.0
    override val bars = 16
    override val reverb = 0.22f

    private val rooster = Rooster(gain = 0.5f)
    private val brass = SawVoice.brass(gain = 0.34f)
    private val bass = SawVoice.bass(gain = 0.45f)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.65f)
    private val clap = Drum(Drum.Kind.CLAP, gain = 0.45f)
    private val hat = Drum(Drum.Kind.SHAKER, gain = 0.22f)

    private val CHORDS = listOf("C", "C", "F", "G")

    // Eighths: the brass copies the rooster's rise and lands with a grin.
    private const val RIFF = "g4 a4 c5.2 r a4 c5.2 | d5.2 c5 a4 g4.4"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            val t0 = b * bar
            val c = CHORDS[b % 4]
            hit(kick, t0, 0.85f); hit(kick, t0 + 1.5, 0.6f); hit(kick, t0 + 2, 0.8f)
            hit(clap, t0 + 1, 0.7f); hit(clap, t0 + 3, 0.75f)
            for (k in 0..7) hit(hat, t0 + k * 0.5, if (k % 2 == 1) 0.7f else 0.35f, 0.3f)
            val root = Chord.root(c, 2)
            for (k in 0..3) note(bass, t0 + k, root + if (k == 3) 7 else 0, 0.4, 0.8f)
            if (b % 4 == 0) note(rooster, t0 + 0.25, 72, 3.0, 0.9f, -0.1f)
            if (b % 4 == 2) play(brass, RIFF, t0, vel = 0.75f, pan = 0.15f)
        }
    }
}

/**
 * A rooster-like call made from scratch: four syllables ("ku-ka-ree-kooo") on a buzzy source
 * shaped by two vocal-like resonances. [freq] 523 Hz (c5) is the natural pitch.
 */
private class Rooster(gain: Float) : Instrument(gain, 0.2f) {
    /** (start s, length s, start pitch, end pitch) relative to the base pitch. */
    private val SYLLABLES = listOf(
        doubleArrayOf(0.00, 0.10, 1.00, 1.04),
        doubleArrayOf(0.15, 0.11, 1.16, 1.22),
        doubleArrayOf(0.31, 0.20, 1.22, 1.68),
        doubleArrayOf(0.53, 0.78, 1.68, 1.22),
    )

    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val base = freq * 1.18
        val f1 = Svf(sr)
        val f2 = Svf(sr)
        val rng = Rng(start)
        for (s in SYLLABLES) {
            val s0 = start + (s[0] * sr).toInt()
            val n = min((s[1] * sr).toInt(), m.frames - s0)
            var p = 0.0
            for (i in 0 until n) {
                val x = i.toDouble() / n
                // The long last syllable bends up, then falls away; a fast flutter gives it grit.
                val curve = if (s[2] > s[3]) x.pow(1.8) else x
                val f = base * (s[2] + (s[3] - s[2]) * curve) * (1 + 0.025 * Sine.at(i * 31.0 / sr))
                p += f / sr
                var src = 0f
                for (k in 1..9) if (f * k < sr * 0.45) src += Sine.at(p * k) / k.toFloat().pow(0.7f)
                src += rng.bi() * 0.25f
                f1.process(src, 1500.0, 4.0)
                f2.process(src, 3100.0, 5.0)
                val env = (minOf(1.0, x / 0.08, (1 - x) / 0.15)).toFloat().coerceAtLeast(0f)
                val v = (f1.bandOut * 1.2f + f2.bandOut * 0.8f + src * 0.08f) * env
                m.add(s0 + i, v * gain * vel, pan, send)
            }
        }
    }
}
