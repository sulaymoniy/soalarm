package com.sulaymoniy.soalarm.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.sin

/** Bubo's moods. */
enum class BuboMood { HAPPY, SLEEPY, CHEERING, THINKING, SAD }

private val Mint = Color(0xFF9FD8CF)
private val MintDeep = Color(0xFF6FB7AB)
private val Peach = Color(0xFFF4B183)
private val Ink = Color(0xFF1B2547)

/**
 * Bubo, SoAlarm's own mascot: a small rounded soap bar in soft mint with peach cheeks, two dot
 * eyes, a small smile, stub arms and a few foam bubbles on top. Drawn in code. A slow bob and
 * a blink every few seconds; still with "Remove animations". Decorative (no screen-reader text).
 */
@Composable
fun Bubo(mood: BuboMood, size: Dp, modifier: Modifier = Modifier, animate: Boolean = true) {
    val reduce = rememberReduceMotion()
    val moving = animate && !reduce
    val still = remember { mutableFloatStateOf(0f) }
    val t: State<Float> = if (moving) {
        rememberInfiniteTransition(label = "bubo").animateFloat(0f, 1f, infiniteRepeatable(tween(4_000, easing = LinearEasing), RepeatMode.Restart), label = "t")
    } else {
        still
    }
    Canvas(modifier.size(size).clearAndSetSemantics { }) { drawBubo(mood, t.value) }
}

/** [t] 0..1 over 4 s: one bob up and down, and a blink near the end. */
fun DrawScope.drawBubo(mood: BuboMood, t: Float) {
    val w = size.width
    val h = size.height
    val bob = sin(t * 2 * PI).toFloat() * h * 0.025f
    val blink = t in 0.92f..0.96f
    val bodyW = w * 0.62f
    val bodyH = h * 0.48f
    val left = (w - bodyW) / 2
    val top = h * 0.36f + bob
    val r = bodyH * 0.38f

    // Shadow on the ground.
    drawOval(Color.Black.copy(alpha = 0.18f), Offset(left + bodyW * 0.1f, h * 0.88f), Size(bodyW * 0.8f, h * 0.07f))

    // Stub arms (up when cheering).
    val arm = Stroke(width = w * 0.06f, cap = StrokeCap.Round)
    val armY = top + bodyH * 0.55f
    if (mood == BuboMood.CHEERING) {
        drawLine(MintDeep, Offset(left + w * 0.02f, armY), Offset(left - w * 0.07f, armY - h * 0.16f), arm.width, StrokeCap.Round)
        drawLine(MintDeep, Offset(left + bodyW - w * 0.02f, armY), Offset(left + bodyW + w * 0.07f, armY - h * 0.16f), arm.width, StrokeCap.Round)
    } else {
        drawLine(MintDeep, Offset(left + w * 0.02f, armY), Offset(left - w * 0.07f, armY + h * 0.06f), arm.width, StrokeCap.Round)
        drawLine(MintDeep, Offset(left + bodyW - w * 0.02f, armY), Offset(left + bodyW + w * 0.07f, armY + h * 0.06f), arm.width, StrokeCap.Round)
    }

    // The soap bar body: lit from above, a soft rim.
    drawRoundRect(
        Brush.verticalGradient(listOf(Color(0xFFC6EDE6), Mint, MintDeep), startY = top, endY = top + bodyH),
        Offset(left, top), Size(bodyW, bodyH), CornerRadius(r),
    )
    drawRoundRect(MintDeep.copy(alpha = 0.7f), Offset(left, top), Size(bodyW, bodyH), CornerRadius(r), style = Stroke(w * 0.012f))
    drawRoundRect(Color.White.copy(alpha = 0.45f), Offset(left + bodyW * 0.12f, top + bodyH * 0.1f), Size(bodyW * 0.34f, bodyH * 0.1f), CornerRadius(bodyH * 0.05f))

    // Foam on top.
    val foam = Color.White.copy(alpha = 0.95f)
    drawCircle(foam, w * 0.07f, Offset(left + bodyW * 0.32f, top + h * 0.005f))
    drawCircle(foam, w * 0.095f, Offset(left + bodyW * 0.5f, top - h * 0.03f))
    drawCircle(foam, w * 0.06f, Offset(left + bodyW * 0.68f, top + h * 0.01f))
    drawCircle(foam.copy(alpha = 0.7f), w * 0.03f, Offset(left + bodyW * 0.8f, top - h * 0.07f))

    // Face.
    val cx = w / 2
    val eyeY = top + bodyH * 0.45f
    val eyeDx = bodyW * 0.17f
    val eyeR = w * 0.028f
    val closed = blink || mood == BuboMood.SLEEPY
    for (s in listOf(-1, 1)) {
        val e = Offset(cx + s * eyeDx, eyeY)
        when {
            closed -> drawArc(Ink, 0f, 180f, false, Offset(e.x - eyeR * 1.3f, e.y - eyeR), Size(eyeR * 2.6f, eyeR * 1.6f), style = Stroke(w * 0.014f, cap = StrokeCap.Round))
            mood == BuboMood.THINKING -> drawCircle(Ink, eyeR, e - Offset(0f, eyeR * 0.6f))
            mood == BuboMood.SAD -> drawCircle(Ink, eyeR, e + Offset(0f, eyeR * 0.3f))
            else -> drawCircle(Ink, eyeR, e)
        }
    }
    // Cheeks.
    drawCircle(Peach.copy(alpha = 0.7f), w * 0.04f, Offset(cx - eyeDx * 1.65f, eyeY + bodyH * 0.16f))
    drawCircle(Peach.copy(alpha = 0.7f), w * 0.04f, Offset(cx + eyeDx * 1.65f, eyeY + bodyH * 0.16f))
    // Mouth.
    val mouthY = eyeY + bodyH * 0.2f
    val mw = bodyW * 0.16f
    val mouth = Stroke(w * 0.014f, cap = StrokeCap.Round)
    when (mood) {
        BuboMood.CHEERING -> drawArc(Ink, 0f, 180f, true, Offset(cx - mw * 0.7f, mouthY - mw * 0.35f), Size(mw * 1.4f, mw * 1.1f))
        BuboMood.SAD -> drawLine(Ink, Offset(cx - mw * 0.4f, mouthY + mw * 0.1f), Offset(cx + mw * 0.4f, mouthY + mw * 0.1f), mouth.width, StrokeCap.Round)
        BuboMood.THINKING -> drawArc(Ink, 20f, 120f, false, Offset(cx - mw * 0.3f, mouthY - mw * 0.25f), Size(mw * 0.8f, mw * 0.5f), style = mouth)
        else -> drawArc(Ink, 20f, 140f, false, Offset(cx - mw / 2, mouthY - mw * 0.35f), Size(mw, mw * 0.6f), style = mouth)
    }

    // Extras per mood.
    when (mood) {
        BuboMood.SLEEPY -> {
            // A small "z", drifting up.
            val zx = left + bodyW + w * 0.02f
            val zy = top - h * 0.06f - t * h * 0.05f
            val z = h * 0.08f
            val p = Path().apply { moveTo(zx, zy); lineTo(zx + z, zy); lineTo(zx, zy + z); lineTo(zx + z, zy + z) }
            drawPath(p, TextSoft, style = Stroke(w * 0.016f, cap = StrokeCap.Round))
        }
        BuboMood.CHEERING -> {
            // Sparkles.
            val twinkle = 0.6f + 0.4f * sin(t * 4 * PI).toFloat()
            for ((sx, sy, k) in listOf(Triple(0.12f, 0.2f, 1f), Triple(0.86f, 0.16f, 0.8f), Triple(0.92f, 0.42f, 0.6f))) {
                val c = Offset(w * sx, h * sy)
                val s = w * 0.04f * k * twinkle
                drawLine(Peach, c - Offset(s, 0f), c + Offset(s, 0f), w * 0.012f, StrokeCap.Round)
                drawLine(Peach, c - Offset(0f, s), c + Offset(0f, s), w * 0.012f, StrokeCap.Round)
            }
        }
        BuboMood.THINKING -> {
            drawCircle(Color.White.copy(alpha = 0.8f), w * 0.02f, Offset(left + bodyW + w * 0.03f, top - h * 0.02f))
            drawCircle(Color.White.copy(alpha = 0.8f), w * 0.032f, Offset(left + bodyW + w * 0.08f, top - h * 0.1f))
        }
        else -> Unit
    }
}

/** Bubo, one sentence and (optionally) one button: for screens with nothing to show yet. */
@Composable
fun BuboEmptyState(mood: BuboMood, text: String, button: String? = null, onClick: () -> Unit = {}, modifier: Modifier = Modifier, size: Dp = 120.dp) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Bubo(mood, size)
        Text(text, color = TextMain, fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
        if (button != null) Button(onClick = onClick) { Text(button, maxLines = 1) }
    }
}

@Preview(name = "Bubo moods", widthDp = 400, heightDp = 120, backgroundColor = 0xFF111936, showBackground = true)
@Composable
private fun BuboPreview() {
    androidx.compose.foundation.layout.Row {
        BuboMood.entries.forEach { Bubo(it, 80.dp, animate = false) }
    }
}
