package com.sulaymoniy.soalarm.ring

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Why a pair of photos passed or not, with the numbers behind it (shown in test mode). */
data class WaterVerdict(
    val pass: Boolean,
    val reasons: List<String>,
    /** Mean absolute brightness difference (0..255) above the BEFORE line, in the drunk band, below the AFTER line. */
    val diffAbove: Float,
    val diffBand: Float,
    val diffBelow: Float,
    val gain: Float,
)

/**
 * The water challenge as two photos. The user marks the water level on each photo (the app
 * suggests it); the app then checks the photos really show the water going down:
 * - same glass (frame and walls within [WaterLevel.SAME_TOLERANCE]),
 * - the AFTER line clearly lower (≥ [MIN_DROP] of the glass) or at the bottom,
 * - the empty part above the BEFORE line looks the same in both photos (same scene),
 * - the band between the two lines changed clearly more than that (water gone there).
 * Overall brightness is evened out first, using the background beside the glass, so a change
 * of light alone never counts as drinking. Thresholds lean towards letting real people through.
 * Pure Kotlin, unit tested.
 */
object WaterPhotos {
    /** Fill (0..1 of the frame) needed in the BEFORE photo. */
    const val MIN_START = 0.15f

    /** How much lower the AFTER line must be, or at most this to count as empty. */
    const val MIN_DROP = 0.15f
    const val EMPTY = 0.04f

    /** Above the BEFORE line the two photos may differ by at most this (0..255). */
    const val ABOVE_MAX = 28f

    /** The drunk band must differ at least this much, and [BAND_RATIO] × the part above. */
    const val BAND_MIN = 12f
    const val BAND_RATIO = 1.5f

    /** Below the AFTER line (water left) the photos may differ by at most this. */
    const val BELOW_MAX = 40f

    /** Lines are this far (fraction of the frame) from the compared bands' edges. */
    private const val MARGIN = 0.03f

    /** Pixels between the walls (a little inside) for rows [y0, y1). */
    private fun inside(sig: GlassSignature, g: LumaGrid): IntRange {
        val l = (sig.leftWall * g.w).roundToInt()
        val r = (sig.rightWall * g.w).roundToInt()
        val inset = max(1, (r - l) / 6)
        return (l + inset)..(r - inset)
    }

    /** Mean brightness of the background beside the glass (unaffected by the water). */
    private fun background(g: LumaGrid, sig: GlassSignature, frame: GlassFrame): Float? {
        val l = (sig.leftWall * g.w).roundToInt() - 2
        val r = (sig.rightWall * g.w).roundToInt() + 2
        val y0 = (frame.top * g.h).toInt().coerceIn(0, g.h - 1)
        val y1 = (frame.bottom * g.h).toInt().coerceIn(0, g.h)
        var sum = 0L
        var n = 0
        for (y in y0 until y1) {
            for (x in 0 until g.w) if (x < l || x > r) { sum += g[x, y]; n++ }
        }
        return if (n < 20) null else sum.toFloat() / n
    }

    /** Mean |before − gain·after| over rows between the two fractions of the grid height. */
    private fun diff(a: LumaGrid, b: LumaGrid, cols: IntRange, from: Float, to: Float, gain: Float): Float? {
        val y0 = (from * a.h).roundToInt().coerceIn(0, a.h)
        val y1 = (to * a.h).roundToInt().coerceIn(0, a.h)
        if (y1 - y0 < 2) return null
        var sum = 0.0
        var n = 0
        for (y in y0 until y1) for (x in cols) { sum += abs(a[x, y] - (b[x, y] * gain).coerceIn(0f, 255f)); n++ }
        return if (n == 0) null else (sum / n).toFloat()
    }

    /** Grid row (fraction) of a level 0..1 inside the frame (0 = base, 1 = rim). */
    private fun rowOf(frame: GlassFrame, level: Float) = frame.bottom - frame.height * level

    fun verify(before: LumaGrid, after: LumaGrid, frame: GlassFrame, beforeLevel: Float, afterLevel: Float): WaterVerdict {
        require(before.w == after.w && before.h == after.h)
        val reasons = mutableListOf<String>()
        val sa = WaterLevel.signature(before, frame)
        val sb = WaterLevel.signature(after, frame)
        if (!WaterLevel.sameGlass(sa, sb)) reasons += "different glass (walls %.2f–%.2f vs %.2f–%.2f)".format(sa.leftWall, sa.rightWall, sb.leftWall, sb.rightWall)
        val empty = afterLevel <= EMPTY
        if (beforeLevel - afterLevel < MIN_DROP && !empty) reasons += "line drop %.2f < %.2f".format(beforeLevel - afterLevel, MIN_DROP)

        // Even out the light: the background beside the glass should match.
        val bgA = background(before, sa, frame)
        val bgB = background(after, sa, frame)
        val gain = if (bgA != null && bgB != null && bgB > 1f) (bgA / bgB).coerceIn(0.5f, 2f) else 1f
        val cols = inside(sa, before)
        val m = frame.height * MARGIN
        val rim = frame.top + frame.height * WaterLevel.RIM_ZONE
        val base = frame.bottom - frame.height * WaterLevel.BASE_ZONE
        val beforeRow = rowOf(frame, beforeLevel)
        val afterRow = if (empty) base else rowOf(frame, afterLevel)
        val dAbove = diff(before, after, cols, rim, beforeRow - m, gain)
        val dBand = diff(before, after, cols, beforeRow + m, afterRow - m, gain)
        val dBelow = if (empty) null else diff(before, after, cols, afterRow + m, base, gain)

        if (dAbove != null && dAbove > ABOVE_MAX) reasons += "above the line changed %.1f > %.0f (different scene?)".format(dAbove, ABOVE_MAX)
        val needed = max(BAND_MIN, (dAbove ?: 0f) * BAND_RATIO)
        when {
            dBand == null -> reasons += "no band between the lines"
            dBand < needed -> reasons += "band changed %.1f < %.1f (water level didn't change?)".format(dBand, needed)
        }
        if (dBelow != null && dBelow > BELOW_MAX) reasons += "below the line changed %.1f > %.0f".format(dBelow, BELOW_MAX)
        return WaterVerdict(reasons.isEmpty(), reasons, dAbove ?: -1f, dBand ?: -1f, dBelow ?: -1f, gain)
    }

    /** A smaller copy (box average), for detection and comparison. */
    fun downscale(g: LumaGrid, w: Int, h: Int): LumaGrid {
        if (g.w == w && g.h == h) return g
        val out = IntArray(w * h)
        for (y in 0 until h) {
            val sy0 = y * g.h / h
            val sy1 = max(sy0 + 1, (y + 1) * g.h / h)
            for (x in 0 until w) {
                val sx0 = x * g.w / w
                val sx1 = max(sx0 + 1, (x + 1) * g.w / w)
                var sum = 0
                var n = 0
                for (yy in sy0 until min(sy1, g.h)) for (xx in sx0 until min(sx1, g.w)) { sum += g[xx, yy]; n++ }
                out[y * w + x] = sum / max(1, n)
            }
        }
        return LumaGrid(w, h, out)
    }
}

/**
 * The two-photo steps. BEFORE: a photo with the line ≥ [WaterPhotos.MIN_START] up. AFTER, at
 * least [minGapMs] later: a photo that passes [WaterPhotos.verify].
 */
class WaterPhotoSteps(private val minGapMs: Long = 5_000) {
    /** 0 = BEFORE photo, 1 = AFTER photo, 2 = done. */
    var stage = 0
        private set
    var before: LumaGrid? = null
        private set
    var beforeLevel = Float.NaN
        private set
    var frame: GlassFrame = GlassFrame.DEFAULT
        private set
    var last: WaterVerdict? = null
        private set
    private var beforeAt = 0L

    val finished get() = stage == 2

    fun canTakeAfter(nowMs: Long) = stage == 1 && nowMs - beforeAt >= minGapMs

    /** Returns false when there isn't enough water marked. */
    fun setBefore(photo: LumaGrid, frame: GlassFrame, level: Float, nowMs: Long): Boolean {
        if (stage != 0 || level < WaterPhotos.MIN_START) return false
        before = photo
        beforeLevel = level
        this.frame = frame
        beforeAt = nowMs
        stage = 1
        return true
    }

    fun checkAfter(photo: LumaGrid, level: Float, nowMs: Long): WaterVerdict {
        val b = before ?: return WaterVerdict(false, listOf("no BEFORE photo"), -1f, -1f, -1f, 1f).also { last = it }
        val v = if (!canTakeAfter(nowMs)) {
            WaterVerdict(false, listOf("too soon after the first photo"), -1f, -1f, -1f, 1f)
        } else {
            WaterPhotos.verify(b, photo, frame, beforeLevel, level)
        }
        last = v
        if (v.pass) stage = 2
        return v
    }

    /** Back to the start (e.g. a different glass). */
    fun reset() {
        stage = 0
        before = null
        beforeLevel = Float.NaN
        last = null
    }
}
