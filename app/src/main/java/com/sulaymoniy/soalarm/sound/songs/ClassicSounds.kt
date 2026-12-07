package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Beep
import com.sulaymoniy.soalarm.sound.synth.Buzzer
import com.sulaymoniy.soalarm.sound.synth.Ringer
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.Struck
import com.sulaymoniy.soalarm.sound.synth.Tick
import com.sulaymoniy.soalarm.sound.synth.Whistle
import com.sulaymoniy.soalarm.sound.synth.bubo

/*
 * Classic: the alarm-clock sounds everyone knows the shape of (bells, beeps, buzzers, cuckoos),
 * built from scratch in our synth. Patterns, not tunes, except where Bubo's motif sneaks in.
 */

/** "Twin Bell": the wind-up clock with two bells on top, ringing hard, then a breath. */
object TwinBell : Song("twin_bell", Section.CLASSIC) {
    override val version = 1
    override val bpm = 60.0 // one beat = one second
    override val bars = 7
    override val reverb = 0.12f

    private val ringer = Ringer(gain = 0.5f, send = 0.1f, rate = 17.0)

    override fun Score.compose() {
        for (b in 0 until bars) {
            // 2.5 s of ringing, 1.5 s of quiet; every other ring a touch higher, like a bell knocked around.
            note(ringer, b * 4.0, if (b % 2 == 0) 86 else 87, 2.5, 0.9f)
        }
    }
}

/** "Digital Beep": four quick beeps and a pause, then it gets impatient and doubles up. */
object DigitalBeep : Song("digital_beep", Section.CLASSIC) {
    override val version = 1
    override val bpm = 120.0
    override val bars = 14
    override val reverb = 0.03f

    private val beep = Beep(gain = 0.4f, bright = 2)

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            val beeps = if (b < 8) 4 else 8
            for (k in 0 until beeps) note(beep, b * bar + k * 0.5, 100, 0.22, 0.9f)
        }
    }
}

/** "Cuckoo Clock": a ticking wooden clock whose bird pops out, calls, and hides again. */
object CuckooClock : Song("cuckoo_clock", Section.CLASSIC) {
    override val version = 1
    override val bpm = 100.0
    override val bars = 12
    override val reverb = 0.2f

    private val tick = Tick(gain = 0.4f)
    private val bird = Whistle(gain = 0.5f, send = 0.3f)
    private val box = Struck.bell(gain = 0.2f, send = 0.4f)

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (beat in 0 until bars * beatsPerBar) hit(tick, beat.toDouble(), if (beat % 2 == 0) 0.8f else 0.6f, freq = if (beat % 2 == 0) 2400.0 else 1800.0)
        // Bars 3-6 and 9-12: three "cuck-oo" calls a bar, a falling major third.
        for (b in (2..5) + (8..11)) {
            for (k in 0..2) {
                val t = b * bar + k * 1.25
                note(bird, t, 88, 0.45, 0.9f)
                note(bird, t + 0.5, 84, 0.55, 0.8f)
            }
        }
        // A music box answers with Bubo's motif under the second set of calls.
        bubo(box, 8 * bar, 84, unit = 1.0, vel = 0.7f)
        bubo(box, 10 * bar, 79, unit = 1.0, vel = 0.7f)
    }
}

/** "Tick Tock": a low old bell in short bursts with the clock still ticking in between. */
object TickTock : Song("tick_tock", Section.CLASSIC) {
    override val version = 1
    override val bpm = 60.0
    override val bars = 8
    override val reverb = 0.15f

    private val tick = Tick(gain = 0.45f, send = 0.15f)
    private val ringer = Ringer(gain = 0.45f, send = 0.15f, rate = 13.0, twin = 1.26)

    override fun Score.compose() {
        for (b in 0 until bars) {
            val ringing = b % 4 >= 2
            for (h in 0 until 8) {
                val t = b * 4.0 + h * 0.5
                if (ringing && h % 2 == 0) note(ringer, t, 79, 0.42, 0.9f)
                else hit(tick, t, if (h % 2 == 0) 0.9f else 0.65f, freq = if (h % 2 == 0) 1500.0 else 1100.0)
            }
        }
    }
}

/** "Bedside Buzzer": the rough electric buzz of an old clock radio. */
object BedsideBuzzer : Song("bedside_buzzer", Section.CLASSIC) {
    override val version = 1
    override val bpm = 120.0
    override val bars = 14
    override val reverb = 0.04f

    private val buzz = Buzzer(gain = 0.4f, rough = 0.35f)

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            if (b < 8) {
                note(buzz, b * bar, 62, 1.5, 0.9f)
                note(buzz, b * bar + 2, 62, 1.5, 0.9f)
            } else {
                // Gets more insistent: a stutter of short buzzes.
                for (k in 0 until 6) note(buzz, b * bar + k * 0.66, 63, 0.45, 0.95f)
            }
        }
    }
}

/** "Ship's Bell": a brass bell struck in pairs, ding-ding, ding-ding, with a second bell replying. */
object ShipsBell : Song("ships_bell", Section.CLASSIC) {
    override val version = 1
    override val bpm = 80.0
    override val bars = 10
    override val reverb = 0.35f

    private val bell = Struck.bell(gain = 0.55f, send = 0.3f)
    private val far = Struck.bell(gain = 0.35f, send = 0.6f)

    override fun Score.compose() {
        val bar = beatsPerBar.toDouble()
        for (b in 0 until bars) {
            val pairs = if (b % 2 == 0) 2 else 1
            for (p in 0 until pairs) {
                note(bell, b * bar + p * 1.5, 67, 1.5, 0.95f)
                note(bell, b * bar + p * 1.5 + 0.5, 67, 1.5, 0.85f)
            }
            if (b % 2 == 1) {
                note(far, b * bar + 2, 74, 1.5, 0.7f, 0.4f)
                note(far, b * bar + 2.5, 74, 1.5, 0.6f, 0.4f)
            }
        }
    }
}

/**
 * "Chime Clock": a tower chime that rings Bubo's motif in four orders (our own changes, not any
 * real clock's), then strikes the hour on a deep bell.
 */
object ChimeClock : Song("chime_clock", Section.CLASSIC) {
    override val version = 1
    override val bpm = 72.0
    override val bars = 9
    override val transpose = -2
    override val reverb = 0.45f

    private val chime = Struck.bell(gain = 0.5f, send = 0.45f)
    private val hour = Struck.bell(gain = 0.6f, send = 0.5f)

    private val ORDERS = listOf(intArrayOf(-5, 0, 4, 2), intArrayOf(4, 2, 0, -5), intArrayOf(0, 4, -5, 2), intArrayOf(2, 4, 0, -5))

    override fun Score.compose() {
        var t = 0.0
        for (o in ORDERS) t = bubo(chime, t, 76, unit = 1.0, vel = 0.85f, steps = o, legato = 1.0)
        // Six strikes of the hour bell, two beats apart.
        for (k in 0 until 6) note(hour, t + k * 2.0, 52, 2.0, 0.95f)
    }
}

/** "Double Ring": the old telephone-style ring-ring, ring-ring. */
object DoubleRing : Song("double_ring", Section.CLASSIC) {
    override val version = 1
    override val bpm = 60.0
    override val bars = 7
    override val reverb = 0.08f

    private val ringer = Ringer(gain = 0.45f, send = 0.08f, rate = 22.0, twin = 1.12)

    override fun Score.compose() {
        for (b in 0 until bars) for (pair in 0..1) {
            val t = b * 4.0 + pair * 2.0
            note(ringer, t, 82, 0.4, 0.9f)
            note(ringer, t + 0.6, 82, 0.4, 0.9f)
        }
    }
}
