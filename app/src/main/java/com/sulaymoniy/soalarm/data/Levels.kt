package com.sulaymoniy.soalarm.data

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import java.time.LocalDate

/**
 * One level: its name, where it starts, its colour (ARGB), the rim drawn around its badge
 * (light by default, so dark levels still stand out on navy) and whether it glows extra.
 */
data class Level(val index: Int, val name: String, val from: Double, val color: Long, val rim: Long? = null, val glow: Boolean = false)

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
    // Water: clearly different steps that all sit in the pre-dawn navy palette.
    val RUN = listOf(
        Level(1, str(R.string.drop), 0.0, 0xFF9CC9E8),
        Level(2, str(R.string.stream), 25.0, 0xFF6CC4C9),
        Level(3, str(R.string.river), 100.0, 0xFF4FA3D9),
        Level(4, str(R.string.lake), 300.0, 0xFF6E86E0),
        Level(5, str(R.string.sea), 750.0, 0xFF4766C4),
        Level(6, str(R.string.ocean), 1500.0, 0xFF2F4FA8, rim = 0xFF9CC9E8),
        Level(7, str(R.string.tide), 3000.0, 0xFF3FB8A8),
        Level(8, str(R.string.deep_blue), 6000.0, 0xFF1C2E6B, rim = 0xFFE8B54A),
    )

    // Dawn sky, night to day.
    val WAKE = listOf(
        Level(1, str(R.string.night_owl), 0.0, 0xFF4B5A8C),
        Level(2, str(R.string.twilight), 7.0, 0xFF7B6CC2),
        Level(3, str(R.string.first_light), 30.0, 0xFFB98BC9),
        Level(4, str(R.string.daybreak), 90.0, 0xFFE99AA3),
        Level(5, str(R.string.sunrise), 180.0, 0xFFF4B183),
        Level(6, str(R.string.early_bird), 365.0, 0xFFE8B54A),
        Level(7, str(R.string.morning_star), 730.0, 0xFFFFE3A3, glow = true),
    )

    const val LOCKED = 0xFF26314F
    const val NAVY_TEXT = 0xFF070B1A
    const val WHITE = 0xFFFFFFFF

    private fun channel(c: Long, shift: Int): Double {
        val v = ((c shr shift) and 0xFF) / 255.0
        return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
    }

    /** WCAG relative luminance of an ARGB colour. */
    fun luminance(c: Long): Double = 0.2126 * channel(c, 16) + 0.7152 * channel(c, 8) + 0.0722 * channel(c, 0)

    fun contrast(a: Long, b: Long): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    const val INK = 0xFF000000

    /** Navy or white, whichever reads better on [bg]; pure ink when neither reaches 4.5:1. */
    fun textOn(bg: Long): Long {
        val best = if (contrast(bg, NAVY_TEXT) >= contrast(bg, WHITE)) NAVY_TEXT else WHITE
        return if (contrast(bg, best) >= 4.5 || contrast(bg, best) >= contrast(bg, INK)) best else INK
    }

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
