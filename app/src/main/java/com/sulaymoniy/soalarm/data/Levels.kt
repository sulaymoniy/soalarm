package com.sulaymoniy.soalarm.data

import java.time.LocalDate

/** One level: its name, where it starts, and its colour (ARGB). */
data class Level(val index: Int, val name: String, val from: Double, val color: Long)

/** Where someone is: the level, the next one, and how far to it. */
data class LevelProgress(val level: Level, val next: Level?, val total: Double) {
    /** 0..1 within the current level (1 at the top level). */
    val fraction: Float get() = next?.let { ((total - level.from) / (it.from - level.from)).toFloat().coerceIn(0f, 1f) } ?: 1f
    val remaining: Double get() = next?.let { (it.from - total).coerceAtLeast(0.0) } ?: 0.0
}

/**
 * SoAlarm's own two level ladders, computed from data the app already has (so they're earned
 * retroactively). Run levels follow water (total lifetime km); wake levels follow dawn (total
 * successful mornings, which never go down, unlike the streak). Pure Kotlin, unit tested.
 */
object Levels {
    val RUN = listOf(
        Level(1, "Drop", 0.0, 0xFF9CC3E6),
        Level(2, "Stream", 25.0, 0xFF7CCAD8),
        Level(3, "River", 100.0, 0xFF4FA6C8),
        Level(4, "Lake", 300.0, 0xFF3F86B8),
        Level(5, "Sea", 750.0, 0xFF3267A6),
        Level(6, "Ocean", 1500.0, 0xFF274E93),
        Level(7, "Tide", 3000.0, 0xFF3A47A0),
        Level(8, "Deep Blue", 6000.0, 0xFF16286A),
    )

    val WAKE = listOf(
        Level(1, "Night Owl", 0.0, 0xFF3D4275),
        Level(2, "Twilight", 7.0, 0xFF5C4F8E),
        Level(3, "First Light", 30.0, 0xFFF4B183),
        Level(4, "Daybreak", 90.0, 0xFFF2A07A),
        Level(5, "Sunrise", 180.0, 0xFFEF8A6B),
        Level(6, "Early Bird", 365.0, 0xFFF5C46E),
        Level(7, "Morning Star", 730.0, 0xFFFFE3A3),
    )

    fun progress(ladder: List<Level>, total: Double): LevelProgress {
        val i = ladder.indexOfLast { total >= it.from }.coerceAtLeast(0)
        return LevelProgress(ladder[i], ladder.getOrNull(i + 1), total)
    }

    fun runProgress(runs: List<Run>): LevelProgress = progress(RUN, runs.sumOf { it.distanceM } / 1000)

    /**
     * Successful mornings: days whose first real alarm was completed without a snooze. Each
     * date counts once and the count never goes down.
     */
    fun successfulMornings(logs: List<WakeLog>): Int = logs
        .groupBy { it.date }
        .count { (_, l) -> Streaks.dayStatus(l.minBy { it.ringAt }) == DayStatus.CLEAN }

    fun wakeProgress(logs: List<WakeLog>): LevelProgress = progress(WAKE, successfulMornings(logs).toDouble())

    /** Dates of successful mornings (for achievements). */
    fun successfulDays(logs: List<WakeLog>): List<LocalDate> = logs
        .groupBy { it.date }
        .filter { (_, l) -> Streaks.dayStatus(l.minBy { it.ringAt }) == DayStatus.CLEAN }
        .keys.map(LocalDate::parse).sorted()
}
