package com.sulaymoniy.soalarm.sleep

/**
 * Plain-language summaries of a night from its 5-minute restlessness slots (0..100, -1 = no
 * data). Describes movement and timing only: no sleep stages and no medical meaning.
 * Pure Kotlin, unit tested.
 */
object SleepSummary {
    const val SLOT_MINUTES = 5
    const val RESTLESS = 50

    /** One bubble of the night picture: [calm] 0..1, plus whether a sound happened in it. */
    data class Chunk(val calm: Float, val hasData: Boolean, val sound: Boolean)

    const val EXPLANATION = "Your phone measures when you sleep, how long, and how restless you are, using movement and sound. " +
        "It can't see sleep stages like deep sleep or REM — only medical devices can. Use it to spot patterns, not to diagnose anything."

    fun duration(minutes: Int): String = "${minutes / 60} h ${minutes % 60} min"

    /** "You slept 6 h 48 min. Calm most of the night." */
    fun sentence(sleepMinutes: Int, slots: List<Int>): String {
        val known = slots.filter { it >= 0 }
        val calmShare = if (known.isEmpty()) -1f else known.count { it < RESTLESS } / known.size.toFloat()
        val mood = when {
            calmShare < 0 -> ""
            calmShare >= 0.8f -> " Calm most of the night."
            calmShare >= 0.55f -> " Mostly calm, a few restless moments."
            else -> " Restless for a good part of the night."
        }
        return "You slept ${duration(sleepMinutes)}.$mood"
    }

    /**
     * Time asleep: from Sleep API segments when there are any, otherwise from the first calm
     * stretch (3 calm slots in a row) to the end of the session.
     */
    fun sleepMinutes(slots: List<Int>, sessionMinutes: Int, segmentMinutes: Int): Int {
        if (segmentMinutes > 0) return segmentMinutes.coerceAtMost(sessionMinutes)
        val firstCalm = slots.windowed(3).indexOfFirst { w -> w.all { it in 0 until RESTLESS } }
        if (firstCalm < 0) return if (slots.all { it < 0 }) sessionMinutes else 0
        return (sessionMinutes - firstCalm * SLOT_MINUTES).coerceAtLeast(0)
    }

    /** The night as bubbles, one per [perChunk] slots (default 30 minutes). */
    fun chunks(slots: List<Int>, soundSlots: Set<Int> = emptySet(), perChunk: Int = 6): List<Chunk> =
        slots.chunked(perChunk).mapIndexed { i, c ->
            val known = c.filter { it >= 0 }
            val sound = (i * perChunk until i * perChunk + c.size).any { it in soundSlots }
            if (known.isEmpty()) Chunk(0.5f, false, sound) else Chunk(1f - known.average().toFloat() / 100f, true, sound)
        }

    /** Restless stretches as (start slot, end slot exclusive). */
    fun restlessPeriods(slots: List<Int>): List<IntRange> {
        val out = mutableListOf<IntRange>()
        var start = -1
        slots.forEachIndexed { i, v ->
            if (v >= RESTLESS) {
                if (start < 0) start = i
            } else if (start >= 0) {
                out += start until i
                start = -1
            }
        }
        if (start >= 0) out += start until slots.size
        return out
    }
}
