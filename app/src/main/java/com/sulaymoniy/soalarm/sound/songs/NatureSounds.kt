package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Chirp
import com.sulaymoniy.soalarm.sound.synth.Cricket
import com.sulaymoniy.soalarm.sound.synth.Croak
import com.sulaymoniy.soalarm.sound.synth.Hoot
import com.sulaymoniy.soalarm.sound.synth.Rng
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.Struck
import com.sulaymoniy.soalarm.sound.synth.brook
import com.sulaymoniy.soalarm.sound.synth.bubo
import com.sulaymoniy.soalarm.sound.synth.rain
import com.sulaymoniy.soalarm.sound.synth.waves
import com.sulaymoniy.soalarm.sound.synth.wind

/*
 * Nature: outdoor mornings, every bird, wave and raindrop synthesized (no recordings), with a
 * fixed random seed so each sound is the same every time. At 60 bpm one beat is one second.
 */

/** A bird phrase: [notes] (MIDI, 0 = a gap) of [len] beats each, starting at [t]. */
private fun Score.phrase(bird: Chirp, t: Double, notes: IntArray, len: Double, vel: Float, pan: Float) {
    for ((i, n) in notes.withIndex()) if (n > 0) note(bird, t + i * len, n, len * 0.85, vel, pan)
}

/** "Forest Morning": light wind in the leaves, two kinds of songbird, a kalimba far away. */
object ForestMorning : Song("forest_morning", Section.NATURE) {
    override val version = 1
    override val bpm = 60.0
    override val bars = 8
    override val reverb = 0.35f

    private val tit = Chirp(gain = 0.3f, from = 0.9, to = 1.25)
    private val thrush = Chirp(gain = 0.28f, from = 1.05, to = 0.85, curve = 0.6)
    private val kalimba = Struck.kalimba(gain = 0.35f, send = 0.5f)

    override fun Score.compose() {
        wind(0.035f, cycles = 2, seed = 21)
        val r = Rng(5)
        var t = 0.3
        while (t < loopBeats - 1) {
            if (r.unit() < 0.55f) phrase(tit, t, intArrayOf(96, 96, 0, 100, 98), 0.11, 0.7f + 0.3f * r.unit(), -0.5f)
            else phrase(thrush, t, intArrayOf(88, 91, 93, 0, 91, 86), 0.16, 0.7f, 0.45f)
            t += 1.6 + r.unit() * 1.8
        }
        bubo(kalimba, 24.0, 79, unit = 0.4, vel = 0.55f, pan = 0.2f)
    }
}

/** "Owl at Dawn": Bubo himself hoots the motif, a second owl answers from far off, crickets fade. */
object OwlDawn : Song("owl_dawn", Section.NATURE) {
    override val version = 1
    override val bpm = 60.0
    override val bars = 8
    override val reverb = 0.5f

    private val owl = Hoot(gain = 0.55f)
    private val far = Hoot(gain = 0.3f, send = 0.7f)
    private val cricket = Cricket(gain = 0.08f)

    override fun Score.compose() {
        wind(0.03f, cycles = 1, seed = 9, low = 200.0, high = 700.0)
        for (k in 0 until 4) {
            bubo(owl, k * 8.0, 67, unit = 0.38, vel = 0.9f, pan = -0.2f, legato = 0.8)
            bubo(far, k * 8.0 + 4.0, 62, unit = 0.42, vel = 0.7f, pan = 0.6f, legato = 0.8)
        }
        for (k in 0 until 40) note(cricket, k * 0.8, 105, 0.1, if (k < 20) 0.8f else 0.5f, if (k % 2 == 0) 0.5f else -0.5f)
    }
}

/** "Sea Shore": waves rolling in and hissing out, gulls overhead, a wind chime on the porch. */
object SeaShore : Song("sea_shore", Section.NATURE) {
    override val version = 1
    override val bpm = 60.0
    override val bars = 8
    override val reverb = 0.3f

    private val gull = Chirp(gain = 0.25f, send = 0.45f, from = 1.25, to = 0.8, curve = 0.5)
    private val chime = Struck.chime(gain = 0.18f)

    override fun Score.compose() {
        waves(0.4f, waves = 4, seed = 31)
        for ((t, p) in listOf(2.0 to 0.5f, 11.5 to -0.4f, 19.0 to 0.2f, 27.5 to -0.6f)) {
            for (k in 0 until 3) note(gull, t + k * 0.42, 86 - k, 0.36, 0.8f - k * 0.1f, p)
        }
        val notes = intArrayOf(84, 88, 91, 86, 93, 89)
        for ((i, t) in doubleArrayOf(5.0, 5.4, 13.2, 21.0, 21.3, 29.6).withIndex()) note(chime, t, notes[i], 2.0, 0.6f)
    }
}

/** "Mountain Brook": cold clear water over stones, and a wren trilling above it. */
object MountainBrook : Song("mountain_brook", Section.NATURE) {
    override val version = 1
    override val bpm = 60.0
    override val bars = 8
    override val reverb = 0.25f

    private val wren = Chirp(gain = 0.24f, from = 0.95, to = 1.05, trill = 34.0)
    private val wrenTop = Chirp(gain = 0.22f, from = 1.2, to = 0.9)

    override fun Score.compose() {
        brook(0.16f, bubbles = 6.0, seed = 41)
        for (t in doubleArrayOf(1.5, 9.0, 16.5, 24.0)) {
            note(wren, t, 98, 0.9, 0.8f, 0.4f)
            phrase(wrenTop, t + 1.0, intArrayOf(101, 99, 97, 0, 101, 101), 0.09, 0.75f, 0.4f)
        }
    }
}

/** "Spring Rain": soft steady rain and a slow marimba tune, each note like a bigger drop. */
object SpringRain : Song("spring_rain", Section.NATURE) {
    override val version = 1
    override val bpm = 70.0
    override val bars = 9
    override val transpose = -3
    override val reverb = 0.45f

    private val marimba = Struck.marimba(gain = 0.4f, send = 0.45f)

    // Quarter notes (unit = 1 beat), pentatonic, lots of space.
    private const val TUNE =
        "e5.2 g5.2 | a5.4 | g5 e5 d5.2 | e5.4 | c6.2 a5.2 | g5.3 e5 | d5.2 c5.2 | r.4 | r.4"

    override fun Score.compose() {
        rain(0.12f, perSecond = 16.0, seed = 51)
        play(marimba, TUNE, 0.0, unit = 1.0, vel = 0.65f)
        bubo(marimba, 28.0, 72, unit = 0.5, vel = 0.55f)
    }
}

/** "Summer Night": crickets in pairs, frogs calling across a pond, and the first bird at the end. */
object SummerNight : Song("summer_night", Section.NATURE) {
    override val version = 1
    override val bpm = 90.0
    override val bars = 12
    override val reverb = 0.35f

    private val cricket = Cricket(gain = 0.12f, pulses = 3)
    private val frog = Croak(gain = 0.35f)
    private val farFrog = Croak(gain = 0.22f, send = 0.5f)
    private val bird = Chirp(gain = 0.26f, from = 0.9, to = 1.2)

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            for (k in 0..3) note(cricket, b * bar + k, 104, 0.1, 0.8f, -0.4f)
            for (k in 0..3) note(cricket, b * bar + k + 0.5, 103, 0.1, 0.6f, 0.5f)
            if (b % 2 == 0) { note(frog, b * bar, 50, 0.7, 0.9f, -0.2f); note(frog, b * bar + 1, 50, 0.5, 0.8f, -0.2f) }
            else note(farFrog, b * bar + 2, 46, 0.9, 0.8f, 0.6f)
        }
        for (t in doubleArrayOf(38.0, 41.0, 44.0)) phrase(bird, t, intArrayOf(93, 96, 0, 98), 0.18, 0.8f, 0.3f)
    }
}

/** "Skylark": a bright, endless rush of high song over the fields. */
object Skylark : Song("skylark", Section.NATURE) {
    override val version = 1
    override val bpm = 60.0
    override val bars = 8
    override val reverb = 0.3f

    private val lark = Chirp(gain = 0.22f, from = 0.92, to = 1.12)
    private val trill = Chirp(gain = 0.18f, from = 1.0, to = 1.0, trill = 40.0)

    override fun Score.compose() {
        wind(0.035f, cycles = 2, seed = 61, low = 500.0, high = 1800.0)
        val r = Rng(17)
        var t = 0.0
        while (t < loopBeats - 0.5) {
            // Bursts of 4-9 quick notes, then a held trill or a short gap.
            val n = 4 + (r.unit() * 6).toInt()
            for (k in 0 until n) note(lark, t + k * 0.08, 96 + (r.unit() * 9).toInt(), 0.07, 0.6f + 0.4f * r.unit(), 0.2f)
            t += n * 0.08
            if (r.unit() < 0.4f) { note(trill, t, 99, 0.5, 0.7f, 0.2f); t += 0.55 } else t += 0.25 + r.unit() * 0.4
        }
    }
}

/** "Windy Hills": gusts over open grass and a wind chime that rings when the gust is strongest. */
object WindyHills : Song("windy_hills", Section.NATURE) {
    override val version = 1
    override val bpm = 60.0
    override val bars = 8
    override val reverb = 0.4f

    private val chime = Struck.chime(gain = 0.26f)
    private val PENTA = intArrayOf(79, 81, 84, 86, 88, 91, 93)

    override fun Score.compose() {
        wind(0.13f, cycles = 3, seed = 71)
        val r = Rng(23)
        // Three gusts per loop peak at 1/6, 3/6, 5/6 of it: the chime rings around each peak.
        for (g in 0 until 3) {
            val peak = loopBeats * (2 * g + 1) / 6.0
            for (k in 0 until 7) {
                val t = peak - 2.0 + r.unit() * 4.0
                note(chime, t, PENTA[(r.unit() * PENTA.size).toInt()], 2.5, 0.4f + 0.5f * r.unit(), r.bi() * 0.6f)
            }
        }
    }
}
