package com.sulaymoniy.soalarm.pro

import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.data.ChallengeStep
import com.sulaymoniy.soalarm.sound.SoundGroup
import com.sulaymoniy.soalarm.sound.songs.Catalog
import com.sulaymoniy.soalarm.sound.synth.Section

/**
 * What SoAlarm Pro adds, and how an alarm rings for a free user who set it up with Pro
 * features (after Pro ended, or from a backup): it always rings, with what's free.
 * Reports, running, backup, unlimited alarms, the other challenges and the streak stay free.
 */
object ProFeatures {
    val PRO_CHALLENGES = setOf(Challenge.PUSHUPS, Challenge.SQUATS, Challenge.STAIRS)

    /** Challenges per alarm on the free plan. */
    const val FREE_CHALLENGE_SLOTS = 1

    /** Built-in sound sections that need Pro (the user's own songs and phone sounds stay free). */
    val PRO_SOUND_SECTIONS = setOf(Section.FUN, Section.LOUD)

    /** Wallpaper realms that stay free: Space (the starter set) and the user's own photo. */
    val FREE_REALMS = setOf("SPACE", "GALLERY")

    /** Soaps in the free starter set (the first ones earned). */
    const val FREE_SOAPS = 5

    fun challengeLocked(type: String, pro: Boolean) = !pro && type in PRO_CHALLENGES

    fun soundSectionLocked(section: Section?, pro: Boolean) = !pro && section in PRO_SOUND_SECTIONS

    fun soundGroupLocked(group: SoundGroup, pro: Boolean) =
        !pro && (group == SoundGroup.FUN || group == SoundGroup.LOUD)

    fun realmLocked(realm: String, pro: Boolean) = !pro && realm !in FREE_REALMS && realm != "NONE"

    fun soapLocked(index: Int, pro: Boolean) = !pro && index >= FREE_SOAPS

    /**
     * The challenges a free user's alarm runs: the first one that isn't Pro, alone; math when
     * every one of them is Pro. With Pro, all of them.
     */
    fun allowedSteps(steps: List<ChallengeStep>, pro: Boolean): List<ChallengeStep> =
        if (pro) steps
        else listOf(steps.firstOrNull { it.type !in PRO_CHALLENGES } ?: ChallengeStep(Challenge.MATH, 1))

    /**
     * The sound a free user's alarm plays: a Fun or Loud built-in sound (or "Random" from those)
     * becomes Dawn, the default. Everything else plays as chosen.
     */
    fun soundFor(uri: String?, pro: Boolean): String? {
        if (pro || uri == null) return uri
        if (uri.startsWith("soalarm:random/")) {
            val g = uri.removePrefix("soalarm:random/")
            return if (g == SoundGroup.FUN.name || g == SoundGroup.LOUD.name) null else uri
        }
        if (uri.startsWith("soalarm:sound/")) {
            val song = Catalog.byId(uri.removePrefix("soalarm:sound/")) ?: return uri
            return if (song.section in PRO_SOUND_SECTIONS) null else uri
        }
        return uri
    }

    /** Wallpaper type a free user sees on the ringing screen: Pro realms become plain. */
    fun wallpaperFor(type: String, pro: Boolean): String = if (realmLocked(type, pro)) "NONE" else type

    /** Wake-up check and Smart wake are Pro: off for free users. */
    fun minutesFor(minutes: Int, pro: Boolean): Int = if (pro) minutes else 0

    /** The editor's note: this alarm uses something that needs Pro. */
    fun usesPro(steps: List<ChallengeStep>, wakeCheckMinutes: Int, smartWakeMinutes: Int, soundUri: String?): Boolean =
        steps.size > FREE_CHALLENGE_SLOTS || steps.any { it.type in PRO_CHALLENGES } ||
            wakeCheckMinutes > 0 || smartWakeMinutes > 0 || soundFor(soundUri, pro = false) != soundUri
}
