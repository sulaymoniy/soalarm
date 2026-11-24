package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * "Legends" wallpapers: original morning scenes drawn in code. Generic subjects only (no
 * characters, logos or quotes from any film, show or manga). Everything is sized relative to
 * the canvas, uses a few dozen shapes at most, and has no randomness, so a scene looks the
 * same in a picker thumbnail and full screen and draws quickly.
 */
object Legends {
    val DESIGNS: List<Wallpapers.Design> = listOf(
        Wallpapers.Design("voyage", str(R.string.endless_voyage), str(R.string.keep_sailing), listOf(Color(0xFF1B2A4E), Color(0xFFF08A4B))) { drawVoyage() },
        Wallpapers.Design("climb", str(R.string.the_climb), str(R.string.keep_climbing), listOf(Color(0xFF151A24), Color(0xFF3A4458))) { drawClimb() },
        Wallpapers.Design("portal", str(R.string.portal), str(R.string.step_through), listOf(Color(0xFF05080A), Color(0xFF0B1A14))) { drawPortal() },
        Wallpapers.Design("reef", str(R.string.underwater_dawn), str(R.string.rise_to_the_light), listOf(Color(0xFF2FB8C9), Color(0xFF0B3A66))) { drawReef() },
        Wallpapers.Design("city", str(R.string.rise), str(R.string.rise_2), listOf(Color(0xFF070B1F), Color(0xFF1C1F4A))) { drawCity() },
        Wallpapers.Design("stage", str(R.string.curtain_up), str(R.string.the_show_begins), listOf(Color(0xFF0D0A0A), Color(0xFF1E1312))) { drawStage() },
        Wallpapers.Design("fists", str(R.string.fists_at_dawn), str(R.string.fight_for_today), listOf(Color(0xFF2A1640), Color(0xFFF2994A))) { drawFists() },
    )
}

/** Tiny deterministic pseudo-random 0..1 from an index, so scenes never flicker between draws. */
private fun hash(i: Int, salt: Int = 0): Float {
    var x = i * 374761393 + salt * 668265263
    x = (x xor (x ushr 13)) * 1274126177
    return ((x xor (x ushr 16)) and 0xFFFF) / 65535f
}

// ---- Endless voyage: a small ship sailing into a huge sunrise --------------------------------

private fun DrawScope.drawVoyage() {
    val w = size.width
    val h = size.height
    val horizon = h * 0.64f
    val sun = Offset(w * 0.5f, horizon)
    drawCircle(
        Brush.radialGradient(listOf(Color(0x99FFD27A), Color.Transparent), center = sun, radius = w * 0.95f),
        radius = w * 0.95f,
        center = sun,
    )
    drawCircle(Color(0xFFFFC35C), radius = w * 0.36f, center = sun)
    drawCircle(Color(0xFFFFE6A6), radius = w * 0.26f, center = sun)
    // Sea.
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFF274B78), Color(0xFF0E1C33)), startY = horizon, endY = h),
        topLeft = Offset(0f, horizon),
        size = Size(w, h - horizon),
    )
    // Sun's path on the water.
    for (i in 0 until 14) {
        val y = horizon + (h - horizon) * (i + 0.5f) / 14f
        val half = w * (0.05f + 0.24f * (1 - i / 14f)) * (0.6f + 0.4f * hash(i))
        drawLine(Color(0xAAFFD58A), Offset(w / 2 - half, y), Offset(w / 2 + half, y), strokeWidth = h * 0.006f, cap = StrokeCap.Round)
    }
    // Ship silhouette.
    val sx = w * 0.5f
    val sy = horizon + h * 0.035f
    val sw = w * 0.16f
    val hull = Path().apply {
        moveTo(sx - sw, sy - sw * 0.12f)
        lineTo(sx + sw, sy - sw * 0.12f)
        lineTo(sx + sw * 0.7f, sy + sw * 0.18f)
        lineTo(sx - sw * 0.75f, sy + sw * 0.18f)
        close()
    }
    val dark = Color(0xFF1A1420)
    drawPath(hull, dark)
    drawLine(dark, Offset(sx, sy - sw * 0.12f), Offset(sx, sy - sw * 1.5f), strokeWidth = w * 0.008f)
    drawPath(
        Path().apply { moveTo(sx + w * 0.006f, sy - sw * 1.45f); lineTo(sx + sw * 0.85f, sy - sw * 0.25f); lineTo(sx + w * 0.006f, sy - sw * 0.25f); close() },
        dark,
    )
    drawPath(
        Path().apply { moveTo(sx - w * 0.006f, sy - sw * 1.2f); lineTo(sx - sw * 0.7f, sy - sw * 0.3f); lineTo(sx - w * 0.006f, sy - sw * 0.3f); close() },
        dark,
    )
}

// ---- The climb: a lone climber on a stormy mountain toward light ----------------------------

private fun DrawScope.drawClimb() {
    val w = size.width
    val h = size.height
    val light = Offset(w * 0.62f, h * 0.17f)
    drawCircle(
        Brush.radialGradient(listOf(Color(0xFFFFF1C4), Color(0x66FFD27A), Color.Transparent), center = light, radius = w * 0.6f),
        radius = w * 0.6f,
        center = light,
    )
    // Storm clouds: overlapping dark circles.
    for (i in 0 until 9) {
        val cx = w * (i / 8f)
        val cy = h * (0.27f + 0.04f * hash(i, 3))
        drawCircle(Color(0xCC1C222E), radius = w * (0.12f + 0.08f * hash(i, 5)), center = Offset(cx, cy))
    }
    // Rain.
    for (i in 0 until 40) {
        val x = w * hash(i, 11)
        val y = h * (0.3f + 0.6f * hash(i, 17))
        drawLine(Color(0x55B9C6D9), Offset(x, y), Offset(x - w * 0.03f, y + h * 0.05f), strokeWidth = w * 0.004f)
    }
    // Mountain with its peak under the light.
    val peak = Offset(w * 0.62f, h * 0.24f)
    val mountain = Path().apply {
        moveTo(-w * 0.1f, h)
        lineTo(w * 0.2f, h * 0.62f)
        lineTo(w * 0.36f, h * 0.55f)
        lineTo(peak.x, peak.y)
        lineTo(w * 0.8f, h * 0.45f)
        lineTo(w * 1.1f, h * 0.7f)
        lineTo(w * 1.1f, h)
        close()
    }
    drawPath(mountain, Brush.verticalGradient(listOf(Color(0xFF3B4252), Color(0xFF0F1218)), startY = peak.y, endY = h))
    // Lit ridge edge.
    drawLine(Color(0x88FFE3A3), Offset(w * 0.36f, h * 0.55f), peak, strokeWidth = w * 0.006f)
    // Climber, two thirds of the way up the lit ridge.
    val t = 0.62f
    val c = Offset(w * 0.36f + (peak.x - w * 0.36f) * t, h * 0.55f + (peak.y - h * 0.55f) * t)
    val u = w * 0.022f
    val ink = Color(0xFF0A0C10)
    drawCircle(ink, radius = u * 0.7f, center = c + Offset(-u * 0.4f, -u * 3.1f))
    drawLine(ink, c + Offset(-u * 0.6f, -u * 2.3f), c + Offset(-u * 1.2f, -u * 0.4f), strokeWidth = u * 0.9f, cap = StrokeCap.Round)
    drawLine(ink, c + Offset(-u * 0.6f, -u * 2.1f), c + Offset(u * 0.6f, -u * 3.3f), strokeWidth = u * 0.5f, cap = StrokeCap.Round)
    drawLine(ink, c + Offset(-u * 1.2f, -u * 0.4f), c + Offset(-u * 0.2f, u * 0.4f), strokeWidth = u * 0.5f, cap = StrokeCap.Round)
    drawLine(ink, c + Offset(-u * 1.2f, -u * 0.4f), c + Offset(-u * 2.2f, u * 0.6f), strokeWidth = u * 0.5f, cap = StrokeCap.Round)
}

// ---- Portal: a glowing green swirl in the dark ----------------------------------------------

private fun DrawScope.drawPortal() {
    val w = size.width
    val h = size.height
    val c = Offset(w * 0.5f, h * 0.52f)
    val r = w * 0.42f
    drawCircle(Brush.radialGradient(listOf(Color(0xAA39FF9C), Color(0x3300B36B), Color.Transparent), center = c, radius = r * 1.6f), radius = r * 1.6f, center = c)
    // Three interleaved spiral arms.
    for (arm in 0 until 3) {
        val path = Path()
        val steps = 90
        for (i in 0..steps) {
            val t = i / steps.toFloat()
            val angle = arm * 2 * PI / 3 + t * 3.4 * PI
            val rad = r * (1 - t) * (0.95f + 0.05f * sin(t * 20).toFloat())
            val p = Offset(c.x + (rad * cos(angle)).toFloat(), c.y + (rad * sin(angle)).toFloat() * 0.92f)
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(path, Color(0xFF7CFFB2).copy(alpha = 0.75f), style = Stroke(width = w * 0.035f, cap = StrokeCap.Round))
        drawPath(path, Color(0xFFE8FFF1).copy(alpha = 0.6f), style = Stroke(width = w * 0.01f, cap = StrokeCap.Round))
    }
    drawCircle(Color(0xFFD9FFE9), radius = r * 0.12f, center = c)
    // Floating sparks.
    for (i in 0 until 24) {
        val a = 2 * PI * hash(i, 7)
        val d = r * (1.05f + 0.5f * hash(i, 9))
        drawCircle(Color(0x997CFFB2), radius = w * 0.006f, center = Offset(c.x + (d * cos(a)).toFloat(), c.y + (d * sin(a)).toFloat()))
    }
}

// ---- Underwater dawn: sunrays through the sea onto a coral reef -----------------------------

private fun DrawScope.drawReef() {
    val w = size.width
    val h = size.height
    // Light rays fanning down from the surface.
    for (i in 0 until 6) {
        val x = w * (0.1f + 0.17f * i)
        val ray = Path().apply {
            moveTo(x - w * 0.03f, 0f)
            lineTo(x + w * 0.03f, 0f)
            lineTo(x + w * 0.16f + w * 0.1f * hash(i), h * 0.8f)
            lineTo(x + w * 0.02f, h * 0.8f)
            close()
        }
        drawPath(ray, Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color.Transparent), startY = 0f, endY = h * 0.8f))
    }
    // Sand.
    drawOval(Color(0xFFE9D4A3), topLeft = Offset(-w * 0.2f, h * 0.84f), size = Size(w * 1.4f, h * 0.4f))
    // Coral: branchy fans and round heads in warm colours.
    val corals = listOf(Color(0xFFFF6F61), Color(0xFFFFB74D), Color(0xFFF06292), Color(0xFFFFD54F), Color(0xFFBA68C8))
    for (i in 0 until 7) {
        val bx = w * (0.06f + 0.145f * i)
        val by = h * (0.88f + 0.02f * hash(i, 2))
        val color = corals[i % corals.size]
        if (i % 2 == 0) {
            for (b in -2..2) {
                val tip = Offset(bx + b * w * 0.035f, by - h * (0.12f + 0.05f * hash(i * 5 + b + 2, 4)))
                drawLine(color, Offset(bx, by), tip, strokeWidth = w * 0.018f, cap = StrokeCap.Round)
                drawCircle(color, radius = w * 0.014f, center = tip)
            }
        } else {
            drawCircle(color, radius = w * (0.05f + 0.025f * hash(i, 6)), center = Offset(bx, by - h * 0.02f))
        }
    }
    // Bubbles and a few small fish.
    for (i in 0 until 12) {
        drawCircle(Color(0x88FFFFFF), radius = w * (0.006f + 0.008f * hash(i, 8)), center = Offset(w * hash(i, 12), h * (0.2f + 0.6f * hash(i, 13))), style = Stroke(w * 0.003f))
    }
    for (i in 0 until 4) {
        val f = Offset(w * (0.2f + 0.18f * i), h * (0.55f + 0.08f * hash(i, 21)))
        drawOval(Color(0xFFFFE082), topLeft = f, size = Size(w * 0.06f, h * 0.014f))
        drawPath(Path().apply { moveTo(f.x, f.y + h * 0.007f); lineTo(f.x - w * 0.02f, f.y - h * 0.002f); lineTo(f.x - w * 0.02f, f.y + h * 0.016f); close() }, Color(0xFFFFE082))
    }
}

// ---- Rise: a night skyline under fireworks ---------------------------------------------------

private fun DrawScope.drawCity() {
    val w = size.width
    val h = size.height
    for (i in 0 until 40) {
        drawCircle(Color(0xAAFFFFFF), radius = w * 0.003f, center = Offset(w * hash(i, 31), h * 0.6f * hash(i, 37)))
    }
    val bursts = listOf(
        Triple(Offset(w * 0.28f, h * 0.3f), w * 0.2f, Color(0xFFFF6B9A)),
        Triple(Offset(w * 0.7f, h * 0.22f), w * 0.24f, Color(0xFFFFD166)),
        Triple(Offset(w * 0.55f, h * 0.42f), w * 0.15f, Color(0xFF6EE7F9)),
    )
    bursts.forEach { (c, r, color) ->
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent), center = c, radius = r * 1.3f), radius = r * 1.3f, center = c)
        for (k in 0 until 16) {
            val a = 2 * PI * k / 16
            val inner = Offset(c.x + (r * 0.25f * cos(a)).toFloat(), c.y + (r * 0.25f * sin(a)).toFloat())
            val outer = Offset(c.x + (r * cos(a)).toFloat(), c.y + (r * sin(a)).toFloat())
            drawLine(color, inner, outer, strokeWidth = w * 0.006f, cap = StrokeCap.Round)
            drawCircle(Color.White, radius = w * 0.005f, center = outer)
        }
    }
    // Skyline with lit windows.
    val ground = h * 0.95f
    var x = -w * 0.02f
    var b = 0
    while (x < w) {
        val bw = w * (0.08f + 0.06f * hash(b, 41))
        val bh = h * (0.14f + 0.22f * hash(b, 43))
        drawRect(Color(0xFF0B0D1A), topLeft = Offset(x, ground - bh), size = Size(bw, bh))
        val cols = 3
        val rows = (bh / (h * 0.03f)).toInt()
        for (r in 0 until rows) for (cIdx in 0 until cols) {
            if (hash(b * 97 + r * 7 + cIdx, 47) > 0.55f) {
                drawRect(
                    Color(0xFFFFD98A),
                    topLeft = Offset(x + bw * (0.18f + 0.26f * cIdx), ground - bh + h * 0.012f + r * h * 0.03f),
                    size = Size(bw * 0.14f, h * 0.012f),
                )
            }
        }
        x += bw + w * 0.008f
        b++
    }
    drawRect(Color(0xFF05060D), topLeft = Offset(0f, ground), size = Size(w, h - ground))
}

// ---- Curtain up: a stage, a spotlight, curtains opening --------------------------------------

private fun DrawScope.drawStage() {
    val w = size.width
    val h = size.height
    val floorTop = h * 0.74f
    // Spotlight cone and its pool of light.
    val cone = Path().apply {
        moveTo(w * 0.46f, 0f)
        lineTo(w * 0.54f, 0f)
        lineTo(w * 0.78f, floorTop + h * 0.05f)
        lineTo(w * 0.22f, floorTop + h * 0.05f)
        close()
    }
    drawPath(cone, Brush.verticalGradient(listOf(Color(0x66FFF6D5), Color(0x22FFF6D5)), startY = 0f, endY = floorTop))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF5A3A22), Color(0xFF2A1A10)), startY = floorTop, endY = h), topLeft = Offset(0f, floorTop), size = Size(w, h - floorTop))
    drawOval(Color(0x88FFF1C1), topLeft = Offset(w * 0.2f, floorTop + h * 0.02f), size = Size(w * 0.6f, h * 0.07f))
    // Curtains, drawn back to each side with folds.
    val red = Color(0xFFA3172B)
    val fold = Color(0xFF6E0D1C)
    for (side in listOf(-1, 1)) {
        val outer = if (side < 0) 0f else w
        val inner = if (side < 0) w * 0.24f else w * 0.76f
        val curtain = Path().apply {
            moveTo(outer, 0f)
            lineTo(inner + side * w * 0.06f, 0f)
            quadraticTo(inner - side * w * 0.04f, h * 0.45f, inner + side * w * 0.04f, floorTop)
            lineTo(outer, floorTop)
            close()
        }
        drawPath(curtain, red)
        for (k in 1..4) {
            val fx = outer + (inner - outer) * k / 5f
            drawLine(fold, Offset(fx, 0f), Offset(fx + side * w * 0.01f * k, floorTop), strokeWidth = w * 0.012f)
        }
    }
    // Valance across the top.
    drawRect(red, topLeft = Offset(0f, 0f), size = Size(w, h * 0.07f))
    for (k in 0 until 8) {
        drawOval(fold, topLeft = Offset(w * k / 8f, h * 0.05f), size = Size(w / 8f, h * 0.04f))
    }
    drawLine(Color(0xFFE6B450), Offset(0f, h * 0.07f), Offset(w, h * 0.07f), strokeWidth = h * 0.004f)
}

// ---- Fists at dawn: two taped fists raised against an early sunrise -------------------------

private fun DrawScope.drawFists() {
    val w = size.width
    val h = size.height
    val sun = Offset(w * 0.5f, h * 0.7f)
    drawCircle(Brush.radialGradient(listOf(Color(0xAAFFD08A), Color.Transparent), center = sun, radius = w * 0.8f), radius = w * 0.8f, center = sun)
    drawCircle(Color(0xFFFFC56B), radius = w * 0.22f, center = sun)
    drawRect(Color(0xFF2B1A2E), topLeft = Offset(0f, h * 0.78f), size = Size(w, h * 0.22f))
    drawFist(Offset(w * 0.33f, h * 0.5f), w * 0.15f, tilt = -1)
    drawFist(Offset(w * 0.67f, h * 0.46f), w * 0.15f, tilt = 1)
}

/** One raised fist: forearm from the bottom edge, fist, knuckles and wrist tape. */
private fun DrawScope.drawFist(top: Offset, fw: Float, tilt: Int) {
    val ink = Color(0xFF140B16)
    val tape = Color(0xCCF3EDE4)
    val h = size.height
    val wristY = top.y + fw * 1.05f
    // Forearm.
    val arm = Path().apply {
        moveTo(top.x - fw * 0.42f, wristY)
        lineTo(top.x + fw * 0.42f, wristY)
        lineTo(top.x + fw * 0.55f + tilt * fw * 0.3f, h)
        lineTo(top.x - fw * 0.55f + tilt * fw * 0.3f, h)
        close()
    }
    drawPath(arm, ink)
    // Fist and knuckles.
    drawRoundRect(ink, topLeft = Offset(top.x - fw * 0.5f, top.y), size = Size(fw, fw * 1.1f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(fw * 0.28f))
    for (k in 0 until 4) {
        drawCircle(ink, radius = fw * 0.15f, center = Offset(top.x - fw * 0.36f + k * fw * 0.24f, top.y + fw * 0.06f))
    }
    // Thumb across the front.
    drawLine(Color(0xFF2A1A2C), Offset(top.x - fw * 0.42f, top.y + fw * 0.55f), Offset(top.x + fw * 0.15f, top.y + fw * 0.45f), strokeWidth = fw * 0.16f, cap = StrokeCap.Round)
    // Tape bands on the knuckles and the wrist.
    drawLine(tape, Offset(top.x - fw * 0.48f, top.y + fw * 0.22f), Offset(top.x + fw * 0.48f, top.y + fw * 0.22f), strokeWidth = fw * 0.07f)
    for (k in 0 until 3) {
        val y = wristY + fw * (0.05f + 0.14f * k)
        drawLine(tape, Offset(top.x - fw * 0.45f, y), Offset(top.x + fw * 0.45f, y - fw * 0.05f), strokeWidth = fw * 0.09f)
    }
}
