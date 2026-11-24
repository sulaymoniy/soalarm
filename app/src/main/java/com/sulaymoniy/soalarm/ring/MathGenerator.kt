package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import kotlin.random.Random

/** One problem: what to show, and the integer answer. Serializable so it survives rotation. */
data class MathProblem(val question: String, val answer: Int) : java.io.Serializable

/** Difficulty levels for the math challenge. Stored in the database by [ordinal]. */
enum class MathLevel(val title: String, val hint: String) {
    EASY(str(R.string.easy), str(R.string.t_1_2_digit_and)),
    MEDIUM(str(R.string.medium), str(R.string.t_2_digit_1_digit_exact_3)),
    HARD(str(R.string.hard), str(R.string.t_2_digit_2_digit_3_step)),
    VERY_HARD(str(R.string.very_hard), str(R.string.t_3_digit_2_digit_long_squares)),
    HOLY_MOLY(str(R.string.holy_moly), str(R.string.t_3_digit_3_digit_a_b));

    companion object {
        fun of(ordinal: Int): MathLevel = entries.getOrElse(ordinal) { MEDIUM }
    }
}

/**
 * Makes math problems whose answers are always integers and can be worked out with pen and
 * paper. Pure Kotlin so it can be unit tested; pass a seeded [Random] for repeatable output.
 *
 * Text uses "×", "÷", "−" (U+2212) and "²". Equations are "ax − b = cx + d", answer = x.
 */
object MathGenerator {
    const val MIN_COUNT = 1
    const val MAX_COUNT = 5
    const val DEFAULT_COUNT = 3

    fun next(level: MathLevel, random: Random = Random): MathProblem = when (level) {
        MathLevel.EASY -> easy(random)
        MathLevel.MEDIUM -> medium(random)
        MathLevel.HARD -> hard(random)
        MathLevel.VERY_HARD -> veryHard(random)
        MathLevel.HOLY_MOLY -> holyMoly(random)
    }

    private fun easy(r: Random): MathProblem {
        val a = r.nextInt(1, 100)
        val b = r.nextInt(1, 100)
        return if (r.nextBoolean()) {
            MathProblem("$a + $b", a + b)
        } else {
            // Keep the answer non-negative.
            val (big, small) = if (a >= b) a to b else b to a
            MathProblem("$big − $small", big - small)
        }
    }

    private fun medium(r: Random): MathProblem = when (r.nextInt(3)) {
        0 -> {
            val a = r.nextInt(12, 100)
            val b = r.nextInt(3, 10)
            MathProblem("$a × $b", a * b)
        }
        1 -> {
            val divisor = r.nextInt(3, 10)
            val quotient = r.nextInt(12, 100)
            MathProblem("${divisor * quotient} ÷ $divisor", quotient)
        }
        else -> {
            val a = r.nextInt(100, 1000)
            val b = r.nextInt(100, 1000)
            if (r.nextBoolean()) {
                MathProblem("$a + $b", a + b)
            } else {
                val (big, small) = if (a >= b) a to b else b to a
                MathProblem("$big − $small", big - small)
            }
        }
    }

    private fun hard(r: Random): MathProblem = when (r.nextInt(2)) {
        0 -> {
            val a = r.nextInt(12, 100)
            val b = r.nextInt(12, 100)
            MathProblem("$a × $b", a * b)
        }
        else -> threeStep(r)
    }

    /** Three operations mixing ×, ÷, + and −, written so the order of operations is clear. */
    private fun threeStep(r: Random): MathProblem = when (r.nextInt(3)) {
        0 -> {
            // a × b + c − d
            val a = r.nextInt(3, 13)
            val b = r.nextInt(3, 13)
            val c = r.nextInt(10, 100)
            val d = r.nextInt(10, a * b + c)
            MathProblem("$a × $b + $c − $d", a * b + c - d)
        }
        1 -> {
            // (a + b) × c − d
            val a = r.nextInt(5, 30)
            val b = r.nextInt(5, 30)
            val c = r.nextInt(3, 10)
            val d = r.nextInt(5, 50)
            MathProblem("($a + $b) × $c − $d", (a + b) * c - d)
        }
        else -> {
            // a ÷ b + c × d (exact division)
            val b = r.nextInt(3, 10)
            val q = r.nextInt(5, 30)
            val c = r.nextInt(3, 13)
            val d = r.nextInt(3, 13)
            MathProblem("${b * q} ÷ $b + $c × $d", q + c * d)
        }
    }

    private fun veryHard(r: Random): MathProblem = when (r.nextInt(3)) {
        0 -> {
            val a = r.nextInt(100, 1000)
            val b = r.nextInt(12, 100)
            MathProblem("$a × $b", a * b)
        }
        1 -> {
            // Long division: 2-digit divisor, 3-digit quotient, no remainder.
            val divisor = r.nextInt(12, 100)
            val quotient = r.nextInt(100, 1000)
            MathProblem("${divisor * quotient} ÷ $divisor", quotient)
        }
        else -> {
            val n = r.nextInt(13, 51)
            MathProblem("$n²", n * n)
        }
    }

    private fun holyMoly(r: Random): MathProblem = when (r.nextInt(3)) {
        0 -> {
            val a = r.nextInt(100, 1000)
            val b = r.nextInt(100, 1000)
            MathProblem("$a × $b", a * b)
        }
        1 -> {
            val a = r.nextInt(12, 100)
            val b = r.nextInt(12, 100)
            val c = r.nextInt(12, 100)
            val d = r.nextInt(12, 100)
            MathProblem("($a × $b) − ($c × $d)", a * b - c * d)
        }
        else -> equation(r)
    }

    /** ax + b = cx + d with a > c, so x = (d − b) / (a − c), always a whole number. */
    private fun equation(r: Random): MathProblem {
        val x = r.nextInt(-12, 31).let { if (it == 0) 7 else it }
        val a = r.nextInt(3, 13)
        val c = r.nextInt(1, a)
        val b = r.nextInt(-60, 61)
        val d = (a - c) * x + b
        return MathProblem("${term(a)}${signed(b)} = ${term(c)}${signed(d)}", x)
    }

    private fun term(k: Int) = if (k == 1) "x" else "${k}x"

    /** " + 5", " − 5", or nothing for zero. */
    private fun signed(n: Int) = when {
        n < 0 -> " − ${-n}"
        n > 0 -> " + $n"
        else -> ""
    }
}
