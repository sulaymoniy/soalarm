package com.sulaymoniy.soalarm.sound.synth

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/*
 * More instruments for the Classic and Nature sections, still all synthesized: no recordings.
 */

/**
 * The old twin-bell alarm clock: a hammer hitting two small bells [rate] times a second for as
 * long as the note lasts. Bell partials are inharmonic, so it rings like metal, not like a beep.
 */
class Ringer(gain: Float = 0.3f, send: Float = 0.12f, private val rate: Double = 18.0, private val twin: Double = 1.19) :
    Instrument(gain, send) {
    private val ratios = doubleArrayOf(1.0, 2.32, 4.25, 6.63)
    private val amps = floatArrayOf(1f, 0.55f, 0.35f, 0.18f)

    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val n = min((sr * (dur + 0.35)).toInt(), m.frames - start)
        if (n <= 0) return
        val off = (sr * dur).toInt()
        val period = sr / rate
        val g = gain * vel
        val pa = DoubleArray(4)
        val pb = DoubleArray(4)
        var ea = 0f
        var eb = 0f
        val decay = exp(-1.0 / (sr * 0.09)).toFloat()
        var nextHit = 0.0
        var hit = 0
        for (i in 0 until n) {
            if (i >= nextHit && i < off) {
                if (hit % 2 == 0) ea = 1f else eb = 1f
                hit++
                nextHit += period
            }
            var v = 0f
            for (k in 0 until 4) {
                pa[k] += freq * ratios[k] / sr
                pb[k] += freq * twin * ratios[k] / sr
                if (freq * twin * ratios[k] < sr * 0.45) v += amps[k] * (Sine.at(pa[k]) * ea + Sine.at(pb[k]) * eb)
            }
            ea *= decay
            eb *= decay
            m.add(start + i, v * 0.5f * g * edge(i, n, sr), pan, send)
        }
    }
}

/** A bedside buzzer: a buzzy square-ish tone, a little rough, steady while held. */
class Buzzer(gain: Float = 0.3f, send: Float = 0.05f, private val rough: Float = 0.25f) : Instrument(gain, send) {
    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val n = min((sr * (dur + 0.01)).toInt(), m.frames - start)
        if (n <= 0) return
        var p = 0.0
        val g = gain * vel
        for (i in 0 until n) {
            p += freq / sr
            var v = 0f
            var k = 1
            while (k <= 9 && freq * k < sr * 0.45) { v += Sine.at(p * k) / k; k += 2 }
            // A 50 Hz-ish rattle on top, like the metal reed of a cheap buzzer.
            v *= 1f - rough + rough * Sine.at(p * 0.125).let { it * it }
            m.add(start + i, v * g * edge(i, n, sr), pan, send)
        }
    }
}

/** A clock's tick: a short wooden click with a tiny pitch, [freq] sets how bright. */
class Tick(gain: Float = 0.3f, send: Float = 0.2f) : Instrument(gain, send) {
    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val n = min((sr * 0.05).toInt(), m.frames - start)
        if (n <= 0) return
        val rng = Rng(start * 7 + 3)
        val f = Svf(sr)
        var p = 0.0
        val g = gain * vel
        for (i in 0 until n) {
            val t = i.toDouble() / sr
            p += freq / sr
            f.process(rng.bi(), freq * 1.5, 2.5)
            val a = exp(-t / 0.006).toFloat()
            m.add(start + i, (f.bandOut * 1.4f + Sine.at(p) * 0.6f) * a * g * edge(i, n, sr), pan, send)
        }
    }
}

/**
 * A songbird's note: a pure tone that sweeps from [from] to [to] times the pitch over the note,
 * with an optional fast warble ([trill] Hz). Short notes chirp, long ones whistle.
 */
class Chirp(
    gain: Float = 0.25f,
    send: Float = 0.35f,
    private val from: Double = 0.85,
    private val to: Double = 1.15,
    private val trill: Double = 0.0,
    private val curve: Double = 1.0,
) : Instrument(gain, send) {
    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val n = min((sr * dur).toInt(), m.frames - start)
        if (n <= 4) return
        var p = 0.0
        val g = gain * vel
        for (i in 0 until n) {
            val x = i.toDouble() / n
            val f = freq * (from + (to - from) * x.pow(curve))
            val warble = if (trill > 0) 1.0 + 0.04 * sin(2 * PI * trill * i / sr) else 1.0
            p += f * warble / sr
            val env = sin(PI * x).pow(0.6).toFloat()
            m.add(start + i, (Sine.at(p) + 0.08f * Sine.at(p * 2)) * env * g, pan, send)
        }
    }
}

/** An owl's soft hoot: a low breathy tone that swells and sags a little. Bubo's own voice. */
class Hoot(gain: Float = 0.35f, send: Float = 0.45f) : Instrument(gain, send) {
    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val n = min((sr * dur).toInt(), m.frames - start)
        if (n <= 4) return
        var p = 0.0
        val rng = Rng(start + 11)
        val f = Svf(sr)
        val g = gain * vel
        for (i in 0 until n) {
            val x = i.toDouble() / n
            p += freq * (1.0 + 0.04 * sin(PI * x) - 0.05 * x) / sr
            f.process(rng.bi(), freq * 2, 4.0)
            val env = sin(PI * x.pow(0.7)).pow(1.4).toFloat()
            m.add(start + i, (Sine.at(p) + 0.15f * Sine.at(p * 2) + 0.12f * f.bandOut) * env * g, pan, send)
        }
    }
}

/** A cricket's chirp: a few very fast pulses of a high tone. */
class Cricket(gain: Float = 0.12f, send: Float = 0.3f, private val pulses: Int = 4) : Instrument(gain, send) {
    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val pulse = (sr * 0.018).toInt()
        val gap = (sr * 0.012).toInt()
        val n = min(pulses * (pulse + gap), m.frames - start)
        var p = 0.0
        val g = gain * vel
        for (i in 0 until n) {
            p += freq / sr
            val k = i % (pulse + gap)
            if (k >= pulse) continue
            val env = sin(PI * k / pulse).toFloat()
            m.add(start + i, Sine.at(p) * env * g, pan, send)
        }
    }
}

/** A frog's croak: a buzzy low pulse train through a nasal formant. */
class Croak(gain: Float = 0.3f, send: Float = 0.2f) : Instrument(gain, send) {
    override fun play(m: Mix, start: Int, freq: Double, dur: Double, vel: Float, pan: Float) {
        val sr = m.sr
        val n = min((sr * dur).toInt(), m.frames - start)
        if (n <= 4) return
        val f = Svf(sr)
        val soft = Svf(sr)
        var p = 0.0
        val g = gain * vel
        for (i in 0 until n) {
            val x = i.toDouble() / n
            p += freq * (1.0 - 0.1 * x) / sr
            // Odd harmonics up to ~2 kHz only (no raw saw edges, so no harsh fizz on top).
            var buzz = 0f
            var k = 1
            while (k <= 15 && freq * k < 2200) { buzz += Sine.at(p * k) / k; k += 2 }
            val y = f.process(buzz, 700.0, 2.5)
            val out = soft.process(f.bandOut * 1.3f + y * 0.4f, 1400.0, 0.7)
            val env = sin(PI * x).pow(0.5).toFloat() * (0.6f + 0.4f * Sine.at(i * 30.0 / sr))
            m.add(start + i, out * env * g, pan, send)
        }
    }
}

// ---- Beds: textures that fill the whole loop ----------------------------------------------------

/** 0..1 swelling [cycles] whole times per loop, so the bed joins itself at the seam. */
private fun Score.swell(i: Int, cycles: Int, phase: Double = 0.0) =
    0.5 - 0.5 * cos(2 * PI * (cycles * i.toDouble() / loopFrames + phase))

/** Wind: filtered noise whose colour and level breathe [cycles] times per loop. */
fun Score.wind(level: Float, cycles: Int = 3, seed: Int = 1, low: Double = 300.0, high: Double = 1400.0, pan: Float = 0f) {
    val rng = Rng(seed)
    val f = Svf(sr)
    for (i in 0 until loopFrames) {
        val s = swell(i, cycles) * 0.7 + swell(i, cycles * 2 + 1, 0.3) * 0.3
        f.process(rng.bi(), low + (high - low) * s, 1.6)
        mix.add(i, f.bandOut * level * (0.35f + 0.65f * s.toFloat()), pan, 0.2f)
    }
}

/** Sea waves: a roar that rises as each wave breaks and hisses back out, [waves] per loop. */
fun Score.waves(level: Float, waves: Int = 4, seed: Int = 2) {
    val rng = Rng(seed)
    val f = Svf(sr)
    val per = loopFrames / waves.toDouble()
    for (i in 0 until loopFrames) {
        val x = (i % per) / per
        val env = (if (x < 0.35) (x / 0.35).pow(2.0) else exp(-(x - 0.35) * 4.5)).toFloat()
        val wrapTail = exp(-(x + 0.65) * 4.5).toFloat() // the last wave's tail at the start
        val e = env + wrapTail
        // Mostly the low roar; the hiss only opens up a little as the wave breaks.
        val lo = f.process(rng.bi(), 250.0 + 1700.0 * e, 0.7)
        mix.add(i, (lo * 0.8f + f.bandOut * 0.35f) * e * level, 0f, 0.25f)
    }
}

/** A brook: a steady bright murmur with little bubbles, [bubbles] per second. */
fun Score.brook(level: Float, bubbles: Double = 7.0, seed: Int = 3, pan: Float = 0f) {
    val rng = Rng(seed)
    val f = Svf(sr)
    for (i in 0 until loopFrames) {
        f.process(rng.bi(), 1800.0 + 500.0 * swell(i, 5), 1.0)
        mix.add(i, f.bandOut * level * 0.5f, pan, 0.2f)
    }
    val drop = Blip.bubble(gain = level * 2.2f, send = 0.3f)
    val r2 = Rng(seed + 100)
    var t = 0.0
    while (t < loopBeats) {
        note(drop, t, 74 + (r2.unit() * 14).toInt(), 0.1, 0.4f + 0.5f * r2.unit(), r2.bi() * 0.6f)
        t += (0.3 + r2.unit() * 1.4) * bpm / 60.0 / bubbles
    }
}

/** Rain: a soft hiss plus drops landing at random, [perSecond] of them. */
fun Score.rain(level: Float, perSecond: Double = 18.0, seed: Int = 4) {
    val rng = Rng(seed)
    val f = Svf(sr)
    for (i in 0 until loopFrames) {
        f.process(rng.bi(), 5000.0, 0.6)
        mix.add(i, f.bandOut * level * 0.3f, 0f, 0.3f)
    }
    val drop = Blip.drop(gain = level * 1.4f, send = 0.35f)
    val r2 = Rng(seed + 50)
    val step = bpm / 60.0 / perSecond
    var t = 0.0
    while (t < loopBeats) {
        note(drop, t, 84 + (r2.unit() * 18).toInt(), 0.05, 0.2f + 0.6f * r2.unit(), r2.bi() * 0.8f)
        t += step * (0.3 + 1.4 * r2.unit())
    }
}
