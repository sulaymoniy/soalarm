package com.sulaymoniy.soalarm.alarm

import android.content.Context
import androidx.core.content.edit
import com.sulaymoniy.soalarm.data.Alarm
import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.data.ChallengeStep
import com.sulaymoniy.soalarm.data.ChallengeSteps

/**
 * Per-alarm settings the ringing service and screen need (challenge, wallpaper, sound
 * level, snooze...), copied to device-protected storage so they work before the first unlock,
 * when the database can't be read. Written every time an alarm is scheduled.
 */
data class RingExtras(
    val challengeType: String = Challenge.WASH,
    val mathLevel: Int = 1,
    val mathCount: Int = 3,
    val wallpaperType: String = "NONE",
    val wallpaperId: String? = null,
    val wallpaperUri: String? = null,
    val quick: Boolean = false,
    val preview: Boolean = false,
    val emoji: String = "",
    val label: String = "",
    val volume: Int = 100,
    val vibrate: Boolean = true,
    val gentleWakeSeconds: Int = 60,
    val snoozeMinutes: Int = 5,
    val snoozeMaxCount: Int = 0,
    val scanCodeValue: String? = null,
    val stairsSteps: Int = 15,
    val pushupCount: Int = 10,
    /** Only from the current step ([forStep]); not stored on its own. */
    val squatCount: Int = 15,
    val challenges: String = "",
    val wakeCheckMinutes: Int = 0,
    val preventPowerOff: Boolean = false,
    val surpriseMe: Boolean = false,
) {
    /** The challenges to run in order. */
    fun steps(): List<ChallengeStep> =
        ChallengeSteps.forThisBuild(ChallengeSteps.decode(challenges).ifEmpty { listOf(ChallengeSteps.legacy(challengeType, mathLevel, stairsSteps, pushupCount)) })

    /** These settings with [step] as the current challenge. */
    fun forStep(step: ChallengeStep): RingExtras = copy(
        challengeType = step.type,
        mathLevel = if (step.type == Challenge.MATH) step.amount else mathLevel,
        stairsSteps = if (step.type == Challenge.STAIRS) step.amount else stairsSteps,
        pushupCount = if (step.type == Challenge.PUSHUPS) step.amount else pushupCount,
        squatCount = if (step.type == Challenge.SQUATS) step.amount else squatCount,
    )

    /** Older saved values ("WASH") and anything unknown mean hand washing. */
    val challenge: String
        get() = when (challengeType) {
            Challenge.MATH -> Challenge.MATH
            Challenge.SCAN -> if (scanCodeValue.isNullOrEmpty()) Challenge.WASH else Challenge.SCAN
            Challenge.STAIRS, Challenge.PUSHUPS, Challenge.SQUATS, Challenge.WATER, Challenge.PROMISE, Challenge.RUN_START -> challengeType
            else -> Challenge.WASH
        }

    companion object {
        private const val PREFS = "ring_extras"

        /** Fake alarm id used by "Preview": never in the database, so nothing is changed. */
        const val PREVIEW_ID = 2_000_000_000L

        fun from(alarm: Alarm, preview: Boolean = false) = RingExtras(
            challengeType = alarm.challengeType,
            mathLevel = alarm.mathLevel,
            mathCount = alarm.mathCount,
            wallpaperType = alarm.wallpaperType,
            wallpaperId = alarm.wallpaperId,
            wallpaperUri = alarm.wallpaperUri,
            quick = alarm.quick,
            preview = preview,
            emoji = alarm.emoji,
            label = alarm.label,
            volume = alarm.volume,
            vibrate = alarm.vibrate,
            gentleWakeSeconds = alarm.gentleWakeSeconds,
            snoozeMinutes = alarm.snoozeMinutes,
            snoozeMaxCount = alarm.snoozeMaxCount,
            scanCodeValue = alarm.scanCodeValue,
            stairsSteps = alarm.stairsSteps,
            pushupCount = alarm.pushupCount,
            challenges = alarm.challenges,
            wakeCheckMinutes = alarm.wakeCheckMinutes,
            preventPowerOff = alarm.preventPowerOff,
            surpriseMe = alarm.surpriseMe,
        )

        fun save(context: Context, id: Long, extras: RingExtras) {
            prefs(context).edit {
                putString("${id}_challenge", extras.challengeType)
                putInt("${id}_level", extras.mathLevel)
                putInt("${id}_count", extras.mathCount)
                putString("${id}_wp_type", extras.wallpaperType)
                putString("${id}_wp_id", extras.wallpaperId)
                putString("${id}_wp_uri", extras.wallpaperUri)
                putBoolean("${id}_quick", extras.quick)
                putBoolean("${id}_preview", extras.preview)
                putString("${id}_emoji", extras.emoji)
                putString("${id}_label", extras.label)
                putInt("${id}_volume", extras.volume)
                putBoolean("${id}_vibrate", extras.vibrate)
                putInt("${id}_gentle", extras.gentleWakeSeconds)
                putInt("${id}_snooze_min", extras.snoozeMinutes)
                putInt("${id}_snooze_max", extras.snoozeMaxCount)
                putString("${id}_scan", extras.scanCodeValue)
                putInt("${id}_stairs", extras.stairsSteps)
                putInt("${id}_pushups", extras.pushupCount)
                putString("${id}_steps", extras.challenges)
                putInt("${id}_wake_check", extras.wakeCheckMinutes)
                putBoolean("${id}_power", extras.preventPowerOff)
                putBoolean("${id}_surprise", extras.surpriseMe)
            }
        }

        /** Settings for [id], or the defaults (wash, no wallpaper, no snooze) if none were saved. */
        fun load(context: Context, id: Long): RingExtras {
            val p = prefs(context)
            if (!p.contains("${id}_challenge")) return RingExtras()
            val d = RingExtras()
            return RingExtras(
                challengeType = p.getString("${id}_challenge", null) ?: Challenge.WASH,
                mathLevel = p.getInt("${id}_level", d.mathLevel),
                mathCount = p.getInt("${id}_count", d.mathCount),
                wallpaperType = p.getString("${id}_wp_type", null) ?: "NONE",
                wallpaperId = p.getString("${id}_wp_id", null),
                wallpaperUri = p.getString("${id}_wp_uri", null),
                quick = p.getBoolean("${id}_quick", false),
                preview = p.getBoolean("${id}_preview", false),
                emoji = p.getString("${id}_emoji", null).orEmpty(),
                label = p.getString("${id}_label", null).orEmpty(),
                volume = p.getInt("${id}_volume", d.volume),
                vibrate = p.getBoolean("${id}_vibrate", d.vibrate),
                gentleWakeSeconds = p.getInt("${id}_gentle", d.gentleWakeSeconds),
                snoozeMinutes = p.getInt("${id}_snooze_min", d.snoozeMinutes),
                snoozeMaxCount = p.getInt("${id}_snooze_max", d.snoozeMaxCount),
                scanCodeValue = p.getString("${id}_scan", null),
                stairsSteps = p.getInt("${id}_stairs", d.stairsSteps),
                pushupCount = p.getInt("${id}_pushups", d.pushupCount),
                challenges = p.getString("${id}_steps", null).orEmpty(),
                wakeCheckMinutes = p.getInt("${id}_wake_check", 0),
                preventPowerOff = p.getBoolean("${id}_power", false),
                surpriseMe = p.getBoolean("${id}_surprise", false),
            )
        }

        fun remove(context: Context, id: Long) {
            val prefix = "${id}_"
            val p = prefs(context)
            p.edit { p.all.keys.filter { it.startsWith(prefix) }.forEach { remove(it) } }
        }

        private fun prefs(context: Context) = DirectBoot.prefs(context, PREFS)
    }
}
