package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Beep
import com.sulaymoniy.soalarm.sound.synth.Drum
import com.sulaymoniy.soalarm.sound.synth.FmKeys
import com.sulaymoniy.soalarm.sound.synth.Pluck
import com.sulaymoniy.soalarm.sound.synth.SawVoice
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.Struck
import com.sulaymoniy.soalarm.sound.synth.bubo

/*
 * Motivation: driving, building, "let's go" music: brass, drums and ostinatos. Bubo's motif
 * becomes the battle cry in most of them.
 */

/** "Rise Up": a heartbeat, then brass calls Bubo's motif over a minor march that keeps growing. */
object RiseUp : Song("rise_up", Section.MOTIVATION) {
    override val version = 1
    override val bpm = 96.0
    override val bars = 12
    override val transpose = 2 // D minor
    override val reverb = 0.3f

    private val brass = SawVoice.brass(gain = 0.45f)
    private val low = SawVoice.brass(gain = 0.32f, send = 0.2f)
    private val pad = SawVoice.pad(gain = 0.25f)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.7f)
    private val tom = Drum(Drum.Kind.TOM, gain = 0.55f, send = 0.2f)

    private val CHORDS = listOf("Cm", "Ab", "Eb", "Bb")
    private val MINOR = intArrayOf(-5, 0, 3, 2)

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b % 4], 3)
            for (n in ch) note(pad, b * bar, n, 4.0, 0.6f)
            hit(kick, b * bar, 0.9f); hit(kick, b * bar + 0.4, 0.6f)
            if (b >= 4) { hit(kick, b * bar + 2, 0.8f); hit(kick, b * bar + 2.4, 0.5f) }
            if (b >= 8) for (k in 0..2) hit(tom, b * bar + 3 + k / 3.0, 0.6f + k * 0.12f, freq = 90.0 + k * 20)
            if (b >= 4) note(low, b * bar, ch[0] - 12, 3.8, 0.7f)
        }
        for (k in 0..1) {
            val s = (4 + k * 4) * bar
            bubo(brass, s, 72, unit = 1.0, vel = 0.82f + k * 0.1f, steps = MINOR)
            play(brass, "g4.2 | ab4.2 g4 f4 | g4.4", s + 6, unit = 1.0, octave = 1, vel = 0.82f + k * 0.1f)
        }
    }
}

/** "Champion": a running plucked ostinato, four-on-the-floor kick and long brass lines. */
object ChampionRun : Song("champion_run", Section.MOTIVATION) {
    override val version = 1
    override val bpm = 128.0
    override val bars = 16
    override val transpose = -3 // A minor written, played in F# minor
    override val reverb = 0.25f

    private val pluck = Pluck(gain = 0.36f, send = 0.12f, brightness = 0.75f)
    private val brass = SawVoice.brass(gain = 0.4f)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.7f)
    private val clap = Drum(Drum.Kind.CLAP, gain = 0.4f)

    private val CHORDS = listOf("Am", "F", "C", "G")
    private val RUN = intArrayOf(0, 0, 7, 0, 12, 0, 7, 3)
    private const val LINE = "e5.4 | c5.4 | g5.4 | d5.2 b4.2 | e5.2 a5.2 | f5.4 | e5 d5 c5 d5 | b4.4"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            val root = Chord.root(CHORDS[b % 4], 3)
            for (k in 0 until 16) note(pluck, b * bar + k * 0.25, root + RUN[k % 8], 0.22, if (k % 4 == 0) 0.9f else 0.65f)
            for (k in 0..3) hit(kick, b * bar + k, 0.85f)
            if (b >= 4) { hit(clap, b * bar + 1, 0.7f); hit(clap, b * bar + 3, 0.7f) }
        }
        play(brass, LINE, 4 * bar, unit = 1.0, vel = 0.8f)
        play(brass, "e5.4 | c5.4", 12 * bar, unit = 1.0, vel = 0.9f, octave = 1)
        bubo(brass, 14 * bar, 81, unit = 0.5, vel = 0.95f, steps = intArrayOf(-5, 0, 3, 2))
        play(brass, "a5.4", 15 * bar, unit = 1.0, vel = 0.9f)
    }
}

/** "First Step": a piano figure alone, then drums, bass and brass join one by one. */
object FirstStep : Song("first_step", Section.MOTIVATION) {
    override val version = 1
    override val bpm = 120.0
    override val bars = 15
    override val transpose = 0
    override val reverb = 0.25f

    private val piano = FmKeys(gain = 0.45f, send = 0.2f, index = 1.1, decay = 1.0)
    private val bass = SawVoice.bass(gain = 0.45f)
    private val brass = SawVoice.brass(gain = 0.42f)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.65f)
    private val clap = Drum(Drum.Kind.CLAP, gain = 0.45f)
    private val shaker = Drum(Drum.Kind.SHAKER, gain = 0.25f)

    private val CHORDS = listOf("C", "Am", "F", "G")

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b % 4], 4)
            val fig = intArrayOf(ch[0], ch[2], ch[1] + 12, ch[2], ch[0] + 12, ch[2], ch[1] + 12, ch[2])
            for (k in 0..7) note(piano, b * bar + k * 0.5, fig[k], 0.45, if (k == 0) 0.85f else 0.65f)
            if (b >= 4) for (k in 0..3) hit(kick, b * bar + k, 0.85f)
            if (b >= 8) {
                hit(clap, b * bar + 1, 0.7f); hit(clap, b * bar + 3, 0.7f)
                for (k in 0..7) hit(shaker, b * bar + k * 0.5 + 0.25, 0.5f)
                for (k in 0..3) note(bass, b * bar + k, ch[0] - 24, 0.8, 0.8f)
            }
        }
        bubo(brass, 12 * bar, 72, unit = 1.0, vel = 0.9f)
        play(brass, "g5.2 c6.4", 12 * bar + 6, unit = 1.0, vel = 0.95f)
    }
}

/** "Summit Push": a heavy 6/8 tom groove and brass climbing in steps, like the last stretch to the top. */
object SummitPush : Song("summit_push", Section.MOTIVATION) {
    override val version = 1
    override val bpm = 210.0 // eighth notes
    override val bars = 18
    override val beatsPerBar = 6
    override val transpose = 4 // E minor
    override val reverb = 0.3f

    private val brass = SawVoice.brass(gain = 0.42f)
    private val tom = Drum(Drum.Kind.TOM, gain = 0.6f, send = 0.2f)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.6f)
    private val pad = SawVoice.pad(gain = 0.2f)

    private val CHORDS = listOf("Am", "Am", "F", "G", "Am", "Am", "Dm", "E")
    // Dotted quarters (unit = 3 eighths): climbing a step higher each phrase.
    private const val CLIMB = "a4 c5 | e5.2 | d5 c5 | b4.2 | c5 e5 | a5.2 | g5 e5 | g#5.2"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b % 8], 3)
            for (n in ch) note(pad, b * bar, n, 6.0, 0.5f)
            hit(kick, b * bar, 0.9f)
            hit(tom, b * bar + 3, 0.8f, freq = 80.0)
            hit(tom, b * bar + 5, 0.6f, freq = 120.0)
            if (b >= 8) hit(tom, b * bar + 4, 0.5f, freq = 100.0)
        }
        play(brass, CLIMB, 0.0, unit = 3.0, vel = 0.75f)
        play(brass, CLIMB, 8 * bar, unit = 3.0, vel = 0.85f, octave = 1)
        bubo(brass, 16 * bar, 81, unit = 1.5, vel = 0.95f, steps = intArrayOf(-5, 0, 3, 2))
        play(brass, "a5.3", 17 * bar + 3, unit = 1.0, vel = 0.9f)
    }
}

/** "No Snooze": a punchy chip-style riff over a club beat; it doesn't let up. */
object NoSnooze : Song("no_snooze", Section.MOTIVATION) {
    override val version = 1
    override val bpm = 124.0
    override val bars = 15
    override val transpose = 1
    override val reverb = 0.15f

    private val chip = Beep(gain = 0.28f, bright = 3)
    private val stab = SawVoice.stab(gain = 0.28f)
    private val bass = SawVoice.bass(gain = 0.45f)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.75f)
    private val clap = Drum(Drum.Kind.CLAP, gain = 0.45f)
    private val hat = Drum(Drum.Kind.SHAKER, gain = 0.25f)

    // Sixteenths: the riff answers itself every two bars.
    private const val RIFF = "c5 c5 g5 c5 bb4 c5 eb5 c5 c5 c5 g5 c5 bb5.2 g5.2 | c5 c5 g5 c5 bb4 c5 eb5 c5 f5 eb5 c5 bb4 c5.4"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until 14 step 2) play(chip, RIFF, b * bar, unit = 0.25, vel = 0.8f)
        bubo(chip, 14 * bar, 72, unit = 0.5, vel = 0.9f, steps = intArrayOf(-5, 0, 3, 2))
        for (b in 0 until bars) {
            for (k in 0..3) hit(kick, b * bar + k, 0.9f)
            hit(clap, b * bar + 1, 0.75f); hit(clap, b * bar + 3, 0.75f)
            for (k in 0..3) hit(hat, b * bar + k + 0.5, 0.6f)
            for (k in 0..3) note(bass, b * bar + k + 0.5, 36 + if (b % 4 == 3) 3 else 0, 0.4, 0.85f)
            if (b % 2 == 1) for (n in Chord.tones("Cm", 4)) { note(stab, b * bar + 2.5, n, 0.25, 0.8f); note(stab, b * bar + 3.5, n, 0.25, 0.8f) }
        }
    }
}

/** "Morning Run": a running sixteenth bass line, shaker and a marimba tune with a long stride. */
object MorningRun : Song("morning_run", Section.MOTIVATION) {
    override val version = 1
    override val bpm = 140.0
    override val bars = 18
    override val transpose = 6 // F# minor written in C minor
    override val reverb = 0.2f

    private val bass = SawVoice.bass(gain = 0.45f)
    private val marimba = Struck.marimba(gain = 0.55f)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.6f)
    private val shaker = Drum(Drum.Kind.SHAKER, gain = 0.3f)

    private val CHORDS = listOf("Cm", "Cm", "Ab", "Bb")
    private const val TUNE = "g4.2 c5.2 eb5.3 d5 | c5.2 g4.6 | ab4.2 c5.2 f5.3 eb5 | d5.8 | " +
        "g5.2 f5.2 eb5.3 d5 | c5.2 eb5.6 | f5.2 eb5.2 d5.2 bb4.2 | c5.8"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            val root = Chord.root(CHORDS[b % 4], 2)
            for (k in 0 until 16) note(bass, b * bar + k * 0.25, root + intArrayOf(0, 12, 0, 7)[k % 4], 0.2, if (k % 4 == 0) 0.9f else 0.6f)
            hit(kick, b * bar, 0.85f); hit(kick, b * bar + 2, 0.75f)
            for (k in 0 until 8) hit(shaker, b * bar + k * 0.5, if (k % 2 == 1) 0.7f else 0.4f)
        }
        play(marimba, TUNE, 0.0, vel = 0.8f)
        play(marimba, TUNE, 8 * bar, vel = 0.85f, octave = 1)
        bubo(marimba, 16 * bar, 72, vel = 0.9f, steps = intArrayOf(-5, 0, 3, 2))
        play(marimba, "c5.2 r.6 g4.2", 16 * bar + 3, vel = 0.8f)
    }
}

/** "Heartbeat": a slow heart that speeds up, warm chords, chimes rising, brass to finish. */
object HeartbeatDrive : Song("heartbeat_drive", Section.MOTIVATION) {
    override val version = 1
    override val bpm = 100.0
    override val bars = 12
    override val transpose = -2 // B-flat major
    override val reverb = 0.3f

    private val kick = Drum(Drum.Kind.KICK, gain = 0.8f)
    private val pad = SawVoice.pad(gain = 0.28f)
    private val chime = Struck.chime(gain = 0.3f, send = 0.4f)
    private val brass = SawVoice.brass(gain = 0.42f)

    private val CHORDS = listOf("C", "G", "Am", "F", "C", "G", "F", "F")

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b % 8], 3)
            for (n in ch) note(pad, b * bar, n, 4.0, 0.6f)
            // Lub-dub: once a bar, then twice, then on every beat.
            val beats = when { b < 4 -> listOf(0.0); b < 8 -> listOf(0.0, 2.0); else -> listOf(0.0, 1.0, 2.0, 3.0) }
            for (t in beats) { hit(kick, b * bar + t, 0.9f); hit(kick, b * bar + t + 0.3, 0.6f) }
            if (b >= 4) for (k in 0..7) note(chime, b * bar + k * 0.5, ch[k % 3] + 24 + if (b >= 8) 12 else 0, 0.6, 0.45f + 0.04f * (b - 4))
        }
        bubo(brass, 8 * bar, 72, unit = 1.0, vel = 0.85f)
        play(brass, "e5.2 | f5 g5 a5 b5 | c6.4", 8 * bar + 6, unit = 1.0, vel = 0.9f)
    }
}

/** "Victory Lap": a triplet march fanfare with a rolling snare and timpani. */
object VictoryLap : Song("victory_lap", Section.MOTIVATION) {
    override val version = 1
    override val bpm = 112.0
    override val bars = 14
    override val transpose = 3 // E-flat major
    override val reverb = 0.3f

    private val lead = SawVoice.brass(gain = 0.45f)
    private val second = SawVoice.brass(gain = 0.3f)
    private val timpani = Drum(Drum.Kind.TOM, gain = 0.6f, send = 0.2f)
    private val snare = Drum(Drum.Kind.CLAP, gain = 0.35f)

    // Triplet units (a third of a beat).
    private const val A = "c5 c5 c5 g5.6 e5.3 | f5.3 a5.3 g5.6 | e5 e5 e5 c6.6 b5.3 | a5.3 b5.3 c6.6"
    private const val B = "d6.3 c6.3 b5.3 a5.3 | g5.6 e5.6 | f5.3 g5.3 a5.3 b5.3 | c6.12"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        val third = 1.0 / 3
        play(lead, "$A | $B | $A", 0.0, unit = third, vel = 0.85f)
        play(second, "$A | $B | $A", 0.0, unit = third, vel = 0.7f, octave = -1)
        bubo(lead, 12 * bar, 84, unit = 1.0, vel = 0.95f)
        for (b in 0 until bars) {
            for (k in 0 until 12) hit(snare, b * bar + k * third, if (k % 3 == 0) 0.6f else 0.3f, 0.2f)
            hit(timpani, b * bar, 0.85f, freq = 65.0)
            hit(timpani, b * bar + 2, 0.7f, freq = 98.0)
        }
    }
}
