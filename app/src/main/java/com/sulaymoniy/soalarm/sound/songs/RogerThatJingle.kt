package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Drum
import com.sulaymoniy.soalarm.sound.synth.SawVoice
import com.sulaymoniy.soalarm.sound.synth.Score
import com.sulaymoniy.soalarm.sound.synth.Section
import com.sulaymoniy.soalarm.sound.synth.Song
import com.sulaymoniy.soalarm.sound.synth.Struck

/** The 2-second "ROGER THAT" jingle for celebrations (streak, level up). Not an alarm. */
object RogerThatJingle : Song("roger_that_jingle", Section.DEFAULT) {
    override val version = 1
    override val bpm = 132.0
    override val bars = 1
    override val beatsPerBar = 5
    override val transpose = Fanfare.KEY
    override val reverb = 0.3f
    override val loops = false

    private val lead = SawVoice.brass(gain = 0.5f)
    private val low = SawVoice.brass(gain = 0.32f)
    private val sparkle = Struck.chime(gain = 0.25f)

    override fun Score.compose() {
        // The motif, its last note held, a warm chord under it and a sparkle on top.
        play(lead, Fanfare.MOTIF.replace("c6.2", "c6.5"), 0.0, vel = 0.9f, legato = 0.92)
        for (n in listOf("c4", "g4", "e4")) note(low, 2.5, Score.midi(n), 2.3, 0.6f)
        play(sparkle, "c7 e7 g7 c8", 3.0, unit = 0.15, vel = 0.6f)
    }
}
