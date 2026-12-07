package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Beep
import com.sulaymoniy.soalarm.sound.synth.Blip
import com.sulaymoniy.soalarm.sound.synth.Buzzer
import com.sulaymoniy.soalarm.sound.synth.Chirp
import com.sulaymoniy.soalarm.sound.synth.Croak
import com.sulaymoniy.soalarm.sound.synth.Drum
import com.sulaymoniy.soalarm.sound.synth.Pluck
import com.sulaymoniy.soalarm.sound.synth.SawVoice
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.Squeak
import com.sulaymoniy.soalarm.sound.synth.Whistle
import com.sulaymoniy.soalarm.sound.synth.bubo

/* Fun: silly on purpose. Our own jokes, no real meme sounds or borrowed tunes. */

/** "Snore Patrol": a giant snore in, a whistling breath out... and Bubo shouting the motif at it. */
object SnorePatrol : Song("snore_patrol", Section.FUN) {
    override val version = 1
    override val bpm = 80.0
    override val bars = 10
    override val reverb = 0.2f

    private val snore = Croak(gain = 0.5f, send = 0.1f)
    private val breath = Chirp(gain = 0.18f, send = 0.2f, from = 1.15, to = 0.75, curve = 0.8)
    private val whistle = Whistle(gain = 0.4f)
    private val clap = Drum(Drum.Kind.CLAP, gain = 0.5f)
    private val tuba = SawVoice.bass(gain = 0.4f)

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            if (b % 5 == 4) {
                // Wake-up call: the motif, twice, with claps.
                bubo(whistle, b * bar, 84, unit = 0.33, vel = 0.95f)
                bubo(whistle, b * bar + 2, 84, unit = 0.33, vel = 1f)
                for (k in 0..3) hit(clap, b * bar + k, 0.85f)
            } else {
                note(snore, b * bar, 38 + b % 2, 1.6, 0.9f)
                note(breath, b * bar + 2, 84, 1.4, 0.8f)
                note(tuba, b * bar + 3.5, 36, 0.3, 0.6f)
            }
        }
    }
}

/** "Bubble Pop": a tune played on bubbles, bass bouncing under it. */
object BubblePop : Song("bubble_pop", Section.FUN) {
    override val version = 1
    override val bpm = 118.0
    override val bars = 15
    override val transpose = 3
    override val reverb = 0.22f

    private val bubbles = Blip.bubble(gain = 0.55f, send = 0.25f)
    private val drops = Blip.drop(gain = 0.35f)
    private val bass = Pluck(gain = 0.45f, send = 0.06f, brightness = 0.35f)
    private val shaker = Drum(Drum.Kind.SHAKER, gain = 0.2f)

    private val CHORDS = listOf("C", "A", "D", "G")
    private const val TUNE = "c5 e5 g5 e5 a5 g5 e5.2 | c#5 e5 a5 e5 c#6 a5 e5.2 | d5 f#5 a5 f#5 d6 a5 f#5.2 | g5 b5 d6 b5 g5.4"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (k in 0 until 3) play(bubbles, TUNE, k * 4 * bar, vel = 0.85f, octave = if (k == 1) 1 else 0)
        bubo(drops, 12 * bar, 84, vel = 0.9f)
        bubo(drops, 13 * bar, 79, vel = 0.9f)
        play(drops, "c6.6 r.2", 14 * bar, vel = 0.9f)
        for (b in 0 until bars) {
            val root = Chord.root(CHORDS[b % 4], 2)
            for (k in 0..3) note(bass, b * bar + k, root + if (k % 2 == 1) 12 else 0, 0.45, 0.8f)
            for (k in 0..7) hit(shaker, b * bar + k * 0.5, 0.4f + 0.2f * (k % 2))
        }
    }
}

/** "Kazoo Parade": a buzzing kazoo-like lead marching with a tuba and a snare. */
object KazooParade : Song("kazoo_parade", Section.FUN) {
    override val version = 1
    override val bpm = 120.0
    override val bars = 15
    override val transpose = -2
    override val reverb = 0.15f

    private val kazoo = Buzzer(gain = 0.28f, send = 0.1f, rough = 0.4f)
    private val tuba = SawVoice.bass(gain = 0.5f)
    private val snare = Drum(Drum.Kind.CLAP, gain = 0.4f)
    private val cymbal = Drum(Drum.Kind.SHAKER, gain = 0.3f)

    private val CHORDS = listOf("C", "G", "G", "C", "C", "F", "G", "C")
    private const val TUNE =
        "c5.2 c5 d5 e5.2 c5.2 | d5.2 b4.2 g4.4 | b4 c5 d5 b4 g5.2 f5.2 | e5.2 c5.2 c5.4 | " +
            "e5.2 e5 f5 g5.2 e5.2 | a5.2 f5.2 c6.4 | b5 a5 g5 f5 e5.2 d5.2 | c5.8"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        play(kazoo, TUNE, 0.0, vel = 0.9f, legato = 0.85)
        play(kazoo, TUNE.split(" | ").take(4).joinToString(" | "), 8 * bar, vel = 0.9f, octave = 1, legato = 0.85)
        bubo(kazoo, 12 * bar, 72, vel = 0.95f)
        bubo(kazoo, 13 * bar, 84, vel = 1f)
        play(kazoo, "c6.4 r.4", 14 * bar, vel = 0.9f)
        for (b in 0 until bars) {
            val ch = Chord.tones(CHORDS[b % 8], 2)
            // Oom-pah on the tuba, snare on the offbeats.
            for (k in 0..3) note(tuba, b * bar + k, if (k % 2 == 0) ch[0] else ch[2], 0.45, 0.85f)
            for (k in 0..3) hit(snare, b * bar + k + 0.5, 0.6f)
            hit(cymbal, b * bar, 0.8f)
        }
    }
}

/** "Robot Boogie": a little robot beeps and squeaks its way through a funky bass line. */
object RobotBoogie : Song("robot_boogie", Section.FUN) {
    override val version = 1
    override val bpm = 116.0
    override val bars = 14
    override val reverb = 0.12f

    private val robot = Beep(gain = 0.26f, bright = 2)
    private val squeak = Squeak(gain = 0.3f)
    private val bass = SawVoice.bass(gain = 0.5f)
    private val kick = Drum(Drum.Kind.KICK, gain = 0.65f)
    private val clap = Drum(Drum.Kind.CLAP, gain = 0.4f)

    // Sixteenths: "beep-boop, bip-bip-boop".
    private const val TALK = "c6 r g5.2 r.2 c6 c6 | g5.2 r.2 e6.4 | r.4 d6 c6 g5 r | c6.4 r.4"
    private const val BASS = "c3.2 r c3 eb3.2 f3.2 | g3.2 r bb3 g3.2 f3 eb3"

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until 12 step 2) play(robot, TALK, b * bar, unit = 0.25, vel = 0.85f)
        for (b in 0 until bars step 2) play(bass, BASS, b * bar, unit = 0.5, vel = 0.85f)
        for (b in 1 until 12 step 2) { note(squeak, b * bar + 2, 84, 0.4, 0.8f); note(squeak, b * bar + 3, 91, 0.3, 0.8f) }
        bubo(robot, 12 * bar, 84, unit = 0.5, vel = 0.9f)
        bubo(squeak, 13 * bar, 84, unit = 0.5, vel = 0.85f)
        for (b in 0 until bars) {
            hit(kick, b * bar, 0.85f); hit(kick, b * bar + 2.5, 0.7f)
            hit(clap, b * bar + 1, 0.7f); hit(clap, b * bar + 3, 0.7f)
        }
    }
}
