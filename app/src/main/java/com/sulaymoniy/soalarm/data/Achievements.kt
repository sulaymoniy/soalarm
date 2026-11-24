package com.sulaymoniy.soalarm.data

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
    private val TIERS = listOf("Copper" to COPPER, "Silver" to SILVER, "Gold" to GOLD_TIER, "Platinum" to PLATINUM)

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
    ) + MONTHLY_MORNINGS.mapIndexed { i, n ->
        val (tier, color) = TIERS[i]
        w(
            "month_mornings_$n", "$tier Month",
            if (n == 0) "Every morning with an alarm in a month snooze-free (at least 20)" else "$n snooze-free mornings in one month",
            if (n == 0) "ALL" else "$n", color, section = S_MONTHLY_MORNINGS, repeatable = true,
        )
    }

    val MONTH_KM = listOf(25, 50, 100, 200)
    val WEEK_STREAKS = listOf(3, 6, 12, 26, 52)
    val WEEKEND_KM = listOf(1, 5, 10)
    val RUN_TOTALS = listOf(50, 100, 500)

    val RUN: List<AchievementDef> = listOf(
        r("first_run", "First Run", "Finish your first run", "1", SKY, S_FIRST),
        r("first_1k", "First 1K", "Run 1 km in one go", "1K", SKY, S_FIRST),
        r("run_5k", "First 5K", "Run 5 km in one go", "5K", WATER, S_FIRST),
        r("run_10k", "First 10K", "Run 10 km in one go", "10K", WATER, S_FIRST),
    ) + MONTH_KM.mapIndexed { i, km ->
        val (tier, color) = TIERS[i]
        r("month_$km", "$tier Month", "Run $km km in one calendar month", "$km", color, S_MONTHLY_KM, repeatable = true)
    } + WEEK_STREAKS.map { n ->
        r("wstreak_$n", "$n Weeks", "Meet your weekly goal $n weeks in a row", "$n×", if (n >= 26) DEEP else WATER, S_WEEKS, repeatable = true)
    } + WEEKEND_KM.map { km ->
        r("weekend_$km", "Weekend ${km}K", "Run $km km on a Saturday or Sunday", "${km}K", if (km >= 10) GOLD else PEACH, S_WEEKEND, repeatable = true)
    } + listOf(
        r("run_half", "Half", "Run 21.1 km in one go", "21K", DEEP, S_MORE),
        r("early_run", "Early Bird Run", "Start a run before 7:00", "<7", PEACH, S_MORE),
        r("night_run", "Night Owl Run", "Start a run after 21:00", ">21", LILAC, S_MORE),
    ) + RUN_TOTALS.map { n ->
        r("total_$n", "$n km Total", "Run $n km in total", "$n", if (n >= 500) DEEP else WATER, S_MORE)
    } + listOf(
        r("wake_and_run", "Wake & Run", "Start a run within 30 minutes of finishing an alarm", "W+R", DAWN, S_MORE),
        r("negative_split", "Negative Split", "Run the second half faster than the first (2 km or more)", "NEG", SOAP, S_MORE),
    )

    private fun dateOf(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    private fun timeOf(ms: Long, zone: ZoneId): LocalDateTime = Instant.ofEpochMilli(ms).atZone(zone).toLocalDateTime()
    private fun monday(d: LocalDate) = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    private fun weekend(d: LocalDate) = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY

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

    fun wake(logs: List<WakeLog>, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)): List<Earned> {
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
            .filter(::weekend)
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

        // Monthly mornings (repeatable): clean mornings per calendar month.
        val cleanByMonth = clean.groupBy { YearMonth.from(it) }
        val loggedByMonth = logs.groupBy { YearMonth.from(LocalDate.parse(it.date)) }
            .mapValues { (_, l) -> l.map { it.date }.distinct().size }
        val monthly = MONTHLY_MORNINGS.associateWith { n ->
            val hits = cleanByMonth.entries.sortedBy { it.key }.mapNotNull { (ym, days) ->
                when {
                    n > 0 && days.size >= n -> days.sorted()[n - 1]
                    // Every logged morning clean, at least 20 of them, and the month is over.
                    n == 0 && days.size >= 20 && days.size == loggedByMonth[ym] && ym.isBefore(YearMonth.from(today)) -> days.max()
                    else -> null
                }
            }
            hits
        }

        return WAKE.map { def ->
            if (def.id.startsWith("month_mornings_")) {
                val hits = monthly.getValue(def.id.removePrefix("month_mornings_").toInt())
                return@map Earned(def, hits.lastOrNull(), times = hits.size)
            }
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
                    if (best > 0) "Best: $best ${if (best == 1) "week" else "weeks"}" else null,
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
    val RUN_RECORD_TITLES = listOf("Farthest run", "Longest run", "Fastest 1K", "Fastest mile", "Fastest 5K", "Fastest 10K", "Fastest half marathon", "Fastest marathon")
    val WAKE_RECORD_TITLES = listOf("Earliest wake-up", "Fastest challenge", "Longest streak")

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
        val streaks = streakDates(logs)
        val best = streaks.keys.maxOrNull()
        return listOfNotNull(
            earliest?.let { l -> timeOf(l.dismissedAt, zone).let { t -> PersonalRecord(WAKE_RECORD_TITLES[0], (t.hour * 60 + t.minute).toDouble(), RecordUnit.CLOCK_MINUTES, t.toLocalDate()) } },
            fastest?.let { PersonalRecord(WAKE_RECORD_TITLES[1], it.challengeSeconds.toDouble(), RecordUnit.SECONDS, LocalDate.parse(it.date)) },
            best?.let { PersonalRecord(WAKE_RECORD_TITLES[2], it.toDouble(), RecordUnit.DAYS, streaks.getValue(it)) },
        )
    }
}
