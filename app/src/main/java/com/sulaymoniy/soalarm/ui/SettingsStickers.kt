package com.sulaymoniy.soalarm.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** One sticker per big Settings section (original drawings, in code). */
enum class SettingsSticker(val color: Color, val tilt: Float) {
    ALARMS(Color(0xFFF4B183), -6f),
    CHALLENGES(Color(0xFF9FD8CF), 5f),
    SLEEP(Color(0xFF5B5FA8), -4f),
    RUN(Color(0xFF4FA3D9), 6f),
    BACKUP(Color(0xFF9CC9E8), -5f),
    LANGUAGE(Color(0xFFE8B54A), 4f),
    PRIVACY(Color(0xFF6FB7AB), -6f),
    RELIABILITY(Color(0xFF7FD6A0), 5f),
    ABOUT(Color(0xFF8A7CC8), -4f),
    DEVELOPER(Color(0xFF6B7899), 6f),
}

private val Ink = Color(0xFF1B2547)
private val Paper = Color(0xFFF7F3EC)

/**
 * A small die-cut sticker: a white border, a slight tilt and a soft shadow, with the section's
 * motif. Decorative (screen readers read the section title instead); it doesn't move.
 */
@Composable
fun Sticker(kind: SettingsSticker, size: Dp = 30.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size).clearAndSetSemantics { }) {
        val w = this.size.width
        rotate(kind.tilt) {
            val r = CornerRadius(w * 0.3f)
            // Shadow, white die-cut border, then the coloured face.
            drawRoundRect(Color.Black.copy(alpha = 0.28f), Offset(w * 0.06f, w * 0.1f), Size(w * 0.92f, w * 0.92f), r)
            drawRoundRect(Paper, Offset(w * 0.02f, w * 0.02f), Size(w * 0.92f, w * 0.92f), r)
            drawRoundRect(kind.color, Offset(w * 0.08f, w * 0.08f), Size(w * 0.8f, w * 0.8f), CornerRadius(w * 0.24f))
            // A little shine on the face.
            drawRoundRect(Color.White.copy(alpha = 0.25f), Offset(w * 0.16f, w * 0.13f), Size(w * 0.34f, w * 0.08f), CornerRadius(w * 0.04f))
            inset(w * 0.12f) { motif(kind) }
        }
    }
}

private fun DrawScope.motif(kind: SettingsSticker) {
    val w = size.width
    val c = Offset(w / 2, w / 2)
    val line = w * 0.075f
    when (kind) {
        SettingsSticker.ALARMS -> {
            // Alarm clock: two bells, a face, hands at 7:00.
            drawCircle(Ink, w * 0.13f, Offset(w * 0.24f, w * 0.24f))
            drawCircle(Ink, w * 0.13f, Offset(w * 0.76f, w * 0.24f))
            drawCircle(Paper, w * 0.32f, c.copy(y = w * 0.54f))
            drawCircle(Ink, w * 0.32f, c.copy(y = w * 0.54f), style = Stroke(line))
            drawLine(Ink, c.copy(y = w * 0.54f), Offset(w * 0.5f, w * 0.34f), line * 0.8f, StrokeCap.Round)
            drawLine(Ink, c.copy(y = w * 0.54f), Offset(w * 0.38f, w * 0.66f), line * 0.8f, StrokeCap.Round)
        }
        SettingsSticker.CHALLENGES -> inset(-w * 0.06f) { drawBubo(BuboMood.HAPPY, 0f) }
        SettingsSticker.SLEEP -> {
            // Crescent moon and a star.
            drawCircle(Paper, w * 0.34f, c)
            drawCircle(SettingsSticker.SLEEP.color, w * 0.3f, Offset(w * 0.64f, w * 0.38f))
            star(Offset(w * 0.78f, w * 0.72f), w * 0.1f, Paper)
        }
        SettingsSticker.RUN -> {
            // Two footprints, one ahead of the other.
            for ((x, y, s) in listOf(Triple(0.32f, 0.62f, 1f), Triple(0.66f, 0.36f, 0.9f))) {
                drawOval(Paper, Offset(w * (x - 0.1f * s), w * (y - 0.08f * s)), Size(w * 0.2f * s, w * 0.3f * s))
                for (k in 0..2) drawCircle(Paper, w * 0.035f * s, Offset(w * (x - 0.06f * s + k * 0.06f * s), w * (y - 0.15f * s)))
            }
        }
        SettingsSticker.BACKUP -> {
            // A cloud with an up arrow.
            drawCircle(Paper, w * 0.2f, Offset(w * 0.36f, w * 0.56f))
            drawCircle(Paper, w * 0.25f, Offset(w * 0.56f, w * 0.46f))
            drawRoundRect(Paper, Offset(w * 0.16f, w * 0.54f), Size(w * 0.68f, w * 0.22f), CornerRadius(w * 0.11f))
            drawLine(Ink, Offset(w * 0.5f, w * 0.7f), Offset(w * 0.5f, w * 0.4f), line, StrokeCap.Round)
            drawLine(Ink, Offset(w * 0.5f, w * 0.4f), Offset(w * 0.38f, w * 0.52f), line, StrokeCap.Round)
            drawLine(Ink, Offset(w * 0.5f, w * 0.4f), Offset(w * 0.62f, w * 0.52f), line, StrokeCap.Round)
        }
        SettingsSticker.LANGUAGE -> {
            // A globe: circle, equator and a meridian.
            drawCircle(Paper, w * 0.36f, c)
            drawCircle(Ink, w * 0.36f, c, style = Stroke(line * 0.8f))
            drawLine(Ink, Offset(w * 0.14f, w * 0.5f), Offset(w * 0.86f, w * 0.5f), line * 0.7f)
            drawOval(Ink, Offset(w * 0.34f, w * 0.14f), Size(w * 0.32f, w * 0.72f), style = Stroke(line * 0.7f))
        }
        SettingsSticker.PRIVACY -> {
            // A shield with a keyhole.
            val shield = Path().apply {
                moveTo(w * 0.5f, w * 0.1f)
                lineTo(w * 0.82f, w * 0.22f)
                quadraticTo(w * 0.82f, w * 0.72f, w * 0.5f, w * 0.92f)
                quadraticTo(w * 0.18f, w * 0.72f, w * 0.18f, w * 0.22f)
                close()
            }
            drawPath(shield, Paper)
            drawCircle(Ink, w * 0.08f, Offset(w * 0.5f, w * 0.44f))
            drawLine(Ink, Offset(w * 0.5f, w * 0.48f), Offset(w * 0.5f, w * 0.64f), line, StrokeCap.Round)
        }
        SettingsSticker.RELIABILITY -> {
            // A full battery with a check.
            drawRoundRect(Paper, Offset(w * 0.18f, w * 0.26f), Size(w * 0.58f, w * 0.48f), CornerRadius(w * 0.08f))
            drawRect(Paper, Offset(w * 0.76f, w * 0.4f), Size(w * 0.08f, w * 0.2f))
            val tick = Path().apply { moveTo(w * 0.32f, w * 0.5f); lineTo(w * 0.44f, w * 0.62f); lineTo(w * 0.62f, w * 0.38f) }
            drawPath(tick, Ink, style = Stroke(line, cap = StrokeCap.Round))
        }
        SettingsSticker.ABOUT -> {
            // A water drop with an "i".
            val drop = Path().apply {
                moveTo(w * 0.5f, w * 0.08f)
                cubicTo(w * 0.62f, w * 0.3f, w * 0.84f, w * 0.48f, w * 0.84f, w * 0.64f)
                cubicTo(w * 0.84f, w * 0.84f, w * 0.68f, w * 0.94f, w * 0.5f, w * 0.94f)
                cubicTo(w * 0.32f, w * 0.94f, w * 0.16f, w * 0.84f, w * 0.16f, w * 0.64f)
                cubicTo(w * 0.16f, w * 0.48f, w * 0.38f, w * 0.3f, w * 0.5f, w * 0.08f)
                close()
            }
            drawPath(drop, Paper)
            drawCircle(Ink, w * 0.05f, Offset(w * 0.5f, w * 0.46f))
            drawLine(Ink, Offset(w * 0.5f, w * 0.58f), Offset(w * 0.5f, w * 0.8f), line, StrokeCap.Round)
        }
        SettingsSticker.DEVELOPER -> {
            // A tiny wrench.
            drawLine(Paper, Offset(w * 0.3f, w * 0.72f), Offset(w * 0.62f, w * 0.4f), w * 0.14f, StrokeCap.Round)
            drawCircle(Paper, w * 0.18f, Offset(w * 0.66f, w * 0.34f))
            drawCircle(SettingsSticker.DEVELOPER.color, w * 0.08f, Offset(w * 0.74f, w * 0.26f))
        }
    }
}

/** A five-point star centred on [c]. */
private fun DrawScope.star(c: Offset, r: Float, color: Color) {
    val p = Path()
    for (i in 0 until 10) {
        val a = -PI / 2 + i * PI / 5
        val rr = if (i % 2 == 0) r else r * 0.45f
        val x = c.x + (rr * cos(a)).toFloat()
        val y = c.y + (rr * sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, color)
}

@Preview(widthDp = 420, heightDp = 60, backgroundColor = 0xFF0B1026, showBackground = true)
@Composable
private fun StickersPreview() {
    androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        SettingsSticker.entries.forEach { Sticker(it, 34.dp) }
    }
}
