package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.ring.GlassFrame
import com.sulaymoniy.soalarm.ring.LumaGrid
import com.sulaymoniy.soalarm.ring.WaterLevel
import com.sulaymoniy.soalarm.ring.WaterSteps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * Synthetic images of a clear glass in the user's frame (rim 0.08, base 0.92): dark walls,
 * bright air, darker water, and a thick dark glass base at the bottom that makes a strong
 * horizontal edge (the old detector read that edge as water).
 */
class WaterLevelTest {
    private val w = 48
    private val h = 96
    private val frame = GlassFrame(0.08f, 0.92f)
    private val baseTop = 0.86f

    /** [fill] = how much of the inside (rim to base) holds water. */
    private fun glass(
        fill: Float,
        left: Float = 0.18f,
        right: Float = 0.82f,
        air: Int = 150,
        water: Int = 95,
        noise: Int = 6,
        seed: Long = 1,
    ): LumaGrid {
        val rnd = Random(seed)
        val lineY = baseTop - fill * (baseTop - frame.top)
        val lx = (left * w).toInt()
        val rx = (right * w).toInt()
        val v = IntArray(w * h) { i ->
            val x = i % w
            val fy = (i / w + 0.5f) / h
            val base = when {
                fy < frame.top || fy > frame.bottom -> 120 // table and wall behind
                x == lx || x == rx -> 40 // glass walls
                x < lx || x > rx -> 120 // background
                fy >= baseTop -> 45 // the thick glass base
                fill > 0f && fy >= lineY -> water
                else -> air
            }
            (base + rnd.nextInt(noise * 2 + 1) - noise).coerceIn(0, 255)
        }
        return LumaGrid(w, h, v)
    }

    private fun fill(g: LumaGrid) = WaterLevel.fillRatio(g, frame)

    @Test
    fun emptyGlassWithAStrongBaseReadsEmpty() {
        assertEquals(0f, fill(glass(0f)), 0f)
    }

    @Test
    fun fullerGlassReadsHigher() {
        assertTrue(fill(glass(0.8f)) > fill(glass(0.4f)) + 0.3f)
        assertTrue(fill(glass(0.25f)) >= WaterSteps.MIN_START)
    }

    @Test
    fun waterLighterThanAirWorksToo() {
        assertTrue(fill(glass(0.7f, air = 90, water = 160)) > 0.5f)
    }

    private fun WaterSteps.feed(g: LumaGrid, fromMs: Long, frames: Int = 10): Long {
        var t = fromMs
        repeat(frames) {
            onFrame(WaterLevel.fillRatio(g, frame), WaterLevel.signature(g, frame), t)
            t += 100
        }
        return t
    }

    @Test
    fun fullToHalfPasses() {
        val s = WaterSteps()
        val t = s.feed(glass(0.8f), 0)
        assertEquals(1, s.stage)
        s.feed(glass(0.4f, seed = 2), t + 6000)
        assertTrue(s.finished)
    }

    @Test
    fun fullToEmptyPassesDespiteTheBaseEdge() {
        val s = WaterStepsOf(glass(0.8f), glass(0f, seed = 3))
        assertTrue(s.finished)
    }

    @Test
    fun quarterFullToEmptyPasses() {
        assertTrue(WaterStepsOf(glass(0.25f), glass(0f, seed = 4)).finished)
    }

    @Test
    fun aFivePercentDropIsNotEnough() {
        val s = WaterStepsOf(glass(0.5f), glass(0.45f, seed = 5))
        assertEquals(1, s.stage)
    }

    @Test
    fun aDifferentGlassIsRejected() {
        val s = WaterStepsOf(glass(0.8f), glass(0.2f, left = 0.38f, right = 0.62f))
        assertEquals(1, s.stage)
        assertEquals("Use the same glass as before", s.hint)
    }

    @Test
    fun theSecondStepNeedsFiveSeconds() {
        val s = WaterSteps()
        val t = s.feed(glass(0.8f), 0)
        s.feed(glass(0.2f), t + 1000)
        assertEquals(1, s.stage)
    }

    @Test
    fun anEmptyGlassCantStart() {
        val s = WaterSteps()
        s.feed(glass(0f), 0)
        assertEquals(0, s.stage)
    }

    @Test
    fun sameGlassIgnoresHowFullItIs() {
        assertTrue(WaterLevel.sameGlass(WaterLevel.signature(glass(0.9f), frame), WaterLevel.signature(glass(0f, seed = 9), frame)))
    }

    private fun WaterStepsOf(first: LumaGrid, second: LumaGrid): WaterSteps {
        val s = WaterSteps()
        val t = s.feed(first, 0)
        s.feed(second, t + 6000)
        return s
    }
}
