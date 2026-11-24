package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Brightness samples (0..255) of the on-screen glass frame, row-major, [w] × [h], top row first. */
class LumaGrid(val w: Int, val h: Int, val values: IntArray) {
    init {
        require(values.size == w * h)
    }

    operator fun get(x: Int, y: Int): Int = values[y * w + x]
}

/** What identifies a glass: where its side walls are and its brightness histogram. */
data class GlassSignature(val leftWall: Float, val rightWall: Float, val histogram: FloatArray) {
    override fun equals(other: Any?) = other is GlassSignature && leftWall == other.leftWall &&
        rightWall == other.rightWall && histogram.contentEquals(other.histogram)

    override fun hashCode() = 31 * (31 * leftWall.hashCode() + rightWall.hashCode()) + histogram.contentHashCode()
}

/**
 * Image analysis for the water challenge. The user holds a clear glass inside the frame
 * (rim at the top, base at the bottom). The water line is the strongest horizontal
 * brightness change between the rim band and the base band; its height gives the fill ratio.
 * Pure Kotlin, unit tested with synthetic images.
 */
object WaterLevel {
    /** Ignore the rim and the base: water lines are searched between these fractions. */
    const val SEARCH_TOP = 0.10f
    const val SEARCH_BOTTOM = 0.95f

    /** Smallest brightness step (0..255) that counts as a water line. */
    const val EDGE_MIN = 10.0

    /** Fill ratio 0..1. No visible water line means empty (0). */
    fun fillRatio(g: LumaGrid): Float {
        val line = waterLine(g) ?: return 0f
        return (1f - line).coerceIn(0f, 1f)
    }

    /** The water line as a fraction of the height from the top, or null when none is visible. */
    fun waterLine(g: LumaGrid): Float? {
        val x0 = g.w / 4
        val x1 = g.w * 3 / 4
        val rows = DoubleArray(g.h) { y -> (x0 until x1).sumOf { g[it, y] }.toDouble() / (x1 - x0) }
        // Light smoothing against sensor noise.
        val smooth = DoubleArray(g.h) { y ->
            val a = max(0, y - 1)
            val b = min(g.h - 1, y + 1)
            (a..b).sumOf { rows[it] } / (b - a + 1)
        }
        val k = max(1, g.h / 48)
        val top = max(k, (g.h * SEARCH_TOP).toInt())
        val bottom = min(g.h - 1 - k, (g.h * SEARCH_BOTTOM).toInt())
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

    fun signature(g: LumaGrid): GlassSignature {
        // Side walls: strongest vertical edges in the left and right halves.
        val cols = DoubleArray(g.w) { x ->
            if (x == 0 || x == g.w - 1) 0.0 else (0 until g.h).sumOf { y -> abs(g[x + 1, y] - g[x - 1, y]).toDouble() }
        }
        val half = g.w / 2
        val left = (1 until half).maxByOrNull { cols[it] } ?: 0
        val right = (half until g.w - 1).maxByOrNull { cols[it] } ?: (g.w - 1)
        val hist = FloatArray(BINS)
        g.values.forEach { hist[(it.coerceIn(0, 255) * BINS) / 256]++ }
        for (i in hist.indices) hist[i] /= g.values.size
        return GlassSignature(left.toFloat() / g.w, right.toFloat() / g.w, hist)
    }

    /** Same glass: walls in about the same place and a similar brightness histogram. */
    fun sameGlass(a: GlassSignature, b: GlassSignature): Boolean {
        val walls = abs(a.leftWall - b.leftWall) <= WALL_TOLERANCE && abs(a.rightWall - b.rightWall) <= WALL_TOLERANCE
        val overlap = a.histogram.indices.sumOf { min(a.histogram[it], b.histogram[it]).toDouble() }
        return walls && overlap >= HISTOGRAM_OVERLAP
    }

    private const val BINS = 16
    const val WALL_TOLERANCE = 0.08f
    /** Lenient: drinking moves pixels between "water" and "air" bins; the walls do most of the work. */
    const val HISTOGRAM_OVERLAP = 0.35
}

/**
 * The three stages in order: more than half full → between 5 % and half → empty. Each stage
 * must hold for [stableFrames] frames, come at least [minGapMs] after the previous one, show
 * the same glass as stage 1 and a lower fill than the stage before.
 */
class WaterStages(private val minGapMs: Long = 5_000, private val stableFrames: Int = 6) {
    var done = 0
        private set
    var hint: String = str(R.string.show_a_glass_more_than_half)
        private set
    val fills = FloatArray(3)

    private var reference: GlassSignature? = null
    private var lastStageAt = Long.MIN_VALUE / 2
    private var streak = 0

    val finished: Boolean get() = done == 3

    fun onFrame(fill: Float, signature: GlassSignature, timeMs: Long) {
        if (finished) return
        val ref = reference
        val ok = when (done) {
            0 -> {
                hint = str(R.string.show_a_glass_more_than_half)
                fill > FULL
            }
            else -> {
                val wantEmpty = done == 2
                val inRange = if (wantEmpty) fill < EMPTY else fill > EMPTY && fill < FULL
                val lower = fill < fills[done - 1] - MIN_DROP
                val same = ref != null && WaterLevel.sameGlass(ref, signature)
                val waited = timeMs - lastStageAt >= minGapMs
                hint = when {
                    !same -> str(R.string.use_the_same_glass_as_before)
                    !inRange || !lower -> if (wantEmpty) str(R.string.drink_it_all) else str(R.string.drink_some_water)
                    !waited -> str(R.string.hold_on_a_moment)
                    else -> str(R.string.hold_the_glass_still)
                }
                same && inRange && lower && waited
            }
        }
        streak = if (ok) streak + 1 else 0
        if (streak >= stableFrames) {
            if (done == 0) reference = signature
            fills[done] = fill
            done++
            lastStageAt = timeMs
            streak = 0
            hint = when (done) {
                1 -> str(R.string.now_drink_some)
                2 -> str(R.string.now_drink_it_all)
                else -> str(R.string.done_2)
            }
        }
    }

    companion object {
        const val FULL = 0.5f
        const val EMPTY = 0.05f
        const val MIN_DROP = 0.03f
    }
}
