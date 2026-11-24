package com.sulaymoniy.soalarm.ring

import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Compares what the user said with the promise, word by word. Case and punctuation are
 * ignored; similarity is 1 − (word edit distance / longer length). Pure Kotlin, unit tested.
 */
object PromiseMatch {
    const val THRESHOLD = 0.7

    const val DEFAULT_PROMISE = "I am awake and I am getting up now."

    fun words(text: String): List<String> =
        text.lowercase(Locale.getDefault())
            .replace("'", "")
            .replace("’", "")
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
            .split(" ")
            .filter { it.isNotEmpty() }

    fun similarity(expected: String, heard: String): Double {
        val a = words(expected)
        val b = words(heard)
        if (a.isEmpty() && b.isEmpty()) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val d = Array(a.size + 1) { IntArray(b.size + 1) }
        for (i in 0..a.size) d[i][0] = i
        for (j in 0..b.size) d[0][j] = j
        for (i in 1..a.size) {
            for (j in 1..b.size) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                d[i][j] = min(min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost)
            }
        }
        return 1.0 - d[a.size][b.size].toDouble() / max(a.size, b.size)
    }

    /** True if any of the recogniser's guesses is close enough. */
    fun matches(expected: String, guesses: List<String>): Boolean =
        guesses.any { similarity(expected, it) >= THRESHOLD }

    /** Today's promise, else the alarm's label, else the default sentence. */
    fun phrase(promise: String?, label: String): String =
        promise?.takeIf { it.isNotBlank() } ?: label.takeIf { words(it).size >= 2 } ?: DEFAULT_PROMISE
}
