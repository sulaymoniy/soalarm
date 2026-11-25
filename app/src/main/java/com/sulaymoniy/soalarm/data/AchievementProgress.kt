package com.sulaymoniy.soalarm.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

enum class ProgressUnit { KM, RUNS, MORNINGS, WEEKS, TIMES, DAYS, WEEKENDS }

/** How far towards a badge: [current] of [target] [unit]. */
data class BadgeProgress(val current: Double, val target: Double, val unit: ProgressUnit) {
    val fraction: Float get() = if (target <= 0) 1f else (current / target).toFloat().coerceIn(0f, 1f)
}

/**
 * Progress towards every achievement (for the ring and "3.2 / 5 km" on locked badges),
 * computed from the same runs and wake log. Pure Kotlin, unit tested.
 */
object AchievementProgress {
    private fun dateOf(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    private fun weekend(d: LocalDate) = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY


    fun run(runs: List<Run>, logs: List<WakeLog>, weeklyGoalKm: Double, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)): Map<String, BadgeProgress> {
        val longest = runs.maxOfOrNull { it.distanceM / 1000 } ?: 0.0
        val total = runs.sumOf { it.distanceM } / 1000
        val thisMonth = runs.filter { YearMonth.from(dateOf(it.startedAt, zone)) == YearMonth.from(today) }.sumOf { it.distanceM } / 1000
        val bestWeeks = Achievements.goalWeekRuns(runs, weeklyGoalKm, zone).maxOfOrNull { it.size } ?: 0
        val longestWeekend = runs.filter { weekend(dateOf(it.startedAt, zone)) }.maxOfOrNull { it.distanceM / 1000 } ?: 0.0
        val out = mutableMapOf<String, BadgeProgress>()
        out["first_run"] = BadgeProgress(minOf(1, runs.size).toDouble(), 1.0, ProgressUnit.RUNS)
        out["first_1k"] = BadgeProgress(minOf(longest, 1.0), 1.0, ProgressUnit.KM)
        out["run_5k"] = BadgeProgress(minOf(longest, 5.0), 5.0, ProgressUnit.KM)
        out["run_10k"] = BadgeProgress(minOf(longest, 10.0), 10.0, ProgressUnit.KM)
        out["run_half"] = BadgeProgress(minOf(longest, 21.1), 21.1, ProgressUnit.KM)
        Achievements.MONTH_KM.forEach { out["month_$it"] = BadgeProgress(minOf(thisMonth, it.toDouble()), it.toDouble(), ProgressUnit.KM) }
        Achievements.WEEK_STREAKS.forEach { out["wstreak_$it"] = BadgeProgress(minOf(bestWeeks, it).toDouble(), it.toDouble(), ProgressUnit.WEEKS) }
        Achievements.WEEKEND_KM.forEach { out["weekend_$it"] = BadgeProgress(minOf(longestWeekend, it.toDouble()), it.toDouble(), ProgressUnit.KM) }
        Achievements.RUN_TOTALS.forEach { out["total_$it"] = BadgeProgress(minOf(total, it.toDouble()), it.toDouble(), ProgressUnit.KM) }
        for (id in listOf("early_run", "night_run", "wake_and_run", "negative_split")) out[id] = BadgeProgress(0.0, 1.0, ProgressUnit.TIMES)
        return out
    }

    /** Same rules as earning (see Achievements.wakeProgress). */
    /** Same rules as earning (see Achievements.wakeProgress). */
    fun wake(logs: List<WakeLog>, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)): Map<String, BadgeProgress> =
        Achievements.wakeProgress(logs, zone, today)
}
