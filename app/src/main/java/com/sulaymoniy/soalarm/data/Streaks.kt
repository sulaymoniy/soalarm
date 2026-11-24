package com.sulaymoniy.soalarm.data

import java.time.LocalDate

/** How one day looks on the streak heatmap. */
enum class DayStatus { NONE, CLEAN, SNOOZED, MISSED }

data class StreakSummary(val current: Int, val best: Int, val days: Map<LocalDate, DayStatus>)

/**
 * Streak rules over the wake log:
 * - Only the first real alarm of a day counts (earliest ring time).
 * - That day is CLEAN when its challenge was completed with no snooze; SNOOZED when a
 *   snooze was used; MISSED when the ring ended without completing the challenge.
 * - Days with no alarm (no log) are NONE and don't break the streak.
 * - The current streak counts CLEAN logged days back from the latest, stopping at the first
 *   SNOOZED or MISSED one.
 */
object Streaks {
    fun dayStatus(firstLogOfDay: WakeLog): DayStatus = when {
        !firstLogOfDay.completed -> DayStatus.MISSED
        firstLogOfDay.snoozesUsed > 0 -> DayStatus.SNOOZED
        else -> DayStatus.CLEAN
    }

    fun summarize(logs: List<WakeLog>, today: LocalDate, heatmapDays: Int = 84): StreakSummary {
        val byDay: Map<LocalDate, DayStatus> = logs
            .groupBy { LocalDate.parse(it.date) }
            .mapValues { (_, list) -> dayStatus(list.minBy { it.ringAt }) }
        val ordered = byDay.keys.filter { it <= today }.sorted()

        var current = 0
        for (d in ordered.asReversed()) {
            if (byDay[d] == DayStatus.CLEAN) current++ else break
        }

        var best = 0
        var run = 0
        for (d in ordered) {
            run = if (byDay[d] == DayStatus.CLEAN) run + 1 else 0
            best = maxOf(best, run)
        }

        val days = (0 until heatmapDays).associate { i ->
            val d = today.minusDays((heatmapDays - 1 - i).toLong())
            d to (byDay[d] ?: DayStatus.NONE)
        }
        return StreakSummary(current, best, days)
    }
}

/**
 * The same one-per-day rule for the live streak: only the first real alarm that rings on a
 * day can change it. Done (challenges, no snooze) adds a day; snoozed or unfinished resets to 0;
 * a later alarm that day changes nothing; days without an alarm change nothing.
 */
object StreakRules {
    /** Returns the new streak and whether this alarm counted. */
    fun next(current: Int, lastCountedDay: LocalDate?, day: LocalDate, clean: Boolean, firstRingOfDay: Boolean): Pair<Int, Boolean> {
        if (!firstRingOfDay) return current to false
        if (lastCountedDay != null && !day.isAfter(lastCountedDay)) return current to false
        return (if (clean) current + 1 else 0) to true
    }
}
