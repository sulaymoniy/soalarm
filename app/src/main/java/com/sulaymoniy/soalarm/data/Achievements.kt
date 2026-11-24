package com.sulaymoniy.soalarm.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class AchievementKind { WAKE, RUN }

/** One of SoAlarm's own achievements: a short bold [label] on a soap bar (wake) or drop (run). */
data class AchievementDef(
    val id: String,
    val kind: AchievementKind,
    val title: String,
    val how: String,
    val label: String,
    val color: Long,
    /** Wake badges drawn as a bubble instead of a soap bar. */
    val bubble: Boolean = false,
)

/** An achievement and when it was earned (null = locked). [runId] is the run that earned it. */
data class Earned(val def: AchievementDef, val date: LocalDate?, val runId: Long? = null) {
    val earned get() = date != null
}

enum class RecordUnit { DISTANCE_M, DURATION_MS, SECONDS, CLOCK_MINUTES, DAYS }

/** A personal best: [value] in [unit], set on [date] (by [runId] for runs). */
data class PersonalRecord(val title: String, val value: Double, val unit: RecordUnit, val date: LocalDate, val runId: Long? = null)

/**
 * Achievements and records computed from the run list and the wake log the app already
 * keeps, so everything is earned retroactively and nothing extra is stored. Pure Kotlin,
 * unit tested.
 */
object Achievements {
    private const val PEACH = 0xFFF4B183
    private const val DAWN = 0xFFEF8A6B
    private const val GOLD = 0xFFF5C46E
    private const val LILAC = 0xFF8A7CC8
    private const val SOAP = 0xFF9FD8CF
    private const val WATER = 0xFF4FA6C8
    private const val DEEP = 0xFF3267A6
    private const val SKY = 0xFF9CC3E6

    private fun w(id: String, title: String, how: String, label: String, color: Long, bubble: Boolean = false) =
        AchievementDef(id, AchievementKind.WAKE, title, how, label, color, bubble)
    private fun r(id: String, title: String, how: String, label: String, color: Long) =
        AchievementDef(id, AchievementKind.RUN, title, how, label, color)

    val STREAKS = listOf(3, 7, 30, 100, 365)

    val WAKE: List<AchievementDef> = listOf(
        w("first_morning", "First Morning", "Finish your first alarm without a snooze", "1", PEACH),
    ) + STREAKS.map { n ->
        w("streak_$n", "$n-Morning Streak", "Wake up clean $n mornings in a row", "$n×", if (n >= 100) GOLD else DAWN, bubble = true)
    } + listOf(
        w("snooze_free_week", "Snooze-Free Week", "7 days in a row with an alarm and no snooze", "7d", SOAP),
        w("clean_hands", "Clean Hands ×50", "Do the hand-washing challenge 50 times", "50", SOAP, bubble = true),
        w("iron_will", "Iron Will", "Solve a Holy moly math challenge", "HM", LILAC),
        w("dawn_patrol", "Dawn Patrol", "Finish 10 alarms that ring before 6:00", "<6", DAWN, bubble = true),
        w("promise_keeper", "Promise Keeper", "Say your promise 30 times", "30", PEACH),
        w("weekend_warrior", "Weekend Warrior", "Finish an alarm 4 weekends in a row", "4W", GOLD),
        w("fresh_air", "Fresh Air", "Step outside 10 times", "10", SKY, bubble = true),
        w("full_glass", "Full Glass", "Drink your water 30 times", "30", WATER),
        w("stair_climber", "Stair Climber", "Finish the stairs challenge 20 times", "20", LILAC, bubble = true),
    )

    val RUN_WEEKS = listOf(3, 5, 10)
    val RUN_TOTALS = listOf(50, 100, 500)

    val RUN: List<AchievementDef> = listOf(
        r("first_run", "First Run", "Finish your first run", "1", SKY),
        r("first_1k", "First 1K", "Run 1 km in one go", "1K", SKY),
        r("run_5k", "5K", "Run 5 km in one go", "5K", WATER),
        r("run_10k", "10K", "Run 10 km in one go", "10K", WATER),
        r("run_half", "Half", "Run 21.1 km in one go", "21K", DEEP),
    ) + RUN_WEEKS.map { n ->
        r("weeks_$n", "$n Weeks Strong", "Meet your weekly goal $n weeks in a row", "${n}W", if (n >= 10) DEEP else WATER)
    } + listOf(
        r("early_run", "Early Bird Run", "Start a run before 7:00", "<7", PEACH),
        r("night_run", "Night Owl Run", "Start a run after 21:00", ">21", LILAC),
    ) + RUN_TOTALS.map { n ->
        r("total_$n", "$n km Total", "Run $n km in total", "$n", if (n >= 500) DEEP else WATER)
    } + listOf(
        r("wake_and_run", "Wake & Run", "Start a run within 30 minutes of finishing an alarm", "W+R", DAWN),
        r("negative_split", "Negative Split", "Run the second half faster than the first (2 km or more)", "NEG", SOAP),
    )

    private fun dateOf(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    private fun timeOf(ms: Long, zone: ZoneId): LocalDateTime = Instant.ofEpochMilli(ms).atZone(zone).toLocalDateTime()
    private fun monday(d: LocalDate) = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Every challenge done in a wake-up (old logs only know their one challenge type). */
    fun steps(log: WakeLog): List<ChallengeStep> =
        ChallengeSteps.decode(log.challenges).ifEmpty { listOf(ChallengeStep(log.challengeType, -1)) }

    /** The date the [n]th matching item happened, from a date-sorted list. */
    private fun nth(dates: List<LocalDate>, n: Int): LocalDate? = dates.sorted().getOrNull(n - 1)

    /** Day each streak length was first reached (logged days only; days without alarms don't break it). */
    private fun streakDates(logs: List<WakeLog>): Map<Int, LocalDate> {
        val byDay = logs.groupBy { LocalDate.parse(it.date) }.mapValues { (_, l) -> Streaks.dayStatus(l.minBy { it.ringAt }) }
        val out = mutableMapOf<Int, LocalDate>()
        var run = 0
        for (d in byDay.keys.sorted()) {
            run = if (byDay[d] == DayStatus.CLEAN) run + 1 else 0
            if (run > 0 && run !in out) out[run] = d
        }
        return out
    }

    fun wake(logs: List<WakeLog>, zone: ZoneId = ZoneId.systemDefault()): List<Earned> {
        val done = logs.filter { it.completed }.sortedBy { it.ringAt }
        val clean = Levels.successfulDays(logs)
        val streaks = streakDates(logs)
        fun countOf(type: String) = done.filter { l -> steps(l).any { it.type == type } }.map { LocalDate.parse(it.date) }

        // Snooze-free week: 7 calendar days in a row, each with a finished alarm and no snooze that day.
        val snoozeFree = logs.groupBy { LocalDate.parse(it.date) }
            .filter { (_, l) -> l.all { it.completed && it.snoozesUsed == 0 } }.keys.sorted()
        var weekDate: LocalDate? = null
        var run = 0
        var prev: LocalDate? = null
        for (d in snoozeFree) {
            run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
            prev = d
            if (run >= 7) { weekDate = d; break }
        }

        // Weekend warrior: 4 weekends in a row (by their Saturday) with a finished alarm.
        val weekends = done.map { LocalDate.parse(it.date) }
            .filter { it.dayOfWeek == DayOfWeek.SATURDAY || it.dayOfWeek == DayOfWeek.SUNDAY }
            .groupBy { it.with(TemporalAdjusters.previousOrSame(DayOfWeek.SATURDAY)) }
            .mapValues { (_, d) -> d.min() }
        var warrior: LocalDate? = null
        run = 0
        prev = null
        for (sat in weekends.keys.sorted()) {
            run = if (prev != null && prev.plusWeeks(1) == sat) run + 1 else 1
            prev = sat
            if (run >= 4) { warrior = weekends[sat]; break }
        }

        val early = done.filter { timeOf(it.ringAt, zone).hour < 6 }.map { LocalDate.parse(it.date) }
        val ironWill = done.firstOrNull { l -> steps(l).any { it.type == Challenge.MATH && it.amount >= 4 } }

        return WAKE.map { def ->
            val date = when (def.id) {
                "first_morning" -> clean.firstOrNull()
                "snooze_free_week" -> weekDate
                "clean_hands" -> nth(countOf(Challenge.WASH), 50)
                "iron_will" -> ironWill?.let { LocalDate.parse(it.date) }
                "dawn_patrol" -> nth(early, 10)
                "promise_keeper" -> nth(countOf(Challenge.PROMISE), 30)
                "weekend_warrior" -> warrior
                "fresh_air" -> nth(countOf(Challenge.RUN_START), 10)
                "full_glass" -> nth(countOf(Challenge.WATER), 30)
                "stair_climber" -> nth(countOf(Challenge.STAIRS), 20)
                else -> def.id.removePrefix("streak_").toIntOrNull()?.let { streaks[it] }
            }
            Earned(def, date)
        }
    }

    /** True when the second half of the run (by whole km) was faster than the first. */
    fun negativeSplit(run: Run): Boolean {
        val km = run.kmTimes().filter { it > 0 }
        if (km.size < 2) return false
        val half = km.size / 2
        return km.takeLast(half).sum() < km.take(half).sum()
    }

    /** Weekly goal in km (a monthly goal counts as a quarter per week). */
    fun run(runs: List<Run>, logs: List<WakeLog>, weeklyGoalKm: Double, zone: ZoneId = ZoneId.systemDefault()): List<Earned> {
        val sorted = runs.sortedBy { it.startedAt }
        fun first(p: (Run) -> Boolean) = sorted.firstOrNull(p)

        // Cumulative distance.
        val totals = mutableMapOf<Int, Run>()
        var sum = 0.0
        for (r in sorted) {
            sum += r.distanceM / 1000
            RUN_TOTALS.filter { sum >= it && it !in totals }.forEach { totals[it] = r }
        }

        // Weeks in a row meeting the weekly goal; earned on the last run of the week that got there.
        val weeks = mutableMapOf<Int, Run>()
        if (weeklyGoalKm > 0) {
            val byWeek = sorted.groupBy { monday(dateOf(it.startedAt, zone)) }
            var streak = 0
            var prev: LocalDate? = null
            for (wk in byWeek.keys.sorted()) {
                val met = byWeek.getValue(wk).sumOf { it.distanceM } / 1000 >= weeklyGoalKm
                streak = when {
                    !met -> 0
                    prev != null && prev.plusWeeks(1) == wk -> streak + 1
                    else -> 1
                }
                if (met) prev = wk
                RUN_WEEKS.filter { streak >= it && it !in weeks }.forEach { weeks[it] = byWeek.getValue(wk).last() }
            }
        }

        val alarmsDone = logs.filter { it.completed && it.dismissedAt > 0 }.map { it.dismissedAt }
        val wakeAndRun = first { r -> alarmsDone.any { d -> r.startedAt >= d && r.startedAt - d <= 30 * 60_000L } }

        return RUN.map { def ->
            val hit: Run? = when (def.id) {
                "first_run" -> sorted.firstOrNull()
                "first_1k" -> first { it.distanceM >= 1000 }
                "run_5k" -> first { it.distanceM >= 5000 }
                "run_10k" -> first { it.distanceM >= 10_000 }
                "run_half" -> first { it.distanceM >= 21_097.5 }
                "early_run" -> first { timeOf(it.startedAt, zone).hour < 7 }
                "night_run" -> first { timeOf(it.startedAt, zone).hour >= 21 }
                "wake_and_run" -> wakeAndRun
                "negative_split" -> first(::negativeSplit)
                else -> when {
                    def.id.startsWith("weeks_") -> weeks[def.id.removePrefix("weeks_").toInt()]
                    def.id.startsWith("total_") -> totals[def.id.removePrefix("total_").toInt()]
                    else -> null
                }
            }
            Earned(def, hit?.let { dateOf(it.startedAt, zone) }, hit?.id)
        }
    }

    /** Achievements earned by this run (for the small icons on activity cards). */
    fun forRun(all: List<Earned>, runId: Long): List<AchievementDef> = all.filter { it.runId == runId }.map { it.def }

    /** Most recently earned first. */
    fun latest(all: List<Earned>, count: Int): List<Earned> = all.filter { it.earned }.sortedByDescending { it.date }.take(count)

    // ---- Records ----

    /** Time (ms) at 1 mile, from the km splits (linear between the 1st and 2nd km). */
    fun mileMs(run: Run): Long? {
        val s = run.splitList()
        if (s.size < 2) return null
        return (s[0] + (s[1] - s[0]) * 0.609344).toLong()
    }

    fun runRecords(runs: List<Run>, zone: ZoneId = ZoneId.systemDefault()): List<PersonalRecord> {
        fun rec(title: String, unit: RecordUnit, best: Pair<Run, Double>?) =
            best?.let { (r, v) -> PersonalRecord(title, v, unit, dateOf(r.startedAt, zone), r.id) }
        fun minOf(f: (Run) -> Double?) = runs.mapNotNull { r -> f(r)?.takeIf { it > 0 }?.let { r to it } }.minByOrNull { it.second }
        fun maxOf(f: (Run) -> Double?) = runs.mapNotNull { r -> f(r)?.takeIf { it > 0 }?.let { r to it } }.maxByOrNull { it.second }
        return listOfNotNull(
            rec("Farthest run", RecordUnit.DISTANCE_M, maxOf { it.distanceM }),
            rec("Longest run", RecordUnit.DURATION_MS, maxOf { it.movingMs.toDouble() }),
            rec("Fastest 1K", RecordUnit.DURATION_MS, minOf { r -> r.kmTimes().filter { it > 0 }.minOrNull()?.toDouble() }),
            rec("Fastest 1 mile", RecordUnit.DURATION_MS, minOf { mileMs(it)?.toDouble() }),
            rec("Fastest 5K", RecordUnit.DURATION_MS, minOf { it.splitList().getOrNull(4)?.toDouble() }),
            rec("Fastest 10K", RecordUnit.DURATION_MS, minOf { it.splitList().getOrNull(9)?.toDouble() }),
        )
    }

    fun wakeRecords(logs: List<WakeLog>, zone: ZoneId = ZoneId.systemDefault()): List<PersonalRecord> {
        val done = logs.filter { it.completed && it.dismissedAt > 0 }
        val earliest = done.minByOrNull { timeOf(it.dismissedAt, zone).toLocalTime() }
        val fastest = done.filter { it.challengeSeconds > 0 }.minByOrNull { it.challengeSeconds }
        val streaks = streakDates(logs)
        val best = streaks.keys.maxOrNull()
        return listOfNotNull(
            earliest?.let { l -> timeOf(l.dismissedAt, zone).let { t -> PersonalRecord("Earliest wake-up", (t.hour * 60 + t.minute).toDouble(), RecordUnit.CLOCK_MINUTES, t.toLocalDate()) } },
            fastest?.let { PersonalRecord("Fastest challenge", it.challengeSeconds.toDouble(), RecordUnit.SECONDS, LocalDate.parse(it.date)) },
            best?.let { PersonalRecord("Longest streak", it.toDouble(), RecordUnit.DAYS, streaks.getValue(it)) },
        )
    }
}
