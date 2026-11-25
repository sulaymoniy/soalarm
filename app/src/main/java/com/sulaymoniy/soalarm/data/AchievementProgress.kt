package com.sulaymoniy.soalarm.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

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

    /** Longest run of consecutive items (each next = previous + 1 step). */
    private fun <T : Comparable<T>> longestRun(items: List<T>, next: (T) -> T): Int {
        var best = 0
        var run = 0
        var prev: T? = null
        for (x in items.sorted()) {
            run = if (prev != null && next(prev) == x) run + 1 else 1
            best = maxOf(best, run)
            prev = x
        }
        return best
    }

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

    fun wake(logs: List<WakeLog>, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)): Map<String, BadgeProgress> {
        val done = logs.filter { it.completed }
        val clean = Levels.successfulDays(logs)
        val bestStreak = Streaks.summarize(logs, today).best
        fun count(type: String) = done.count { l -> Achievements.steps(l).any { it.type == type } }.toDouble()
        val snoozeFree = logs.groupBy { LocalDate.parse(it.date) }.filter { (_, l) -> l.all { it.completed && it.snoozesUsed == 0 } }.keys.toList()
        val weekends = done.map { LocalDate.parse(it.date) }.filter(::weekend).map { it.with(TemporalAdjusters.previousOrSame(DayOfWeek.SATURDAY)) }.distinct()
        val early = done.count { Instant.ofEpochMilli(it.ringAt).atZone(zone).hour < 6 }.toDouble()
        val monthClean = clean.count { YearMonth.from(it) == YearMonth.from(today) }.toDouble()
        val out = mutableMapOf<String, BadgeProgress>()
        out["first_morning"] = BadgeProgress(minOf(1, clean.size).toDouble(), 1.0, ProgressUnit.MORNINGS)
        Achievements.STREAKS.forEach { out["streak_$it"] = BadgeProgress(minOf(bestStreak, it).toDouble(), it.toDouble(), ProgressUnit.MORNINGS) }
        out["snooze_free_week"] = BadgeProgress(minOf(longestRun(snoozeFree) { it.plusDays(1) }, 7).toDouble(), 7.0, ProgressUnit.DAYS)
        out["clean_hands"] = BadgeProgress(minOf(count(Challenge.WASH), 50.0), 50.0, ProgressUnit.TIMES)
        out["iron_will"] = BadgeProgress(0.0, 1.0, ProgressUnit.TIMES)
        out["dawn_patrol"] = BadgeProgress(minOf(early, 10.0), 10.0, ProgressUnit.MORNINGS)
        out["promise_keeper"] = BadgeProgress(minOf(count(Challenge.PROMISE), 30.0), 30.0, ProgressUnit.TIMES)
        out["weekend_warrior"] = BadgeProgress(minOf(longestRun(weekends) { it.plusWeeks(1) }, 4).toDouble(), 4.0, ProgressUnit.WEEKENDS)
        out["fresh_air"] = BadgeProgress(minOf(count(Challenge.RUN_START), 10.0), 10.0, ProgressUnit.TIMES)
        out["full_glass"] = BadgeProgress(minOf(count(Challenge.WATER), 30.0), 30.0, ProgressUnit.TIMES)
        out["stair_climber"] = BadgeProgress(minOf(count(Challenge.STAIRS), 20.0), 20.0, ProgressUnit.TIMES)
        Achievements.MONTHLY_MORNINGS.forEach { n ->
            val target = if (n == 0) 20.0 else n.toDouble()
            out["month_mornings_$n"] = BadgeProgress(minOf(monthClean, target), target, ProgressUnit.MORNINGS)
        }
        return out
    }
}
