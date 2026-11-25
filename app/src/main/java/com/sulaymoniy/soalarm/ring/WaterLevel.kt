package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Brightness samples (0..255) of the analysed area, row-major, [w] × [h], top row first. */
class LumaGrid(val w: Int, val h: Int, val values: IntArray) {
    init {
        require(values.size == w * h)
    }

    operator fun get(x: Int, y: Int): Int = values[y * w + x]
}

/** The frame the user fits to their glass: rim and base, as fractions of the grid height. */
data class GlassFrame(val top: Float, val bottom: Float) {
    val height: Float get() = bottom - top

    companion object {
        val DEFAULT = GlassFrame(0.08f, 0.92f)
    }
}

/**
 * What identifies a glass: the user's frame and the side walls (fractions of the grid), plus
 * how strong the walls are (to tell whether a glass is in view at all). No colours: a glass
 * looks very different full and empty, but its outline doesn't change.
 */
data class GlassSignature(val top: Float, val bottom: Float, val leftWall: Float, val rightWall: Float, val wallStrength: Float)

/**
 * Image analysis for the water challenge. Inside the user's frame, the water line is the
 * strongest horizontal brightness change between the rim zone and the base zone. The bottom
 * [BASE_ZONE] of the frame is the glass base and is ignored, so a thick base never looks like
 * water; no line above it means the glass is empty. Pure Kotlin, unit tested.
 */
object WaterLevel {
    /** Ignore the rim (top) and the base (bottom) parts of the frame. */
    const val RIM_ZONE = 0.05f
    const val BASE_ZONE = 0.12f

    /** Smallest brightness step (0..255) that counts as a water line. */
    const val EDGE_MIN = 10.0

    /** Average wall edge strength above which a glass counts as being in view. */
    const val MIN_WALL = 12f

    /** Frames, walls: how much may differ (fraction of the grid) and still be the same glass. */
    const val SAME_TOLERANCE = 0.10f

    private fun rows(g: LumaGrid, frame: GlassFrame) =
        (frame.top * g.h).toInt().coerceIn(0, g.h - 1)..(frame.bottom * g.h).toInt().coerceIn(0, g.h - 1)

    /** Side walls inside the frame's rows: strongest vertical edges in each half. */
    fun signature(g: LumaGrid, frame: GlassFrame = GlassFrame.DEFAULT): GlassSignature {
        val ys = rows(g, frame)
        val n = max(1, ys.count())
        val cols = FloatArray(g.w) { x ->
            if (x == 0 || x == g.w - 1) 0f else ys.sumOf { y -> abs(g[x + 1, y] - g[x - 1, y]) }.toFloat() / n
        }
        val half = g.w / 2
        val left = (1 until half).maxByOrNull { cols[it] } ?: 1
        val right = (half until g.w - 1).maxByOrNull { cols[it] } ?: (g.w - 2)
        return GlassSignature(frame.top, frame.bottom, left.toFloat() / g.w, right.toFloat() / g.w, min(cols[left], cols[right]))
    }

    fun glassInView(sig: GlassSignature) = sig.wallStrength >= MIN_WALL

    /** Fill 0..1 of the framed height. No water line above the base zone = empty (0). */
    fun fillRatio(g: LumaGrid, frame: GlassFrame = GlassFrame.DEFAULT, sig: GlassSignature = signature(g, frame)): Float {
        val line = waterLine(g, frame, sig) ?: return 0f
        return ((frame.bottom - line) / frame.height).coerceIn(0f, 1f)
    }

    /** The water line as a fraction of the grid height, or null when none is visible. */
    fun waterLine(g: LumaGrid, frame: GlassFrame = GlassFrame.DEFAULT, sig: GlassSignature = signature(g, frame)): Float? {
        // Look between the walls (a little inside them), or the middle half without walls.
        val (x0, x1) = if (glassInView(sig)) {
            val l = (sig.leftWall * g.w).toInt()
            val r = (sig.rightWall * g.w).toInt()
            val inset = max(1, (r - l) / 6)
            (l + inset) to (r - inset)
        } else {
            g.w / 4 to g.w * 3 / 4
        }
        if (x1 - x0 < 2) return null
        val rowMean = DoubleArray(g.h) { y -> (x0 until x1).sumOf { g[it, y] }.toDouble() / (x1 - x0) }
        val smooth = DoubleArray(g.h) { y ->
            val a = max(0, y - 1)
            val b = min(g.h - 1, y + 1)
            (a..b).sumOf { rowMean[it] } / (b - a + 1)
        }
        val k = max(1, g.h / 48)
        val top = max(k, ((frame.top + frame.height * RIM_ZONE) * g.h).toInt())
        val bottom = min(g.h - 1 - k, ((frame.bottom - frame.height * BASE_ZONE) * g.h).toInt())
        var best = -1
        var bestStep = 0.0
        for (y in top..bottom) {
            val step = abs(smooth[y + k] - smooth[y - k])
            if (step > bestStep) {
                bestStep = step
                best = y
            }
        }
        if (best < 0 || bestStep < EDGE_MIN) return null
        return best.toFloat() / g.h
    }

    /** Same glass: frame and walls in about the same place (colours are not compared). */
    fun sameGlass(a: GlassSignature, b: GlassSignature): Boolean =
        abs(a.leftWall - b.leftWall) <= SAME_TOLERANCE && abs(a.rightWall - b.rightWall) <= SAME_TOLERANCE &&
            abs(a.top - b.top) <= SAME_TOLERANCE && abs(a.bottom - b.bottom) <= SAME_TOLERANCE
}

/**
 * Two steps. BEFORE: a glass with visible water (≥ [MIN_START] of the frame) held steady
 * for [stableFrames] frames locks its level. AFTER (at least [minGapMs] later): the same glass,
 * clearly lower (a drop of ≥ [MIN_DROP]) or empty, again held steady. Any glass, any amount.
 */
class WaterSteps(private val minGapMs: Long = 5_000, private val stableFrames: Int = 8) {
    /** 0 = showing the glass, 1 = drinking, 2 = done. */
    var stage = 0
        private set
    var hint: String = str(R.string.water_fit_frame)
        private set

    /** The locked BEFORE level (0..1), NaN until step 1 is done. */
    var before = Float.NaN
        private set

    val finished: Boolean get() = stage == 2

    private var reference: GlassSignature? = null
    private var lockedAt = 0L
    private var streak = 0
    private var last = Float.NaN

    fun onFrame(fill: Float, sig: GlassSignature, timeMs: Long) {
        if (finished) return
        val present = WaterLevel.glassInView(sig)
        val steady = last.isNaN() || abs(fill - last) <= STEADY
        last = fill
        val ok = when (stage) {
            0 -> {
                val enough = present && fill >= MIN_START
                hint = if (!enough) str(R.string.water_fit_frame) else str(R.string.water_hold_still)
                enough && steady
            }
            else -> {
                val same = reference?.let { WaterLevel.sameGlass(it, sig) } == true
                val waited = timeMs - lockedAt >= minGapMs
                val lower = before - fill >= MIN_DROP || (present && fill == 0f)
                hint = when {
                    !waited -> str(R.string.water_drink_now)
                    !present -> str(R.string.water_show_again)
                    !same -> str(R.string.use_the_same_glass_as_before)
                    !lower -> str(R.string.water_show_again)
                    else -> str(R.string.water_hold_still)
                }
                present && same && waited && lower && steady
            }
        }
        streak = if (ok) streak + 1 else 0
        if (streak >= stableFrames) {
            streak = 0
            if (stage == 0) {
                before = fill
                reference = sig
                lockedAt = timeMs
                stage = 1
                hint = str(R.string.water_drink_now)
            } else {
                stage = 2
                hint = str(R.string.water_done)
            }
        }
    }

    companion object {
        const val MIN_START = 0.15f
        const val MIN_DROP = 0.15f
        const val STEADY = 0.04f
    }
}
