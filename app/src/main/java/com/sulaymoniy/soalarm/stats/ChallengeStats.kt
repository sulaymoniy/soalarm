package com.sulaymoniy.soalarm.stats

import android.content.Context
import androidx.core.content.edit
import com.sulaymoniy.soalarm.alarm.DirectBoot

/**
 * How each challenge goes for this user on real alarms (previews and tests don't count):
 * tries, fallback and abandon rates, and recent completion times. On the phone only; never
 * uploaded or backed up. Used by Report → Wake up, the editor's time hint and level suggestions.
 */
object ChallengeStats {
    private const val PREFS = "challenge_stats"

    /** Completion times kept per challenge (newest last) for the "typical" time. */
    const val RECENT = 10

    /** A normal morning's challenge should take 1–3 minutes; longer gets a gentle hint (6.4). */
    const val BUDGET_MS = 3 * 60_000L

    /** Completions needed before the typical time means anything. */
    const val MIN_SAMPLES = 3

    /** This challenge usually takes the user longer than [BUDGET_MS]. */
    fun overBudget(s: Stats): Boolean = s.recentMs.size >= MIN_SAMPLES && s.typicalMs > BUDGET_MS

    data class Stats(
        val type: String,
        val tries: Int,
        val passed: Int,
        val fallback: Int,
        val abandoned: Int,
        /** Completion times (passed or fallback) in ms, oldest first, at most [RECENT]. */
        val recentMs: List<Long>,
        val fastestMs: Long,
        val slowestMs: Long,
        val totalMs: Long,
        /** Outcomes of the most recent tries, oldest first: 'P', 'F' or 'A'. */
        val recentOutcomes: String,
    ) {
        val completed get() = passed + fallback
        val averageMs: Long get() = if (completed == 0) 0 else totalMs / completed
        val fallbackRate: Float get() = if (tries == 0) 0f else fallback / tries.toFloat()
        val abandonRate: Float get() = if (tries == 0) 0f else abandoned / tries.toFloat()

        /** The usual time: the median of the recent completions (0 without any). */
        val typicalMs: Long get() = recentMs.sorted().let { if (it.isEmpty()) 0 else it[it.size / 2] }
    }

    fun record(context: Context, type: String, outcome: Attempts.Outcome, ms: Long) {
        val p = DirectBoot.prefs(context, PREFS)
        val old = get(context, type)
        val done = outcome != Attempts.Outcome.ABANDONED
        val recent = if (done) (old.recentMs + ms).takeLast(RECENT) else old.recentMs
        val mark = when (outcome) {
            Attempts.Outcome.PASSED -> 'P'
            Attempts.Outcome.FALLBACK -> 'F'
            Attempts.Outcome.ABANDONED -> 'A'
        }
        p.edit {
            putInt("$type.tries", old.tries + 1)
            putInt("$type.passed", old.passed + if (outcome == Attempts.Outcome.PASSED) 1 else 0)
            putInt("$type.fallback", old.fallback + if (outcome == Attempts.Outcome.FALLBACK) 1 else 0)
            putInt("$type.abandoned", old.abandoned + if (outcome == Attempts.Outcome.ABANDONED) 1 else 0)
            putString("$type.recent", recent.joinToString(","))
            putString("$type.outcomes", (old.recentOutcomes + mark).takeLast(RECENT))
            if (done) {
                putLong("$type.total", old.totalMs + ms)
                putLong("$type.fastest", if (old.completed == 0) ms else minOf(old.fastestMs, ms))
                putLong("$type.slowest", maxOf(old.slowestMs, ms))
            }
            putStringSet("types", p.getStringSet("types", emptySet()).orEmpty() + type)
        }
    }

    fun get(context: Context, type: String): Stats {
        val p = DirectBoot.prefs(context, PREFS)
        return Stats(
            type = type,
            tries = p.getInt("$type.tries", 0),
            passed = p.getInt("$type.passed", 0),
            fallback = p.getInt("$type.fallback", 0),
            abandoned = p.getInt("$type.abandoned", 0),
            recentMs = p.getString("$type.recent", "").orEmpty().split(",").mapNotNull { it.toLongOrNull() },
            fastestMs = p.getLong("$type.fastest", 0),
            slowestMs = p.getLong("$type.slowest", 0),
            totalMs = p.getLong("$type.total", 0),
            recentOutcomes = p.getString("$type.outcomes", "").orEmpty(),
        )
    }

    /**
     * A level suggestion for [step] (adaptive difficulty), from the tries since its level was
     * last set. A changed level (in the editor, or by a suggestion) starts counting again.
     */
    fun adviceFor(context: Context, step: com.sulaymoniy.soalarm.data.ChallengeStep): LevelAdvice.Advice? {
        if (LevelAdvice.levels(step.type).isEmpty()) return null
        val p = DirectBoot.prefs(context, PREFS)
        val t = step.type
        if (p.getInt("$t.baseAmount", -1) != step.amount) {
            setBaseline(context, t, step.amount)
            return null
        }
        val s = get(context, t)
        val newTries = (s.tries - p.getInt("$t.baseTries", 0)).coerceAtLeast(0)
        val newDone = (s.completed - p.getInt("$t.baseDone", 0)).coerceAtLeast(0)
        return LevelAdvice.advise(t, step.amount, s.recentOutcomes.takeLast(newTries), s.recentMs.takeLast(newDone))
    }

    /** Counts from now at [amount] ("Not now", or the level just changed). */
    fun setBaseline(context: Context, type: String, amount: Int) {
        val s = get(context, type)
        DirectBoot.prefs(context, PREFS).edit {
            putInt("$type.baseAmount", amount)
            putInt("$type.baseTries", s.tries)
            putInt("$type.baseDone", s.completed)
        }
    }

    /** Every challenge with at least one real try. */
    fun all(context: Context): List<Stats> =
        DirectBoot.prefs(context, PREFS).getStringSet("types", emptySet()).orEmpty().map { get(context, it) }.filter { it.tries > 0 }
}
