package com.sulaymoniy.soalarm

import com.sulaymoniy.soalarm.ring.GlassFrame
import com.sulaymoniy.soalarm.ring.LumaGrid
import com.sulaymoniy.soalarm.ring.WaterLevel
import com.sulaymoniy.soalarm.ring.WaterPhotoSteps
import com.sulaymoniy.soalarm.ring.WaterPhotos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * Synthetic photos of a clear glass in the user's frame (rim 0.08, base 0.92): dark walls,
 * bright air, darker water, a thick dark base, and background beside the glass.
 */
class WaterLevelTest {
    private val w = 48
    private val h = 96
    private val frame = GlassFrame(0.08f, 0.92f)
    private val baseTop = 0.86f

    /** [fill] = how much of the inside (rim to base) holds water; [light] scales everything. */
    private fun photo(
        fill: Float,
        left: Float = 0.18f,
        right: Float = 0.82f,
        air: Int = 150,
        water: Int = 95,
        light: Float = 1f,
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
                fy < frame.top || fy > frame.bottom -> 120
                x == lx || x == rx -> 40
                x < lx || x > rx -> 120
                fy >= baseTop -> 45
                fill > 0f && fy >= lineY -> water
                else -> air
            }
            ((base + rnd.nextInt(noise * 2 + 1) - noise) * light).toInt().coerceIn(0, 255)
        }
        return LumaGrid(w, h, v)
    }

    /** The level as the user would mark it: the fill as a fraction of the whole frame. */
    private fun level(fill: Float) = (frame.bottom - (baseTop - fill * (baseTop - frame.top))) / frame.height

    private fun verify(a: LumaGrid, b: LumaGrid, fa: Float, fb: Float) = WaterPhotos.verify(a, b, frame, level(fa), if (fb == 0f) 0f else level(fb))

    @Test
    fun fullToHalfPasses() {
        val v = verify(photo(0.8f), photo(0.4f, seed = 2), 0.8f, 0.4f)
        assertTrue(v.reasons.toString(), v.pass)
    }

    @Test
    fun fullToEmptyWithAStrongBasePasses() {
        val v = verify(photo(0.8f), photo(0f, seed = 3), 0.8f, 0f)
        assertTrue(v.reasons.toString(), v.pass)
    }

    @Test
    fun theSamePhotoTwiceFails() {
        val p = photo(0.8f)
        // The user drags the line down, but nothing in the picture changed.
        assertFalse(verify(p, p, 0.8f, 0.4f).pass)
    }

    @Test
    fun aFivePercentChangeFails() {
        assertFalse(verify(photo(0.5f), photo(0.45f, seed = 5), 0.5f, 0.45f).pass)
    }

    @Test
    fun aDifferentGlassFails() {
        val v = verify(photo(0.8f), photo(0.3f, left = 0.38f, right = 0.62f), 0.8f, 0.3f)
        assertFalse(v.pass)
        assertTrue(v.reasons.any { it.startsWith("different glass") })
    }

    @Test
    fun aLightingChangeWithoutDrinkingFails() {
        // Same level, darker room; the line is dragged down anyway.
        assertFalse(verify(photo(0.8f), photo(0.8f, light = 0.7f, seed = 6), 0.8f, 0.4f).pass)
    }

    @Test
    fun drinkingInDifferentLightStillPasses() {
        val v = verify(photo(0.8f), photo(0.3f, light = 0.75f, seed = 7), 0.8f, 0.3f)
        assertTrue(v.reasons.toString(), v.pass)
    }

    @Test
    fun suggestedLineIsNearTheWater() {
        assertEquals(level(0.6f), WaterLevel.fillRatio(photo(0.6f), frame), 0.06f)
        assertEquals(0f, WaterLevel.fillRatio(photo(0f), frame), 0f)
    }

    @Test
    fun stepsNeedWaterAndFiveSeconds() {
        val s = WaterPhotoSteps()
        assertFalse(s.setBefore(photo(0.1f), frame, 0.1f, 0))
        assertTrue(s.setBefore(photo(0.8f), frame, level(0.8f), 0))
        assertFalse(s.checkAfter(photo(0.3f), level(0.3f), 2_000).pass)
        assertTrue(s.checkAfter(photo(0.3f, seed = 8), level(0.3f), 6_000).pass)
        assertTrue(s.finished)
    }

    @Test
    fun downscaleKeepsTheLevel() {
        val big = WaterPhotos.downscale(LumaGrid(96, 192, IntArray(96 * 192) { if (it / 96 > 96) 90 else 150 }), 48, 96)
        assertEquals(150, big[10, 10])
        assertEquals(90, big[10, 80])
    }
}
