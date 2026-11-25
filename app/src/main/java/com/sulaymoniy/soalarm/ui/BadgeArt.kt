package com.sulaymoniy.soalarm.ui

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.data.AchievementDef
import com.sulaymoniy.soalarm.data.AchievementKind
import com.sulaymoniy.soalarm.data.Achievements
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ui.theme.NumberStyle
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Each achievement category has its own look. */
enum class BadgeFamily {
    // Run
    STEPS_MEDALLION, COIN_CALENDAR, HEX_DROPS, SUN_MOON, ROAD, RECORD_MEDAL, TROPHY_CUP,
    // Wake
    SUNRISE, STEAM_CUP, CLOCK_CHECK, SOAP_BUBBLES, MATH_PLATE, STAR_HORIZON, SPEECH_HEART, TWO_SUNS, COIN_SUN, WIND, GLASS, STAIRS,
}

enum class RecordIcon { ARROW, STOPWATCH, LIGHTNING }

/** One badge's design: family, colours, its short label, a tier (more drops, more steam…). */
data class BadgeDesign(
    val family: BadgeFamily,
    val color: Color,
    val accent: Color = color,
    val label: String = "",
    val tier: Int = 0,
    val icon: RecordIcon = RecordIcon.ARROW,
    val metallicShine: Boolean = false,
)

private val Navy = Color(0xFF1D3A8A)
private val Gold = Color(0xFFE8B54A)
private val Ink = Color(0xFF1B2547)
private val Cream = Color(0xFFFFF4E4)
private val METALS = listOf(Color(0xFFC8794E), Color(0xFFC9D1DC), Color(0xFFE8B54A), Color(0xFFB9E3E8))
private val STEPS = listOf(Color(0xFF7FD6C8), Color(0xFF4FB3BF), Color(0xFF4F86D9), Color(0xFF8A7CE0))
private val COOL_TO_WARM = listOf(Color(0xFF4FB3BF), Color(0xFF6CC4A0), Color(0xFFE8B54A), Color(0xFFED8A4E), Color(0xFFE5676B))
private val MONTHS = listOf(Color(0xFFF28C38), Color(0xFFED6A2E), Color(0xFFE8B54A), Navy)

/** The tier index of an id like "month_50" in [tiers], or null when the id isn't one of them. */
private fun tier(id: String, prefix: String, tiers: List<Int>): Int? =
    if (id.startsWith(prefix)) id.removePrefix(prefix).toIntOrNull()?.let { n -> tiers.indexOf(n).takeIf { it >= 0 } } else null

fun designFor(def: AchievementDef): BadgeDesign {
    val c = Color(def.color)
    val id = def.id
    // Exact ids first: "weekend_warrior" also starts with "weekend_" (the run km badges).
    return when {
        id == "first_morning" -> BadgeDesign(BadgeFamily.SUNRISE, Color(0xFFF4B183), Color(0xFF3D4275))
        id == "snooze_free_week" -> BadgeDesign(BadgeFamily.CLOCK_CHECK, Color(0xFF9FD8CF), Ink)
        id == "clean_hands" -> BadgeDesign(BadgeFamily.SOAP_BUBBLES, Color(0xFF9FD8CF), Color(0xFF4FB3BF), def.label)
        id == "iron_will" -> BadgeDesign(BadgeFamily.MATH_PLATE, Color(0xFF2A2F45), Color(0xFFB9A7F0))
        id == "dawn_patrol" -> BadgeDesign(BadgeFamily.STAR_HORIZON, Color(0xFF3D4275), Color(0xFFFFE3A3))
        id == "promise_keeper" -> BadgeDesign(BadgeFamily.SPEECH_HEART, Color(0xFFF4B183), Color(0xFFE5676B))
        id == "weekend_warrior" -> BadgeDesign(BadgeFamily.TWO_SUNS, Color(0xFF5C4F8E), Color(0xFFF5C46E))
        id == "fresh_air" -> BadgeDesign(BadgeFamily.WIND, Color(0xFF9CC9E8), Ink)
        id == "full_glass" -> BadgeDesign(BadgeFamily.GLASS, Color(0xFF3F86B8), Color(0xFF9CC9E8))
        id == "stair_climber" -> BadgeDesign(BadgeFamily.STAIRS, Color(0xFF8A7CC8), Cream)
        id in listOf("first_run", "first_1k", "run_5k", "run_10k") ->
            BadgeDesign(BadgeFamily.STEPS_MEDALLION, STEPS[listOf("first_run", "first_1k", "run_5k", "run_10k").indexOf(id)], label = def.label)
        tier(id, "month_mornings_", Achievements.MONTHLY_MORNINGS) != null -> {
            val i = tier(id, "month_mornings_", Achievements.MONTHLY_MORNINGS)!!
            BadgeDesign(BadgeFamily.COIN_SUN, METALS[i], label = def.label, metallicShine = i == 3)
        }
        tier(id, "month_", Achievements.MONTH_KM) != null -> {
            val i = tier(id, "month_", Achievements.MONTH_KM)!!
            BadgeDesign(BadgeFamily.COIN_CALENDAR, METALS[i], label = def.label, metallicShine = i == 3)
        }
        tier(id, "wstreak_", Achievements.WEEK_STREAKS) != null -> {
            val i = tier(id, "wstreak_", Achievements.WEEK_STREAKS)!!
            BadgeDesign(BadgeFamily.HEX_DROPS, COOL_TO_WARM[i], label = def.label, tier = i)
        }
        tier(id, "weekend_", Achievements.WEEKEND_KM) != null -> {
            val i = tier(id, "weekend_", Achievements.WEEKEND_KM)!!
            BadgeDesign(BadgeFamily.SUN_MOON, listOf(Color(0xFFF5C46E), Color(0xFFF2A07A), Color(0xFFED6A2E))[i], Navy, def.label)
        }
        tier(id, "streak_", Achievements.STREAKS) != null -> {
            val i = tier(id, "streak_", Achievements.STREAKS)!!
            BadgeDesign(BadgeFamily.STEAM_CUP, lerp(Color(0xFF8FA3D6), Color(0xFFF4B183), i / 4f), label = def.label, tier = i)
        }
        else -> BadgeDesign(BadgeFamily.ROAD, c, label = def.label)
    }
}

fun designForRecord(title: String): BadgeDesign {
    val icon = when (title) {
        Achievements.RUN_RECORD_TITLES[0] -> RecordIcon.ARROW
        Achievements.RUN_RECORD_TITLES[1], Achievements.WAKE_RECORD_TITLES[2] -> RecordIcon.STOPWATCH
        else -> RecordIcon.LIGHTNING
    }
    return BadgeDesign(BadgeFamily.RECORD_MEDAL, Navy, Gold, icon = icon)
}

fun designForTrophy(monthShort: String, monthIndex: Int): BadgeDesign =
    BadgeDesign(BadgeFamily.TROPHY_CUP, MONTHS[monthIndex % MONTHS.size], Gold, monthShort)

/** The outline used for the veil and the shine. */
private fun DrawScope.outline(d: BadgeDesign): Path {
    val s = size.minDimension
    val c = center
    val r = s * 0.4f
    return when (d.family) {
        BadgeFamily.ROAD, BadgeFamily.MATH_PLATE -> Path().apply { addRoundRect(RoundRect(c.x - r, c.y - r, c.x + r, c.y + r, CornerRadius(r * 0.32f))) }
        BadgeFamily.HEX_DROPS -> hexPath(c, r * 0.78f)
        BadgeFamily.RECORD_MEDAL -> Path().apply { addOval(Rect(Offset(c.x, c.y + s * 0.08f), r * 0.78f)) }
        else -> Path().apply { addOval(Rect(c, r)) }
    }
}

private fun hexPath(c: Offset, r: Float): Path = Path().apply {
    val v = (0 until 6).map { i -> val a = PI / 6 + i * PI / 3; Offset(c.x + (r * cos(a)).toFloat(), c.y + (r * sin(a)).toFloat()) }
    val t = 0.18f
    for (i in v.indices) {
        val prev = v[(i + 5) % 6]
        val cur = v[i]
        val next = v[(i + 1) % 6]
        val a = Offset(cur.x + (prev.x - cur.x) * t, cur.y + (prev.y - cur.y) * t)
        val b = Offset(cur.x + (next.x - cur.x) * t, cur.y + (next.y - cur.y) * t)
        if (i == 0) moveTo(a.x, a.y) else lineTo(a.x, a.y)
        quadraticTo(cur.x, cur.y, b.x, b.y)
    }
    close()
}

private fun light(c: Color, f: Float) = lerp(c, Color.White, f)
private fun dark(c: Color, f: Float) = lerp(c, Color.Black, f)

private fun DrawScope.label(tm: TextMeasurer, text: String, at: Offset, size: Float, color: Color) {
    if (text.isEmpty()) return
    val style = NumberStyle.copy(fontSize = (size / density).sp, color = color)
    val layout = tm.measure(text, style)
    drawText(layout, topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f))
}

private fun DrawScope.sun(c: Offset, r: Float, color: Color) {
    drawCircle(color, r, c)
    for (i in 0 until 8) {
        val a = i * PI / 4
        drawLine(color, Offset(c.x + (r * 1.35f * cos(a)).toFloat(), c.y + (r * 1.35f * sin(a)).toFloat()), Offset(c.x + (r * 1.75f * cos(a)).toFloat(), c.y + (r * 1.75f * sin(a)).toFloat()), r * 0.3f, StrokeCap.Round)
    }
}

/** Draws [d] filling the canvas (square). */
fun DrawScope.drawBadge(d: BadgeDesign, tm: TextMeasurer) {
    val s = size.minDimension
    val c = center
    val r = s * 0.4f
    val col = d.color
    fun disc(color: Color = col) {
        drawCircle(Brush.radialGradient(listOf(light(color, 0.3f), color, dark(color, 0.25f)), center = c - Offset(r * 0.3f, r * 0.3f), radius = r * 1.6f), r, c)
        drawCircle(light(color, 0.55f), r, c, style = Stroke(s * 0.025f))
    }
    when (d.family) {
        BadgeFamily.STEPS_MEDALLION -> {
            disc()
            // A trail of footprints along the bottom.
            for (i in 0 until 5) {
                val a = PI * (0.18 + i * 0.16)
                val p = Offset(c.x - (r * 0.72f * cos(a)).toFloat(), c.y + (r * 0.72f * sin(a)).toFloat() * 0.9f)
                rotate((a * 180 / PI).toFloat() - 90f, p) {
                    drawOval(Color.White.copy(alpha = 0.8f), Offset(p.x - s * 0.022f + (if (i % 2 == 0) -s * 0.012f else s * 0.012f), p.y - s * 0.035f), Size(s * 0.044f, s * 0.07f))
                }
            }
            label(tm, d.label, c - Offset(0f, r * 0.12f), s * 0.22f, Ink)
        }
        BadgeFamily.COIN_CALENDAR, BadgeFamily.COIN_SUN -> {
            // A coin: ridged edge, metallic face, a calendar tab (run) or a sun (wake) on top.
            for (i in 0 until 40) {
                val a = i * 2 * PI / 40
                drawLine(dark(col, 0.2f), Offset(c.x + (r * 0.92f * cos(a)).toFloat(), c.y + (r * 0.92f * sin(a)).toFloat()), Offset(c.x + (r * 1.02f * cos(a)).toFloat(), c.y + (r * 1.02f * sin(a)).toFloat()), s * 0.018f)
            }
            drawCircle(Brush.linearGradient(listOf(light(col, 0.55f), col, dark(col, 0.25f), light(col, 0.35f)), start = c - Offset(r, r), end = c + Offset(r, r)), r * 0.9f, c)
            drawCircle(dark(col, 0.25f), r * 0.72f, c, style = Stroke(s * 0.018f))
            if (d.family == BadgeFamily.COIN_CALENDAR) {
                val tab = Rect(c.x - r * 0.28f, c.y - r * 0.62f, c.x + r * 0.28f, c.y - r * 0.3f)
                drawRoundRect(Cream, tab.topLeft, tab.size, CornerRadius(s * 0.02f))
                drawRect(Color(0xFFE5676B), tab.topLeft, Size(tab.width, tab.height * 0.32f))
                drawCircle(dark(col, 0.4f), s * 0.014f, Offset(tab.left + tab.width * 0.28f, tab.top))
                drawCircle(dark(col, 0.4f), s * 0.014f, Offset(tab.right - tab.width * 0.28f, tab.top))
            } else {
                sun(Offset(c.x, c.y - r * 0.45f), r * 0.11f, Color(0xFFFFE3A3))
            }
            label(tm, d.label, c + Offset(0f, r * 0.18f), s * 0.2f, dark(col, 0.6f))
        }
        BadgeFamily.HEX_DROPS -> {
            // A ring of drops (more for higher tiers) around a rounded hexagon.
            val n = 6 + d.tier * 3
            for (i in 0 until n) {
                val a = i * 2 * PI / n - PI / 2
                val p = Offset(c.x + (r * 0.98f * cos(a)).toFloat(), c.y + (r * 0.98f * sin(a)).toFloat())
                drawCircle(light(col, 0.3f), s * 0.03f, p)
            }
            val hex = hexPath(c, r * 0.78f)
            drawPath(hex, Brush.linearGradient(listOf(light(col, 0.3f), col, dark(col, 0.25f)), start = c - Offset(r, r), end = c + Offset(r, r)))
            drawPath(hex, light(col, 0.55f), style = Stroke(s * 0.022f))
            label(tm, d.label, c, s * 0.22f, Ink)
        }
        BadgeFamily.SUN_MOON -> {
            // Split diagonally: the sun half (Saturday) and the moon half (Sunday).
            val circle = Path().apply { addOval(Rect(c, r)) }
            clipPath(circle) {
                drawRect(Brush.linearGradient(listOf(light(col, 0.3f), col)), Offset(c.x - r, c.y - r), Size(2 * r, 2 * r))
                val half = Path().apply { moveTo(c.x + r, c.y - r); lineTo(c.x + r, c.y + r); lineTo(c.x - r, c.y + r); close() }
                drawPath(half, d.accent)
                sun(Offset(c.x - r * 0.45f, c.y - r * 0.45f), r * 0.12f, Color(0xFFFFF1C2))
                drawCircle(Color(0xFFDDE6F2), r * 0.16f, Offset(c.x + r * 0.45f, c.y + r * 0.45f))
                drawCircle(d.accent, r * 0.14f, Offset(c.x + r * 0.52f, c.y + r * 0.4f))
            }
            drawCircle(light(col, 0.5f), r, c, style = Stroke(s * 0.025f))
            label(tm, d.label, c, s * 0.2f, Color.White)
        }
        BadgeFamily.ROAD -> {
            val box = RoundRect(c.x - r, c.y - r, c.x + r, c.y + r, CornerRadius(r * 0.32f))
            val p = Path().apply { addRoundRect(box) }
            drawPath(p, Brush.linearGradient(listOf(light(col, 0.3f), col, dark(col, 0.25f)), start = c - Offset(r, r), end = c + Offset(r, r)))
            clipPath(p) {
                val road = Path().apply {
                    moveTo(c.x - r * 0.3f, c.y + r)
                    cubicTo(c.x - r * 0.9f, c.y + r * 0.2f, c.x + r * 0.9f, c.y + r * 0.1f, c.x + r * 0.2f, c.y - r)
                }
                drawPath(road, dark(col, 0.35f).copy(alpha = 0.6f), style = Stroke(s * 0.12f, cap = StrokeCap.Round))
                drawPath(road, Color.White.copy(alpha = 0.7f), style = Stroke(s * 0.012f, cap = StrokeCap.Round, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(s * 0.04f, s * 0.04f))))
            }
            drawPath(p, light(col, 0.5f), style = Stroke(s * 0.022f))
            label(tm, d.label, c, s * 0.2f, Color.White)
        }
        BadgeFamily.RECORD_MEDAL -> {
            // A short ribbon, then a navy medal with a gold rim and its icon.
            val top = c.y - r
            drawPath(Path().apply { moveTo(c.x - r * 0.55f, top); lineTo(c.x - r * 0.15f, top); lineTo(c.x + r * 0.15f, c.y); lineTo(c.x - r * 0.25f, c.y); close() }, Color(0xFFE5676B))
            drawPath(Path().apply { moveTo(c.x + r * 0.55f, top); lineTo(c.x + r * 0.15f, top); lineTo(c.x - r * 0.15f, c.y); lineTo(c.x + r * 0.25f, c.y); close() }, Color(0xFF4F86D9))
            val mc = Offset(c.x, c.y + s * 0.08f)
            val mr = r * 0.78f
            drawCircle(Brush.radialGradient(listOf(light(col, 0.25f), col), center = mc - Offset(mr * 0.3f, mr * 0.3f), radius = mr * 1.5f), mr, mc)
            drawCircle(d.accent, mr, mc, style = Stroke(s * 0.04f))
            val k = mr * 0.5f
            when (d.icon) {
                RecordIcon.ARROW -> {
                    drawLine(d.accent, Offset(mc.x - k, mc.y + k * 0.5f), Offset(mc.x + k, mc.y - k * 0.5f), s * 0.035f, StrokeCap.Round)
                    drawPath(Path().apply { moveTo(mc.x + k * 1.1f, mc.y - k * 0.55f); lineTo(mc.x + k * 0.45f, mc.y - k * 0.6f); lineTo(mc.x + k * 0.8f, mc.y - k * 0.05f); close() }, d.accent)
                }
                RecordIcon.STOPWATCH -> {
                    drawCircle(d.accent, k * 0.85f, Offset(mc.x, mc.y + k * 0.1f), style = Stroke(s * 0.03f))
                    drawLine(d.accent, Offset(mc.x, mc.y - k * 0.75f), Offset(mc.x, mc.y - k * 1.05f), s * 0.04f, StrokeCap.Round)
                    drawLine(d.accent, Offset(mc.x, mc.y + k * 0.1f), Offset(mc.x + k * 0.4f, mc.y - k * 0.3f), s * 0.03f, StrokeCap.Round)
                }
                RecordIcon.LIGHTNING -> drawPath(Path().apply {
                    moveTo(mc.x + k * 0.2f, mc.y - k); lineTo(mc.x - k * 0.5f, mc.y + k * 0.15f); lineTo(mc.x, mc.y + k * 0.15f)
                    lineTo(mc.x - k * 0.2f, mc.y + k); lineTo(mc.x + k * 0.5f, mc.y - k * 0.15f); lineTo(mc.x, mc.y - k * 0.15f); close()
                }, d.accent)
            }
        }
        BadgeFamily.TROPHY_CUP -> {
            disc(Color(0xFF1B2547))
            val bowl = Path().apply {
                moveTo(c.x - r * 0.5f, c.y - r * 0.5f)
                lineTo(c.x + r * 0.5f, c.y - r * 0.5f)
                cubicTo(c.x + r * 0.5f, c.y + r * 0.1f, c.x + r * 0.25f, c.y + r * 0.25f, c.x, c.y + r * 0.25f)
                cubicTo(c.x - r * 0.25f, c.y + r * 0.25f, c.x - r * 0.5f, c.y + r * 0.1f, c.x - r * 0.5f, c.y - r * 0.5f)
                close()
            }
            drawArc(col, 90f, 180f, false, Offset(c.x - r * 0.75f, c.y - r * 0.45f), Size(r * 0.5f, r * 0.45f), style = Stroke(s * 0.035f))
            drawArc(col, -90f, 180f, false, Offset(c.x + r * 0.25f, c.y - r * 0.45f), Size(r * 0.5f, r * 0.45f), style = Stroke(s * 0.035f))
            drawPath(bowl, Brush.linearGradient(listOf(light(col, 0.35f), col, dark(col, 0.2f)), start = Offset(c.x - r, c.y), end = Offset(c.x + r, c.y)))
            drawRect(col, Offset(c.x - r * 0.08f, c.y + r * 0.25f), Size(r * 0.16f, r * 0.3f))
            drawRoundRect(dark(col, 0.15f), Offset(c.x - r * 0.35f, c.y + r * 0.55f), Size(r * 0.7f, r * 0.16f), CornerRadius(r * 0.05f))
            label(tm, d.label, Offset(c.x, c.y - r * 0.18f), s * 0.11f, Ink)
        }
        BadgeFamily.SUNRISE -> {
            disc(d.accent)
            clipPath(Path().apply { addOval(Rect(c, r)) }) {
                sun(Offset(c.x, c.y + r * 0.25f), r * 0.32f, col)
                drawRect(dark(d.accent, 0.3f), Offset(c.x - r, c.y + r * 0.25f), Size(2 * r, r))
                drawArc(light(col, 0.3f), 180f, 180f, false, Offset(c.x - r * 0.9f, c.y + r * 0.2f), Size(r * 1.8f, r * 0.6f), style = Stroke(s * 0.02f))
            }
        }
        BadgeFamily.STEAM_CUP -> {
            disc()
            val cup = Rect(c.x - r * 0.38f, c.y + r * 0.02f, c.x + r * 0.32f, c.y + r * 0.55f)
            drawRoundRect(Cream, cup.topLeft, cup.size, CornerRadius(r * 0.12f))
            drawArc(Cream, -90f, 180f, false, Offset(cup.right - r * 0.12f, cup.top + r * 0.08f), Size(r * 0.3f, r * 0.3f), style = Stroke(s * 0.03f))
            val wisps = d.tier + 1
            for (i in 0 until wisps) {
                val x = c.x - r * 0.25f + i * (r * 0.5f / maxOf(1, wisps - 1).coerceAtLeast(1)) * (if (wisps == 1) 0f else 1f) + if (wisps == 1) r * 0.25f else 0f
                val p = Path().apply {
                    moveTo(x, cup.top - r * 0.05f)
                    cubicTo(x - r * 0.12f, cup.top - r * 0.25f, x + r * 0.12f, cup.top - r * 0.4f, x, cup.top - r * 0.6f)
                }
                drawPath(p, Color.White.copy(alpha = 0.85f), style = Stroke(s * 0.03f, cap = StrokeCap.Round))
            }
            label(tm, d.label, Offset(c.x - r * 0.03f, c.y + r * 0.3f), s * 0.11f, Ink)
        }
        BadgeFamily.CLOCK_CHECK -> {
            disc()
            drawCircle(Cream, r * 0.48f, c + Offset(0f, r * 0.08f))
            drawArc(Cream, 200f, 70f, false, Offset(c.x - r * 0.72f, c.y - r * 0.68f), Size(r * 0.6f, r * 0.6f), style = Stroke(s * 0.05f, cap = StrokeCap.Round))
            drawArc(Cream, 270f, 70f, false, Offset(c.x + r * 0.12f, c.y - r * 0.68f), Size(r * 0.6f, r * 0.6f), style = Stroke(s * 0.05f, cap = StrokeCap.Round))
            drawPath(Path().apply { moveTo(c.x - r * 0.25f, c.y + r * 0.1f); lineTo(c.x - r * 0.05f, c.y + r * 0.3f); lineTo(c.x + r * 0.28f, c.y - r * 0.12f) }, d.accent, style = Stroke(s * 0.045f, cap = StrokeCap.Round))
        }
        BadgeFamily.SOAP_BUBBLES -> {
            disc(Color(0xFF2B3F6B))
            drawRoundRect(Brush.verticalGradient(listOf(light(col, 0.3f), col), startY = c.y, endY = c.y + r * 0.5f), Offset(c.x - r * 0.55f, c.y), Size(r * 1.1f, r * 0.5f), CornerRadius(r * 0.18f))
            for ((dx, dy, k) in listOf(Triple(-0.3f, -0.15f, 0.14f), Triple(0.05f, -0.32f, 0.18f), Triple(0.35f, -0.12f, 0.1f), Triple(0.2f, -0.6f, 0.08f))) {
                drawCircle(Color.White.copy(alpha = 0.85f), r * k, Offset(c.x + r * dx, c.y + r * dy), style = Stroke(s * 0.015f))
            }
            label(tm, d.label, Offset(c.x, c.y + r * 0.25f), s * 0.13f, Ink)
        }
        BadgeFamily.MATH_PLATE -> {
            val p = Path().apply { addRoundRect(RoundRect(c.x - r, c.y - r, c.x + r, c.y + r, CornerRadius(r * 0.32f))) }
            drawPath(p, Brush.linearGradient(listOf(light(col, 0.15f), col), start = c - Offset(r, r), end = c + Offset(r, r)))
            drawPath(p, d.accent.copy(alpha = 0.6f), style = Stroke(s * 0.02f))
            label(tm, "÷×", c, s * 0.3f, d.accent)
        }
        BadgeFamily.STAR_HORIZON -> {
            disc()
            drawArc(light(col, 0.4f), 180f, 180f, false, Offset(c.x - r * 0.85f, c.y + r * 0.3f), Size(r * 1.7f, r * 0.6f), style = Stroke(s * 0.025f))
            val st = Offset(c.x, c.y - r * 0.2f)
            val k = r * 0.38f
            drawPath(Path().apply {
                moveTo(st.x, st.y - k); quadraticTo(st.x, st.y, st.x + k, st.y); quadraticTo(st.x, st.y, st.x, st.y + k)
                quadraticTo(st.x, st.y, st.x - k, st.y); quadraticTo(st.x, st.y, st.x, st.y - k); close()
            }, d.accent)
        }
        BadgeFamily.SPEECH_HEART -> {
            disc(Color(0xFF2B3F6B))
            val b = Path().apply {
                addRoundRect(RoundRect(c.x - r * 0.6f, c.y - r * 0.5f, c.x + r * 0.6f, c.y + r * 0.25f, CornerRadius(r * 0.25f)))
                moveTo(c.x - r * 0.25f, c.y + r * 0.2f); lineTo(c.x - r * 0.4f, c.y + r * 0.55f); lineTo(c.x, c.y + r * 0.2f); close()
            }
            drawPath(b, col)
            val h = Offset(c.x, c.y - r * 0.1f)
            val k = r * 0.17f
            drawCircle(d.accent, k, h + Offset(-k * 0.75f, -k * 0.3f))
            drawCircle(d.accent, k, h + Offset(k * 0.75f, -k * 0.3f))
            drawPath(Path().apply { moveTo(h.x - k * 1.7f, h.y - k * 0.1f); lineTo(h.x, h.y + k * 1.6f); lineTo(h.x + k * 1.7f, h.y - k * 0.1f); close() }, d.accent)
        }
        BadgeFamily.TWO_SUNS -> {
            disc()
            sun(Offset(c.x - r * 0.38f, c.y), r * 0.16f, d.accent)
            sun(Offset(c.x + r * 0.38f, c.y), r * 0.16f, d.accent)
        }
        BadgeFamily.WIND -> {
            disc()
            for ((i, w) in listOf(0.9f, 0.7f, 0.5f).withIndex()) {
                val y = c.y - r * 0.3f + i * r * 0.3f
                drawPath(Path().apply {
                    moveTo(c.x - r * 0.55f, y)
                    lineTo(c.x - r * 0.55f + r * w, y)
                    quadraticTo(c.x - r * 0.4f + r * w + r * 0.2f, y - r * 0.15f, c.x - r * 0.45f + r * w, y - r * 0.2f)
                }, d.accent, style = Stroke(s * 0.035f, cap = StrokeCap.Round))
            }
        }
        BadgeFamily.GLASS -> {
            disc()
            val g = Path().apply { moveTo(c.x - r * 0.38f, c.y - r * 0.5f); lineTo(c.x + r * 0.38f, c.y - r * 0.5f); lineTo(c.x + r * 0.28f, c.y + r * 0.55f); lineTo(c.x - r * 0.28f, c.y + r * 0.55f); close() }
            clipPath(g) { drawRect(d.accent, Offset(c.x - r, c.y - r * 0.05f), Size(2 * r, r)) }
            drawPath(g, Color.White.copy(alpha = 0.9f), style = Stroke(s * 0.025f))
        }
        BadgeFamily.STAIRS -> {
            disc()
            drawPath(Path().apply {
                moveTo(c.x - r * 0.55f, c.y + r * 0.45f)
                for (i in 0 until 4) { lineTo(c.x - r * 0.55f + i * r * 0.28f, c.y + r * 0.45f - (i + 1) * r * 0.24f); lineTo(c.x - r * 0.27f + i * r * 0.28f, c.y + r * 0.45f - (i + 1) * r * 0.24f) }
            }, d.accent, style = Stroke(s * 0.035f, cap = StrokeCap.Round))
        }
    }
}

/**
 * A badge in one of three states. Earned: full colour, a soft glow, a light sweep every few
 * seconds. New: a "NEW" ribbon and a sparkle burst the first time. Locked: the real design,
 * faded and frosted (like locked levels), a small lock and a thin progress ring.
 */
@Composable
fun AchievementArt(d: BadgeDesign, earned: Boolean, size: Dp, modifier: Modifier = Modifier, isNew: Boolean = false, progress: Float? = null) {
    val tm = rememberTextMeasurer()
    val reduce = rememberReduceMotion()
    val still = remember { mutableFloatStateOf(0f) }
    val sweep: State<Float> = if (earned && !reduce) {
        rememberInfiniteTransition(label = "shine").animateFloat(0f, 1f, infiniteRepeatable(tween(4_000, easing = LinearEasing), RepeatMode.Restart), label = "t")
    } else {
        still
    }
    val burst = remember { Animatable(if (isNew && !reduce) 0f else 1f) }
    LaunchedEffect(isNew) { if (isNew && !reduce) burst.animateTo(1f, tween(900)) }
    Box(modifier.size(size).clearAndSetSemantics { }) {
        if (earned) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(Brush.radialGradient(listOf(d.color.copy(alpha = 0.35f), Color.Transparent)), this.size.minDimension * 0.55f)
                drawBadge(d, tm)
                // The light sweep: a soft band crossing the badge in the first quarter of each cycle.
                val t = sweep.value
                if (t < 0.3f || d.metallicShine) {
                    val k = if (d.metallicShine) t else t / 0.3f
                    clipPath(outline(d)) {
                        val x = -this.size.width * 0.5f + k * this.size.width * 2f
                        rotate(25f) { drawRect(Color.White.copy(alpha = 0.22f), Offset(x, -this.size.height), Size(this.size.width * 0.18f, this.size.height * 3f)) }
                    }
                }
                if (burst.value < 1f) {
                    val p = burst.value
                    for (i in 0 until 10) {
                        val a = i * 2 * PI / 10
                        val r0 = this.size.minDimension * (0.42f + 0.1f * p)
                        val r1 = r0 + this.size.minDimension * 0.08f
                        drawLine(Color(0xFFFFE3A3).copy(alpha = 1f - p), Offset(center.x + (r0 * cos(a)).toFloat(), center.y + (r0 * sin(a)).toFloat()), Offset(center.x + (r1 * cos(a)).toFloat(), center.y + (r1 * sin(a)).toFloat()), 3f, StrokeCap.Round)
                    }
                }
            }
            if (isNew) {
                androidx.compose.material3.Text(
                    str(R.string.badge_new),
                    color = Color(0xFF2A1708),
                    fontSize = (size.value * 0.12f).coerceAtLeast(8f).sp,
                    modifier = Modifier.background(Color(0xFFF4B183), androidx.compose.foundation.shape.RoundedCornerShape(4.dp)).padding(horizontal = 3.dp),
                )
            }
        } else {
            val faded = d.copy(color = desaturate(d.color), accent = desaturate(d.accent))
            val blur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            Canvas(Modifier.fillMaxSize().then(if (blur) Modifier.blur((size.value * 0.05f).dp, BlurredEdgeTreatment.Unbounded) else Modifier)) { drawBadge(faded, tm) }
            Canvas(Modifier.fillMaxSize()) {
                drawPath(outline(d), Color(0xFF26314F).copy(alpha = if (blur) 0.35f else 0.6f))
                val s = this.size.minDimension
                // Progress ring around it.
                if (progress != null) {
                    drawCircle(Color.White.copy(alpha = 0.12f), s * 0.47f, style = Stroke(s * 0.03f))
                    drawArc(Color(0xFF7FD6C8), -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(s * 0.03f, s * 0.03f), Size(s * 0.94f, s * 0.94f), style = Stroke(s * 0.03f, cap = StrokeCap.Round))
                }
                val k = s * 0.18f
                val lc = Offset(center.x, center.y + s * 0.05f)
                drawArc(Color.White.copy(alpha = 0.9f), 180f, 180f, false, Offset(lc.x - k * 0.32f, lc.y - k * 0.78f), Size(k * 0.64f, k * 0.7f), style = Stroke(k * 0.14f))
                drawRoundRect(Color.White.copy(alpha = 0.9f), Offset(lc.x - k / 2, lc.y - k * 0.42f), Size(k, k * 0.8f), CornerRadius(k * 0.16f))
            }
        }
    }
}

@Preview(name = "Badge families: earned, new, locked", widthDp = 420, heightDp = 640, backgroundColor = 0xFF111936, showBackground = true)
@Composable
private fun BadgeFamiliesPreview() {
    val defs = (Achievements.RUN + Achievements.WAKE).distinctBy { designFor(it).family }
    val extra = listOf(designForRecord(Achievements.RUN_RECORD_TITLES[2]), designForTrophy("NOV", 1))
    val designs = defs.map { designFor(it) } + extra
    Column(Modifier.background(Color(0xFF111936)).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        designs.chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { row.forEach { AchievementArt(it, earned = true, size = 64.dp) } }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { row.forEachIndexed { i, d -> AchievementArt(d, earned = i % 2 == 0, size = 64.dp, isNew = i % 2 == 0, progress = 0.4f) } }
        }
    }
}
