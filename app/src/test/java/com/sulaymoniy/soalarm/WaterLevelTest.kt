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

    private fun photo(fill: Float, left: Float = 0.18f, right: Float = 0.82f, light: Float = 1f, seed: Long = 1): LumaGrid {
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
                fill > 0f && fy >= lineY -> 95
                else -> 150
            }
            ((base + rnd.nextInt(13) - 6) * light).toInt().coerceIn(0, 255)
        }
        return LumaGrid(w, h, v)
    }

    /** The level as the user would mark it (fraction of the frame). */
    private fun level(fill: Float) = if (fill == 0f) 0f else (frame.bottom - (baseTop - fill * (baseTop - frame.top))) / frame.height

    private fun check(a: LumaGrid, b: LumaGrid, fa: Float, fb: Float, glassA: Boolean = true, glassB: Boolean = true) =
        WaterPhotos.check(glassA, glassB, a, b, level(fa), level(fb))

    @Test
    fun fullToHalfPasses() {
        val v = check(photo(0.8f), photo(0.4f, seed = 2), 0.8f, 0.4f)
        assertTrue(v.reasons.toString(), v.pass)
    }

    @Test
    fun fullToEmptyPasses() {
        assertTrue(check(photo(0.8f), photo(0f, seed = 3), 0.8f, 0f).pass)
    }

    @Test
    fun aDifferentGlassIsFineNow() {
        assertTrue(check(photo(0.8f), photo(0.3f, left = 0.38f, right = 0.62f), 0.8f, 0.3f).pass)
    }

    @Test
    fun theSamePhotoTwiceFails() {
        val p = photo(0.8f)
        val v = check(p, p, 0.8f, 0.4f)
        assertFalse(v.pass)
        assertTrue(v.reasons.any { it.startsWith("same photo") })
    }

    @Test
    fun aFivePercentDropFails() {
        assertFalse(check(photo(0.5f), photo(0.45f, seed = 5), 0.5f, 0.45f).pass)
    }

    @Test
    fun noGlassFails() {
        val v = check(photo(0.8f), photo(0.4f, seed = 2), 0.8f, 0.4f, glassB = false)
        assertFalse(v.pass)
        assertTrue(v.reasons.any { it.startsWith("no glass") })
    }

    @Test
    fun glassLabels() {
        assertTrue(WaterPhotos.isGlassLabel("Cup", 0.6f))
        assertTrue(WaterPhotos.isGlassLabel("Drinkware", 0.5f))
        assertFalse(WaterPhotos.isGlassLabel("Cup", 0.4f))
        assertFalse(WaterPhotos.isGlassLabel("Glasses", 0.9f)) // eyeglasses
    }

    @Test
    fun stepsNeedAGlassWaterAndFiveSeconds() {
        val s = WaterPhotoSteps()
        assertEquals(WaterPhotoSteps.Before.NO_GLASS, s.setBefore(photo(0.8f), frame, level(0.8f), 0, glass = false))
        assertEquals(WaterPhotoSteps.Before.NO_WATER, s.setBefore(photo(0.1f), frame, 0.1f, 0, glass = true))
        assertEquals(WaterPhotoSteps.Before.OK, s.setBefore(photo(0.8f), frame, level(0.8f), 0, glass = true))
        assertFalse(s.checkAfter(photo(0.3f), level(0.3f), 2_000, glass = true).pass)
        assertTrue(s.checkAfter(photo(0.3f, seed = 8), level(0.3f), 6_000, glass = true).pass)
        assertTrue(s.finished)
    }

    @Test
    fun strictChecksOnlyInformInTestMode() {
        val s = WaterPhotoSteps(strictChecks = true)
        s.setBefore(photo(0.8f), frame, level(0.8f), 0, glass = true)
        // A different glass: the forgiving check passes, the strict one only reports it.
        val v = s.checkAfter(photo(0.3f, left = 0.38f, right = 0.62f), level(0.3f), 6_000, glass = true)
        assertTrue(v.pass)
        assertFalse(s.strict!!.pass)
    }

    @Test
    fun suggestedLineIsNearTheWater() {
        assertEquals(level(0.6f), WaterLevel.fillRatio(photo(0.6f), frame), 0.06f)
        assertEquals(0f, WaterLevel.fillRatio(photo(0f), frame), 0f)
    }
}
