package com.sulaymoniy.soalarm.sound.synth

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tanh

/*
 * SoAlarm's tiny synthesizer: DSP building blocks. Pure Kotlin (no Android), deterministic:
 * the same code always renders the same samples (a fixed sine table and a seeded generator).
 */

/** Sine from a fixed table; [phase] is in cycles. */
object Sine {
    private const val N = 4096
    private val table = FloatArray(N + 1) { StrictMath.sin(2.0 * PI * it / N).toFloat() }

    fun at(phase: Double): Float {
        val p = phase - floor(phase)
        val x = p * N
        val i = x.toInt()
        val f = (x - i).toFloat()
        return table[i] + (table[i + 1] - table[i]) * f
    }
}

/** Deterministic random numbers (xorshift32). */
class Rng(seed: Int) {
    private var s = if (seed == 0) 0x2545F491 else seed

    fun next(): Int {
        var x = s
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        s = x
        return x
    }

    /** -1..1 */
    fun bi(): Float = (next() and 0xFFFFFF) / 8388608f - 1f

    /** 0..1 */
    fun unit(): Float = (next() and 0xFFFFFF) / 16777216f
}

/** MIDI note number to Hz. */
fun hz(midi: Double): Double = 440.0 * 2.0.pow((midi - 69.0) / 12.0)

/** Band-limited sawtooth step (polyBLEP); [phase] in cycles 0..1, [dt] = freq / sampleRate. */
fun polyBlep(phase: Double, dt: Double): Double = when {
    phase < dt -> { val t = phase / dt; t + t - t * t - 1.0 }
    phase > 1.0 - dt -> { val t = (phase - 1.0) / dt; t * t + t + t + 1.0 }
    else -> 0.0
}

/** State-variable filter (trapezoidal, always stable while it sweeps). */
class Svf(private val sr: Int) {
    private var ic1 = 0.0
    private var ic2 = 0.0
    private var lastCutoff = -1.0
    private var lastQ = -1.0
    private var g = 0.0
    private var k = 0.0
    private var a1 = 0.0
    private var a2 = 0.0
    private var a3 = 0.0

    /** Returns the low-pass output; [bandOut] and [lastHigh] hold the other two. */
    fun process(x: Float, cutoff: Double, q: Double = 0.7): Float {
        val fc = cutoff.coerceIn(20.0, sr * 0.45)
        // Coefficients only change when the cutoff moves noticeably.
        if (kotlin.math.abs(fc - lastCutoff) > lastCutoff * 0.002 || q != lastQ) {
            lastCutoff = fc; lastQ = q
            g = kotlin.math.tan(PI * fc / sr)
            k = 1.0 / q
            a1 = 1.0 / (1.0 + g * (g + k))
            a2 = g * a1
            a3 = g * a2
        }
        val v3 = x - ic2
        val v1 = a1 * ic1 + a2 * v3
        val v2 = ic2 + a2 * ic1 + a3 * v3
        ic1 = 2 * v1 - ic1
        ic2 = 2 * v2 - ic2
        bandOut = v1.toFloat()
        lastHigh = (x - k * v1 - v2).toFloat()
        return v2.toFloat()
    }

    var lastHigh = 0f
        private set
    var bandOut = 0f
        private set
}

/**
 * A light stereo reverb (Freeverb-style: 4 damped combs + 2 all-passes per channel,
 * the right side slightly longer for width).
 */
class Reverb(sr: Int, private val room: Float = 0.78f, private val damp: Float = 0.35f) {
    private val scale = sr / 44100.0
    private fun len(n: Int) = (n * scale).toInt().coerceAtLeast(8)
    private val combL = intArrayOf(1116, 1277, 1422, 1557).map { Comb(len(it)) }
    private val combR = intArrayOf(1139, 1300, 1445, 1580).map { Comb(len(it)) }
    private val apL = intArrayOf(556, 341).map { AllPass(len(it)) }
    private val apR = intArrayOf(579, 364).map { AllPass(len(it)) }

    private inner class Comb(n: Int) {
        val buf = FloatArray(n)
        var i = 0
        var store = 0f
        fun process(x: Float): Float {
            val y = buf[i]
            store = y * (1 - damp) + store * damp
            buf[i] = x + store * room
            if (++i == buf.size) i = 0
            return y
        }
    }

    private class AllPass(n: Int) {
        val buf = FloatArray(n)
        var i = 0
        fun process(x: Float): Float {
            val b = buf[i]
            val y = b - x
            buf[i] = x + b * 0.5f
            if (++i == buf.size) i = 0
            return y
        }
    }

    /** Adds the reverb of [send] into [left] / [right] (same array twice for mono). */
    fun apply(send: FloatArray, left: FloatArray, right: FloatArray, wet: Float) {
        val stereo = left !== right
        for (n in send.indices) {
            val x = send[n] * 0.25f
            var l = 0f
            for (c in combL) l += c.process(x)
            for (a in apL) l = a.process(l)
            if (stereo) {
                var r = 0f
                for (c in combR) r += c.process(x)
                for (a in apR) r = a.process(r)
                left[n] += l * wet
                right[n] += r * wet
            } else {
                left[n] += l * wet
            }
        }
    }
}

/** Where notes are mixed: dry left/right (the same array when mono) and a reverb send. */
class Mix(val sr: Int, val frames: Int, val stereo: Boolean) {
    val left = FloatArray(frames)
    val right: FloatArray = if (stereo) FloatArray(frames) else left
    val send = FloatArray(frames)

    /** Adds one sample at frame [i] with equal-power [pan] (-1 left .. 1 right). */
    fun add(i: Int, v: Float, pan: Float, sendAmount: Float) {
        if (i < 0 || i >= frames) return
        if (stereo) {
            val a = (pan.coerceIn(-1f, 1f) + 1f) * 0.25f * PI.toFloat()
            left[i] += v * kotlin.math.cos(a) * 1.41f
            right[i] += v * kotlin.math.sin(a) * 1.41f
        } else {
            left[i] += v
        }
        send[i] += v * sendAmount
    }
}

/**
 * Loudness of each section, so sounds feel consistent: Calm quietest, Loud loudest. Loud sits
 * right at the limiter, so it's as loud as a phone speaker gets without distorting.
 */
enum class Loudness(val rmsDb: Double) {
    CALM(-24.0), NATURE(-21.5), DEFAULT(-19.0), CHEERFUL(-18.0), FUN(-18.0), MOTIVATION(-17.0), CLASSIC(-16.0), LOUD(-12.5),
}

object Master {
    /** -1 dBFS */
    const val PEAK = 0.891f

    /**
     * Seamless loop: everything that rings past the loop end (decays, reverb) is folded back
     * onto the start, so the end flows into the beginning with no click.
     */
    fun wrap(data: FloatArray, loop: Int): FloatArray {
        val out = data.copyOf(loop)
        var i = loop
        while (i < data.size) {
            out[(i - loop) % loop] += data[i]
            i++
        }
        return out
    }

    fun rms(vararg ch: FloatArray): Double {
        var s = 0.0
        var n = 0
        for (c in ch) { for (v in c) s += v * v; n += c.size }
        return sqrt(s / n.coerceAtLeast(1))
    }

    /** Brings the sound to the section's loudness, soft-limits peaks and keeps them at or under -1 dBFS. */
    fun finish(loudness: Loudness, vararg ch: FloatArray) {
        val target = 10.0.pow(loudness.rmsDb / 20.0)
        val gain = (target / rms(*ch).coerceAtLeast(1e-9)).toFloat()
        var peak = 0f
        for (c in ch) for (i in c.indices) {
            val x = c[i] * gain
            c[i] = softLimit(x)
            peak = maxOf(peak, abs(c[i]))
        }
        if (peak > PEAK) {
            val k = PEAK / peak
            for (c in ch) for (i in c.indices) c[i] *= k
        }
    }

    private const val KNEE = 0.6f

    /** Linear below the knee, a smooth curve above it that never passes 0.95. */
    fun softLimit(x: Float): Float {
        val a = abs(x)
        if (a <= KNEE) return x
        val y = KNEE + (0.95f - KNEE) * tanh((a - KNEE) / (0.95f - KNEE))
        return if (x < 0) -y else y
    }

    /** Gentle one-pole low-pass over a whole channel. */
    fun lowPass(c: FloatArray, sr: Int, cutoff: Double) {
        val a = (1.0 - exp(-2.0 * PI * cutoff / sr)).toFloat()
        var y = c.lastOrNull() ?: 0f
        // Two passes so the loop's start already knows its end (keeps the seam smooth).
        repeat(2) { for (i in c.indices) { y += a * (c[i] - y); if (it == 1) c[i] = y } }
    }
}
