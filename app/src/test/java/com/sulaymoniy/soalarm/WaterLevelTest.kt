package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.ring.LumaGrid
import com.sulaymoniy.soalarm.ring.WaterLevel
import com.sulaymoniy.soalarm.ring.WaterStages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/** Synthetic images of a clear glass: dark walls, bright air, darker water below the line. */
class WaterLevelTest {
    private val w = 48
    private val h = 96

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
        val lineY = ((1 - fill) * h).toInt()
        val lx = (left * w).toInt()
        val rx = (right * w).toInt()
        val v = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            val base = when {
                x == lx || x == rx -> 40 // glass walls
                x < lx || x > rx -> 120 // background
                y >= lineY && fill > 0f -> water
                else -> air
            }
            (base + rnd.nextInt(noise * 2 + 1) - noise).coerceIn(0, 255)
        }
        return LumaGrid(w, h, v)
    }

    @Test
    fun measuresFillLevels() {
        for (fill in listOf(0.8f, 0.6f, 0.4f, 0.25f)) {
            assertEquals("fill $fill", fill, WaterLevel.fillRatio(glass(fill)), 0.06f)
        }
    }

    @Test
    fun emptyGlassReadsEmpty() {
        assertTrue(WaterLevel.fillRatio(glass(0f)) < WaterStages.EMPTY)
    }

    @Test
    fun waterLighterThanAirWorksToo() {
        assertEquals(0.7f, WaterLevel.fillRatio(glass(0.7f, air = 90, water = 160)), 0.06f)
    }

    @Test
    fun sameGlassIsRecognised() {
        val a = WaterLevel.signature(glass(0.8f))
        val b = WaterLevel.signature(glass(0.3f, seed = 2))
        assertTrue(WaterLevel.sameGlass(a, b))
    }

    @Test
    fun differentGlassIsRejected() {
        val a = WaterLevel.signature(glass(0.8f))
        val narrow = WaterLevel.signature(glass(0.3f, left = 0.35f, right = 0.65f))
        assertFalse(WaterLevel.sameGlass(a, narrow))
    }

    private fun WaterStages.feed(grid: LumaGrid, fromMs: Long, frames: Int = 8): Long {
        var t = fromMs
        repeat(frames) {
            onFrame(WaterLevel.fillRatio(grid), WaterLevel.signature(grid), t)
            t += 100
        }
        return t
    }

    @Test
    fun fullThenHalfThenEmptyPasses() {
        val s = WaterStages()
        var t = s.feed(glass(0.8f), 0)
        assertEquals(1, s.done)
        t = s.feed(glass(0.3f), t + 6000)
        assertEquals(2, s.done)
        s.feed(glass(0f), t + 6000)
        assertTrue(s.finished)
    }

    @Test
    fun stagesNeedFiveSecondsBetweenThem() {
        val s = WaterStages()
        val t = s.feed(glass(0.8f), 0)
        s.feed(glass(0.3f), t + 1000)
        assertEquals(1, s.done)
    }

    @Test
    fun mustStartWithAFullGlass() {
        val s = WaterStages()
        s.feed(glass(0f), 0)
        s.feed(glass(0.3f), 10_000)
        assertEquals(0, s.done)
    }

    @Test
    fun swappingGlassesIsRejected() {
        val s = WaterStages()
        val t = s.feed(glass(0.8f), 0)
        s.feed(glass(0.3f, left = 0.35f, right = 0.65f), t + 6000)
        assertEquals(1, s.done)
        assertEquals("Use the same glass as before", s.hint)
    }

    @Test
    fun fillMustGoDown() {
        val s = WaterStages()
        val sig = WaterLevel.signature(glass(0.5f))
        var t = 0L
        repeat(8) { s.onFrame(0.52f, sig, t); t += 100 }
        assertEquals(1, s.done)
        // 0.50 is "half" but barely lower than the 0.52 we started with: not a real drink.
        t += 6000
        repeat(8) { s.onFrame(0.50f, sig, t); t += 100 }
        repeat(8) { s.onFrame(0.495f, sig, t); t += 100 }
        assertEquals(1, s.done)
        repeat(8) { s.onFrame(0.3f, sig, t); t += 100 }
        assertEquals(2, s.done)
    }
}
