package com.sulaymoniy.soalarm.run

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.data.Run
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** W | M | Y | All for the Activity screen. */
enum class ActivityPeriod(val short: String) { Week("W"), Month("M"), Year("Y"), All(str(R.string.all)) }

/** Totals and chart bars for one period. Pure Kotlin, unit tested. */
object ActivityStats {
    data class Bar(val label: String, val detail: String, val km: Double)
    data class Summary(val totalKm: Double, val runs: Int, val avgPaceSec: Double?, val movingMs: Long, val bars: List<Bar>)

    /** "Monday Evening Run" from the weekday and time of day. */
    fun generatedName(startedAt: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.ENGLISH): String {
        val t = Instant.ofEpochMilli(startedAt).atZone(zone)
        val part = when (t.hour) {
            in 5..11 -> str(R.string.morning)
            in 12..16 -> str(R.string.afternoon)
            in 17..20 -> str(R.string.evening)
            else -> str(R.string.night)
        }
        return str(R.string.x_x_run, t.dayOfWeek.getDisplayName(TextStyle.FULL, locale), part)
    }

    fun displayName(run: Run): String = run.name.ifBlank { generatedName(run.startedAt) }

    /** 5'37" (minutes ' seconds "). */
    fun paceQuote(secPerKm: Double?): String =
        secPerKm?.takeIf { it.isFinite() && it < 3600 }?.let { "%d'%02d\"".format((it / 60).toInt(), (it % 60).toInt()) } ?: "–'––\""

    /** 5:12:05 */
    fun hms(ms: Long): String {
        val s = ms / 1000
        return "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60)
    }

    /** The first day of the period that contains [anchor]. */
    fun periodStart(period: ActivityPeriod, anchor: LocalDate): LocalDate = when (period) {
        ActivityPeriod.Week -> anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        ActivityPeriod.Month -> anchor.withDayOfMonth(1)
        ActivityPeriod.Year -> anchor.withDayOfYear(1)
        ActivityPeriod.All -> LocalDate.of(1970, 1, 1)
    }

    fun periodEnd(period: ActivityPeriod, anchor: LocalDate): LocalDate = when (period) {
        ActivityPeriod.Week -> periodStart(period, anchor).plusDays(6)
        ActivityPeriod.Month -> YearMonth.from(anchor).atEndOfMonth()
        ActivityPeriod.Year -> anchor.withDayOfYear(anchor.lengthOfYear())
        ActivityPeriod.All -> LocalDate.of(9999, 12, 31)
    }

    fun summarize(runs: List<Run>, period: ActivityPeriod, anchor: LocalDate, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): Summary {
        val from = periodStart(period, anchor)
        val to = periodEnd(period, anchor)
        val inPeriod = runs.filter { RunStats.dateOf(it, zone) in from..to }
        val km = inPeriod.sumOf { it.distanceM } / 1000
        val ms = inPeriod.sumOf { it.movingMs }
        fun kmOn(pred: (LocalDate) -> Boolean) = inPeriod.filter { pred(RunStats.dateOf(it, zone)) }.sumOf { it.distanceM } / 1000
        val bars = when (period) {
            ActivityPeriod.Week -> (0L..6L).map { from.plusDays(it) }.map { d ->
                Bar(d.dayOfWeek.getDisplayName(TextStyle.NARROW, locale), "${d.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)} ${d.dayOfMonth}", kmOn { it == d })
            }
            ActivityPeriod.Month -> (0 until from.lengthOfMonth()).map { from.plusDays(it.toLong()) }.map { d ->
                Bar(if (d.dayOfMonth % 5 == 1) "${d.dayOfMonth}" else "", "${d.month.getDisplayName(TextStyle.SHORT, locale)} ${d.dayOfMonth}", kmOn { it == d })
            }
            ActivityPeriod.Year -> (1..12).map { m ->
                val name = java.time.Month.of(m).getDisplayName(TextStyle.SHORT, locale)
                Bar(name.take(1), name, kmOn { it.monthValue == m })
            }
            ActivityPeriod.All -> {
                val years = runs.map { RunStats.dateOf(it, zone).year }.ifEmpty { listOf(anchor.year) }
                (years.min()..maxOf(years.max(), anchor.year)).map { y -> Bar("$y", "$y", kmOn { it.year == y }) }
            }
        }
        return Summary(km, inPeriod.size, if (km > 0.05) ms / 1000.0 / km else null, ms, bars)
    }

    /** The label for the period dropdown: "November 2026", "2026", "Nov 16 – Nov 22", "All time". */
    fun periodLabel(period: ActivityPeriod, anchor: LocalDate, locale: Locale = Locale.getDefault()): String = when (period) {
        ActivityPeriod.Week -> {
            val s = periodStart(period, anchor)
            val e = s.plusDays(6)
            "${s.month.getDisplayName(TextStyle.SHORT, locale)} ${s.dayOfMonth} – ${e.month.getDisplayName(TextStyle.SHORT, locale)} ${e.dayOfMonth}"
        }
        ActivityPeriod.Month -> "${anchor.month.getDisplayName(TextStyle.FULL, locale)} ${anchor.year}"
        ActivityPeriod.Year -> "${anchor.year}"
        ActivityPeriod.All -> str(R.string.all_time)
    }

    /** Earlier periods to pick from (newest first). */
    fun choices(period: ActivityPeriod, today: LocalDate, count: Int = 12): List<LocalDate> = when (period) {
        ActivityPeriod.Week -> (0 until count).map { today.minusWeeks(it.toLong()) }
        ActivityPeriod.Month -> (0 until count).map { today.minusMonths(it.toLong()) }
        ActivityPeriod.Year -> (0 until 6).map { today.minusYears(it.toLong()) }
        ActivityPeriod.All -> listOf(today)
    }
}
