package com.sulaymoniy.soalarm.data

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.plural
import com.sulaymoniy.soalarm.i18n.str
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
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
    /** Group on the achievements screen. */
    val section: String = "",
    /** Earned again and again ("N times"). */
    val repeatable: Boolean = false,
)

/**
 * An achievement and when it was (last) earned; null = locked. [runId] is the run that earned
 * it, [times] how often a repeatable one was earned, [note] extra text such as the best streak.
 */
data class Earned(val def: AchievementDef, val date: LocalDate?, val runId: Long? = null, val times: Int = 0, val note: String? = null) {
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
    private const val GOLD = 0xFFE8B54A
    private const val LILAC = 0xFF8A7CC8
    private const val SOAP = 0xFF9FD8CF
    private const val WATER = 0xFF4FA3D9
    private const val DEEP = 0xFF4766C4
    private const val SKY = 0xFF9CC9E8

    // Monthly tiers: our own warm metal tones.
    const val COPPER = 0xFFC9825B
    const val SILVER = 0xFFB9C3D6
    const val GOLD_TIER = 0xFFE8B54A
    const val PLATINUM = 0xFFDDE6F2
    private val TIERS = listOf(str(R.string.copper) to COPPER, str(R.string.silver) to SILVER, str(R.string.gold) to GOLD_TIER, str(R.string.platinum) to PLATINUM)

    const val S_MORNINGS = "Mornings"
    const val S_MONTHLY_MORNINGS = "Monthly mornings"
    const val S_FIRST = "First steps"
    const val S_MONTHLY_KM = "Monthly distance"
    const val S_WEEKS = "Week streaks"
    const val S_WEEKEND = "Weekend runs"
    const val S_MORE = "More"

    private fun w(id: String, title: String, how: String, label: String, color: Long, bubble: Boolean = false, section: String = S_MORNINGS, repeatable: Boolean = false) =
        AchievementDef(id, AchievementKind.WAKE, title, how, label, color, bubble, section, repeatable)
    private fun r(id: String, title: String, how: String, label: String, color: Long, section: String, repeatable: Boolean = false) =
        AchievementDef(id, AchievementKind.RUN, title, how, label, color, false, section, repeatable)

    val STREAKS = listOf(3, 7, 30, 100, 365)
    val MONTHLY_MORNINGS = listOf(10, 20, 25, 0) // 0 = every morning of the month

    val WAKE: List<AchievementDef> = listOf(
        w("first_morning", str(R.string.first_morning), str(R.string.finish_your_first_alarm_without_a), "1", PEACH),
    ) + STREAKS.map { n ->
        w("streak_$n", plural(R.plurals.pl_morning_streak, n, n), plural(R.plurals.pl_clean_mornings_row, n, n), "$n×", if (n >= 100) GOLD else DAWN, bubble = true)
    } + listOf(
        w("snooze_free_week", str(R.string.snooze_free_week), str(R.string.t_7_days_in_a_row_with), "7d", SOAP),
        w("clean_hands", str(R.string.clean_hands_50), str(R.string.do_the_hand_washing_challenge_50), "50", SOAP, bubble = true),
        w("iron_will", str(R.string.iron_will), str(R.string.solve_a_holy_moly_math_challenge), "HM", LILAC),
        w("dawn_patrol", str(R.string.dawn_patrol), str(R.string.finish_10_alarms_that_ring_before), "<6", DAWN, bubble = true),
        w("promise_keeper", str(R.string.promise_keeper), str(R.string.say_your_promise_30_times), "30", PEACH),
        w("weekend_warrior", str(R.string.weekend_warrior), str(R.string.finish_an_alarm_4_weekends_in), "4W", GOLD),
        w("fresh_air", str(R.string.fresh_air), str(R.string.step_outside_10_times), "10", SKY, bubble = true),
        w("full_glass", str(R.string.full_glass), str(R.string.drink_your_water_30_times), "30", WATER),
        w("stair_climber", str(R.string.stair_climber), str(R.string.finish_the_stairs_challenge_20_times), "20", LILAC, bubble = true),
    ) + MONTHLY_MORNINGS.mapIndexed { i, n ->
        val (tier, color) = TIERS[i]
        w(
            "month_mornings_$n", str(R.string.x_month, tier),
            if (n == 0) str(R.string.every_morning_with_an_alarm_in) else str(R.string.x_snooze_free_mornings_in_one, n),
            if (n == 0) "ALL" else "$n", color, section = S_MONTHLY_MORNINGS, repeatable = true,
        )
    }

    val MONTH_KM = listOf(25, 50, 100, 200)
    val WEEK_STREAKS = listOf(3, 6, 12, 26, 52)
    val WEEKEND_KM = listOf(1, 5, 10)
    val RUN_TOTALS = listOf(50, 100, 500)

    val RUN: List<AchievementDef> = listOf(
        r("first_run", str(R.string.first_run), str(R.string.finish_your_first_run), "1", SKY, S_FIRST),
        r("first_1k", str(R.string.first_1k), str(R.string.run_1_km_in_one_go), "1K", SKY, S_FIRST),
        r("run_5k", str(R.string.first_5k), str(R.string.run_5_km_in_one_go), "5K", WATER, S_FIRST),
        r("run_10k", str(R.string.first_10k), str(R.string.run_10_km_in_one_go), "10K", WATER, S_FIRST),
    ) + MONTH_KM.mapIndexed { i, km ->
        val (tier, color) = TIERS[i]
        r("month_$km", str(R.string.x_month, tier), str(R.string.run_x_km_in_one_calendar, km), "$km", color, S_MONTHLY_KM, repeatable = true)
    } + WEEK_STREAKS.map { n ->
        r("wstreak_$n", str(R.string.x_weeks, n), str(R.string.meet_your_weekly_goal_x_weeks, n), "$n×", if (n >= 26) DEEP else WATER, S_WEEKS, repeatable = true)
    } + WEEKEND_KM.map { km ->
        r("weekend_$km", str(R.string.weekend_x_k, km), str(R.string.run_x_km_on_a_saturday, km), "${km}K", if (km >= 10) GOLD else PEACH, S_WEEKEND, repeatable = true)
    } + listOf(
        r("run_half", str(R.string.half), str(R.string.run_21_1_km_in_one), "21K", DEEP, S_MORE),
        r("early_run", str(R.string.early_bird_run), str(R.string.start_a_run_before_7_00), "<7", PEACH, S_MORE),
        r("night_run", str(R.string.night_owl_run), str(R.string.start_a_run_after_21_00), ">21", LILAC, S_MORE),
    ) + RUN_TOTALS.map { n ->
        r("total_$n", str(R.string.x_km_total, n), str(R.string.run_x_km_in_total, n), "$n", if (n >= 500) DEEP else WATER, S_MORE)
    } + listOf(
        r("wake_and_run", str(R.string.wake_and_run), str(R.string.start_a_run_within_30_minutes), "W+R", DAWN, S_MORE),
        r("negative_split", str(R.string.negative_split), str(R.string.run_the_second_half_faster_than), "NEG", SOAP, S_MORE),
    )

    private fun dateOf(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    private fun timeOf(ms: Long, zone: ZoneId): LocalDateTime = Instant.ofEpochMilli(ms).atZone(zone).toLocalDateTime()
    private fun monday(d: LocalDate) = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    private fun weekend(d: LocalDate) = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY

    /** Every challenge done in a wake-up (old logs only know their one challenge type, with amount -1). */
    fun steps(log: WakeLog): List<ChallengeStep> =
        ChallengeSteps.decode(log.challenges).ifEmpty { listOf(ChallengeStep(log.challengeType, -1)) }

    /**
     * A math step's amount is its level (0 easy .. 4 Holy moly, see MathLevel), not the number
     * of problems (that is a separate setting). Old logs (amount -1) don't know their level.
     */
    const val HOLY_MOLY_LEVEL = 4

    /** The date the [n]th matching item happened, from a date-sorted list. */
    private fun nth(dates: List<LocalDate>, n: Int): LocalDate? = dates.sorted().getOrNull(n - 1)

    /**
     * The clean-run length on every logged day, in date order. Streak rule: only the first alarm
     * of a day counts, and days without an alarm are skipped (they don't break a run).
     */
    private fun cleanRuns(logs: List<WakeLog>): List<Pair<LocalDate, Int>> {
        var run = 0
        return logs.groupBy { LocalDate.parse(it.date) }.toSortedMap()
            .map { (d, l) ->
                run = if (Streaks.dayStatus(l.minBy { it.ringAt }) == DayStatus.CLEAN) run + 1 else 0
                d to run
            }
    }

    /** Weekends in a row (by their Saturday) with a finished alarm: (first finished day of that weekend, run length). */
    private fun weekendRuns(done: List<WakeLog>): List<Pair<LocalDate, Int>> {
        var run = 0
        var prev: LocalDate? = null
        return done.map { LocalDate.parse(it.date) }.filter(::weekend)
            .groupBy { it.with(TemporalAdjusters.previousOrSame(DayOfWeek.SATURDAY)) }
            .mapValues { (_, d) -> d.min() }.toSortedMap()
            .map { (sat, first) ->
                run = if (prev?.plusWeeks(1) == sat) run + 1 else 1
                prev = sat
                first to run
            }
    }

    /** Everything the wake rules look at, computed once from the log. */
    private class WakeFacts(logs: List<WakeLog>, zone: ZoneId, val today: LocalDate) {
        val done = logs.filter { it.completed }.sortedBy { it.ringAt }
        /** Days whose first alarm was finished without a snooze. */
        val clean = Levels.successfulDays(logs)
        val cleanRuns = cleanRuns(logs)
        val weekendRuns = weekendRuns(done)
        /** Dawn patrol: mornings with a finished alarm that rang before 6:00 (snoozing allowed; one per day). */
        val dawn = done.filter { timeOf(it.ringAt, zone).hour < 6 }.map { LocalDate.parse(it.date) }.distinct().sorted()
        /** Iron will: finished wake-ups that included a Holy moly math step. */
        val holyMoly = done.filter { l -> steps(l).any { it.type == Challenge.MATH && it.amount == HOLY_MOLY_LEVEL } }.map { LocalDate.parse(it.date) }
        /** Finished wake-ups that included a [type] step (counted per wake-up). */
        fun count(type: String) = done.filter { l -> steps(l).any { it.type == type } }.map { LocalDate.parse(it.date) }.sorted()
        val cleanByMonth = clean.groupBy { YearMonth.from(it) }
        val loggedByMonth = logs.groupBy { YearMonth.from(LocalDate.parse(it.date)) }.mapValues { (_, l) -> l.map { it.date }.distinct().size }

        /** Monthly mornings: the day each month reached [n] clean mornings (0 = every logged morning, at least 20, month over). */
        fun monthlyHits(n: Int): List<LocalDate> = cleanByMonth.entries.sortedBy { it.key }.mapNotNull { (ym, days) ->
            when {
                n > 0 && days.size >= n -> days.sorted()[n - 1]
                n == 0 && days.size >= 20 && days.size == loggedByMonth[ym] && ym.isBefore(YearMonth.from(today)) -> days.max()
                else -> null
            }
        }
    }

    /** One wake achievement's state: when it was (last) earned, how often, and the progress towards it. */
    private class WakeState(val date: LocalDate?, val progress: BadgeProgress, val times: Int = 0)

    /** The single place each wake rule lives, so earning and the progress ring can't disagree. */
    private fun wakeState(id: String, f: WakeFacts): WakeState {
        fun count(dates: List<LocalDate>, n: Int, unit: ProgressUnit) =
            WakeState(nth(dates, n), BadgeProgress(minOf(dates.size, n).toDouble(), n.toDouble(), unit))
        fun inARow(runs: List<Pair<LocalDate, Int>>, n: Int, unit: ProgressUnit) =
            WakeState(runs.firstOrNull { it.second >= n }?.first, BadgeProgress(minOf(runs.maxOfOrNull { it.second } ?: 0, n).toDouble(), n.toDouble(), unit))
        if (id.startsWith("month_mornings_")) {
            val n = id.removePrefix("month_mornings_").toInt()
            val hits = f.monthlyHits(n)
            val month = YearMonth.from(f.today)
            val cleanNow = f.cleanByMonth[month].orEmpty().size
            // "Every morning": no progress once a morning this month wasn't clean.
            val current = if (n == 0 && cleanNow < (f.loggedByMonth[month] ?: 0)) 0 else cleanNow
            val target = if (n == 0) 20 else n
            return WakeState(hits.lastOrNull(), BadgeProgress(minOf(current, target).toDouble(), target.toDouble(), ProgressUnit.MORNINGS), hits.size)
        }
        if (id.startsWith("streak_")) return inARow(f.cleanRuns, id.removePrefix("streak_").toInt(), ProgressUnit.MORNINGS)
        return when (id) {
            "first_morning" -> count(f.clean, 1, ProgressUnit.MORNINGS)
            "snooze_free_week" -> inARow(f.cleanRuns, 7, ProgressUnit.MORNINGS)
            "clean_hands" -> count(f.count(Challenge.WASH), 50, ProgressUnit.TIMES)
            "iron_will" -> count(f.holyMoly, 1, ProgressUnit.TIMES)
            "dawn_patrol" -> count(f.dawn, 10, ProgressUnit.MORNINGS)
            "promise_keeper" -> count(f.count(Challenge.PROMISE), 30, ProgressUnit.TIMES)
            "weekend_warrior" -> inARow(f.weekendRuns, 4, ProgressUnit.WEEKENDS)
            "fresh_air" -> count(f.count(Challenge.RUN_START), 10, ProgressUnit.TIMES)
            "full_glass" -> count(f.count(Challenge.WATER), 30, ProgressUnit.TIMES)
            "stair_climber" -> count(f.count(Challenge.STAIRS), 20, ProgressUnit.TIMES)
            else -> error("No wake rule for $id")
        }
    }

    fun wake(logs: List<WakeLog>, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)): List<Earned> {
        val f = WakeFacts(logs, zone, today)
        return WAKE.map { def -> wakeState(def.id, f).let { Earned(def, it.date, times = it.times) } }
    }

    /** Progress towards every wake achievement, by exactly the rules that earn them. */
    fun wakeProgress(logs: List<WakeLog>, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)): Map<String, BadgeProgress> {
        val f = WakeFacts(logs, zone, today)
        return WAKE.associate { it.id to wakeState(it.id, f).progress }
    }

    /** True when the second half of the run (by whole km) was faster than the first. */
    fun negativeSplit(run: Run): Boolean {
        val km = run.kmTimes().filter { it > 0 }
        if (km.size < 2) return false
        val half = km.size / 2
        return km.takeLast(half).sum() < km.take(half).sum()
    }

    /** Runs of consecutive weeks that met the goal: each is the list of its weeks' runs. */
    fun goalWeekRuns(runs: List<Run>, weeklyGoalKm: Double, zone: ZoneId = ZoneId.systemDefault()): List<List<List<Run>>> {
        if (weeklyGoalKm <= 0) return emptyList()
        val byWeek = runs.sortedBy { it.startedAt }.groupBy { monday(dateOf(it.startedAt, zone)) }
        val met = byWeek.filter { (_, r) -> r.sumOf { it.distanceM } / 1000 >= weeklyGoalKm }.toSortedMap()
        val out = mutableListOf<MutableList<List<Run>>>()
        var prev: LocalDate? = null
        for ((wk, r) in met) {
            if (prev == null || prev.plusWeeks(1) != wk) out += mutableListOf<List<Run>>()
            out.last() += r
            prev = wk
        }
        return out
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

        // Monthly distance (repeatable): the run that crossed the tier, per month.
        val byMonth = sorted.groupBy { YearMonth.from(dateOf(it.startedAt, zone)) }.toSortedMap()
        val monthHits = MONTH_KM.associateWith { km ->
            byMonth.values.mapNotNull { month ->
                var acc = 0.0
                month.firstOrNull { acc += it.distanceM / 1000; acc >= km }
            }
        }

        // Week streaks (repeatable): every streak that reached N weeks counts once.
        val streaks = goalWeekRuns(sorted, weeklyGoalKm, zone)
        val best = streaks.maxOfOrNull { it.size } ?: 0
        val weekHits = WEEK_STREAKS.associateWith { n -> streaks.filter { it.size >= n }.map { it[n - 1].last() } }

        // Weekend runs (repeatable).
        val weekendHits = WEEKEND_KM.associateWith { km -> sorted.filter { it.distanceM >= km * 1000 && weekend(dateOf(it.startedAt, zone)) } }

        val alarmsDone = logs.filter { it.completed && it.dismissedAt > 0 }.map { it.dismissedAt }
        val wakeAndRun = first { r -> alarmsDone.any { d -> r.startedAt >= d && r.startedAt - d <= 30 * 60_000L } }

        fun repeat(def: AchievementDef, hits: List<Run>, note: String? = null) =
            Earned(def, hits.lastOrNull()?.let { dateOf(it.startedAt, zone) }, hits.lastOrNull()?.id, hits.size, note)

        return RUN.map { def ->
            when {
                def.id.startsWith("month_") -> return@map repeat(def, monthHits.getValue(def.id.removePrefix("month_").toInt()))
                def.id.startsWith("wstreak_") -> return@map repeat(
                    def, weekHits.getValue(def.id.removePrefix("wstreak_").toInt()),
                    if (best > 0) plural(R.plurals.pl_best_weeks, best, best) else null,
                )
                def.id.startsWith("weekend_") -> return@map repeat(def, weekendHits.getValue(def.id.removePrefix("weekend_").toInt()))
            }
            val hit: Run? = when (def.id) {
                "first_run" -> sorted.firstOrNull()
                "first_1k" -> first { it.distanceM >= 1000 }
                "run_5k" -> first { it.distanceM >= 5000 }
                "run_10k" -> first { it.distanceM >= 10_000 }
                "run_half" -> first { it.distanceM >= HALF_M }
                "early_run" -> first { timeOf(it.startedAt, zone).hour < 7 }
                "night_run" -> first { timeOf(it.startedAt, zone).hour >= 21 }
                "wake_and_run" -> wakeAndRun
                "negative_split" -> first(::negativeSplit)
                else -> if (def.id.startsWith("total_")) totals[def.id.removePrefix("total_").toInt()] else null
            }
            Earned(def, hit?.let { dateOf(it.startedAt, zone) }, hit?.id)
        }
    }

    /** Achievements earned by this run (for the small icons on activity cards). */
    fun forRun(all: List<Earned>, runId: Long): List<AchievementDef> = all.filter { it.runId == runId }.map { it.def }

    /** Most recently earned first. */
    fun latest(all: List<Earned>, count: Int): List<Earned> = all.filter { it.earned }.sortedByDescending { it.date }.take(count)

    // ---- Records ----

    const val MILE_M = 1609.344
    const val HALF_M = 21_097.5
    const val MARATHON_M = 42_195.0

    /** Moving time (ms) at [m] metres, interpolated between km splits and the run's end. */
    fun timeAt(run: Run, m: Double): Long? {
        if (m <= 0 || run.distanceM < m) return null
        val pts = mutableListOf(0.0 to 0L)
        run.splitList().forEachIndexed { i, t -> pts += (i + 1) * 1000.0 to t }
        if (run.distanceM > pts.last().first && run.movingMs > pts.last().second) pts += run.distanceM to run.movingMs
        for (i in 1 until pts.size) {
            val (d1, t1) = pts[i]
            if (d1 >= m) {
                val (d0, t0) = pts[i - 1]
                return (t0 + (t1 - t0) * (m - d0) / (d1 - d0)).toLong()
            }
        }
        return null
    }

    /** Time at 1 mile (kept for callers). */
    fun mileMs(run: Run): Long? = timeAt(run, MILE_M)

    /** Every run record in order; not reached yet = missing from [runRecords]. */
    val RUN_RECORD_TITLES = listOf(str(R.string.farthest_run), str(R.string.longest_run), str(R.string.fastest_1k), str(R.string.fastest_mile), str(R.string.fastest_5k), str(R.string.fastest_10k), str(R.string.fastest_half_marathon), str(R.string.fastest_marathon))
    val WAKE_RECORD_TITLES = listOf(str(R.string.earliest_wake_up), str(R.string.fastest_challenge), str(R.string.longest_streak))

    fun runRecords(runs: List<Run>, zone: ZoneId = ZoneId.systemDefault()): List<PersonalRecord> {
        fun rec(title: String, unit: RecordUnit, best: Pair<Run, Double>?) =
            best?.let { (r, v) -> PersonalRecord(title, v, unit, dateOf(r.startedAt, zone), r.id) }
        fun minOf(f: (Run) -> Double?) = runs.mapNotNull { r -> f(r)?.takeIf { it > 0 }?.let { r to it } }.minByOrNull { it.second }
        fun maxOf(f: (Run) -> Double?) = runs.mapNotNull { r -> f(r)?.takeIf { it > 0 }?.let { r to it } }.maxByOrNull { it.second }
        fun fastest(m: Double) = minOf { timeAt(it, m)?.toDouble() }
        return listOfNotNull(
            rec(RUN_RECORD_TITLES[0], RecordUnit.DISTANCE_M, maxOf { it.distanceM }),
            rec(RUN_RECORD_TITLES[1], RecordUnit.DURATION_MS, maxOf { it.movingMs.toDouble() }),
            rec(RUN_RECORD_TITLES[2], RecordUnit.DURATION_MS, minOf { r -> r.kmTimes().filter { it > 0 }.minOrNull()?.toDouble() }),
            rec(RUN_RECORD_TITLES[3], RecordUnit.DURATION_MS, fastest(MILE_M)),
            rec(RUN_RECORD_TITLES[4], RecordUnit.DURATION_MS, fastest(5000.0)),
            rec(RUN_RECORD_TITLES[5], RecordUnit.DURATION_MS, fastest(10_000.0)),
            rec(RUN_RECORD_TITLES[6], RecordUnit.DURATION_MS, fastest(HALF_M)),
            rec(RUN_RECORD_TITLES[7], RecordUnit.DURATION_MS, fastest(MARATHON_M)),
        )
    }

    fun wakeRecords(logs: List<WakeLog>, zone: ZoneId = ZoneId.systemDefault()): List<PersonalRecord> {
        val done = logs.filter { it.completed && it.dismissedAt > 0 }
        val earliest = done.minByOrNull { timeOf(it.dismissedAt, zone).toLocalTime() }
        val fastest = done.filter { it.challengeSeconds > 0 }.minByOrNull { it.challengeSeconds }
        val runs = cleanRuns(logs)
        val best = runs.maxOfOrNull { it.second }?.takeIf { it > 0 }
        return listOfNotNull(
            earliest?.let { l -> timeOf(l.dismissedAt, zone).let { t -> PersonalRecord(WAKE_RECORD_TITLES[0], (t.hour * 60 + t.minute).toDouble(), RecordUnit.CLOCK_MINUTES, t.toLocalDate()) } },
            fastest?.let { PersonalRecord(WAKE_RECORD_TITLES[1], it.challengeSeconds.toDouble(), RecordUnit.SECONDS, LocalDate.parse(it.date)) },
            best?.let { PersonalRecord(WAKE_RECORD_TITLES[2], it.toDouble(), RecordUnit.DAYS, runs.first { r -> r.second == it }.first) },
        )
    }
}
