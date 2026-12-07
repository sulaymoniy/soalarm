package com.sulaymoniy.soalarm.stats

import com.sulaymoniy.soalarm.data.Challenge

/**
 * Adaptive difficulty (opt-in per alarm): after 5 quick mornings in a row, suggest the next
 * level; when the fallback was needed on 3 of the last 5, suggest an easier one. Only ever a
 * suggestion: the level changes when the user taps it. Pure Kotlin, unit tested.
 */
object LevelAdvice {
    enum class Direction { HARDER, EASIER }

    data class Advice(val type: String, val from: Int, val to: Int, val direction: Direction)

    /** Mornings looked at. */
    const val WINDOW = 5

    /** "Quick": finished within a minute. */
    const val QUICK_MS = 60_000L

    /** Fallbacks out of the last [WINDOW] that make a level too hard. */
    const val TOO_HARD_FALLBACKS = 3

    /** The levels a challenge has, easiest first (math: level index; push-ups, stairs: counts). */
    fun levels(type: String): List<Int> = when (type) {
        Challenge.MATH -> listOf(0, 1, 2, 3, 4)
        Challenge.PUSHUPS -> listOf(5, 10, 15, 20)
        Challenge.SQUATS -> listOf(10, 15, 20, 30)
        Challenge.STAIRS -> listOf(10, 15, 20, 25, 30)
        else -> emptyList()
    }

    /**
     * [outcomes]: 'P'/'F'/'A' for each try since the level was last set (oldest first);
     * [timesMs]: completion times since then (oldest first).
     */
    fun advise(type: String, amount: Int, outcomes: String, timesMs: List<Long>): Advice? {
        val levels = levels(type)
        val at = levels.indexOf(amount)
        if (at < 0) return null
        val last = outcomes.takeLast(WINDOW)
        if (last.length < WINDOW) return null
        if (last.count { it == 'F' } >= TOO_HARD_FALLBACKS && at > 0) {
            return Advice(type, amount, levels[at - 1], Direction.EASIER)
        }
        val quick = last.all { it == 'P' } && timesMs.size >= WINDOW && timesMs.takeLast(WINDOW).all { it <= QUICK_MS }
        if (quick && at < levels.size - 1) return Advice(type, amount, levels[at + 1], Direction.HARDER)
        return null
    }
}
