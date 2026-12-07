package com.sulaymoniy.soalarm.data

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str

/** One wake-up challenge in an alarm's list, with its one setting (level, count or steps). */
data class ChallengeStep(val type: String, val amount: Int)

/**
 * An alarm runs up to [MAX] challenges in order; the alarm stops after the last one.
 * Stored as "TYPE:amount,TYPE:amount". Alarms from before this list (empty string) use their
 * single challenge and its settings. Pure Kotlin, unit tested.
 */
object ChallengeSteps {
    const val MAX = 5

    private val MATH_LEVELS = listOf(str(R.string.easy), str(R.string.medium), str(R.string.hard), str(R.string.very_hard), str(R.string.holy_moly))

    fun encode(steps: List<ChallengeStep>): String = steps.take(MAX).joinToString(",") { "${it.type}:${it.amount}" }

    fun decode(text: String): List<ChallengeStep> = text.split(",").mapNotNull { part ->
        val (type, amount) = part.split(":").let { it.getOrNull(0).orEmpty() to it.getOrNull(1)?.toIntOrNull() }
        if (type.isBlank()) null else ChallengeStep(type, amount ?: defaultAmount(type))
    }.take(MAX)

    /**
     * An alarm's steps as this build can run them. The store build has no water challenge yet,
     * so those alarms ring with "Wash hands" (past wake-ups keep what they really were).
     */
    fun forThisBuild(steps: List<ChallengeStep>): List<ChallengeStep> =
        if (com.sulaymoniy.soalarm.Features.WATER_CHALLENGE) steps
        else steps.map { if (it.type == Challenge.WATER) ChallengeStep(Challenge.WASH, defaultAmount(Challenge.WASH)) else it }

    /** The alarm's list, or its single (older) challenge. */
    fun of(alarm: Alarm): List<ChallengeStep> =
        forThisBuild(decode(alarm.challenges).ifEmpty { listOf(legacy(alarm.challengeType, alarm.mathLevel, alarm.stairsSteps, alarm.pushupCount)) })

    fun legacy(type: String, mathLevel: Int, stairsSteps: Int, pushupCount: Int): ChallengeStep = ChallengeStep(
        type,
        when (type) {
            Challenge.MATH -> mathLevel
            Challenge.STAIRS -> stairsSteps
            Challenge.PUSHUPS -> pushupCount
            else -> 0
        },
    )

    fun defaultAmount(type: String): Int = when (type) {
        Challenge.MATH -> 1
        Challenge.STAIRS -> 15
        Challenge.PUSHUPS -> 10
        Challenge.SQUATS -> 15
        else -> 0
    }

    fun title(type: String): String = when (type) {
        Challenge.WASH -> str(R.string.wash_hands)
        Challenge.MATH -> str(R.string.math)
        Challenge.SCAN -> str(R.string.scan_code)
        Challenge.STAIRS -> str(R.string.stairs)
        Challenge.PUSHUPS -> str(R.string.push_ups)
        Challenge.SQUATS -> str(R.string.squats)
        Challenge.WATER -> str(R.string.drink_water)
        Challenge.PROMISE -> str(R.string.say_promise)
        Challenge.RUN_START -> str(R.string.step_outside)
        else -> str(R.string.challenge)
    }

    /** Short tile text: "Math · Hard", "Push-ups · 10", "Stairs · 15". */
    fun label(step: ChallengeStep): String = when (step.type) {
        Challenge.MATH -> str(R.string.math_x, MATH_LEVELS.getOrElse(step.amount) { str(R.string.medium) })
        Challenge.STAIRS -> str(R.string.stairs_x, step.amount)
        Challenge.PUSHUPS -> str(R.string.push_ups_x, step.amount)
        Challenge.SQUATS -> str(R.string.squats_x, step.amount)
        else -> title(step.type)
    }

    fun icon(type: String): String = when (type) {
        Challenge.WASH -> "🧼"
        Challenge.MATH -> "➗"
        Challenge.SCAN -> "🔍"
        Challenge.STAIRS -> "🪜"
        Challenge.PUSHUPS -> "💪"
        Challenge.SQUATS -> "🦵"
        Challenge.WATER -> "🥛"
        Challenge.PROMISE -> "🗣️"
        Challenge.RUN_START -> "🚶"
        else -> "⭐"
    }
}
