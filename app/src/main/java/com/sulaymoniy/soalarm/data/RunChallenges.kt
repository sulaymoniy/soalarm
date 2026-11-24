package com.sulaymoniy.soalarm.data

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** A challenge the user made: distance (km) or number of runs between two dates (inclusive). */
@Entity(tableName = "custom_challenges")
data class CustomChallenge(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** DISTANCE_KM or RUNS. */
    val metric: String,
    val target: Double,
    /** yyyy-MM-dd */
    val startDate: String,
    val endDate: String,
    val createdAt: Long,
)

enum class ChallengeMetric { DISTANCE_KM, RUNS, DAWN_RUNS, NIGHT_RUNS, WAKE_RUNS, DAYS }

enum class ChallengePeriod { WEEK, MONTH, CUSTOM }

/**
 * One challenge for one period. [key] is unique per period ("2026-11:month_50"); [templateId]
 * is the same every period ("month_50"), so hiding one hides it in later periods too.
 */
data class RunChallenge(
    val key: String,
    val templateId: String,
    val title: String,
    val description: String,
    val metric: ChallengeMetric,
    val target: Double,
    val start: LocalDate,
    val end: LocalDate,
    val color: Long,
    val period: ChallengePeriod,
    val featured: Boolean = false,
    val customId: Long? = null,
) {
    /** Short bold badge text: "50", "8×". */
    val label: String get() = if (metric == ChallengeMetric.DISTANCE_KM) "%.0f".format(target) else "%.0f×".format(target)
}

data class ChallengeProgress(val challenge: RunChallenge, val value: Double, val completedOn: LocalDate?) {
    val done get() = completedOn != null
    val fraction: Float get() = (value / challenge.target).toFloat().coerceIn(0f, 1f)
}

/**
 * Run challenges generated on the phone: new weekly ones every Monday and monthly ones on the
 * 1st, including a monthly theme that changes each month. Progress is personal (no server).
 * Pure Kotlin, unit tested.
 */
object RunChallenges {
    const val ORANGE = 0xFFF28C38
    const val CARROT = 0xFFED6A2E
    const val GOLDEN = 0xFFE8B54A
    const val NAVY = 0xFF1D3A8A

    private data class Theme(val id: String, val title: String, val description: String, val metric: ChallengeMetric, val target: Double)

    private val THEMES = listOf(
        Theme("dawn_runner", str(R.string.dawn_runner), str(R.string.t_8_runs_that_start_before_8), ChallengeMetric.DAWN_RUNS, 8.0),
        Theme("night_shift", str(R.string.night_shift), str(R.string.t_5_runs_that_start_after_20), ChallengeMetric.NIGHT_RUNS, 5.0),
        Theme("wake_and_run", str(R.string.wake_and_run), str(R.string.t_10_runs_within_30_minutes_of), ChallengeMetric.WAKE_RUNS, 10.0),
        Theme("consistency", str(R.string.consistency), str(R.string.run_on_12_different_days), ChallengeMetric.DAYS, 12.0),
    )

    fun monday(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun weekly(anyDay: LocalDate): List<RunChallenge> {
        val start = monday(anyDay)
        return listOf(5 to ORANGE, 10 to CARROT, 15 to GOLDEN).map { (km, color) ->
            RunChallenge("$start:week_$km", "week_$km", str(R.string.run_x_km_this_week, km), str(R.string.x_km_between_monday_and_sunday, km), ChallengeMetric.DISTANCE_KM, km.toDouble(), start, start.plusDays(6), color, ChallengePeriod.WEEK)
        }
    }

    fun monthly(ym: YearMonth): List<RunChallenge> {
        val start = ym.atDay(1)
        val end = ym.atEndOfMonth()
        val theme = THEMES[((ym.year * 12 + ym.monthValue) % THEMES.size)]
        return listOf(
            RunChallenge("$ym:theme", "theme", theme.title, theme.description, theme.metric, theme.target, start, end, NAVY, ChallengePeriod.MONTH, featured = true),
        ) + listOf(25 to ORANGE, 50 to CARROT, 100 to GOLDEN).map { (km, color) ->
            RunChallenge("$ym:month_$km", "month_$km", str(R.string.run_x_km_this_month, km), str(R.string.x_km_in_x, km, ym.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, java.util.Locale.getDefault())), ChallengeMetric.DISTANCE_KM, km.toDouble(), start, end, color, ChallengePeriod.MONTH)
        }
    }

    fun custom(c: CustomChallenge): RunChallenge {
        val metric = runCatching { ChallengeMetric.valueOf(c.metric) }.getOrDefault(ChallengeMetric.DISTANCE_KM)
        val start = LocalDate.parse(c.startDate)
        val end = LocalDate.parse(c.endDate)
        val what = if (metric == ChallengeMetric.RUNS) str(R.string.pct_0f_runs).format(c.target) else str(R.string.pct_0f_km).format(c.target)
        return RunChallenge(
            "custom_${c.id}", "custom_${c.id}", c.name.ifBlank { what }, str(R.string.x_by_x_x, what, end.dayOfMonth, end.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, java.util.Locale.getDefault())),
            metric, c.target, start, end, if (metric == ChallengeMetric.RUNS) CARROT else ORANGE, ChallengePeriod.CUSTOM, customId = c.id,
        )
    }

    /** What's on now: this week, this month and the user's own that are running. */
    fun current(today: LocalDate, customs: List<CustomChallenge>): List<RunChallenge> =
        weekly(today) + monthly(YearMonth.from(today)) + customs.map(::custom).filter { !today.isBefore(it.start) && !today.isAfter(it.end) }

    /** Ended periods, newest first: monthly since the first run, the last 12 weeks, and ended custom ones. */
    fun past(today: LocalDate, firstRun: LocalDate?, customs: List<CustomChallenge>): List<RunChallenge> {
        val out = mutableListOf<RunChallenge>()
        if (firstRun != null) {
            var ym = YearMonth.from(today).minusMonths(1)
            while (!ym.isBefore(YearMonth.from(firstRun))) {
                out += monthly(ym)
                ym = ym.minusMonths(1)
            }
            var wk = monday(today).minusWeeks(1)
            var n = 0
            while (!wk.plusDays(6).isBefore(firstRun) && n < 12) {
                out += weekly(wk)
                wk = wk.minusWeeks(1)
                n++
            }
        }
        out += customs.map(::custom).filter { it.end.isBefore(today) }
        return out.sortedByDescending { it.end }
    }

    fun daysLeft(c: RunChallenge, today: LocalDate): Long = (ChronoUnit.DAYS.between(today, c.end) + 1).coerceAtLeast(0)

    private fun dateOf(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    fun progress(c: RunChallenge, runs: List<Run>, logs: List<WakeLog>, zone: ZoneId = ZoneId.systemDefault()): ChallengeProgress {
        val inside = runs.filter { r -> dateOf(r.startedAt, zone).let { !it.isBefore(c.start) && !it.isAfter(c.end) } }.sortedBy { it.startedAt }
        val alarms = logs.filter { it.completed && it.dismissedAt > 0 }.map { it.dismissedAt }
        val counted: List<Pair<Run, Double>> = when (c.metric) {
            ChallengeMetric.DISTANCE_KM -> inside.map { it to it.distanceM / 1000 }
            ChallengeMetric.RUNS -> inside.map { it to 1.0 }
            ChallengeMetric.DAWN_RUNS -> inside.filter { Instant.ofEpochMilli(it.startedAt).atZone(zone).hour < 8 }.map { it to 1.0 }
            ChallengeMetric.NIGHT_RUNS -> inside.filter { Instant.ofEpochMilli(it.startedAt).atZone(zone).hour >= 20 }.map { it to 1.0 }
            ChallengeMetric.WAKE_RUNS -> inside.filter { r -> alarms.any { d -> r.startedAt >= d && r.startedAt - d <= 30 * 60_000L } }.map { it to 1.0 }
            ChallengeMetric.DAYS -> inside.distinctBy { dateOf(it.startedAt, zone) }.map { it to 1.0 }
        }
        var acc = 0.0
        var doneOn: LocalDate? = null
        for ((r, v) in counted) {
            acc += v
            if (doneOn == null && acc >= c.target - 1e-9) doneOn = dateOf(r.startedAt, zone)
        }
        return ChallengeProgress(c, acc, doneOn)
    }
}
