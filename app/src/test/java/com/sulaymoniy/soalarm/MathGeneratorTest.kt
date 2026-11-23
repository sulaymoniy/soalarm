package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.ring.MathGenerator
import com.sulaymoniy.soalarm.ring.MathLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MathGeneratorTest {

    private val samples = 3000

    @Test
    fun everyAnswerMatchesItsQuestion() {
        for (level in MathLevel.entries) {
            val random = Random(level.ordinal * 31 + 7)
            repeat(samples) {
                val p = MathGenerator.next(level, random)
                val expected = if ("=" in p.question) solveEquation(p.question) else Expr(p.question).evaluate()
                assertEquals("${level.name}: ${p.question}", expected, p.answer.toLong())
            }
        }
    }

    @Test
    fun easyAndMediumNeverGoNegative() {
        for (level in listOf(MathLevel.EASY, MathLevel.MEDIUM)) {
            val random = Random(42)
            repeat(samples) {
                val p = MathGenerator.next(level, random)
                assertTrue("${level.name}: ${p.question} = ${p.answer}", p.answer >= 0)
            }
        }
    }

    @Test
    fun easyUsesOnlyOneOrTwoDigitAddAndSubtract() {
        val random = Random(1)
        repeat(samples) {
            val q = MathGenerator.next(MathLevel.EASY, random).question
            assertTrue(q, Regex("""\d{1,2} [+−] \d{1,2}""").matches(q))
        }
    }

    @Test
    fun everyLevelProducesEachKindOfProblem() {
        fun kinds(level: MathLevel): Set<String> {
            val random = Random(99)
            return (1..samples).map { MathGenerator.next(level, random).question }.map { q ->
                when {
                    "=" in q -> "equation"
                    "²" in q -> "square"
                    q.startsWith("(") && q.count { it == '×' } == 2 -> "diffOfProducts"
                    "÷" in q && !q.contains("+") -> "divide"
                    Regex("""^\d+ × \d+$""").matches(q) -> "multiply"
                    Regex("""^\d+ [+−] \d+$""").matches(q) -> "addSub"
                    else -> "mixed"
                }
            }.toSet()
        }
        assertEquals(setOf("addSub"), kinds(MathLevel.EASY))
        assertEquals(setOf("multiply", "divide", "addSub"), kinds(MathLevel.MEDIUM))
        assertEquals(setOf("multiply", "mixed"), kinds(MathLevel.HARD))
        assertEquals(setOf("multiply", "divide", "square"), kinds(MathLevel.VERY_HARD))
        assertEquals(setOf("multiply", "diffOfProducts", "equation"), kinds(MathLevel.HOLY_MOLY))
    }

    @Test
    fun answersFitTheInputField() {
        for (level in MathLevel.entries) {
            val random = Random(5)
            repeat(samples) {
                val answer = MathGenerator.next(level, random).answer
                assertTrue(answer.toString().length <= 9)
            }
        }
    }

    @Test
    fun levelOfFallsBackToMedium() {
        assertEquals(MathLevel.MEDIUM, MathLevel.of(-1))
        assertEquals(MathLevel.MEDIUM, MathLevel.of(99))
        assertEquals(MathLevel.HOLY_MOLY, MathLevel.of(4))
    }

    /** Solves "ax ± b = cx ± d" by trying integers; also checks there is exactly one integer answer. */
    private fun solveEquation(q: String): Long {
        val (left, right) = q.split("=").map { it.trim() }
        val hits = (-1000L..1000L).filter { x -> eval(left, x) == eval(right, x) }
        assertEquals("one integer solution for $q", 1, hits.size)
        return hits.single()
    }

    private fun eval(side: String, x: Long): Long {
        val withX = Regex("""(\d*)x""").replace(side) { m ->
            val k = m.groupValues[1].ifEmpty { "1" }
            "($k × ${if (x < 0) "(0 − ${-x})" else x})"
        }
        return Expr(withX).evaluate()
    }

    /** Tiny recursive-descent evaluator for + − × ÷ ² and parentheses. Division must be exact. */
    private class Expr(text: String) {
        private val s = text.replace(" ", "")
        private var i = 0

        fun evaluate(): Long = sum().also { assertEquals("unparsed rest of $s", s.length, i) }

        private fun sum(): Long {
            var v = product()
            while (i < s.length && (s[i] == '+' || s[i] == '−')) {
                val op = s[i++]
                val r = product()
                v = if (op == '+') v + r else v - r
            }
            return v
        }

        private fun product(): Long {
            var v = power()
            while (i < s.length && (s[i] == '×' || s[i] == '÷')) {
                val op = s[i++]
                val r = power()
                if (op == '×') {
                    v *= r
                } else {
                    assertEquals("exact division in $s", 0L, v % r)
                    v /= r
                }
            }
            return v
        }

        private fun power(): Long {
            val v = atom()
            if (i < s.length && s[i] == '²') {
                i++
                return v * v
            }
            return v
        }

        private fun atom(): Long {
            if (s[i] == '(') {
                i++
                val v = sum()
                check(s[i] == ')') { "expected ) in $s" }
                i++
                return v
            }
            val start = i
            while (i < s.length && s[i].isDigit()) i++
            check(i > start) { "expected a number at $i in $s" }
            return s.substring(start, i).toLong()
        }
    }
}
