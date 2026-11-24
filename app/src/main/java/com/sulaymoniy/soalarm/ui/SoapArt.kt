package com.sulaymoniy.soalarm.ui

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sulaymoniy.soalarm.alarm.Soap
import com.sulaymoniy.soalarm.alarm.SoapShape
import com.sulaymoniy.soalarm.alarm.SoapStore
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/*
 * Twelve soaps, twelve silhouettes, each drawn in code: its own outline, texture, a soft
 * highlight and a shadow so it looks solid. The flat bars carry a small embossed "S".
 */

private fun lighten(c: Color, f: Float) = lerp(c, Color.White, f)
private fun darken(c: Color, f: Float) = lerp(c, Color.Black, f)

/** Where a soap sits in the canvas: centred, resting on the bottom, scaled by [scale]. */
private fun DrawScope.soapBox(scale: Float): Rect {
    val w = min(size.width * 0.94f, size.height * 1.35f) * scale
    val h = w * 0.72f
    val bottom = size.height * 0.9f
    return Rect(size.width / 2 - w / 2, bottom - h, size.width / 2 + w / 2, bottom)
}

/** The outline of [shape] inside [r]. */
fun soapOutline(shape: SoapShape, r: Rect): Path {
    val w = r.width
    val h = r.height
    val cx = r.center.x
    return when (shape) {
        SoapShape.WAVE -> Path().apply {
            // A bar whose top edge rolls like a wave.
            val rad = h * 0.18f
            val top = r.top + h * 0.24f
            val amp = h * 0.09f
            val y0 = r.top + h * 0.12f
            moveTo(r.left, top + rad)
            quadraticTo(r.left, top, r.left + rad, top)
            val waves = 3
            val step = (w - 2 * rad) / waves
            for (i in 0 until waves) {
                val x = r.left + rad + step * i
                quadraticTo(x + step * 0.25f, top - amp * 2.2f, x + step * 0.5f, top)
                quadraticTo(x + step * 0.75f, top + amp * 0.4f, x + step, if (i == waves - 1) top else y0 + amp)
            }
            quadraticTo(r.right, top, r.right, top + rad)
            lineTo(r.right, r.bottom - rad)
            quadraticTo(r.right, r.bottom, r.right - rad, r.bottom)
            lineTo(r.left + rad, r.bottom)
            quadraticTo(r.left, r.bottom, r.left, r.bottom - rad)
            close()
        }
        SoapShape.CAPSULE -> Path().apply {
            val t = r.top + h * 0.3f
            addRoundRect(RoundRect(r.left, t, r.right, r.bottom, CornerRadius((r.bottom - t) / 2)))
        }
        SoapShape.CITRUS -> Path().apply {
            val rr = min(w, h) / 2
            addOval(Rect(Offset(cx, r.bottom - rr), rr))
        }
        SoapShape.ROSE -> {
            // Layered petals from above: a scalloped round silhouette.
            val rr = min(w, h) / 2
            val c = Offset(cx, r.bottom - rr)
            var p = Path().apply { addOval(Rect(c, rr * 0.72f)) }
            for (i in 0 until 7) {
                val a = i * 2 * PI / 7 - PI / 2
                val petal = Path().apply { addOval(Rect(Offset(c.x + (rr * 0.58f * cos(a)).toFloat(), c.y + (rr * 0.58f * sin(a)).toFloat()), rr * 0.42f)) }
                p = Path.combine(PathOperation.Union, p, petal)
            }
            p
        }
        SoapShape.LOG -> Path().apply {
            val rr = min(w, h) / 2
            addOval(Rect(cx - rr * 1.08f, r.bottom - rr * 2, cx + rr * 1.08f, r.bottom))
        }
        SoapShape.CHARCOAL -> Path().apply {
            // A rough-edged block: a square whose edge is chipped (always the same chips).
            val s = min(w * 0.8f, h)
            val b = Rect(cx - s / 2, r.bottom - s, cx + s / 2, r.bottom)
            val rnd = Random(7)
            val pts = mutableListOf<Offset>()
            val n = 10
            fun j() = (rnd.nextFloat() - 0.5f) * s * 0.06f
            for (i in 0 until n) pts += Offset(b.left + s * i / n, b.top + j())
            for (i in 0 until n) pts += Offset(b.right + j(), b.top + s * i / n)
            for (i in 0 until n) pts += Offset(b.right - s * i / n, b.bottom + j() * 0.3f)
            for (i in 0 until n) pts += Offset(b.left + j(), b.bottom - s * i / n)
            moveTo(pts[0].x, pts[0].y)
            pts.drop(1).forEach { lineTo(it.x, it.y) }
            close()
        }
        SoapShape.HONEY -> Path().apply {
            val hh = h * 0.95f
            val ww = min(w * 0.9f, hh * 1.15f)
            val top = r.bottom - hh
            moveTo(cx - ww / 2, top + hh / 2)
            lineTo(cx - ww / 4, top)
            lineTo(cx + ww / 4, top)
            lineTo(cx + ww / 2, top + hh / 2)
            lineTo(cx + ww / 4, r.bottom)
            lineTo(cx - ww / 4, r.bottom)
            close()
        }
        SoapShape.LEAF -> Path().apply {
            val l = Offset(r.left + w * 0.04f, r.top + h * 0.72f)
            val rt = Offset(r.right - w * 0.04f, r.top + h * 0.28f)
            moveTo(l.x, l.y)
            cubicTo(r.left + w * 0.25f, r.top - h * 0.05f, r.left + w * 0.7f, r.top - h * 0.02f, rt.x, rt.y)
            cubicTo(r.left + w * 0.75f, r.bottom + h * 0.02f, r.left + w * 0.3f, r.bottom + h * 0.05f, l.x, l.y)
            close()
        }
        SoapShape.SHELL -> Path().apply {
            // A scallop: bumpy fan rising from a hinge with two little ears.
            val c = Offset(cx, r.bottom - h * 0.1f)
            val rs = min(w * 0.5f, h * 0.88f)
            val n = 7
            val a0 = PI * 1.08
            val a1 = PI * 1.92
            fun at(a: Double, k: Float) = Offset(c.x + (rs * k * cos(a)).toFloat(), c.y + (rs * k * sin(a)).toFloat())
            moveTo(c.x - rs * 0.3f, r.bottom)
            lineTo(c.x - rs * 0.3f, c.y + h * 0.02f)
            val p0 = at(a0, 1f)
            lineTo(p0.x, p0.y)
            for (i in 0 until n) {
                val am = a0 + (a1 - a0) * (i + 0.5) / n
                val ae = a0 + (a1 - a0) * (i + 1) / n
                val ctl = at(am, 1.16f)
                val end = at(ae, 1f)
                quadraticTo(ctl.x, ctl.y, end.x, end.y)
            }
            lineTo(c.x + rs * 0.3f, c.y + h * 0.02f)
            lineTo(c.x + rs * 0.3f, r.bottom)
            close()
        }
        SoapShape.CUBE -> Path().apply {
            val s = min(w * 0.78f, h)
            addRoundRect(RoundRect(cx - s / 2, r.bottom - s, cx + s / 2, r.bottom, CornerRadius(s * 0.24f)))
        }
        SoapShape.DOME -> Path().apply {
            val rr = min(w * 0.46f, h)
            moveTo(cx - rr, r.bottom)
            arcTo(Rect(cx - rr, r.bottom - rr, cx + rr, r.bottom + rr), 180f, 180f, false)
            close()
        }
        SoapShape.TEARDROP -> Path().apply {
            val ww = min(w * 0.62f, h * 0.8f)
            val top = r.top - h * 0.05f
            moveTo(cx, top)
            cubicTo(cx + ww * 0.15f, top + h * 0.25f, cx + ww / 2, top + h * 0.45f, cx + ww / 2, top + h * 0.7f)
            cubicTo(cx + ww / 2, r.bottom - h * 0.02f, cx + ww * 0.25f, r.bottom, cx, r.bottom)
            cubicTo(cx - ww * 0.25f, r.bottom, cx - ww / 2, r.bottom - h * 0.02f, cx - ww / 2, top + h * 0.7f)
            cubicTo(cx - ww / 2, top + h * 0.45f, cx - ww * 0.15f, top + h * 0.25f, cx, top)
            close()
        }
    }
}

/** A small embossed "S": a light edge up-left, a dark edge down-right. */
private fun DrawScope.embossS(c: Offset, height: Float, base: Color) {
    val w = height * 0.62f
    val s = Path().apply {
        moveTo(c.x + w / 2, c.y - height * 0.38f)
        cubicTo(c.x + w * 0.1f, c.y - height * 0.58f, c.x - w * 0.75f, c.y - height * 0.3f, c.x - w * 0.15f, c.y - height * 0.04f)
        cubicTo(c.x + w * 0.75f, c.y + height * 0.25f, c.x + w * 0.05f, c.y + height * 0.62f, c.x - w / 2, c.y + height * 0.38f)
    }
    val sw = height * 0.13f
    val d = height * 0.05f
    drawPath(s, Color.White.copy(alpha = 0.45f), style = Stroke(sw, cap = StrokeCap.Round))
    translate(d, d) { drawPath(s, darken(base, 0.35f).copy(alpha = 0.45f), style = Stroke(sw, cap = StrokeCap.Round)) }
    translate(d * 0.4f, d * 0.4f) { drawPath(s, base, style = Stroke(sw * 0.8f, cap = StrokeCap.Round)) }
}

/** Each soap's own texture, drawn inside its outline. */
private fun DrawScope.texture(shape: SoapShape, r: Rect, c: Color) {
    val w = r.width
    val h = r.height
    val cx = r.center.x
    val line = Stroke(maxOf(1f, min(w, h) * 0.035f), cap = StrokeCap.Round)
    when (shape) {
        SoapShape.WAVE -> {
            val y = r.top + h * 0.5f
            val p = Path().apply {
                moveTo(r.left + w * 0.08f, y)
                quadraticTo(r.left + w * 0.3f, y - h * 0.12f, cx, y)
                quadraticTo(r.left + w * 0.7f, y + h * 0.12f, r.right - w * 0.08f, y)
            }
            drawPath(p, Color.White.copy(alpha = 0.35f), style = line)
            embossS(Offset(r.left + w * 0.75f, r.top + h * 0.7f), h * 0.32f, c)
        }
        SoapShape.CAPSULE -> {
            // An embossed lavender sprig.
            val a = Offset(r.left + w * 0.28f, r.top + h * 0.82f)
            val b = Offset(r.left + w * 0.7f, r.top + h * 0.5f)
            drawLine(darken(c, 0.3f).copy(alpha = 0.5f), a, b, line.width)
            drawLine(Color.White.copy(alpha = 0.35f), a - Offset(0f, 1.2f), b - Offset(0f, 1.2f), line.width * 0.6f)
            for (i in 1..5) {
                val t = i / 6f
                val p = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
                val k = h * 0.07f
                drawOval(darken(c, 0.25f).copy(alpha = 0.55f), Offset(p.x - k, p.y - k * 1.6f), Size(k * 1.4f, k * 1.1f))
                drawOval(darken(c, 0.25f).copy(alpha = 0.55f), Offset(p.x - k * 0.2f, p.y + k * 0.1f), Size(k * 1.4f, k * 1.1f))
            }
        }
        SoapShape.CITRUS -> {
            val rr = min(w, h) / 2
            val center = Offset(cx, r.bottom - rr)
            drawCircle(Color.White.copy(alpha = 0.55f), rr * 0.86f, center, style = Stroke(rr * 0.08f))
            for (i in 0 until 9) {
                val a = i * 2 * PI / 9
                drawLine(Color.White.copy(alpha = 0.55f), center, Offset(center.x + (rr * 0.8f * cos(a)).toFloat(), center.y + (rr * 0.8f * sin(a)).toFloat()), rr * 0.05f)
            }
            drawCircle(Color.White.copy(alpha = 0.6f), rr * 0.1f, center)
        }
        SoapShape.ROSE -> {
            val rr = min(w, h) / 2
            val center = Offset(cx, r.bottom - rr)
            val edge = darken(c, 0.3f).copy(alpha = 0.45f)
            for (i in 0 until 7) {
                val a = i * 2 * PI / 7 - PI / 2
                drawCircle(edge, rr * 0.42f, Offset(center.x + (rr * 0.58f * cos(a)).toFloat(), center.y + (rr * 0.58f * sin(a)).toFloat()), style = line)
            }
            for (i in 0 until 5) {
                val a = i * 2 * PI / 5
                val p = Offset(center.x + (rr * 0.3f * cos(a)).toFloat(), center.y + (rr * 0.3f * sin(a)).toFloat())
                drawCircle(lighten(c, 0.12f), rr * 0.3f, p)
                drawCircle(edge, rr * 0.3f, p, style = line)
            }
            drawCircle(lighten(c, 0.2f), rr * 0.2f, center)
            drawArc(edge, 0f, 300f, false, Offset(center.x - rr * 0.12f, center.y - rr * 0.12f), Size(rr * 0.24f, rr * 0.24f), style = line)
        }
        SoapShape.LOG -> {
            val rr = min(w, h) / 2
            val o = Rect(cx - rr * 1.08f, r.bottom - rr * 2, cx + rr * 1.08f, r.bottom)
            drawOval(darken(c, 0.4f), o.topLeft, o.size, style = Stroke(rr * 0.16f))
            for (k in listOf(0.72f, 0.5f, 0.3f)) {
                val s = Size(o.width * k, o.height * k)
                drawOval(darken(c, 0.25f).copy(alpha = 0.55f), Offset(o.center.x - s.width / 2, o.center.y - s.height / 2), s, style = line)
            }
            drawCircle(darken(c, 0.3f), rr * 0.06f, o.center)
            drawLine(darken(c, 0.35f).copy(alpha = 0.5f), o.center, Offset(o.right - rr * 0.2f, o.top + rr * 0.6f), line.width)
        }
        SoapShape.CHARCOAL -> {
            val rnd = Random(11)
            repeat(26) {
                val p = Offset(r.left + w * (0.15f + rnd.nextFloat() * 0.7f), r.top + h * (0.1f + rnd.nextFloat() * 0.85f))
                drawCircle(Color.White.copy(alpha = 0.18f + rnd.nextFloat() * 0.25f), min(w, h) * (0.012f + rnd.nextFloat() * 0.018f), p)
            }
            embossS(Offset(cx, r.top + h * 0.58f), h * 0.36f, c)
        }
        SoapShape.HONEY -> {
            val cell = h * 0.2f
            val edge = darken(c, 0.3f).copy(alpha = 0.5f)
            var row = 0
            var y = r.top
            while (y < r.bottom + cell) {
                var x = r.left + if (row % 2 == 0) 0f else cell * 0.87f
                while (x < r.right + cell) {
                    val hex = Path().apply {
                        for (i in 0 until 6) {
                            val a = PI / 6 + i * PI / 3
                            val px = x + (cell * 0.55f * cos(a)).toFloat()
                            val py = y + (cell * 0.55f * sin(a)).toFloat()
                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        close()
                    }
                    drawPath(hex, edge, style = Stroke(line.width * 0.7f))
                    x += cell * 1.74f
                }
                y += cell * 0.75f
                row++
            }
        }
        SoapShape.LEAF -> {
            val l = Offset(r.left + w * 0.06f, r.top + h * 0.7f)
            val rt = Offset(r.right - w * 0.06f, r.top + h * 0.3f)
            val vein = darken(c, 0.25f).copy(alpha = 0.6f)
            drawLine(vein, l, rt, line.width)
            for (i in 1..4) {
                val t = i / 5f
                val p = Offset(l.x + (rt.x - l.x) * t, l.y + (rt.y - l.y) * t)
                drawLine(vein, p, p + Offset(w * 0.08f, -h * 0.2f), line.width * 0.7f)
                drawLine(vein, p, p + Offset(w * 0.1f, h * 0.14f), line.width * 0.7f)
            }
        }
        SoapShape.SHELL -> {
            val c0 = Offset(cx, r.bottom - h * 0.1f)
            val rs = min(w * 0.5f, h * 0.88f)
            for (i in 1 until 7) {
                val a = PI * 1.08 + (PI * 0.84) * i / 7
                val end = Offset(c0.x + (rs * 0.95f * cos(a)).toFloat(), c0.y + (rs * 0.95f * sin(a)).toFloat())
                drawLine(darken(c, 0.25f).copy(alpha = 0.5f), c0, end, line.width)
                drawLine(Color.White.copy(alpha = 0.35f), c0 + Offset(-1.5f, 0f), end + Offset(-1.5f, 0f), line.width * 0.5f)
            }
        }
        SoapShape.CUBE -> {
            val s = min(w * 0.78f, h)
            val top = r.bottom - s
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent), startY = top, endY = top + s * 0.45f), Offset(cx - s / 2, top), Size(s, s * 0.45f))
            embossS(Offset(cx, top + s * 0.6f), s * 0.42f, c)
        }
        SoapShape.DOME -> {
            val rr = min(w * 0.46f, h)
            val center = Offset(cx, r.bottom)
            val fibre = Color(0xFF8B6B4E).copy(alpha = 0.55f)
            for (i in 0..26) {
                val a = PI + PI * i / 26
                val o = Offset(center.x + (rr * cos(a)).toFloat(), center.y + (rr * sin(a)).toFloat())
                val inner = Offset(center.x + (rr * 0.88f * cos(a + 0.05)).toFloat(), center.y + (rr * 0.88f * sin(a + 0.05)).toFloat())
                drawLine(fibre, o, inner, line.width * 0.6f)
            }
            drawLine(darken(c, 0.15f), Offset(cx - rr, r.bottom - 1f), Offset(cx + rr, r.bottom - 1f), line.width * 1.4f)
        }
        SoapShape.TEARDROP -> {
            // Peppermint swirls: red and white curved stripes.
            for (i in 0 until 4) {
                val y = r.top + h * (0.1f + 0.24f * i)
                val p = Path().apply {
                    moveTo(r.left, y + h * 0.3f)
                    quadraticTo(cx, y - h * 0.15f, r.right, y + h * 0.2f)
                }
                drawPath(p, if (i % 2 == 0) Color(0xCCE05A6B) else Color.White.copy(alpha = 0.75f), style = Stroke(h * 0.07f, cap = StrokeCap.Round))
            }
        }
    }
}

/** A soap of [soap]'s colour and shape, scaled by [scale]; [foam] only for the bar in use. */
fun DrawScope.drawSoap(soap: Soap, scale: Float, foam: Boolean = false) {
    val r = soapBox(scale)
    val c = Color(soap.color)
    val path = soapOutline(soap.shape, r)
    val b = path.getBounds()
    // Soft shadow under it.
    drawOval(Color.Black.copy(alpha = 0.22f), Offset(b.left + b.width * 0.08f, b.bottom - b.height * 0.06f), Size(b.width * 0.84f, b.height * 0.14f))
    // Lit from above: lighter top, darker bottom.
    drawPath(path, Brush.verticalGradient(listOf(lighten(c, 0.3f), c, darken(c, 0.22f)), startY = b.top, endY = b.bottom))
    clipPath(path) {
        texture(soap.shape, r, c)
        // A soft highlight on the upper left.
        drawOval(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent), center = Offset(b.left + b.width * 0.32f, b.top + b.height * 0.25f), radius = b.width * 0.3f),
            Offset(b.left, b.top), Size(b.width * 0.7f, b.height * 0.6f),
        )
    }
    drawPath(path, darken(c, 0.35f).copy(alpha = 0.55f), style = Stroke(maxOf(1f, b.height * 0.03f)))
    if (foam) {
        val f = Color.White.copy(alpha = 0.92f)
        drawCircle(f, b.height * 0.13f, Offset(b.left + b.width * 0.36f, b.top + b.height * 0.04f))
        drawCircle(f, b.height * 0.17f, Offset(b.left + b.width * 0.5f, b.top - b.height * 0.02f))
        drawCircle(f, b.height * 0.1f, Offset(b.left + b.width * 0.62f, b.top + b.height * 0.06f))
    }
}

/**
 * One soap for the collection. Locked: the real silhouette and colour, but faded and frosted
 * (blurred on Android 12+, a navy veil below) with a small lock, so each one differs.
 */
@Composable
fun SoapIcon(soap: Soap, locked: Boolean, size: Dp, scale: Float = 1f, foam: Boolean = false, modifier: Modifier = Modifier) {
    Box(modifier.size(width = size, height = size * 0.72f)) {
        if (!locked) {
            Canvas(Modifier.fillMaxSize()) { drawSoap(soap, scale, foam) }
            return@Box
        }
        val blur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val faded = soap.copy(color = desaturate(Color(soap.color)).toArgbLong())
        Canvas(Modifier.fillMaxSize().then(if (blur) Modifier.blur(4.dp, BlurredEdgeTreatment.Unbounded) else Modifier)) { drawSoap(faded, scale) }
        Canvas(Modifier.fillMaxSize()) {
            val r = soapBox(scale)
            drawPath(soapOutline(soap.shape, r), Color(0xFF26314F).copy(alpha = if (blur) 0.35f else 0.65f))
            // Small lock.
            val k = min(this.size.width, this.size.height) * 0.22f
            val c = soapOutline(soap.shape, r).getBounds().center
            drawArc(Color.White.copy(alpha = 0.9f), 180f, 180f, false, Offset(c.x - k * 0.32f, c.y - k * 0.78f), Size(k * 0.64f, k * 0.7f), style = Stroke(k * 0.14f))
            drawRoundRect(Color.White.copy(alpha = 0.9f), Offset(c.x - k / 2, c.y - k * 0.42f), Size(k, k * 0.8f), CornerRadius(k * 0.16f))
        }
    }
}

private fun Color.toArgbLong(): Long {
    fun ch(v: Float) = (v * 255 + 0.5f).toInt().coerceIn(0, 255).toLong()
    return (ch(alpha) shl 24) or (ch(red) shl 16) or (ch(green) shl 8) or ch(blue)
}

@OptIn(ExperimentalLayoutApi::class)
@Preview(name = "All soaps, unlocked and locked", widthDp = 420, heightDp = 420, backgroundColor = 0xFF111936, showBackground = true)
@Composable
private fun SoapsPreview() {
    Column(Modifier.background(Color(0xFF111936)).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(false, true).forEach { locked ->
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SoapStore.CATALOG.forEach { SoapIcon(it, locked, 60.dp) }
            }
        }
    }
}
