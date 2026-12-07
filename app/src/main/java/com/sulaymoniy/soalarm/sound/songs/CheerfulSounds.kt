package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Blip
import com.sulaymoniy.soalarm.sound.synth.Drum
import com.sulaymoniy.soalarm.sound.synth.FmKeys
import com.sulaymoniy.soalarm.sound.synth.Pluck
import com.sulaymoniy.soalarm.sound.synth.SawVoice
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.Struck
import com.sulaymoniy.soalarm.sound.synth.Whistle
import com.sulaymoniy.soalarm.sound.synth.bubo

/*
 * Cheerful: sunny, bouncy tunes that make getting up feel like a good idea. All original
 * melodies; each one ends its loop with Bubo's motif in its own rhythm.
 */

/** "Sunshine Skip": a swung marimba tune that skips along over bass and claps. */
object SunshineSkip : Song("sunshine_skip", Section.CHEERFUL) {
    override val version = 1
    override val bpm = 132.0
    override val bars = 16
    override val transpose = 4 // E major
    override val reverb = 0.2f

    private val lead = Struck.marimba(gain = 0.55f, send = 0.18f)
    private val bass = Pluck(gain = 0.45f, send = 0.08f, brightness = 0.35f)
    private val clap = Drum(Drum.Kind.CLAP, gain = 0.4f, send = 0.12f)
    private val shaker = Drum(Drum.Kind.SHAKER, gain = 0.2f)

    private val CHORDS = listOf("C", "Am", "F", "G", "C", "F", "Dm", "C")

    // Triplet units (a third of a beat): ".2 .1" is a long-short swung pair.
    private const val A = "e5.2 g5 c6.3 g5.2 e5 g5.3 | a5.2 g5 e5.3 d5.6 | f5.2 a5 c6.3 a5.2 f5 a5.3 | g5.2 f5 d5.3 b4.6"
    private const val B = "e5.2 g5 c6.3 d6.2 c6 b5.3 | a5.2 c6 a5.3 g5.6 | f5.2 e5 d5.3 g5.2 f5 d5.3 | c5.3 e5.3 c5.6"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        val third = 1.0 / 3
        play(lead, "$A | $B", 0.0, unit = third, vel = 0.8f)
        play(lead, A, 8 * bar, unit = third, vel = 0.85f)
        play(lead, "e5.2 g5 c6.3 d6.2 c6 b5.3 | a5.2 c6 a5.3 g5.6", 12 * bar, unit = third, vel = 0.85f)
        bubo(lead, 14 * bar, 84, unit = 2 * third, vel = 0.9f)
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b % 8], 2)
            for (k in 0..3) note(bass, b * bar + k, if (k % 2 == 0) ch[0] else ch[2], 0.9, 0.8f)
            hit(clap, b * bar + 1, 0.7f); hit(clap, b * bar + 3, 0.75f)
            for (k in 0..3) { hit(shaker, b * bar + k, 0.6f, 0.3f); hit(shaker, b * bar + k + 2 * third, 0.4f, 0.3f) }
        }
    }
}

/** "Happy Toast": island-style strums on a plucked guitar and a kalimba tune on top. */
object HappyToast : Song("happy_toast", Section.CHEERFUL) {
    override val version = 1
    override val bpm = 108.0
    override val bars = 14
    override val transpose = 2 // D major
    override val reverb = 0.2f

    private val guitar = Pluck(gain = 0.32f, send = 0.15f, brightness = 0.7f)
    private val lead = Struck.kalimba(gain = 0.6f, send = 0.2f)
    private val clap = Drum(Drum.Kind.CLAP, gain = 0.35f)

    private val CHORDS = listOf("C", "F", "G", "F")
    private const val TUNE = "e5.2 e5 g5.3 e5 c5 | f5.2 a5.2 g5.4 | e5.2 e5 g5.3 c6 b5 | a5.2 g5.2 f5.4"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (k in 0 until 3) play(lead, TUNE, k * 4 * bar, vel = 0.75f + k * 0.05f)
        bubo(lead, 12 * bar, 84, vel = 0.9f)
        play(lead, "c6.4 r.4", 13 * bar)
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b % 4], 4)
            // Down, down-up, up: a quick strum is the chord's notes 15 ms apart.
            for (s in doubleArrayOf(0.0, 1.5, 2.0, 3.0)) for ((i, n) in ch.withIndex()) note(guitar, b * bar + s + i * 0.03, n - 12, 0.5, 0.7f, -0.2f)
            hit(clap, b * bar + 1.5, 0.6f); hit(clap, b * bar + 3, 0.7f)
        }
    }
}

/** "Balloon Day": a kalimba that jumps octaves like a bouncing balloon, with bubbles popping. */
object BalloonDay : Song("balloon_day", Section.CHEERFUL) {
    override val version = 1
    override val bpm = 124.0
    override val bars = 16
    override val transpose = 5 // F major
    override val reverb = 0.25f

    private val lead = Struck.kalimba(gain = 0.55f)
    private val bell = Struck.bell(gain = 0.2f, send = 0.4f)
    private val pops = Blip.bubble(gain = 0.3f)
    private val bass = Pluck(gain = 0.4f, send = 0.08f, brightness = 0.3f)

    private val CHORDS = listOf("C", "G", "Am", "F", "C", "G", "Am", "F")
    private const val TUNE =
        "c5 c6 g5 e5 c5 c6 g5.2 | b4 b5 g5 d5 b4 g5 d5.2 | a4 a5 e5 c5 a4 e5 c6.2 | f5 a5 c6 a5 f5.4 | " +
            "e5 g5 c6 e6 d6.2 c6.2 | b5 g5 d5 g5 b5.4 | c6 a5 e5 a5 c6.2 e6.2"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (half in 0..1) {
            val s = half * 8 * bar
            play(lead, TUNE, s, vel = 0.8f)
            if (half == 1) play(bell, TUNE, s, vel = 0.6f, octave = 1)
            bubo(lead, s + 7 * bar, 77, vel = 0.9f)
        }
        for (b in 0 until bars) {
            note(bass, b * bar, Chord.root(CHORDS[b % 8], 2), 1.8, 0.85f)
            note(bass, b * bar + 2, Chord.root(CHORDS[b % 8], 2) + 7, 1.8, 0.7f)
            for (k in 0..3) note(pops, b * bar + k + 0.5, 79 + (k * 5 + b * 3) % 12, 0.2, 0.5f, if (k % 2 == 0) 0.5f else -0.5f)
        }
    }
}

/** "Lemonade": a sunny 3-3-2 calypso rhythm with a pan-like keyboard and a whistled tune. */
object Lemonade : Song("lemonade", Section.CHEERFUL) {
    override val version = 1
    override val bpm = 112.0
    override val bars = 14
    override val transpose = -5 // G major
    override val reverb = 0.22f

    private val pan = FmKeys(gain = 0.4f, send = 0.2f, ratio = 3.5, index = 1.2, decay = 0.6)
    private val whistle = Whistle(gain = 0.34f)
    private val bass = SawVoice.bass(gain = 0.4f)
    private val shaker = Drum(Drum.Kind.SHAKER, gain = 0.25f)

    private val CHORDS = listOf("C", "C", "Am", "G", "C", "Em", "G", "C")
    private const val TUNE = "g5.3 e5.3 c5.2 | d5.3 e5.3 g5.2 | a5.3 g5.3 e5.2 | d5.8 | g5.3 e5.3 c6.2 | b5.3 a5.3 g5.2 | f5.3 d5.3 b4.2 | c5.8"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        play(whistle, TUNE, 0.0, vel = 0.8f)
        play(whistle, TUNE.substringBefore(" | g5.3 e5.3 c6.2"), 8 * bar, vel = 0.85f, octave = 1)
        bubo(whistle, 12 * bar, 72, vel = 0.9f)
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b % 8], 4)
            for (s in doubleArrayOf(0.0, 1.5, 3.0)) for (n in ch) note(pan, b * bar + s, n, 0.6, 0.6f, 0.25f)
            note(bass, b * bar, ch[0] - 24, 1.2, 0.85f); note(bass, b * bar + 1.5, ch[2] - 24, 1.2, 0.7f); note(bass, b * bar + 3, ch[0] - 12, 0.9, 0.7f)
            for (k in 0..7) hit(shaker, b * bar + k * 0.5, if (k % 3 == 0) 0.7f else 0.4f, -0.3f)
        }
    }
}

/** "Hop Scotch": a quick 6/8 jig, whistled, with a hopping bass and a little drum. */
object HopScotch : Song("hop_scotch", Section.CHEERFUL) {
    override val version = 1
    override val bpm = 264.0 // eighth notes; two dotted-quarter "hops" a bar
    override val bars = 22
    override val beatsPerBar = 6
    override val transpose = 2 // D major
    override val reverb = 0.2f

    private val whistle = Whistle(gain = 0.36f)
    private val bass = Pluck(gain = 0.45f, send = 0.08f, brightness = 0.4f)
    private val tom = Drum(Drum.Kind.TOM, gain = 0.4f)
    private val shaker = Drum(Drum.Kind.SHAKER, gain = 0.18f)

    private val CHORDS = listOf("C", "F", "G", "C", "C", "F", "Dm", "C")
    private const val A = "c5 e5 g5 c6 g5 e5 | f5 a5 c6 a5 f5 a5 | g5 b5 d6 b5 g5 b5 | c6.3 g5.3"
    private const val B = "e5 g5 c6 e6 d6 c6 | a5 c6 a5 f5.3 | d5 f5 a5 g5 f5 d5 | c5.6"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        play(whistle, "$A | $B | $A | $B | $B", 0.0, unit = 1.0, vel = 0.8f)
        bubo(whistle, 20 * bar, 84, unit = 1.0, vel = 0.9f)
        play(whistle, "c6.3 r.3", 21 * bar, unit = 1.0)
        for (b in 0 until bars) {
            val root = Chord.root(CHORDS[b % 8], 2)
            note(bass, b * bar, root, 2.5, 0.85f); note(bass, b * bar + 3, root + 7, 2.5, 0.7f)
            hit(tom, b * bar, 0.7f, freq = 110.0)
            for (k in 0..5) hit(shaker, b * bar + k, if (k % 3 == 0) 0.7f else 0.4f)
        }
    }
}

/** "Good Vibes": a relaxed one-drop groove, offbeat chops, a bell-like keyboard melody. */
object GoodVibes : Song("good_vibes", Section.CHEERFUL) {
    override val version = 1
    override val bpm = 100.0
    override val bars = 13
    override val reverb = 0.25f

    private val chop = SawVoice.stab(gain = 0.26f)
    private val keys = FmKeys(gain = 0.42f, send = 0.25f, ratio = 2.0, index = 1.4, decay = 0.9)
    private val bass = SawVoice.bass(gain = 0.5f)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.6f)
    private val clap = Drum(Drum.Kind.CLAP, gain = 0.4f)

    private val CHORDS = listOf("Am7", "D9")
    private const val TUNE = "r.2 e5 g5 a5.2 g5 e5 | d5.2 f#5 a5.4 r | r.2 e5 g5 a5.2 c6 b5 | a5.4 r.4"
    private const val BASS = "a2.3 a2 c3.2 e3.2 | d3.3 d3 f#3.2 a3.2"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (k in 0 until 3) play(keys, TUNE, k * 4 * bar, vel = 0.8f)
        bubo(keys, 12 * bar, 81, vel = 0.9f, steps = intArrayOf(-5, 0, 3, 2))
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b % 2], 4)
            for (k in 0..3) for (n in ch) note(chop, b * bar + k + 0.5, n - 12, 0.2, 0.7f, 0.3f)
            hit(kick, b * bar + 2, 0.85f); hit(clap, b * bar + 2, 0.6f)
        }
        // Two-bar bass line; the odd last bar gets only its first half, so nothing spills over the loop.
        for (b in 0 until bars step 2) play(bass, if (b + 1 < bars) BASS else BASS.substringBefore(" |"), b * bar, vel = 0.85f)
    }
}

/** "Picnic": a quick oom-pah-pah waltz with a whistled tune. */
object Picnic : Song("picnic", Section.CHEERFUL) {
    override val version = 1
    override val bpm = 168.0
    override val bars = 28
    override val beatsPerBar = 3
    override val transpose = 5 // F major
    override val reverb = 0.2f

    private val whistle = Whistle(gain = 0.34f)
    private val oom = Pluck(gain = 0.45f, send = 0.06f, brightness = 0.35f)
    private val pah = Struck.marimba(gain = 0.3f, send = 0.12f)

    private val CHORDS = listOf(
        "C", "C", "G7", "G7", "G7", "G7", "C", "C",
        "C", "C", "F", "F", "C", "G7", "C", "C",
    )
    private const val A = "e5 f5 g5 | c6.3 | d5 e5 f5 | b5.3 | b5 c6 d6 | g5.3 | f5 e5 d5 | c5.3"
    private const val B = "e5 g5 c6 | e6.3 | d6 c6 a5 | f5.3 | g5 a5 g5 | e5 d5 c5 | d5 e5 d5 | c5.3"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        play(whistle, "$A | $B | $A", 0.0, unit = 1.0, vel = 0.8f)
        bubo(whistle, 24 * bar, 84, unit = 1.0, vel = 0.9f)
        play(whistle, "c6.3 | r.3", 26 * bar, unit = 1.0)
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b % 16], 4)
            note(oom, b * bar, ch[0] - 24, 0.9, 0.85f)
            for (k in 1..2) for (n in ch.drop(1)) note(pah, b * bar + k, n, 0.5, 0.55f, 0.2f)
        }
    }
}

/** "Bright Side": a bright pop loop, bells on the tune, plucked chords and a steady beat. */
object BrightSide : Song("bright_side", Section.CHEERFUL) {
    override val version = 1
    override val bpm = 120.0
    override val bars = 15
    override val transpose = 3 // E-flat major
    override val reverb = 0.25f

    private val bell = Struck.bell(gain = 0.45f, send = 0.3f)
    private val pluck = Pluck(gain = 0.3f, send = 0.15f, brightness = 0.6f)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.55f)
    private val clap = Drum(Drum.Kind.CLAP, gain = 0.4f)

    private val CHORDS = listOf("C", "G", "Am", "F")
    private const val TUNE =
        "g5.2 g5 a5 g5.2 e5.2 | d5.2 d5 e5 g5.4 | e5.2 e5 g5 c6.2 b5.2 | a5.2 g5 f5 e5.4 | " +
            "g5.2 g5 a5 g5.2 c6.2 | b5.2 a5 g5 d5.4 | e5 f5 g5.2 a5.2 c6.2 | c6.8"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        play(bell, TUNE, 0.0, vel = 0.8f)
        play(bell, TUNE.split(" | ").take(6).joinToString(" | "), 8 * bar, vel = 0.85f)
        bubo(bell, 14 * bar, 84, vel = 0.95f)
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b % 4], 3)
            for (k in 0..7) note(pluck, b * bar + k * 0.5, ch[k % 3] + if (k >= 4) 12 else 0, 0.45, 0.65f, -0.25f)
            hit(kick, b * bar, 0.8f); hit(kick, b * bar + 2, 0.7f)
            hit(clap, b * bar + 1, 0.7f); hit(clap, b * bar + 3, 0.75f)
        }
    }
}
