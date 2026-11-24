package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.plural
import com.sulaymoniy.soalarm.i18n.str
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.ui.theme.NightGradient
import com.sulaymoniy.soalarm.ui.theme.SoAlarmTheme
import com.sulaymoniy.soalarm.ui.theme.rememberHaptics
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

private val SteamWhite = Color(0xFFF5EFE8)
private val SteamGrey = Color(0xFF9A97A0)
private val BadgeFill = Color(0xFF2A2730)
private val BadgeEdge = Color(0xFF4A4553)
private val LabelGrey = Color(0xFFC9C4CF)

/** How many wisps a streak earns: 0 → a faint grey one, 1–6 → 1, 7–29 → 2, 30+ → 3. */
fun steamWisps(count: Int): Int = when {
    count <= 6 -> 1
    count <= 29 -> 2
    else -> 3
}

/**
 * The streak as rising steam over a cloud badge with the number (replaces the old flame).
 * Drawn in code so the number can change. Steam strength grows with the streak (more
 * wisps, sparkles at 30+, a stronger glow at 100+) and fades between levels.
 *
 * All motion is read in the draw phase only. The loop uses whole-number multiples of one
 * base period, so it never snaps. [celebrate]: the steam puffs up, the number counts up from
 * N−1 to N with a small bounce of the badge, then a light haptic tick.
 * With "Remove animations" (or [animate] false) it's a still drawing of the final number.
 */
@Composable
fun SteamStreak(count: Int, size: Dp, animate: Boolean = true, celebrate: Boolean = false, modifier: Modifier = Modifier) {
    val reduce = rememberReduceMotion()
    val moving = animate && !reduce
    val haptics = rememberHaptics()

    val transition = rememberInfiniteTransition(label = "steam")
    val time = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(PERIOD_MS, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val clock: State<Float> = if (moving) time else remember { androidx.compose.runtime.mutableFloatStateOf(0.15f) }

    // Each wisp fades in or out as the level changes.
    val wisps = steamWisps(count)
    val middle = animateFloatAsState(1f, label = "w0")
    val right = animateFloatAsState(if (wisps >= 2) 1f else 0f, tween(if (moving) 700 else 0), label = "w1")
    val left = animateFloatAsState(if (wisps >= 3) 1f else 0f, tween(if (moving) 700 else 0), label = "w2")
    val sparkles = animateFloatAsState(if (count >= 30) 1f else 0f, tween(if (moving) 700 else 0), label = "sp")
    val glow = animateFloatAsState(if (count >= 100) 1f else if (count > 0) 0.6f else 0.25f, tween(if (moving) 700 else 0), label = "glow")

    val puff = remember { Animatable(if (celebrate && moving) 0f else 1f) }
    val bounce = remember { Animatable(1f) }
    var shown by remember { mutableIntStateOf(if (celebrate && moving && count > 0) count - 1 else count) }
    LaunchedEffect(count, celebrate, moving) {
        if (celebrate && moving) {
            puff.animateTo(1f, tween(600))
            if (shown != count) {
                shown = count
                bounce.animateTo(1.12f, tween(120))
                bounce.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
            }
            haptics.bloop()
        } else {
            shown = count
            puff.snapTo(1f)
        }
    }

    val digits = shown.coerceIn(0, 9999).toString().length
    val small = size < 90.dp
    val broken = count <= 0
    Column(
        modifier.semantics(mergeDescendants = true) {
            contentDescription = if (broken) str(R.string.streak_0_days_start_again_today) else plural(R.plurals.pl_day_streak, count, count)
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(width = size * (0.9f + 0.12f * digits), height = size), contentAlignment = Alignment.BottomCenter) {
            Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
                val t = clock.value
                val p = puff.value
                drawGlow(glow.value, broken)
                // Wisps start just inside the badge, so they rise from behind it.
                val badgeTop = this.size.height * 0.72f
                val h = this.size.height * 0.62f * (0.35f + 0.65f * p)
                val cx = this.size.width / 2
                val w = this.size.height * 0.16f
                val color = if (broken) SteamGrey else SteamWhite
                val baseAlpha = if (broken) 0.45f else 1f
                drawWisp(cx, badgeTop, h, w, lean = 0f, phase = 0.2f, k = 1, t = t, color = color, alpha = middle.value * baseAlpha * p)
                drawWisp(cx + w * 1.45f, badgeTop, h * 0.72f, w * 0.8f, lean = 1f, phase = 1.7f, k = 2, t = t, color = color, alpha = right.value * p)
                drawWisp(cx - w * 1.45f, badgeTop, h * 0.72f, w * 0.8f, lean = -1f, phase = 3.9f, k = 1, t = t, color = color, alpha = left.value * p)
                if (sparkles.value > 0f) {
                    drawSparkle(Offset(cx - w * 2.6f, badgeTop - h * 0.55f), w * 0.32f, t, 0f, sparkles.value)
                    drawSparkle(Offset(cx + w * 2.5f, badgeTop - h * 0.85f), w * 0.26f, t, PI.toFloat(), sparkles.value)
                }
            }
            // The cloud badge with the number; it bounces (read in the layer phase).
            Box(
                Modifier
                    .padding(bottom = 0.dp)
                    .graphicsLayer {
                        scaleX = bounce.value
                        scaleY = bounce.value
                    },
                contentAlignment = Alignment.Center,
            ) {
                CloudBadge(digits, size)
                Text(
                    "$shown",
                    color = SteamWhite,
                    fontSize = (size.value * 0.22f).sp,
                    style = com.sulaymoniy.soalarm.ui.theme.NumberStyle,
                    modifier = Modifier.padding(top = size * 0.03f),
                )
            }
        }
        if (!small) {
            Text(
                if (broken) str(R.string.start_again_today) else plural(R.plurals.pl_day_streak_label, count),
                color = LabelGrey,
                fontSize = (size.value * 0.075f).sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = size * 0.03f),
            )
        }
    }
}

/** The bumpy dark cloud behind the number: one bump per digit, so it widens with the number. */
@Composable
private fun CloudBadge(digits: Int, size: Dp) {
    val badgeH = size * 0.3f
    val badgeW = size * (0.42f + 0.16f * digits)
    Canvas(Modifier.size(width = badgeW, height = badgeH + size * 0.06f).clearAndSetSemantics { }) {
        val bodyTop = this.size.height * 0.34f
        val r = this.size.height * 0.3f
        val edge = 1.5.dp.toPx()
        val n = digits.coerceAtLeast(1)
        fun shapes(grow: Float, color: Color) {
            drawRoundRect(color, Offset(-grow, bodyTop - grow), Size(this.size.width + 2 * grow, this.size.height - bodyTop + 2 * grow), CornerRadius(this.size.height * 0.32f + grow))
            for (i in 0 until n) {
                val x = this.size.width * (i + 0.5f) / n
                drawCircle(color, r * (if (n == 1) 1.3f else 1f) + grow, Offset(x, bodyTop + r * 0.15f))
            }
        }
        shapes(edge, BadgeEdge) // the thin lighter edge shows around the outside only
        shapes(0f, BadgeFill)
    }
}

private fun DrawScope.drawGlow(strength: Float, broken: Boolean) {
    val c = Offset(size.width / 2, size.height * 0.5f)
    val r = size.minDimension * 0.62f
    drawCircle(
        Brush.radialGradient(listOf(Color.White.copy(alpha = (if (broken) 0.04f else 0.12f) * strength), Color.Transparent), center = c, radius = r),
        radius = r,
        center = c,
    )
}

/**
 * One S-shaped wisp: a filled curve, thick at the bottom and pointed at the top, swaying
 * and rising. [k] is a whole number, so the motion returns exactly to its start each period.
 */
private fun DrawScope.drawWisp(cx: Float, baseY: Float, h: Float, w: Float, lean: Float, phase: Float, k: Int, t: Float, color: Color, alpha: Float) {
    if (alpha <= 0.01f || h <= 1f) return
    val n = 24
    val tau = (2 * PI).toFloat()
    val left = ArrayList<Offset>(n + 1)
    val right = ArrayList<Offset>(n + 1)
    for (i in 0..n) {
        val s = i / n.toFloat()
        // The S-curve travels upward over time (−k·t), and leans slightly outward with height.
        val sway = sin(tau * (1.1f * s - k * t) + phase) * w * 0.55f * (0.35f + s)
        val x = cx + sway + lean * s * w * 0.9f
        val y = baseY - s * h
        val half = w * 0.5f * (1f - s).pow(0.85f) + 0.5f
        left += Offset(x - half, y)
        right += Offset(x + half, y)
    }
    val path = Path().apply {
        moveTo(left[0].x, left[0].y)
        left.drop(1).forEach { lineTo(it.x, it.y) }
        right.asReversed().forEach { lineTo(it.x, it.y) }
        close()
    }
    // The tip fades out and reforms: its alpha breathes once per period.
    val tip = 0.55f + 0.45f * ((1f + kotlin.math.cos(tau * t * k + phase)) / 2f)
    val brush = Brush.verticalGradient(
        listOf(color.copy(alpha = alpha * tip * 0.15f), color.copy(alpha = alpha * 0.95f)),
        startY = baseY - h,
        endY = baseY,
    )
    // Soft outer glow, the wisp, then a lighter inner highlight.
    drawPath(path, color.copy(alpha = alpha * 0.08f), style = Stroke(w * 0.55f))
    drawPath(path, brush)
    drawPath(path, Color.White.copy(alpha = alpha * 0.25f), style = Stroke(w * 0.08f))
}

/** A four-point sparkle that twinkles (scale and alpha), out of sync with the other. */
private fun DrawScope.drawSparkle(c: Offset, r: Float, t: Float, phase: Float, strength: Float) {
    val tw = (1f + sin((2 * PI).toFloat() * t + phase)) / 2f
    val s = r * (0.65f + 0.35f * tw)
    val a = strength * (0.45f + 0.55f * tw)
    val path = Path().apply {
        moveTo(c.x, c.y - s)
        quadraticTo(c.x, c.y, c.x + s, c.y)
        quadraticTo(c.x, c.y, c.x, c.y + s)
        quadraticTo(c.x, c.y, c.x - s, c.y)
        quadraticTo(c.x, c.y, c.x, c.y - s)
        close()
    }
    drawCircle(Color.White.copy(alpha = a * 0.15f), s * 1.6f, c)
    drawPath(path, SteamWhite.copy(alpha = a))
}

private const val PERIOD_MS = 4200

// ---- Previews for 1, 7, 30, 100 and 1000 days ----

@Composable
private fun SteamPreviewBox(count: Int) {
    SoAlarmTheme {
        Box(Modifier.background(NightGradient).padding(16.dp)) { SteamStreak(count, 200.dp, animate = false) }
    }
}

@Preview(name = "1 day") @Composable private fun Steam1() = SteamPreviewBox(1)
@Preview(name = "7 days") @Composable private fun Steam7() = SteamPreviewBox(7)
@Preview(name = "30 days") @Composable private fun Steam30() = SteamPreviewBox(30)
@Preview(name = "100 days") @Composable private fun Steam100() = SteamPreviewBox(100)
@Preview(name = "1000 days") @Composable private fun Steam1000() = SteamPreviewBox(1000)
@Preview(name = "Broken") @Composable private fun Steam0() = SteamPreviewBox(0)

@Preview(name = "Header size")
@Composable
private fun SteamSmall() = SoAlarmTheme {
    Row(Modifier.background(NightGradient).padding(8.dp)) { SteamStreak(42, 40.dp, animate = false, modifier = Modifier.width(60.dp)) }
}
