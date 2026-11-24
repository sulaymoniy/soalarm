package com.sulaymoniy.soalarm.run

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.data.Run
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Records, streaks and totals over saved runs. Pure Kotlin, unit tested. */
object RunStats {
    data class Records(val fastest1kMs: Long?, val fastest5kMs: Long?, val longestM: Double?)

    enum class Record(val title: String) { FASTEST_1K(str(R.string.fastest_1_km)), FASTEST_5K(str(R.string.fastest_5_km)), LONGEST(str(R.string.longest_run)) }

    fun records(runs: List<Run>): Records = Records(
        fastest1kMs = runs.flatMap { it.kmTimes() }.filter { it > 0 }.minOrNull(),
        fastest5kMs = runs.mapNotNull { it.splitList().getOrNull(4) }.minOrNull(),
        longestM = runs.maxOfOrNull { it.distanceM },
    )

    /** Records [run] beat compared with the runs before it. The very first run sets no "new" record. */
    fun newRecords(run: Run, all: List<Run>): List<Record> {
        val before = all.filter { it.startedAt < run.startedAt && it.id != run.id }
        if (before.isEmpty()) return emptyList()
        val old = records(before)
        val mine = records(listOf(run))
        return buildList {
            if (mine.fastest1kMs != null && (old.fastest1kMs == null || mine.fastest1kMs < old.fastest1kMs)) add(Record.FASTEST_1K)
            if (mine.fastest5kMs != null && (old.fastest5kMs == null || mine.fastest5kMs < old.fastest5kMs)) add(Record.FASTEST_5K)
            if (mine.longestM != null && mine.longestM > (old.longestM ?: 0.0)) add(Record.LONGEST)
        }
    }

    fun dateOf(run: Run, zone: ZoneId = ZoneId.systemDefault()): LocalDate = Instant.ofEpochMilli(run.startedAt).atZone(zone).toLocalDate()

    private fun monday(d: LocalDate) = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /**
     * Weeks in a row (Monday–Sunday) with at least [perWeek] runs. The current week only
     * counts once it reaches the target; until then it doesn't break the streak either.
     */
    fun weeklyStreak(runs: List<Run>, perWeek: Int, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Int {
        val perMonday = runs.groupingBy { monday(dateOf(it, zone)) }.eachCount()
        var week = monday(today)
        var streak = 0
        if ((perMonday[week] ?: 0) >= perWeek) streak++
        week = week.minusWeeks(1)
        while ((perMonday[week] ?: 0) >= perWeek) {
            streak++
            week = week.minusWeeks(1)
        }
        return streak
    }

    /** Distance (m) per day for the last [days] days, oldest first. */
    fun dailyDistance(runs: List<Run>, today: LocalDate, days: Int = 30, zone: ZoneId = ZoneId.systemDefault()): List<Pair<LocalDate, Double>> {
        val byDay = runs.groupBy { dateOf(it, zone) }.mapValues { (_, r) -> r.sumOf { it.distanceM } }
        return (days - 1 downTo 0).map { today.minusDays(it.toLong()).let { d -> d to (byDay[d] ?: 0.0) } }
    }

    fun weeklyTotals(runs: List<Run>, today: LocalDate, weeks: Int = 8, zone: ZoneId = ZoneId.systemDefault()): List<Pair<LocalDate, Double>> {
        val byWeek = runs.groupBy { monday(dateOf(it, zone)) }.mapValues { (_, r) -> r.sumOf { it.distanceM } }
        return (weeks - 1 downTo 0).map { monday(today).minusWeeks(it.toLong()).let { w -> w to (byWeek[w] ?: 0.0) } }
    }

    fun monthlyTotals(runs: List<Run>, today: LocalDate, months: Int = 6, zone: ZoneId = ZoneId.systemDefault()): List<Pair<LocalDate, Double>> {
        val byMonth = runs.groupBy { dateOf(it, zone).withDayOfMonth(1) }.mapValues { (_, r) -> r.sumOf { it.distanceM } }
        return (months - 1 downTo 0).map { today.withDayOfMonth(1).minusMonths(it.toLong()).let { m -> m to (byMonth[m] ?: 0.0) } }
    }

    /** Average pace (s/km) of the last [count] runs of at least 500 m, oldest first. */
    fun paceTrend(runs: List<Run>, count: Int = 20): List<Double> =
        runs.filter { it.distanceM >= 500 }.sortedBy { it.startedAt }.takeLast(count).mapNotNull { it.averagePaceSecPerKm }
}
