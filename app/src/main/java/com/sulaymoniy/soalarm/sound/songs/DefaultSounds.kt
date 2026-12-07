package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Drum
import com.sulaymoniy.soalarm.sound.synth.FmKeys
import com.sulaymoniy.soalarm.sound.synth.Pluck
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.Struck
import com.sulaymoniy.soalarm.sound.synth.Whistle
import com.sulaymoniy.soalarm.sound.synth.bubo

/* Default: friendly, clear, medium-loud morning sounds; the ones that suit most people. */

/** "Bubo Wakes": the signature itself, called and answered on kalimba through a little song. */
object BuboWakes : Song("bubo_wakes", Section.DEFAULT) {
    override val version = 1
    override val bpm = 100.0
    override val bars = 12
    override val transpose = 2 // D major
    override val reverb = 0.25f

    private val lead = Struck.kalimba(gain = 0.6f)
    private val echo = Struck.kalimba(gain = 0.35f, send = 0.4f)
    private val bell = Struck.bell(gain = 0.2f, send = 0.45f)
    private val bass = Pluck(gain = 0.42f, send = 0.08f, brightness = 0.3f)
    private val shaker = Drum(Drum.Kind.SHAKER, gain = 0.2f)

    private val CHORDS = listOf("C", "F", "G", "C", "Am", "F", "G", "C", "C", "F", "G", "C")
    /** The motif's "do" for each bar, following the chords. */
    private val TONICS = intArrayOf(72, 77, 79, 72, 69, 77, 79, 72, 84, 77, 79, 84)
    private val MINOR = intArrayOf(-5, 0, 3, 2)

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b], 2)
            bubo(lead, b * bar, TONICS[b], vel = 0.8f, steps = if (CHORDS[b].endsWith("m")) MINOR else intArrayOf(-5, 0, 4, 2))
            if (b >= 8) bubo(bell, b * bar, TONICS[b], vel = 0.6f)
            // The fourth beat: a two-note echo, like a far-off answer.
            note(echo, b * bar + 3, TONICS[b] + 7, 0.5, 0.6f, 0.4f)
            note(echo, b * bar + 3.5, TONICS[b] + 4, 0.5, 0.5f, 0.4f)
            note(bass, b * bar, ch[0], 1.9, 0.85f)
            note(bass, b * bar + 2, ch[2], 1.9, 0.7f)
            if (b >= 4) for (k in 0..3) hit(shaker, b * bar + k + 0.5, 0.6f, 0.3f)
        }
    }
}

/** "Sunny Steps": rolling 6/8 guitar arpeggios and a whistled tune that walks uphill. */
object SunnySteps : Song("sunny_steps", Section.DEFAULT) {
    override val version = 1
    override val bpm = 180.0 // eighth notes
    override val bars = 16
    override val beatsPerBar = 6
    override val reverb = 0.25f

    private val guitar = Pluck(gain = 0.4f, send = 0.15f, brightness = 0.55f)
    private val whistle = Whistle(gain = 0.32f)

    private val CHORDS = listOf("G", "D", "Em", "C", "G", "D", "C", "D", "Em", "C", "G", "D", "C", "D", "G", "G")
    // Dotted quarters (3 eighths) in G, no transposing.
    private const val TUNE =
        "b5.3 a5.3 | a5.3 f#5.3 | g5.3 e5.3 | e5.6 | d5.3 g5.3 | a5.3 f#5.3 | e5.3 g5.3 | a5.6 | " +
            "b5.3 c6.3 | e6.3 c6.3 | b5.3 g5.3 | a5.6 | e5.3 g5.3 | f#5.3 a5.3 | g5.6"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        play(whistle, TUNE, 0.0, unit = 1.0, vel = 0.8f)
        bubo(whistle, 15 * bar, 79, unit = 1.0, vel = 0.85f)
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b], 3)
            val arp = intArrayOf(ch[0] - 12, ch[2] - 12, ch[0], ch[1] + 12, ch[0], ch[2] - 12)
            for (k in 0..5) note(guitar, b * bar + k, arp[k], 1.2, if (k == 0) 0.9f else 0.6f, -0.2f)
        }
    }
}

/** "Morning Glass": soft electric-piano chords that push ahead of the beat, bells singing over them. */
object MorningGlass : Song("morning_glass", Section.DEFAULT) {
    override val version = 1
    override val bpm = 88.0
    override val bars = 12
    override val transpose = -2 // B-flat major
    override val reverb = 0.3f

    private val keys = FmKeys(gain = 0.4f, send = 0.25f, index = 1.4, decay = 1.3)
    private val bell = Struck.bell(gain = 0.4f, send = 0.35f)
    private val bass = Pluck(gain = 0.4f, send = 0.06f, brightness = 0.25f)

    private val CHORDS = listOf("Fmaj7", "Em", "Dm7", "C", "Fmaj7", "Em", "Dm7", "G", "Fmaj7", "C", "Fmaj7", "C")
    private const val TUNE =
        "a5.3 g5 e5.2 c5.2 | g5.3 e5 d5.4 | f5.3 e5 d5.2 a4.2 | e5.8 | " +
            "a5.3 g5 e5.2 c6.2 | b5.3 g5 e5.4 | f5.3 a5 d6.2 c6.2 | c6 b5 g5.2 r.4"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        play(bell, TUNE, 0.0, vel = 0.75f)
        bubo(bell, 8 * bar, 84, vel = 0.85f)
        play(bell, "c6.2 a5.2 g5.4", 9 * bar, vel = 0.8f)
        bubo(bell, 10 * bar, 77, vel = 0.8f)
        play(bell, "e5.8", 11 * bar, vel = 0.75f)
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b], 4)
            // Hits on 1, the "and" of 2, and the "and" of 3.
            for (s in doubleArrayOf(0.0, 1.5, 2.5)) for (n in ch) note(keys, b * bar + s, n - 12, 0.7, if (s == 0.0) 0.7f else 0.55f, 0.2f)
            note(bass, b * bar, ch[0] - 24, 1.4, 0.85f)
            note(bass, b * bar + 2.5, ch[0] - 24, 1.2, 0.65f)
        }
    }
}

/** "New Page": a minor-key marimba groove with a whistled melody that turns bright at the end. */
object NewPage : Song("new_page", Section.DEFAULT) {
    override val version = 1
    override val bpm = 120.0
    override val bars = 14
    override val transpose = 2 // B minor
    override val reverb = 0.22f

    private val groove = Struck.marimba(gain = 0.45f, send = 0.12f)
    private val whistle = Whistle(gain = 0.32f)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.5f)

    private val CHORDS = listOf("Am", "F", "C", "G")
    private const val A = "r.2 e5 e5 a5.2 g5 e5 | d5.3 c5 d5.4 | r.2 e5 e5 a5.2 b5 c6 | b5.3 g5 b5.4"
    private const val B = "c6.2 b5 a5 g5.2 e5.2 | f5.2 e5 d5 c5.4 | c5 d5 e5.2 g5.2 a5.2 | b5.8"
    /** 3-3-2 sixteenths across each bar. */
    private val HITS = doubleArrayOf(0.0, 0.75, 1.5, 2.0, 2.75, 3.5)

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        play(whistle, "$A | $B | $A", 0.0, vel = 0.8f)
        bubo(whistle, 12 * bar, 81, vel = 0.85f, steps = intArrayOf(-5, 0, 3, 2))
        play(whistle, "a5.6 r.2", 13 * bar, vel = 0.8f)
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b % 4], 3)
            for ((i, s) in HITS.withIndex()) note(groove, b * bar + s, ch[i % 3] + if (i >= 3) 12 else 0, 0.4, if (i % 3 == 0) 0.85f else 0.6f, -0.2f)
            hit(kick, b * bar, 0.8f); hit(kick, b * bar + 2, 0.6f)
        }
    }
}

/** "Hello Day": a gentle waltz on chimes with a plucked bass and soft marimba chords. */
object HelloDay : Song("hello_day", Section.DEFAULT) {
    override val version = 1
    override val bpm = 138.0
    override val bars = 24
    override val beatsPerBar = 3
    override val transpose = 7 // G major
    override val reverb = 0.3f

    private val chime = Struck.chime(gain = 0.42f, send = 0.35f)
    private val bass = Pluck(gain = 0.4f, send = 0.06f, brightness = 0.3f)
    private val chords = Struck.marimba(gain = 0.25f, send = 0.15f)

    private val CHORDS = listOf(
        "C", "C", "F", "C", "Dm", "G", "C", "C", "Am", "Em", "F", "C",
        "F", "G", "C", "Am", "Dm", "G", "Em", "Am", "F", "G", "C", "C",
    )
    // Quarter notes, three per bar.
    private const val TUNE =
        "e5.2 g5 | c6.3 | a5.2 f5 | e5.3 | d5.2 f5 | b5.2 a5 | g5.3 | r.3 | " +
            "c6.2 b5 | b5.2 g5 | a5.2 c6 | g5.3 | a5.2 f5 | d5.2 b4 | c5.3 | r e5 g5 | " +
            "f5.2 a5 | g5.2 b5 | e5.2 g5 | a5.3 | f5.2 e5"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        play(chime, TUNE, 0.0, unit = 1.0, vel = 0.75f)
        bubo(chime, 21 * bar, 74, unit = 0.5, vel = 0.8f) // three beats: one bar
        play(chime, "c5.3 | c5.2 r", 22 * bar, unit = 1.0, vel = 0.75f)
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b], 3)
            note(bass, b * bar, ch[0] - 12, 0.9, 0.85f)
            for (k in 1..2) for (n in ch) note(chords, b * bar + k, n, 0.5, 0.5f, 0.25f)
        }
    }
}
