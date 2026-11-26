package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Song

/** Every SoAlarm sound, in picker order. All original, synthesized in code. */
object Catalog {
    val ALARMS: List<Song> = listOf(
        Dawn, Ripple, SoapBubbles,
        MorningMist, FirstLight, StillWater, Breeze,
        BuboBounce, RubberDuck, SoapDisco, RoosterRemix,
        WakeSiren, FireDrill, AlarmPulse, RogerThat,
    )

    /** The default and the fallback: an alarm always has this to play. */
    val DEFAULT: Song = Dawn

    /** Celebrations (streak, level up), never an alarm. */
    val JINGLE: Song = RogerThatJingle

    val ALL: List<Song> = ALARMS + JINGLE

    fun byId(id: String): Song? = ALL.firstOrNull { it.id == id }
}
