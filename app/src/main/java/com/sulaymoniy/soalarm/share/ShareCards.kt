package com.sulaymoniy.soalarm.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.data.Run
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.run.Geo
import com.sulaymoniy.soalarm.ui.SharedFiles
import java.io.File
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

/**
 * Share images in SoAlarm's own look: the navy dawn sky, the ROGER THAT wordmark and
 * "SoAlarm". Story (1080×1920) or square (1080×1080). Drawn with plain Android graphics, so
 * nothing needs to be on screen.
 */
object ShareCards {
    enum class Format(val w: Int, val h: Int) { STORY(1080, 1920), SQUARE(1080, 1080) }

    enum class Shape { DROP, SOAP, BUBBLE, HEX }

    /** What goes on a card. */
    sealed class Card {
        /** [count] day streak, with the wake level name and colour. */
        data class Streak(val count: Int, val level: String, val levelColor: Int) : Card()

        data class RunCard(val run: Run, val title: String, val distance: String, val time: String, val pace: String, val date: String) : Card()

        /** A level, achievement or challenge badge. */
        data class Badge(val kicker: String, val title: String, val subtitle: String, val label: String, val color: Int, val shape: Shape) : Card()
    }

    private const val NAVY_TOP = 0xFF070B1A.toInt()
    private const val NAVY_MID = 0xFF0B1330.toInt()
    private const val NAVY_LOW = 0xFF1C2A55.toInt()
    private const val PEACH = 0xFFF4B183.toInt()
    private const val WATER = 0xFF4FA3D9.toInt()
    private const val TEXT = 0xFFE8ECF7.toInt()
    private const val SOFT = 0xFF9AA6C4.toInt()

    /** Renders [card] to a PNG in the shared folder and returns it. */
    fun render(context: Context, card: Card, format: Format): File {
        val bmp = Bitmap.createBitmap(format.w, format.h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val brand = ResourcesCompat.getFont(context, R.font.barlow_condensed_extrabold_italic) ?: Typeface.DEFAULT_BOLD
        background(c, format)
        val w = format.w.toFloat()
        val h = format.h.toFloat()
        val story = format == Format.STORY
        // Wordmark at the top.
        text(c, "ROGER THAT", w / 2, if (story) 200f else 130f, if (story) 120f else 96f, PEACH, brand)
        val body = RectF(80f, if (story) 300f else 200f, w - 80f, if (story) h - 240f else h - 150f)
        when (card) {
            is Card.Streak -> streak(c, card, body, brand, story)
            is Card.RunCard -> run(c, card, body, brand, story)
            is Card.Badge -> badge(c, card, body, brand, story)
        }
        // App name at the bottom.
        text(c, com.sulaymoniy.soalarm.i18n.str(com.sulaymoniy.soalarm.R.string.app_name), w / 2, h - if (story) 110f else 70f, 48f, SOFT, Typeface.create(Typeface.DEFAULT, Typeface.BOLD))
        val file = File(SharedFiles.dir(context), "soalarm-${card.javaClass.simpleName.lowercase()}-${format.name.lowercase()}.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return file
    }

    private fun background(c: Canvas, f: Format) {
        val p = Paint()
        p.shader = LinearGradient(0f, 0f, 0f, f.h.toFloat(), intArrayOf(NAVY_TOP, NAVY_MID, NAVY_LOW), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, f.w.toFloat(), f.h.toFloat(), p)
        // First light on the horizon.
        p.shader = RadialGradient(f.w / 2f, f.h * 1.05f, f.w * 0.9f, intArrayOf(0x66F4B183, 0x00F4B183), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, f.w.toFloat(), f.h.toFloat(), p)
        // A few stars.
        p.shader = null
        p.color = 0x55FFFFFF
        val stars = listOf(0.12f to 0.08f, 0.82f to 0.12f, 0.3f to 0.2f, 0.68f to 0.26f, 0.9f to 0.4f, 0.08f to 0.45f, 0.5f to 0.06f)
        for ((x, y) in stars) c.drawCircle(f.w * x, f.h * y * 0.7f, 3f, p)
    }

    private fun text(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, face: Typeface, align: Paint.Align = Paint.Align.CENTER, maxWidth: Float = 940f) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.typeface = face
        p.color = color
        p.textAlign = align
        p.textSize = size
        // Shrink long text to fit.
        while (p.measureText(s) > maxWidth && p.textSize > 20f) p.textSize -= 2f
        c.drawText(s, x, y, p)
    }

    private fun streak(c: Canvas, card: Card.Streak, r: RectF, brand: Typeface, story: Boolean) {
        val cx = r.centerX()
        val baseY = r.top + r.height() * (if (story) 0.55f else 0.62f)
        // Steam, at its fullest: three soft wisps rising.
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        val wisps = if (card.count >= 7) 3 else if (card.count >= 3) 2 else 1
        val height = r.height() * (if (story) 0.32f else 0.3f)
        for (i in 0 until wisps) {
            val dx = (i - (wisps - 1) / 2f) * 120f
            val path = Path()
            val x0 = cx + dx
            val y0 = baseY - 230f
            path.moveTo(x0, y0)
            path.cubicTo(x0 - 60f, y0 - height * 0.3f, x0 + 60f, y0 - height * 0.6f, x0, y0 - height)
            p.shader = LinearGradient(x0, y0, x0, y0 - height, 0xCCFFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP)
            p.strokeWidth = 34f
            p.maskFilter = BlurMaskFilter(14f, BlurMaskFilter.Blur.NORMAL)
            c.drawPath(path, p)
        }
        p.maskFilter = null
        p.shader = null
        text(c, card.count.toString(), cx, baseY, if (story) 300f else 240f, TEXT, brand)
        text(c, com.sulaymoniy.soalarm.i18n.plural(R.plurals.pl_day_streak_label, card.count), cx, baseY + 90f, 64f, TEXT, Typeface.create(Typeface.DEFAULT, Typeface.BOLD))
        // The wake level as a soap bar with its name.
        val badgeTop = baseY + (if (story) 170f else 130f)
        shape(c, Shape.SOAP, RectF(cx - 90f, badgeTop, cx + 90f, badgeTop + 130f), card.levelColor)
        text(c, str(R.string.share_wake_level, card.level), cx, badgeTop + 200f, 54f, PEACH, Typeface.create(Typeface.DEFAULT, Typeface.BOLD))
    }

    private fun run(c: Canvas, card: Card.RunCard, r: RectF, brand: Typeface, story: Boolean) {
        val mapBox = RectF(r.left + 20f, r.top + 20f, r.right - 20f, r.top + r.height() * (if (story) 0.55f else 0.45f))
        val pts = trimmedRoute(card.run)
        if (pts.size >= 2) {
            val minLat = pts.minOf { it.first }
            val maxLat = pts.maxOf { it.first }
            val minLon = pts.minOf { it.second }
            val maxLon = pts.maxOf { it.second }
            val k = cos(Math.toRadians((minLat + maxLat) / 2))
            val spanX = max((maxLon - minLon) * k, 1e-6)
            val spanY = max(maxLat - minLat, 1e-6)
            val scale = min(mapBox.width() / spanX, mapBox.height() / spanY) * 0.9
            val ox = mapBox.centerX() - ((minLon + maxLon) / 2 * k) * scale
            val oy = mapBox.centerY() + ((minLat + maxLat) / 2) * scale
            val path = Path()
            pts.forEachIndexed { i, (lat, lon) ->
                val x = (ox + lon * k * scale).toFloat()
                val y = (oy - lat * scale).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.style = Paint.Style.STROKE
            p.strokeJoin = Paint.Join.ROUND
            p.strokeCap = Paint.Cap.ROUND
            p.color = WATER
            p.alpha = 90
            p.strokeWidth = 34f
            p.maskFilter = BlurMaskFilter(18f, BlurMaskFilter.Blur.NORMAL)
            c.drawPath(path, p)
            p.maskFilter = null
            p.alpha = 255
            p.strokeWidth = 14f
            c.drawPath(path, p)
        } else {
            // No route (indoor or too short to share safely): a big water drop instead.
            shape(c, Shape.DROP, RectF(mapBox.centerX() - 160f, mapBox.top + 40f, mapBox.centerX() + 160f, mapBox.bottom - 20f), WATER)
        }
        var y = mapBox.bottom + (if (story) 190f else 140f)
        text(c, card.distance, r.centerX(), y, if (story) 220f else 170f, TEXT, brand)
        y += 80f
        text(c, card.title, r.centerX(), y, 52f, SOFT, Typeface.create(Typeface.DEFAULT, Typeface.BOLD))
        y += if (story) 150f else 110f
        val third = r.width() / 3
        listOf(str(R.string.time) to card.time, str(R.string.pace) to card.pace, "" to card.date).forEachIndexed { i, (label, value) ->
            val x = r.left + third * i + third / 2
            text(c, value, x, y, 64f, TEXT, brand, maxWidth = third - 20f)
            if (label.isNotEmpty()) text(c, label, x, y + 56f, 38f, SOFT, Typeface.DEFAULT, maxWidth = third - 20f)
        }
    }

    private fun badge(c: Canvas, card: Card.Badge, r: RectF, brand: Typeface, story: Boolean) {
        val size = if (story) 560f else 420f
        val top = r.top + (if (story) 120f else 30f)
        val box = RectF(r.centerX() - size / 2, top, r.centerX() + size / 2, top + size)
        // Glow behind the badge.
        val g = Paint(Paint.ANTI_ALIAS_FLAG)
        g.shader = RadialGradient(box.centerX(), box.centerY(), size * 0.75f, intArrayOf((card.color and 0x00FFFFFF) or 0x66000000, 0), null, Shader.TileMode.CLAMP)
        c.drawCircle(box.centerX(), box.centerY(), size * 0.75f, g)
        shape(c, card.shape, box, card.color)
        val labelY = box.centerY() + (if (card.shape == Shape.DROP) size * 0.2f else size * 0.1f)
        text(c, card.label, box.centerX(), labelY, size * 0.28f, onColor(card.color), brand, maxWidth = size * 0.8f)
        var y = box.bottom + (if (story) 150f else 90f)
        text(c, card.kicker, r.centerX(), y, 48f, PEACH, Typeface.create(Typeface.DEFAULT, Typeface.BOLD))
        y += if (story) 120f else 95f
        text(c, card.title, r.centerX(), y, if (story) 100f else 82f, TEXT, brand)
        y += 80f
        if (card.subtitle.isNotEmpty()) text(c, card.subtitle, r.centerX(), y, 44f, SOFT, Typeface.DEFAULT)
    }

    private fun onColor(color: Int): Int {
        val l = com.sulaymoniy.soalarm.data.Levels.textOn((color.toLong() and 0xFFFFFFFFL))
        return l.toInt()
    }

    /** SoAlarm's badge shapes, with a light rim and a gradient. */
    private fun shape(c: Canvas, s: Shape, b: RectF, color: Int) {
        val path = Path()
        when (s) {
            Shape.DROP -> {
                val w = b.width()
                val h = b.height()
                fun x(f: Float) = b.left + w * f
                fun y(f: Float) = b.top + h * f
                path.moveTo(x(0.5f), y(0.02f))
                path.cubicTo(x(0.62f), y(0.2f), x(0.95f), y(0.46f), x(0.95f), y(0.66f))
                path.cubicTo(x(0.95f), y(0.86f), x(0.75f), y(0.98f), x(0.5f), y(0.98f))
                path.cubicTo(x(0.25f), y(0.98f), x(0.05f), y(0.86f), x(0.05f), y(0.66f))
                path.cubicTo(x(0.05f), y(0.46f), x(0.38f), y(0.2f), x(0.5f), y(0.02f))
                path.close()
            }
            Shape.SOAP -> {
                val bar = RectF(b.left, b.top + b.height() * 0.2f, b.right, b.top + b.height() * 0.85f)
                path.addRoundRect(bar, bar.height() * 0.4f, bar.height() * 0.4f, Path.Direction.CW)
            }
            Shape.BUBBLE -> path.addCircle(b.centerX(), b.centerY(), min(b.width(), b.height()) / 2, Path.Direction.CW)
            Shape.HEX -> {
                val v = listOf(0.04f to 0.5f, 0.27f to 0.1f, 0.73f to 0.1f, 0.96f to 0.5f, 0.73f to 0.9f, 0.27f to 0.9f)
                    .map { (fx, fy) -> b.left + b.width() * fx to b.top + b.height() * fy }
                val t = 0.22f
                for (i in v.indices) {
                    val prev = v[(i + v.size - 1) % v.size]
                    val cur = v[i]
                    val next = v[(i + 1) % v.size]
                    val inX = cur.first + (prev.first - cur.first) * t
                    val inY = cur.second + (prev.second - cur.second) * t
                    val outX = cur.first + (next.first - cur.first) * t
                    val outY = cur.second + (next.second - cur.second) * t
                    if (i == 0) path.moveTo(inX, inY) else path.lineTo(inX, inY)
                    path.quadTo(cur.first, cur.second, outX, outY)
                }
                path.close()
            }
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(b.left, b.top, b.right, b.bottom, intArrayOf(lighten(color, 0.3f), color, darken(color, 0.2f)), null, Shader.TileMode.CLAMP)
        c.drawPath(path, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(4f, b.width() * 0.015f)
        p.color = lighten(color, 0.6f)
        c.drawPath(path, p)
    }

    private fun lighten(c: Int, f: Float) = mix(c, 0xFFFFFFFF.toInt(), f)
    private fun darken(c: Int, f: Float) = mix(c, 0xFF000000.toInt(), f)
    private fun mix(a: Int, b: Int, f: Float): Int {
        fun ch(s: Int) = (((a shr s) and 0xFF) * (1 - f) + ((b shr s) and 0xFF) * f).toInt() and 0xFF
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /**
     * The route without its first and last 200 m, so home or work isn't shown. Runs shorter
     * than 500 m show no route at all.
     */
    fun trimmedRoute(run: Run, trimM: Double = 200.0): List<Pair<Double, Double>> {
        val pts = run.routePoints().map { it.first to it.second }
        if (pts.size < 2) return emptyList()
        val cum = DoubleArray(pts.size)
        for (i in 1 until pts.size) cum[i] = cum[i - 1] + Geo.distanceM(pts[i - 1].first, pts[i - 1].second, pts[i].first, pts[i].second)
        val total = cum.last()
        if (total < 2 * trimM + 100) return emptyList()
        return pts.filterIndexed { i, _ -> cum[i] >= trimM && cum[i] <= total - trimM }
    }
}
