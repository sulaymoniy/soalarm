package com.sulaymoniy.soalarm.ui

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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.NightGradient
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private const val PANELS = 4

/**
 * "Why SoAlarm": four short panels with Bubo (swipe or Next, dots at the bottom, Skip at the
 * top). The first page of onboarding ([onboarding] = true: "Let's start") and Settings →
 * About → "Why SoAlarm" ("Close"). [onDone] runs on Skip or the last button.
 */
@Composable
fun WhyStory(onboarding: Boolean, onDone: () -> Unit) {
    val pager = rememberPagerState { PANELS }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == PANELS - 1
    Box(Modifier.fillMaxSize().background(NightGradient)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDone) { Text(str(R.string.onb_skip), color = TextSoft) }
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)) {
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        StoryPanel(page, Modifier.size(min(maxWidth, maxHeight)))
                    }
                    Text(storyText(page), color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, lineHeight = 27.sp)
                    if (page == PANELS - 1) {
                        Text(str(R.string.story_sign), color = TextSoft, fontSize = 14.sp, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center)
                    }
                }
            }
            // Dots.
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                repeat(PANELS) { i ->
                    Box(Modifier.size(if (i == pager.currentPage) 10.dp else 7.dp).background(if (i == pager.currentPage) FirstLight else DividerNavy, CircleShape))
                }
            }
            Button(
                onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Text(
                    when {
                        !last -> str(R.string.wind_down_next)
                        onboarding -> str(R.string.story_lets_start)
                        else -> str(R.string.close)
                    },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

private fun storyText(page: Int) = str(
    when (page) {
        0 -> R.string.story_1
        1 -> R.string.story_2
        2 -> R.string.story_3
        else -> R.string.story_4
    },
)

/** Icons the panels borrow (Material Symbols, Apache 2.0). */
private class StoryIcons(val hand: Painter, val drop: Painter)

/** One looping picture (4 s); "Remove animations" shows its key moment, still. */
@Composable
private fun StoryPanel(page: Int, modifier: Modifier) {
    val reduce = rememberReduceMotion()
    val t: State<Float> = if (reduce) {
        remember(page) { mutableFloatStateOf(listOf(0.5f, 0.55f, 0.5f, 0.8f)[page]) }
    } else {
        rememberInfiniteTransition(label = "story").animateFloat(0f, 1f, infiniteRepeatable(tween(4_000, easing = LinearEasing), RepeatMode.Restart), label = "t")
    }
    val tm = rememberTextMeasurer()
    val icons = StoryIcons(painterResource(R.drawable.ms_back_hand), painterResource(R.drawable.ms_water_drop))
    val stop = str(R.string.story_stop)
    Canvas(modifier.clearAndSetSemantics { }) {
        val p = t.value
        drawRoundRect(Color(0xFF151C38), cornerRadius = CornerRadius(size.width * 0.08f))
        when (page) {
            0 -> bedroom(p, tm, icons, stop, counter = null)
            1 -> bedroom((p * 3) % 1f, tm, icons, stop, counter = 600 + floor(p * 48.99f).toInt())
            2 -> washing(p, icons)
            else -> sunrise(p)
        }
    }
}

private val Cream = Color(0xFFF3E9DC)
private val SkinS = Color(0xFFF2C6A2)
private val WaterS = Color(0xFF4FA3D9)
private val PeachS = Color(0xFFF4B183)

private fun DrawScope.pt(x: Float, y: Float) = Offset(size.width * x, size.height * y)

private fun DrawScope.iconAt(painter: Painter, c: Offset, s: Float, color: Color, deg: Float = 0f, alpha: Float = 1f) {
    rotate(deg, c) { translate(c.x - s / 2, c.y - s / 2) { with(painter) { draw(Size(s, s), alpha = alpha, colorFilter = ColorFilter.tint(color)) } } }
}

private fun DrawScope.bubo(cx: Float, cy: Float, s: Float, mood: BuboMood, t: Float) {
    inset(cx - s / 2, cy - s / 2, size.width - cx - s / 2, size.height - cy - s / 2) { drawBubo(mood, t) }
}

/** Bubo asleep in bed, the phone rings on the nightstand, a sleepy hand taps "Stop". */
private fun DrawScope.bedroom(p: Float, tm: TextMeasurer, icons: StoryIcons, stop: String, counter: Int?) {
    val w = size.width
    val h = size.height
    // Night window with a moon.
    drawRoundRect(Color(0xFF0B1026), pt(0.08f, 0.08f), Size(w * 0.3f, h * 0.24f), CornerRadius(w * 0.02f))
    drawCircle(Cream.copy(alpha = 0.8f), w * 0.04f, pt(0.28f, 0.16f))
    drawCircle(Color(0xFF0B1026), w * 0.035f, pt(0.3f, 0.15f))
    // Bed: frame, pillow, Bubo, blanket.
    drawRoundRect(Color(0xFF3A3F6B), pt(0.06f, 0.6f), Size(w * 0.62f, h * 0.22f), CornerRadius(w * 0.03f))
    drawRoundRect(Cream.copy(alpha = 0.9f), pt(0.1f, 0.5f), Size(w * 0.22f, h * 0.1f), CornerRadius(w * 0.05f))
    bubo(w * 0.24f, h * 0.5f, w * 0.3f, BuboMood.SLEEPY, p)
    drawRoundRect(Color(0xFF5B5FA8), pt(0.12f, 0.58f), Size(w * 0.56f, h * 0.18f), CornerRadius(w * 0.05f))
    // Nightstand and the phone, buzzing while it rings.
    drawRect(Color(0xFF2B3158), pt(0.72f, 0.62f), Size(w * 0.2f, h * 0.2f))
    val ringing = p < 0.6f
    val shake = if (ringing) sin(p * 90f) * w * 0.006f else 0f
    val phone = pt(0.82f, 0.5f) + Offset(shake, 0f)
    drawRoundRect(Color(0xFF1B2547), phone - Offset(w * 0.06f, h * 0.1f), Size(w * 0.12f, h * 0.2f), CornerRadius(w * 0.02f))
    drawRoundRect(if (ringing) PeachS.copy(alpha = 0.85f) else Color(0xFF2B3866), phone - Offset(w * 0.045f, h * 0.035f), Size(w * 0.09f, h * 0.07f), CornerRadius(w * 0.02f))
    val label = tm.measure(stop, TextStyle(color = Color(0xFF1B2547), fontSize = (w * 0.032f).toSp(), fontWeight = FontWeight.Bold))
    drawText(label, topLeft = phone - Offset(label.size.width / 2f, label.size.height / 2f))
    if (ringing) for (k in 1..2) {
        val a = 0.6f - 0.25f * k
        drawArc(PeachS.copy(alpha = a), -60f, 120f, false, phone - Offset(w * 0.04f * k - w * 0.04f, h * 0.06f * k), Size(w * 0.08f * k, h * 0.12f * k), style = Stroke(w * 0.008f, cap = StrokeCap.Round))
    }
    // The sleepy hand comes out, taps Stop, goes back.
    val reach = sin((((p - 0.4f) / 0.45f).coerceIn(0f, 1f)) * PI.toFloat())
    if (reach > 0f) {
        val from = pt(0.55f, 0.72f)
        val to = phone + Offset(-w * 0.02f, h * 0.02f)
        iconAt(icons.hand, Offset(from.x + (to.x - from.x) * reach, from.y + (to.y - from.y) * reach), w * 0.16f, SkinS, deg = -70f)
    }
    counter?.let {
        val r = tm.measure("×$it", TextStyle(color = PeachS, fontSize = (w * 0.1f).toSp(), fontWeight = FontWeight.Bold))
        drawText(r, topLeft = pt(0.92f, 0.1f) - Offset(r.size.width.toFloat(), 0f))
    }
}

/** A sink: drops, soap, Bubo washing ONE hand, sparkles. */
private fun DrawScope.washing(p: Float, icons: StoryIcons) {
    val w = size.width
    val h = size.height
    // Tap and sink.
    drawLine(Color(0xFFB9C3D6), pt(0.62f, 0.14f), pt(0.44f, 0.14f), w * 0.04f, StrokeCap.Round)
    drawLine(Color(0xFFB9C3D6), pt(0.44f, 0.14f), pt(0.44f, 0.24f), w * 0.04f, StrokeCap.Round)
    drawArc(Color(0xFF3A4878), 0f, 180f, false, pt(0.18f, 0.6f), Size(w * 0.56f, h * 0.24f), style = Stroke(w * 0.022f))
    // Bubo stands in the sink with his own short right arm under the stream (one hand is
    // enough). His right arm tip sits at (+0.38 s, +0.18 s) from his centre.
    val s = w * 0.42f
    val tip = pt(0.44f, 0.56f)
    bubo(tip.x - 0.38f * s, tip.y - 0.184f * s, s, BuboMood.HAPPY, p)
    // Drops fall from the tap onto that arm.
    for (i in 0..2) {
        val y = 0.27f + ((p * 5 + i / 3f) % 1f) * (tip.y / h - 0.3f)
        iconAt(icons.drop, pt(0.44f, y), w * 0.06f, WaterS)
    }
    // Foam grows and shrinks around the arm while he rubs.
    val foam = 0.5f + 0.5f * sin(p * 2 * PI.toFloat())
    for ((dx, dy, r) in listOf(Triple(0.0f, -0.02f, 0.03f), Triple(0.04f, 0.0f, 0.026f), Triple(-0.03f, 0.01f, 0.022f), Triple(0.015f, 0.035f, 0.02f))) {
        drawCircle(Color.White.copy(alpha = 0.92f), w * r * (0.6f + 0.4f * foam), tip + Offset(w * dx, h * dy))
    }
    // A soap bar on the sink edge.
    soapBar(pt(0.68f, 0.66f), w * 0.16f, deg = -8f)
    // Sparkles.
    for ((x, y, k) in listOf(Triple(0.2f, 0.3f, 0f), Triple(0.84f, 0.26f, 0.33f), Triple(0.7f, 0.86f, 0.66f))) {
        val tw = (0.5f + 0.5f * sin((p + k) * 2 * PI.toFloat())).coerceIn(0f, 1f)
        val c = pt(x, y)
        val s = w * 0.03f * (0.5f + tw)
        drawLine(PeachS.copy(alpha = tw), c - Offset(s, 0f), c + Offset(s, 0f), w * 0.01f, StrokeCap.Round)
        drawLine(PeachS.copy(alpha = tw), c - Offset(0f, s), c + Offset(0f, s), w * 0.01f, StrokeCap.Round)
    }
}

/** Bubo awake and smiling, the sun rising behind. */
private fun DrawScope.sunrise(p: Float) {
    val w = size.width
    val h = size.height
    val rise = (p / 0.7f).coerceIn(0f, 1f)
    // Sky warms up as the sun rises.
    drawRoundRect(
        Brush.verticalGradient(listOf(Color(0xFF1A2448), androidx.compose.ui.graphics.lerp(Color(0xFF3D4275), Color(0xFFF4B183), rise * 0.7f))),
        cornerRadius = CornerRadius(w * 0.08f),
    )
    val horizon = h * 0.7f
    clipRect(bottom = horizon) {
        val sun = Offset(w * 0.5f, horizon + h * 0.12f - rise * h * 0.32f)
        drawCircle(Color(0xFFFFD27F).copy(alpha = 0.25f), w * 0.3f, sun)
        drawCircle(Color(0xFFFFD27F), w * 0.17f, sun)
        for (k in 0 until 8) {
            val a = k * PI.toFloat() / 4 + p
            drawLine(Color(0xFFFFD27F).copy(alpha = 0.6f * rise), sun + Offset(cos(a), sin(a)) * (w * 0.22f), sun + Offset(cos(a), sin(a)) * (w * 0.28f), w * 0.012f, StrokeCap.Round)
        }
    }
    drawRect(Color(0xFF0E1530), Offset(0f, horizon), Size(w, h - horizon))
    bubo(w * 0.5f, h * 0.66f, w * 0.46f, if (rise >= 1f) BuboMood.CHEERING else BuboMood.HAPPY, p)
}

@Preview(widthDp = 380, heightDp = 760, backgroundColor = 0xFF0B1026, showBackground = true)
@Composable
private fun WhyStoryPreview() {
    WhyStory(onboarding = true) {}
}
