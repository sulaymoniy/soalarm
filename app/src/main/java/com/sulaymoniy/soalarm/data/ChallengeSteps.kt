package com.sulaymoniy.soalarm.data

/** One wake-up challenge in an alarm's list, with its one setting (level, count or steps). */
data class ChallengeStep(val type: String, val amount: Int)

/**
 * An alarm runs up to [MAX] challenges in order; the alarm stops after the last one.
 * Stored as "TYPE:amount,TYPE:amount". Alarms from before this list (empty string) use their
 * single challenge and its settings. Pure Kotlin, unit tested.
 */
object ChallengeSteps {
    const val MAX = 5

    private val MATH_LEVELS = listOf("Easy", "Medium", "Hard", "Very hard", "Holy moly")

    fun encode(steps: List<ChallengeStep>): String = steps.take(MAX).joinToString(",") { "${it.type}:${it.amount}" }

    fun decode(text: String): List<ChallengeStep> = text.split(",").mapNotNull { part ->
        val (type, amount) = part.split(":").let { it.getOrNull(0).orEmpty() to it.getOrNull(1)?.toIntOrNull() }
        if (type.isBlank()) null else ChallengeStep(type, amount ?: defaultAmount(type))
    }.take(MAX)

    /** The alarm's list, or its single (older) challenge. */
    fun of(alarm: Alarm): List<ChallengeStep> =
        decode(alarm.challenges).ifEmpty { listOf(legacy(alarm.challengeType, alarm.mathLevel, alarm.stairsSteps, alarm.pushupCount)) }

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
        else -> 0
    }

    fun title(type: String): String = when (type) {
        Challenge.WASH -> "Wash hands"
        Challenge.MATH -> "Math"
        Challenge.SCAN -> "Scan code"
        Challenge.STAIRS -> "Stairs"
        Challenge.PUSHUPS -> "Push-ups"
        Challenge.WATER -> "Drink water"
        Challenge.PROMISE -> "Say promise"
        Challenge.RUN_START -> "Step outside"
        else -> "Challenge"
    }

    /** Short tile text: "Math · Hard", "Push-ups · 10", "Stairs · 15". */
    fun label(step: ChallengeStep): String = when (step.type) {
        Challenge.MATH -> "Math · ${MATH_LEVELS.getOrElse(step.amount) { "Medium" }}"
        Challenge.STAIRS -> "Stairs · ${step.amount}"
        Challenge.PUSHUPS -> "Push-ups · ${step.amount}"
        else -> title(step.type)
    }

    fun icon(type: String): String = when (type) {
        Challenge.WASH -> "🧼"
        Challenge.MATH -> "➗"
        Challenge.SCAN -> "🔍"
        Challenge.STAIRS -> "🪜"
        Challenge.PUSHUPS -> "💪"
        Challenge.WATER -> "🥛"
        Challenge.PROMISE -> "🗣️"
        Challenge.RUN_START -> "🚶"
        else -> "⭐"
    }
}
