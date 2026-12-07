package com.sulaymoniy.soalarm.sound.songs

import com.sulaymoniy.soalarm.sound.synth.Song

/** Every SoAlarm sound, in picker order. All original, synthesized in code. */
object Catalog {
    val ALARMS: List<Song> = listOf(
        // Default
        Dawn, Ripple, SoapBubbles, BuboWakes, SunnySteps, MorningGlass, NewPage, HelloDay,
        // Loud
        WakeSiren, FireDrill, AlarmPulse, RogerThat, RedAlert, ThunderHorn, Klaxon, BuboBugle,
        // Classic
        TwinBell, DigitalBeep, CuckooClock, TickTock, BedsideBuzzer, ShipsBell, ChimeClock, DoubleRing,
        // Nature
        ForestMorning, OwlDawn, SeaShore, MountainBrook, SpringRain, SummerNight, Skylark, WindyHills,
        // Cheerful
        SunshineSkip, HappyToast, BalloonDay, Lemonade, HopScotch, GoodVibes, Picnic, BrightSide,
        // Calm
        MorningMist, FirstLight, StillWater, Breeze, SoftLight, Feather, SlowSunrise, WarmTea,
        // Motivation
        RiseUp, ChampionRun, FirstStep, SummitPush, NoSnooze, MorningRun, HeartbeatDrive, VictoryLap,
        // Fun
        BuboBounce, RubberDuck, SoapDisco, RoosterRemix, SnorePatrol, BubblePop, KazooParade, RobotBoogie,
    )

    /** The default and the fallback: an alarm always has this to play. */
    val DEFAULT: Song = Dawn

    /** Celebrations (streak, level up), never an alarm. */
    val JINGLE: Song = RogerThatJingle

    val ALL: List<Song> = ALARMS + JINGLE

    fun byId(id: String): Song? = ALL.firstOrNull { it.id == id }
}
