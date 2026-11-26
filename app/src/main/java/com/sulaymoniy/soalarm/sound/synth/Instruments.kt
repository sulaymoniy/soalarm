package com.sulaymoniy.soalarm.sound.synth

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/*
 * Instruments, all built from scratch (no samples). Each one writes a note into a [Mix].
 * [gain] is its level, [send] how much goes to the reverb.
 */

abstract class Instrument(val gain: Float, val send: Float) {
    /** One note starting at frame [start], [dur] seconds long (how a held key would last). */
    abstract fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float)

    /** A short fade-in (3.5 ms) and fade at the very end, so no note ever clicks. */
    protected fun edge(i: Int, n: Int, sr: Int): Float {
        val a = (sr * 0.0035).toInt().coerceAtLeast(1)
        val r = (sr * 0.005).toInt().coerceAtLeast(1)
        return when {
            i < a -> i / a.toFloat()
            i > n - r -> ((n - i).coerceAtLeast(0)) / r.toFloat()
            else -> 1f
        }
    }
}

/**
 * Struck bars and tines (marimba, kalimba, bells): a few sine partials, each with its own
 * decay. [ratios] are partial frequencies relative to the note, [amps] their levels,
 * [decays] their decay times in seconds (shorter for higher notes).
 */
class Struck(
    private val ratios: DoubleArray,
    private val amps: FloatArray,
    private val decays: DoubleArray,
    gain: Float,
    send: Float,
    /** Small detune between two copies of the first partial: the shimmer of a bell. */
    private val shimmer: Double = 0.0,
    /** Higher notes ring shorter: decay x (440 / f) ^ [pitchDecay]. */
    private val pitchDecay: Double = 0.35,
    /** A held note can be damped after [dur] (marimba); bells ring on. */
    private val damped: Boolean = false,
) : Instrument(gain, send) {
    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val scale = (440.0 / freq).pow(pitchDecay)
        val longest = decays.max() * scale
        var n = (sr * longest * 5.0).toInt()
        if (damped) n = min(n, (sr * (dur + 0.12)).toInt())
        n = min(n, m.frames - start)
        if (n <= 0) return
        val k = ratios.size
        val phase = DoubleArray(k)
        val inc = DoubleArray(k) { freq * ratios[it] / sr }
        val env = FloatArray(k) { amps[it] }
        val mul = FloatArray(k) { exp(-1.0 / (sr * decays[it] * scale)).toFloat() }
        val alive = BooleanArray(k) { inc[it] < 0.45 } // skip partials above Nyquist
        var shPhase = 0.0
        val shInc = freq * (1.0 + shimmer) / sr
        val dampStart = (sr * dur).toInt()
        val dampMul = exp(-1.0 / (sr * 0.04)).toFloat()
        var damp = 1f
        val g = gain * vel
        for (i in 0 until n) {
            var v = 0f
            for (p in 0 until k) {
                if (!alive[p]) continue
                v += Sine.at(phase[p]) * env[p]
                phase[p] += inc[p]
                env[p] *= mul[p]
            }
            if (shimmer != 0.0) { v += Sine.at(shPhase) * env[0] * 0.6f; shPhase += shInc }
            if (damped && i > dampStart) damp *= dampMul
            m.add(start + i, v * g * damp * edge(i, n, sr), pan, send)
        }
    }

    companion object {
        fun marimba(gain: Float = 0.5f, send: Float = 0.18f) = Struck(
            doubleArrayOf(1.0, 3.93, 9.2), floatArrayOf(1f, 0.3f, 0.08f), doubleArrayOf(0.42, 0.07, 0.025),
            gain, send, pitchDecay = 0.4,
        )

        fun kalimba(gain: Float = 0.5f, send: Float = 0.25f) = Struck(
            doubleArrayOf(1.0, 5.38, 9.86), floatArrayOf(1f, 0.22f, 0.06f), doubleArrayOf(0.9, 0.12, 0.04),
            gain, send, shimmer = 0.0012, pitchDecay = 0.3,
        )

        fun bell(gain: Float = 0.35f, send: Float = 0.45f) = Struck(
            doubleArrayOf(1.0, 2.0, 2.76, 5.4, 8.93), floatArrayOf(1f, 0.35f, 0.5f, 0.22f, 0.1f),
            doubleArrayOf(2.4, 1.3, 0.9, 0.4, 0.2),
            gain, send, shimmer = 0.0021, pitchDecay = 0.25,
        )

        /** Small, bright, short: wind chimes and celebratory sparkle. */
        fun chime(gain: Float = 0.3f, send: Float = 0.55f) = Struck(
            doubleArrayOf(1.0, 2.76, 5.4), floatArrayOf(1f, 0.4f, 0.15f), doubleArrayOf(1.8, 0.7, 0.25),
            gain, send, shimmer = 0.0035, pitchDecay = 0.2,
        )
    }
}

/** Soft piano-like keys: two-operator FM with a brightness that fades as the note decays. */
class FmKeys(
    gain: Float = 0.45f,
    send: Float = 0.3f,
    private val ratio: Double = 1.0,
    private val index: Double = 1.6,
    private val decay: Double = 1.4,
) : Instrument(gain, send) {
    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val scale = (440.0 / freq).pow(0.3)
        val release = 0.25
        val n = min((sr * (dur + release)).toInt(), m.frames - start)
        if (n <= 0) return
        var pc = 0.0
        var pc2 = 0.0
        var pm = 0.0
        val ic = freq / sr
        val ic2 = freq * 1.0016 / sr
        val im = freq * ratio / sr
        val amul = exp(-1.0 / (sr * decay * scale)).toFloat()
        val imul = exp(-1.0 / (sr * 0.35)).toFloat()
        var a = 1f
        var idx = index.toFloat()
        val off = (sr * dur).toInt()
        val rmul = exp(-1.0 / (sr * 0.06)).toFloat()
        var r = 1f
        val g = gain * vel
        for (i in 0 until n) {
            val mod = Sine.at(pm) * (idx * vel + 0.25f)
            val v = (Sine.at(pc + mod) + 0.5f * Sine.at(pc2 + mod * 0.5f)) / 1.5f
            pc += ic; pc2 += ic2; pm += im
            a *= amul; idx *= imul
            if (i > off) r *= rmul
            m.add(start + i, v * a * r * g * edge(i, n, sr), pan, send)
        }
    }
}

/** Saw-based voices: warm pads, brass, bass. Detuned saws through a swept low-pass. */
class SawVoice(
    gain: Float,
    send: Float,
    private val voices: Int = 3,
    private val detuneCents: Double = 7.0,
    private val attack: Double = 0.02,
    private val decay: Double = 0.2,
    private val sustain: Float = 0.8f,
    private val release: Double = 0.2,
    /** Filter cutoff = note x [cutoffBase], plus [cutoffEnv] x note at the attack peak. */
    private val cutoffBase: Double = 3.0,
    private val cutoffEnv: Double = 0.0,
    private val cutoffMax: Double = 6000.0,
    private val q: Double = 0.8,
    /** Vibrato depth (fraction of the pitch) starting after 0.15 s. */
    private val vibrato: Double = 0.0,
    private val lfoRate: Double = 0.0,
) : Instrument(gain, send) {
    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val n = min((sr * (dur + release * 4)).toInt(), m.frames - start)
        if (n <= 0) return
        val ph = DoubleArray(voices) { it * 0.37 % 1.0 }
        val det = DoubleArray(voices) { v ->
            if (voices == 1) 1.0 else 2.0.pow(((v - (voices - 1) / 2.0) / ((voices - 1) / 2.0)) * detuneCents / 1200.0)
        }
        val filter = Svf(sr)
        val g = gain * vel / voices
        val atk = max(1, (sr * attack).toInt())
        val off = (sr * dur).toInt()
        val dmul = exp(-1.0 / (sr * decay)).toFloat()
        val rmul = exp(-1.0 / (sr * release)).toFloat()
        var env = 0f
        var level = 0f
        for (i in 0 until n) {
            val t = i.toDouble() / sr
            env = when {
                i < atk -> i / atk.toFloat()
                i < off -> sustain + (env - sustain) * dmul
                else -> env * rmul
            }
            if (i == off) level = env
            val vib = if (vibrato > 0 && t > 0.15) 1.0 + vibrato * StrictMathSin(2 * PI * 5.5 * t) else 1.0
            var s = 0.0
            for (v in 0 until voices) {
                val dt = freq * det[v] * vib / sr
                var p = ph[v] + dt
                if (p >= 1.0) p -= floor(p)
                ph[v] = p
                s += 2.0 * p - 1.0 - polyBlep(p, dt)
            }
            val lfo = if (lfoRate > 0) 1.0 + 0.25 * Sine.at(t * lfoRate) else 1.0
            val cutoff = (freq * (cutoffBase + cutoffEnv * env) * lfo).coerceAtMost(cutoffMax)
            val y = filter.process(s.toFloat(), cutoff, q)
            m.add(start + i, y * env * g * edge(i, n, sr), pan, send)
        }
    }

    companion object {
        fun pad(gain: Float = 0.35f, send: Float = 0.5f) = SawVoice(
            gain, send, voices = 3, detuneCents = 9.0, attack = 1.4, decay = 1.0, sustain = 0.85f, release = 1.4,
            cutoffBase = 2.2, cutoffEnv = 0.6, cutoffMax = 1600.0, q = 0.7, lfoRate = 0.15,
        )

        fun brass(gain: Float = 0.42f, send: Float = 0.25f) = SawVoice(
            gain, send, voices = 2, detuneCents = 6.0, attack = 0.045, decay = 0.25, sustain = 0.7f, release = 0.09,
            cutoffBase = 2.0, cutoffEnv = 5.0, cutoffMax = 5200.0, q = 0.9, vibrato = 0.004,
        )

        fun bass(gain: Float = 0.5f, send: Float = 0.05f) = SawVoice(
            gain, send, voices = 1, attack = 0.004, decay = 0.12, sustain = 0.5f, release = 0.05,
            cutoffBase = 2.0, cutoffEnv = 6.0, cutoffMax = 2200.0, q = 1.1,
        )

        /** Short funky chord stabs. */
        fun stab(gain: Float = 0.3f, send: Float = 0.2f) = SawVoice(
            gain, send, voices = 2, detuneCents = 10.0, attack = 0.003, decay = 0.09, sustain = 0.25f, release = 0.05,
            cutoffBase = 2.5, cutoffEnv = 9.0, cutoffMax = 6000.0, q = 1.6,
        )
    }
}

private fun StrictMathSin(x: Double) = StrictMath.sin(x)

/** Plucked string (Karplus-Strong), tuned with a fractional all-pass. */
class Pluck(gain: Float = 0.5f, send: Float = 0.15f, private val brightness: Float = 0.6f, private val sustain: Double = 0.996) :
    Instrument(gain, send) {
    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val period = sr / freq
        val len = floor(period - 0.5).toInt().coerceAtLeast(2)
        val d = (period - len - 0.5).coerceIn(0.01, 0.99)
        val c = ((1 - d) / (1 + d)).toFloat()
        val rng = Rng((freq * 1000).toInt() + start)
        val buf = FloatArray(len)
        var lp = 0f
        for (i in 0 until len) { lp += brightness * (rng.bi() - lp); buf[i] = lp }
        val n = min((sr * min(dur + 0.6, 4.0)).toInt(), m.frames - start)
        var idx = 0
        var prev = 0f
        var apX = 0f
        var apY = 0f
        val off = (sr * dur).toInt()
        val dmul = exp(-1.0 / (sr * 0.08)).toFloat()
        var damp = 1f
        val g = gain * vel
        for (i in 0 until n) {
            val cur = buf[idx]
            val avg = (cur + prev) * 0.5f * sustain.toFloat()
            prev = cur
            val y = c * avg + apX - c * apY
            apX = avg; apY = y
            buf[idx] = y
            if (++idx == len) idx = 0
            if (i > off) damp *= dmul
            m.add(start + i, cur * g * damp * edge(i, n, sr), pan, send)
        }
    }
}

/**
 * Pitch-gliding sine blips: water drops (an upward "plip") and bubble pops.
 * [rise] is how far the pitch climbs, [time] how long the blip lasts.
 */
class Blip(gain: Float, send: Float, private val rise: Double = 1.9, private val glide: Double = 0.035, private val time: Double = 0.07) :
    Instrument(gain, send) {
    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val n = min((sr * time * 5).toInt(), m.frames - start)
        if (n <= 0) return
        var p = 0.0
        val amul = exp(-1.0 / (sr * time)).toFloat()
        var a = 1f
        val g = gain * vel
        for (i in 0 until n) {
            val t = i.toDouble() / sr
            val f = freq * (1 + (rise - 1) * (1 - exp(-t / glide)))
            p += f / sr
            a *= amul
            m.add(start + i, Sine.at(p) * a * g * edge(i, n, sr), pan, send)
        }
    }

    companion object {
        fun drop(gain: Float = 0.45f, send: Float = 0.4f) = Blip(gain, send, rise = 2.1, glide = 0.03, time = 0.06)
        fun bubble(gain: Float = 0.4f, send: Float = 0.3f) = Blip(gain, send, rise = 1.6, glide = 0.012, time = 0.03)
    }
}

/** Whistle-like lead: a pure tone with gentle vibrato and a breath of noise. */
class Whistle(gain: Float = 0.3f, send: Float = 0.25f) : Instrument(gain, send) {
    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val n = min((sr * (dur + 0.06)).toInt(), m.frames - start)
        if (n <= 0) return
        var p = 0.0
        val rng = Rng(start)
        val noise = Svf(sr)
        val atk = (sr * 0.025).toInt()
        val off = (sr * dur).toInt()
        val g = gain * vel
        for (i in 0 until n) {
            val t = i.toDouble() / sr
            val vib = 1.0 + 0.011 * Sine.at(t * 6.0) * (t / 0.2).coerceAtMost(1.0)
            // A tiny scoop up into the note.
            val scoop = 1.0 - 0.03 * exp(-t / 0.02)
            p += freq * vib * scoop / sr
            val env = when { i < atk -> i / atk.toFloat(); i > off -> max(0f, 1f - (i - off) / (sr * 0.06f)); else -> 1f }
            noise.process(rng.bi(), freq, 6.0)
            val v = Sine.at(p) + 0.06f * noise.bandOut
            m.add(start + i, v * env * g * edge(i, n, sr), pan, send)
        }
    }
}

/** Squeaky rubber-toy voice: a nasal tone that bends up and back down in each note. */
class Squeak(gain: Float = 0.3f, send: Float = 0.15f) : Instrument(gain, send) {
    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val n = min((sr * (dur * 0.9 + 0.02)).toInt(), m.frames - start)
        if (n <= 0) return
        var p = 0.0
        val f1 = Svf(sr)
        val g = gain * vel
        for (i in 0 until n) {
            val x = i.toDouble() / n
            val bend = 1.0 + 0.16 * StrictMath.sin(PI * x) - 0.05 * x
            p += freq * bend / sr
            val raw = Sine.at(p) + 0.6f * Sine.at(p * 2) + 0.45f * Sine.at(p * 3) + 0.3f * Sine.at(p * 4)
            f1.process(raw, 2600.0, 3.0)
            val v = raw * 0.35f + f1.bandOut * 0.9f
            val env = (StrictMath.sin(PI * x).pow(0.35)).toFloat()
            m.add(start + i, v * env * g * edge(i, n, sr), pan, send)
        }
    }
}

/** Plain tones for alarms: a square-ish beep (odd harmonics), [bright] = how many. */
class Beep(gain: Float = 0.35f, send: Float = 0.08f, private val bright: Int = 4) : Instrument(gain, send) {
    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val n = min((sr * dur).toInt(), m.frames - start)
        if (n <= 0) return
        var p = 0.0
        val g = gain * vel
        val attack = (sr * 0.004).toInt()
        for (i in 0 until n) {
            var v = 0f
            for (h in 0 until bright) {
                val k = 2 * h + 1
                if (freq * k < sr * 0.45) v += Sine.at(p * k) / k
            }
            p += freq / sr
            val env = if (i < attack) i / attack.toFloat() else 1f
            val tail = ((n - i) / (sr * 0.006f)).coerceAtMost(1f)
            m.add(start + i, v * env * tail * g, pan, send)
        }
    }
}

/** Synthesized drums: kick, clap, shaker. */
class Drum(private val kind: Kind, gain: Float, send: Float = 0.08f) : Instrument(gain, send) {
    enum class Kind { KICK, CLAP, SHAKER, TOM }

    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val g = gain * vel
        val rng = Rng(start * 31 + kind.ordinal)
        when (kind) {
            Kind.KICK, Kind.TOM -> {
                val base = if (kind == Kind.KICK) 46.0 else freq
                val n = min((sr * 0.45).toInt(), m.frames - start)
                var p = 0.0
                for (i in 0 until n) {
                    val t = i.toDouble() / sr
                    val f = base + base * 2.6 * exp(-t / 0.028)
                    p += f / sr
                    val a = exp(-t / (if (kind == Kind.KICK) 0.22 else 0.18)).toFloat()
                    val click = if (i < sr * 0.003) rng.bi() * 0.3f * (1 - i / (sr * 0.003f)) else 0f
                    m.add(start + i, (Sine.at(p) * a + click) * g * edge(i, n, sr), pan, send)
                }
            }
            Kind.CLAP -> {
                val n = min((sr * 0.3).toInt(), m.frames - start)
                val f = Svf(sr)
                for (i in 0 until n) {
                    val t = i.toDouble() / sr
                    // Three quick hand slaps, then a short room tail.
                    var e = 0.0
                    for (k in 0..2) { val tk = t - k * 0.011; if (tk >= 0) e += exp(-tk / 0.004) }
                    e += 0.5 * exp(-(t - 0.022).coerceAtLeast(0.0) / 0.07) * (if (t > 0.022) 1 else 0)
                    f.process(rng.bi(), 1300.0, 1.4)
                    m.add(start + i, f.bandOut * e.toFloat() * 1.6f * g * edge(i, n, sr), pan, send)
                }
            }
            Kind.SHAKER -> {
                val n = min((sr * 0.09).toInt(), m.frames - start)
                val f = Svf(sr)
                for (i in 0 until n) {
                    val t = i.toDouble() / sr
                    val a = (if (t < 0.012) t / 0.012 else exp(-(t - 0.012) / 0.025)).toFloat()
                    f.process(rng.bi(), sr * 0.2, 0.8)
                    m.add(start + i, f.lastHigh * a * g * edge(i, n, sr), pan, send)
                }
            }
        }
    }
}
