package com.sulaymoniy.soalarm.data

import java.time.LocalDate

/** How one day looks on the streak heatmap. */
enum class DayStatus { NONE, CLEAN, SNOOZED, MISSED }

data class StreakSummary(val current: Int, val best: Int, val days: Map<LocalDate, DayStatus>)

/**
 * Streak math over the wake log. A day is CLEAN when it has at least one dismissal and no
 * snooze was used that day, SNOOZED when any snooze was used. Days with no dismissal after
 * the first logged day are MISSED (earlier days are NONE). The current streak counts clean
 * days in a row ending today, or yesterday while today has no entry yet.
 */
object Streaks {
    fun summarize(logs: List<WakeLog>, today: LocalDate, heatmapDays: Int = 84): StreakSummary {
        val byDay: Map<LocalDate, DayStatus> = logs
            .groupBy { LocalDate.parse(it.date) }
            .mapValues { (_, list) -> if (list.any { it.snoozesUsed > 0 }) DayStatus.SNOOZED else DayStatus.CLEAN }
        val first = byDay.keys.minOrNull()

        fun status(day: LocalDate): DayStatus = byDay[day]
            ?: if (first != null && day > first && day <= today) DayStatus.MISSED else DayStatus.NONE

        // Current: walk back from today (or yesterday if today isn't logged yet).
        var day = if (byDay.containsKey(today)) today else today.minusDays(1)
        var current = 0
        while (byDay[day] == DayStatus.CLEAN) {
            current++
            day = day.minusDays(1)
        }

        // Best: longest run of consecutive clean days anywhere.
        var best = 0
        var run = 0
        var prev: LocalDate? = null
        for (d in byDay.keys.sorted()) {
            run = if (byDay[d] == DayStatus.CLEAN) (if (prev != null && prev.plusDays(1) == d && run > 0) run + 1 else 1) else 0
            best = maxOf(best, run)
            prev = d
        }

        val days = (0 until heatmapDays).associate { i ->
            val d = today.minusDays((heatmapDays - 1 - i).toLong())
            d to status(d)
        }
        return StreakSummary(current, maxOf(best, current), days)
    }
}
