package com.sulaymoniy.soalarm.ui

import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.data.ChallengeSteps
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

/**
 * Every challenge type that has a visual demo. The `when`s below are exhaustive, so a new
 * entry without a demo doesn't compile; WakeDemoTest checks every Challenge type has an entry.
 */
enum class DemoKind(val type: String) {
    WASH(Challenge.WASH), MATH(Challenge.MATH), SCAN(Challenge.SCAN), STAIRS(Challenge.STAIRS),
    PUSHUPS(Challenge.PUSHUPS), SQUATS(Challenge.SQUATS), WATER(Challenge.WATER), PROMISE(Challenge.PROMISE), RUN_START(Challenge.RUN_START);

    companion object {
        fun of(type: String): DemoKind? = entries.firstOrNull { it.type == type }
    }
}

/** The one short line under a demo (max ~6 words). */
fun demoCaption(type: String): String = when (DemoKind.of(type)) {
    DemoKind.WASH -> str(R.string.demo_wash)
    DemoKind.MATH -> str(R.string.demo_math)
    DemoKind.SCAN -> str(R.string.demo_scan)
    DemoKind.STAIRS -> str(R.string.demo_stairs)
    DemoKind.PUSHUPS -> str(R.string.demo_pushups)
    DemoKind.SQUATS -> str(R.string.demo_squats)
    DemoKind.WATER -> str(R.string.demo_water)
    DemoKind.PROMISE -> str(R.string.demo_promise)
    DemoKind.RUN_START -> str(R.string.demo_run_start)
    null -> ChallengeSteps.title(type)
}

/** With "Remove animations": the one frame that explains the action best. */
private fun keyFrame(kind: DemoKind): Float = when (kind) {
    DemoKind.WASH -> 0.48f
    DemoKind.MATH -> 0.5f
    DemoKind.SCAN -> 0.58f
    DemoKind.STAIRS -> 0.3f
    DemoKind.PUSHUPS -> 0.5f
    DemoKind.SQUATS -> 0.5f
    DemoKind.WATER -> 0.45f
    DemoKind.PROMISE -> 0.7f
    DemoKind.RUN_START -> 0.6f
}

private const val PERIOD_MS = 4_000

private val Panel = Color(0xFF1A2448)
private val Line = Color(0xFF3A4878)
private val Metal = Color(0xFFB9C3D6)
private val Skin = Color(0xFFF2C6A2)
private val Water = Color(0xFF4FA3D9)
private val Peach = Color(0xFFF4B183)
private val Foam = Color(0xFFF7FBFF)
private val Ink = Color(0xFF1B2547)
private val Bulb = Color(0xFFFFE08A)

/**
 * A short looping picture of what a challenge asks (Bubo shows it), plus one caption line.
 * [amount] is the step's setting (math level, push-ups, stairs) so the picture matches it.
 * "Remove animations" (or [animate] = false) shows the key frame as a still picture.
 */
@Composable
fun ChallengeDemo(type: String, size: Dp, modifier: Modifier = Modifier, amount: Int? = null, caption: Boolean = true, animate: Boolean = true) {
    val kind = DemoKind.of(type)
    val moving = animate && !rememberReduceMotion() && kind != null
    val t: State<Float> = if (moving) {
        // Push-ups: three reps of ~1.6 s each; the others loop every 4 s.
        val period = if (kind == DemoKind.PUSHUPS || kind == DemoKind.SQUATS) 4_800 else PERIOD_MS
        rememberInfiniteTransition(label = "demo").animateFloat(0f, 1f, infiniteRepeatable(tween(period, easing = LinearEasing), RepeatMode.Restart), label = "t")
    } else {
        remember(kind) { mutableFloatStateOf(kind?.let(::keyFrame) ?: 0f) }
    }
    val tm = rememberTextMeasurer()
    val washIcons = if (kind == DemoKind.WASH) WashIcons(
        androidx.compose.ui.res.painterResource(R.drawable.ms_back_hand),
        androidx.compose.ui.res.painterResource(R.drawable.ms_water_drop),
    ) else null
    val text = demoCaption(type)
    Column(
        modifier.semantics(mergeDescendants = true) { contentDescription = text },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(Modifier.size(size).clearAndSetSemantics { }) {
            val p = t.value
            drawRoundRect(Panel, cornerRadius = CornerRadius(this.size.minDimension * 0.12f))
            when (kind) {
                DemoKind.WASH -> washIcons?.let { wash(p, it) }
                DemoKind.MATH -> math(p, tm, amount ?: 1)
                DemoKind.SCAN -> scan(p)
                DemoKind.STAIRS -> stairs(p, tm, amount ?: 20)
                DemoKind.PUSHUPS -> pushups(p, tm, amount)
                DemoKind.SQUATS -> squats(p, tm, amount)
                DemoKind.WATER -> water(p)
                DemoKind.PROMISE -> promise(p)
                DemoKind.RUN_START -> runStart(p, tm)
                null -> inset(this.size.width * 0.15f) { drawBubo(BuboMood.HAPPY, p) }
            }
        }
        if (caption) {
            Text(
                text, color = TextSoft, fontSize = (size.value / 12f).coerceIn(12f, 17f).sp, textAlign = TextAlign.Center,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(size + 24.dp),
            )
        }
    }
}

// ---- helpers ----

private fun seg(p: Float, a: Float, b: Float) = ((p - a) / (b - a)).coerceIn(0f, 1f)
private fun ease(x: Float) = x * x * (3 - 2 * x)
private fun DrawScope.at(x: Float, y: Float) = Offset(size.width * x, size.height * y)

/** Bubo [s] px wide centred on ([cx], [cy]), optionally turned by [deg]. */
private fun DrawScope.buboAt(cx: Float, cy: Float, s: Float, mood: BuboMood, t: Float, deg: Float = 0f) {
    val w = size.width
    val h = size.height
    rotate(deg, Offset(cx, cy)) {
        inset(cx - s / 2, cy - s / 2, w - cx - s / 2, h - cy - s / 2) { drawBubo(mood, t) }
    }
}

/** A peach ✓ that pops in from [start]. */
private fun DrawScope.doneCheck(p: Float, start: Float, center: Offset = at(0.5f, 0.5f), r: Float = size.width * 0.15f) {
    val a = seg(p, start, start + 0.06f)
    if (a <= 0f) return
    val rr = r * (0.6f + 0.4f * ease(a))
    drawCircle(Peach.copy(alpha = 0.95f * a), rr, center)
    val tick = Path().apply {
        moveTo(center.x - rr * 0.45f, center.y + rr * 0.02f)
        lineTo(center.x - rr * 0.1f, center.y + rr * 0.36f)
        lineTo(center.x + rr * 0.48f, center.y - rr * 0.32f)
    }
    drawPath(tick, Ink.copy(alpha = a), style = Stroke(rr * 0.2f, cap = StrokeCap.Round))
}

private fun DrawScope.label(tm: TextMeasurer, text: String, center: Offset, px: Float, color: Color = Color.White, bold: Boolean = true) {
    val r = tm.measure(text, TextStyle(color = color, fontSize = px.toSp(), fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal))
    drawText(r, topLeft = Offset(center.x - r.size.width / 2f, center.y - r.size.height / 2f))
}

/** A phone outline; [lens] marks the back camera. */
private fun DrawScope.phone(topLeft: Offset, w: Float, h: Float, lens: Boolean = true) {
    drawRoundRect(Color(0xFF2B355C), topLeft, Size(w, h), CornerRadius(w * 0.18f))
    drawRoundRect(Metal, topLeft, Size(w, h), CornerRadius(w * 0.18f), style = Stroke(w * 0.07f))
    if (lens) drawCircle(Peach, w * 0.13f, topLeft + Offset(w * 0.3f, h * 0.12f))
}

// ---- the demos ----

/** Material Symbols icons (Google, Apache 2.0) the hand-washing demo is built from. */
private class WashIcons(val hand: Painter, val drop: Painter)
/** A plain soap bar (the "soap" symbol is a hand with bubbles, which read as a second hand). */
internal fun DrawScope.soapBar(c: Offset, width: Float, deg: Float = 0f) {
    val h = width * 0.55f
    rotate(deg, c) {
        drawRoundRect(Color(0xFF6FB7AB), Offset(c.x - width / 2, c.y - h / 2 + h * 0.12f), Size(width, h), CornerRadius(h * 0.42f))
        drawRoundRect(Color(0xFF9FD8CF), Offset(c.x - width / 2, c.y - h / 2), Size(width, h), CornerRadius(h * 0.42f))
        drawRoundRect(Color.White.copy(alpha = 0.45f), Offset(c.x - width * 0.32f, c.y - h * 0.3f), Size(width * 0.38f, h * 0.16f), CornerRadius(h * 0.08f))
    }
}


/** [painter] drawn [s] px wide centred on [c], turned by [deg], in [color]. */
private fun DrawScope.icon(painter: Painter, c: Offset, s: Float, color: Color, deg: Float = 0f, alpha: Float = 1f) {
    rotate(deg, c) {
        translate(c.x - s / 2, c.y - s / 2) {
            with(painter) { draw(Size(s, s), alpha = alpha, colorFilter = ColorFilter.tint(color)) }
        }
    }
}

/**
 * One hand is enough: drops wet the hand under the tap, the soap touches it, the hand turns a
 * little left and right while foam grows around it, drops rinse the foam away, then ✓.
 */
private fun DrawScope.wash(p: Float, icons: WashIcons) {
    val w = size.width
    val h = size.height
    // Sink below, tap above.
    drawArc(Line, 0f, 180f, false, at(0.14f, 0.62f), Size(w * 0.72f, h * 0.3f), style = Stroke(w * 0.025f))
    drawLine(Metal, at(0.7f, 0.09f), at(0.5f, 0.09f), w * 0.045f, StrokeCap.Round)
    drawLine(Metal, at(0.5f, 0.09f), at(0.5f, 0.18f), w * 0.045f, StrokeCap.Round)
    // Drops: wetting first, rinsing at the end.
    val wet = seg(p, 0.0f, 0.03f) * (1 - seg(p, 0.13f, 0.16f))
    val rinse = seg(p, 0.64f, 0.67f) * (1 - seg(p, 0.8f, 0.83f))
    val flow = maxOf(wet, rinse)
    if (flow > 0f) {
        for (i in 0..2) {
            val y = 0.22f + ((p * 7 + i / 3f) % 1f) * 0.22f
            icon(icons.drop, at(0.5f + (i - 1) * 0.05f, y), w * 0.09f, Water, alpha = flow)
        }
    }
    // The hand: rubbing turns it a little left and right.
    val rubbing = p in 0.3f..0.64f
    val turn = if (rubbing) sin((p - 0.3f) * 34f) * 9f else 0f
    val handC = at(0.48f, 0.58f)
    icon(icons.hand, handC, w * 0.46f, Skin, deg = turn)
    // The soap comes over, touches the hand, goes back.
    val touch = sin(seg(p, 0.15f, 0.32f) * PI.toFloat())
    soapBar(Offset(w * (0.84f - 0.16f * touch), h * (0.7f - 0.08f * touch)), w * 0.2f, deg = -20f * touch)
    // Foam grows around the hand, rinses away.
    val foam = seg(p, 0.28f, 0.6f) * (1 - seg(p, 0.66f, 0.8f))
    if (foam > 0f) {
        for ((x, y, r) in listOf(Triple(0.34f, 0.46f, 0.04f), Triple(0.44f, 0.4f, 0.05f), Triple(0.56f, 0.43f, 0.045f), Triple(0.64f, 0.52f, 0.035f), Triple(0.38f, 0.62f, 0.03f), Triple(0.6f, 0.66f, 0.035f), Triple(0.5f, 0.36f, 0.03f))) {
            drawCircle(Foam.copy(alpha = 0.92f), w * r * foam, at(x, y))
        }
    }
    doneCheck(p, 0.86f)
}

private val MATH_EXAMPLES = listOf("7 + 5" to "12", "23 + 48" to "71", "17 × 6" to "102", "36 × 14" to "504", "217 × 38" to "8246")

/** "23 + 48 = ?" (by level), the answer tapped in on a keypad, then ✓. */
private fun DrawScope.math(p: Float, tm: TextMeasurer, level: Int) {
    val w = size.width
    val h = size.height
    val (q, a) = MATH_EXAMPLES[level.coerceIn(0, MATH_EXAMPLES.size - 1)]
    val typing = seg(p, 0.22f, 0.56f)
    val typed = a.take(floor(typing * a.length + 0.001f).toInt())
    drawRoundRect(Color(0xFF26335F), at(0.08f, 0.07f), Size(w * 0.84f, h * 0.22f), CornerRadius(w * 0.05f))
    val text = "$q = ${typed.ifEmpty { "?" }}"
    val base = w * 0.1f
    val fit = tm.measure(text, TextStyle(fontSize = base.toSp(), fontWeight = FontWeight.Bold)).size.width
    label(tm, text, at(0.5f, 0.18f), if (fit > w * 0.76f) base * w * 0.76f / fit else base)
    // Keypad: the key being "pressed" lights up.
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "OK")
    val pressed: String? = a.indices.firstOrNull { i -> abs(p - (0.22f + (i + 0.5f) * 0.34f / a.length)) < 0.03f }?.let { a[it].toString() }
        ?: if (abs(p - 0.62f) < 0.03f) "OK" else null
    val kw = w * 0.24f
    val kh = h * 0.12f
    for ((i, k) in keys.withIndex()) {
        val x = w * 0.12f + (i % 3) * (kw + w * 0.04f)
        val y = h * 0.36f + (i / 3) * (kh + h * 0.03f)
        val on = k == pressed
        drawRoundRect(if (on) Peach else Color(0xFF2B3866), Offset(x, y), Size(kw, kh), CornerRadius(kh * 0.3f))
        label(tm, k, Offset(x + kw / 2, y + kh / 2), kh * 0.48f, if (on) Ink else Color.White.copy(alpha = 0.85f), bold = on)
    }
    doneCheck(p, 0.68f)
}

/** The phone moves to a toothpaste box, a scan line sweeps the barcode, then ✓. */
private fun DrawScope.scan(p: Float) {
    val w = size.width
    val h = size.height
    // The box, with its barcode.
    drawRoundRect(Color(0xFFE9F1F7), at(0.54f, 0.26f), Size(w * 0.36f, h * 0.5f), CornerRadius(w * 0.03f))
    drawRect(Water, at(0.54f, 0.3f), Size(w * 0.36f, h * 0.08f))
    val bars = listOf(2, 1, 3, 1, 1, 2, 3, 1, 2, 1, 1, 3, 2, 1)
    var x = w * 0.6f
    val unit = w * 0.24f / bars.sum()
    for ((i, b) in bars.withIndex()) {
        if (i % 2 == 0) drawRect(Ink, Offset(x, h * 0.46f), Size(unit * b, h * 0.2f))
        x += unit * b
    }
    // The phone comes over.
    val m = ease(seg(p, 0.0f, 0.35f))
    val px = w * (0.05f + 0.22f * m)
    phone(Offset(px, h * 0.3f), w * 0.2f, h * 0.4f, lens = false)
    // Its view, and the scan line sweeping the code.
    val scanning = seg(p, 0.38f, 0.42f) * (1 - seg(p, 0.74f, 0.78f))
    if (scanning > 0f) {
        val cone = Path().apply { moveTo(px + w * 0.2f, h * 0.42f); lineTo(w * 0.6f, h * 0.44f); lineTo(w * 0.6f, h * 0.68f); lineTo(px + w * 0.2f, h * 0.58f); close() }
        drawPath(cone, Peach.copy(alpha = 0.12f * scanning))
        val y = h * (0.45f + 0.22f * ((p - 0.4f) / 0.15f).let { (it % 2f).let { v -> if (v > 1f) 2f - v else v } }.coerceIn(0f, 1f))
        drawLine(Peach.copy(alpha = scanning), Offset(w * 0.57f, y), Offset(w * 0.87f, y), w * 0.012f, StrokeCap.Round)
    }
    doneCheck(p, 0.78f)
}

/** Bubo climbs the stairs and comes back down; ↑/↓ and a step counter. */
private fun DrawScope.stairs(p: Float, tm: TextMeasurer, total: Int) {
    val w = size.width
    val h = size.height
    val n = 5
    val sw = w * 0.15f
    val sh = h * 0.1f
    val baseY = h * 0.9f
    val path = Path().apply {
        moveTo(w * 0.06f, baseY)
        for (i in 0 until n) {
            lineTo(w * 0.06f + i * sw, baseY - (i + 1) * sh)
            lineTo(w * 0.06f + (i + 1) * sw, baseY - (i + 1) * sh)
        }
        lineTo(w * 0.06f + n * sw, baseY)
        close()
    }
    drawPath(path, Color(0xFF2B3866))
    for (i in 0 until n) drawLine(Line, Offset(w * 0.06f + i * sw, baseY - (i + 1) * sh), Offset(w * 0.06f + (i + 1) * sw, baseY - (i + 1) * sh), w * 0.012f)
    val up = p < 0.5f
    val pos = if (up) seg(p, 0.02f, 0.46f) * (n - 1) else (1 - seg(p, 0.54f, 0.98f)) * (n - 1)
    val i = floor(pos)
    val frac = pos - i
    val hop = sin(frac * PI.toFloat()) * h * 0.05f
    val stepTop = baseY - (pos + 1) * sh
    val s = w * 0.26f
    buboAt(w * 0.06f + pos * sw + sw / 2, stepTop - s * 0.36f - hop, s, BuboMood.HAPPY, p)
    // Arrow and counter.
    label(tm, if (up) "↑" else "↓", at(0.14f, 0.16f), w * 0.14f, Peach)
    val done = if (up) (seg(p, 0.02f, 0.46f) * total / 2).toInt() else total / 2 + (seg(p, 0.54f, 0.98f) * (total - total / 2)).toInt()
    label(tm, "$done / $total", at(0.76f, 0.14f), w * 0.09f)
}

private val Athlete = Color(0xFF3B5BA3)
private val AthleteDark = Color(0xFF263E78)
private val Shorts = Color(0xFFD98E66)

/** Elbow of a 2-bone arm from [s] (shoulder) to [wr] (wrist) with bones [u] and [f], bending towards smaller x. */
private fun elbow(s: Offset, wr: Offset, u: Float, f: Float): Offset {
    val dx = wr.x - s.x
    val dy = wr.y - s.y
    val d = kotlin.math.sqrt(dx * dx + dy * dy).coerceIn(1e-3f, u + f - 1e-3f)
    val a = (u * u - f * f + d * d) / (2 * d)
    val k = kotlin.math.sqrt((u * u - a * a).coerceAtLeast(0f))
    val px = s.x + a * dx / d
    val py = s.y + a * dy / d
    val e1 = Offset(px - k * dy / d, py + k * dx / d)
    val e2 = Offset(px + k * dy / d, py - k * dx / d)
    return if (e1.x < e2.x) e1 else e2
}

/**
 * Side view of an athlete doing push-ups (~1.6 s per rep, eased): high plank with straight arms,
 * the body pivots around the toes as one straight line, elbows bend back towards the body,
 * chest close to the floor, push back up. The arms are a 2-bone chain with the wrists fixed
 * on the floor, so they bend rather than stretch. The phone stands in front of him, its back
 * camera on him, with the rep counter and a beep on each rep.
 */
private fun DrawScope.pushups(p: Float, tm: TextMeasurer, target: Int?) {
    val w = size.width
    val h = size.height
    val floorY = h * 0.84f
    drawLine(Line, Offset(w * 0.03f, floorY), Offset(w * 0.97f, floorY), w * 0.012f, StrokeCap.Round)

    val reps = 3
    val phase = (p * reps) % 1f
    val down = (1 - kotlin.math.cos(phase * 2 * PI.toFloat())) / 2 // 0 = top, 1 = bottom, eased both ways

    // Proportions (w units): toes→shoulders, upper arm, forearm.
    val body = w * 0.5f
    val upper = w * 0.125f
    val fore = w * 0.115f
    val toes = Offset(w * 0.1f, floorY - w * 0.012f)
    val topH = (upper + fore) * 0.985f
    val bottomH = w * 0.075f
    val thetaTop = kotlin.math.asin(topH / body)
    val thetaBottom = kotlin.math.asin(bottomH / body)
    val theta = thetaTop + (thetaBottom - thetaTop) * down
    val dir = Offset(kotlin.math.cos(theta), -kotlin.math.sin(theta))
    val up = Offset(-kotlin.math.sin(theta), -kotlin.math.cos(theta)) // away from the floor
    fun along(s: Float) = toes + dir * (body * s)
    val shoulder = along(1f)
    val wrist = Offset(toes.x + body * kotlin.math.cos(thetaTop) + w * 0.01f, floorY - w * 0.012f)
    val elb = elbow(shoulder, wrist, upper, fore)

    // Far arm first (darker), a touch behind.
    val back = Offset(w * 0.012f, -w * 0.008f)
    val farElbow = elbow(shoulder + back, wrist + back, upper, fore)
    drawLine(AthleteDark, shoulder + back, farElbow, w * 0.045f, StrokeCap.Round)
    drawLine(AthleteDark, farElbow, wrist + back, w * 0.036f, StrokeCap.Round)

    // Legs: calves then thighs, thicker towards the hips; toes on the floor.
    drawLine(Athlete, toes, along(0.27f), w * 0.04f, StrokeCap.Round)
    drawLine(Athlete, along(0.27f), along(0.5f), w * 0.058f, StrokeCap.Round)
    drawLine(AthleteDark, toes, toes + Offset(w * 0.025f, w * 0.008f), w * 0.026f, StrokeCap.Round)
    // Shorts on the hips.
    drawLine(Shorts, along(0.43f), along(0.56f), w * 0.07f, StrokeCap.Round)
    // Torso: a straight back, the chest broader towards the shoulders.
    val torso = Path().apply {
        val hipBack = along(0.55f) + up * (w * 0.03f)
        val shBack = along(0.98f) + up * (w * 0.035f)
        val shChest = along(0.98f) - up * (w * 0.035f)
        val chest = along(0.86f) - up * (w * 0.062f)
        val hipChest = along(0.55f) - up * (w * 0.03f)
        moveTo(hipBack.x, hipBack.y)
        lineTo(shBack.x, shBack.y)
        quadraticTo(shChest.x + dir.x * w * 0.03f, shChest.y + dir.y * w * 0.03f, shChest.x, shChest.y)
        quadraticTo(chest.x, chest.y, (chest.x + hipChest.x) / 2, (chest.y + hipChest.y) / 2 - up.y * 0f)
        lineTo(hipChest.x, hipChest.y)
        close()
    }
    drawPath(torso, Brush.linearGradient(listOf(Athlete, AthleteDark), start = along(0.7f) + up * (w * 0.04f), end = along(0.7f) - up * (w * 0.06f)))
    // Soft highlight along the back.
    drawLine(Peach.copy(alpha = 0.45f), along(0.56f) + up * (w * 0.028f), along(0.96f) + up * (w * 0.033f), w * 0.01f, StrokeCap.Round)
    // Neck and head, neutral (in line with the body).
    val neck = along(1.04f) + up * (w * 0.012f)
    drawLine(Athlete, shoulder, neck, w * 0.035f, StrokeCap.Round)
    val head = along(1.13f) + up * (w * 0.018f)
    drawCircle(Athlete, w * 0.048f, head)
    drawCircle(Peach.copy(alpha = 0.35f), w * 0.048f, head, style = Stroke(w * 0.008f))
    // Near arm: defined upper arm and forearm, hand flat on the floor under the shoulder.
    drawLine(Athlete, shoulder, elb, w * 0.05f, StrokeCap.Round)
    drawLine(Athlete, elb, wrist, w * 0.04f, StrokeCap.Round)
    drawLine(Peach.copy(alpha = 0.35f), shoulder + up * (w * 0.02f), elb + up * (w * 0.016f), w * 0.008f, StrokeCap.Round)
    drawOval(AthleteDark, Offset(wrist.x - w * 0.006f, floorY - w * 0.022f), Size(w * 0.05f, w * 0.022f))

    // The phone stands in front of him, its back camera on him.
    rotate(8f, at(0.88f, 0.84f)) {
        phone(at(0.84f, 0.5f), w * 0.09f, h * 0.32f, lens = false)
        drawCircle(Peach, w * 0.016f, at(0.85f, 0.56f))
    }
    drawLine(Metal, at(0.95f, 0.6f), at(0.99f, 0.84f), w * 0.014f, StrokeCap.Round)

    // Counter: a rep counts as the arms straighten again, with a beep.
    val count = (floor(p * reps).toInt() + if (phase >= 0.85f) 1 else 0).coerceIn(0, reps)
    label(tm, if (target != null) "$count / $target" else "$count", at(0.42f, 0.17f), w * 0.12f, Peach)
    val beep = if (phase >= 0.85f) 1f - (phase - 0.85f) / 0.15f else 0f
    val spk = at(0.72f, 0.17f)
    drawRect(Metal, Offset(spk.x - w * 0.04f, spk.y - h * 0.025f), Size(w * 0.03f, h * 0.05f))
    val horn = Path().apply { moveTo(spk.x - w * 0.01f, spk.y - h * 0.025f); lineTo(spk.x + w * 0.03f, spk.y - h * 0.06f); lineTo(spk.x + w * 0.03f, spk.y + h * 0.06f); lineTo(spk.x - w * 0.01f, spk.y + h * 0.025f); close() }
    drawPath(horn, Metal)
    for (k in 1..2) drawArc(Peach.copy(alpha = 0.25f + 0.75f * beep), -40f, 80f, false, Offset(spk.x + w * (0.02f + 0.03f * k) - w * 0.05f * k, spk.y - w * 0.05f * k), Size(w * 0.1f * k, w * 0.1f * k), style = Stroke(w * 0.014f, cap = StrokeCap.Round))
}

/**
 * Side view of an athlete doing squats (~1.6 s per rep, eased), facing the phone: feet flat,
 * hips go back and down, knees forward, the back leans a little and the arms reach forward
 * for balance, then stand up straight. Legs are 2-bone chains with the ankles fixed. The rep
 * counts as he stands up again, with a beep, like push-ups.
 */
private fun DrawScope.squats(p: Float, tm: TextMeasurer, target: Int?) {
    val w = size.width
    val h = size.height
    val floorY = h * 0.86f
    drawLine(Line, Offset(w * 0.03f, floorY), Offset(w * 0.97f, floorY), w * 0.012f, StrokeCap.Round)

    val reps = 3
    val phase = (p * reps) % 1f
    val down = (1 - kotlin.math.cos(phase * 2 * PI.toFloat())) / 2 // 0 = standing, 1 = bottom

    val thigh = h * 0.2f
    val shin = h * 0.2f
    val torsoLen = h * 0.24f
    val ankle = Offset(w * 0.42f, floorY - h * 0.02f)
    val standHip = Offset(ankle.x - w * 0.01f, ankle.y - (thigh + shin) * 0.985f)
    val lowHip = Offset(ankle.x - w * 0.17f, ankle.y - shin * 0.95f)
    val hip = standHip + (lowHip - standHip) * down
    // Knees bend forward (towards the phone): the arm helper mirrored.
    fun knee(hp: Offset, an: Offset): Offset {
        val m = elbow(Offset(-hp.x, hp.y), Offset(-an.x, an.y), thigh, shin)
        return Offset(-m.x, m.y)
    }
    val lean = (0.05f + 0.6f * down) // radians forward
    val shoulder = hip + Offset(kotlin.math.sin(lean), -kotlin.math.cos(lean)) * torsoLen
    val head = hip + Offset(kotlin.math.sin(lean), -kotlin.math.cos(lean)) * (torsoLen + h * 0.08f)
    val armAngle = 1.35f * down + 0.1f // from hanging down to reaching forward
    val hand = shoulder + Offset(kotlin.math.sin(armAngle), kotlin.math.cos(armAngle)) * (h * 0.2f)

    // Far leg and arm first (darker), a touch behind.
    val back = Offset(-w * 0.012f, -w * 0.006f)
    val farKnee = knee(hip + back, ankle + back)
    drawLine(AthleteDark, hip + back, farKnee, w * 0.055f, StrokeCap.Round)
    drawLine(AthleteDark, farKnee, ankle + back, w * 0.042f, StrokeCap.Round)
    drawLine(AthleteDark, shoulder + back, hand + back, w * 0.036f, StrokeCap.Round)
    // Near leg, foot flat on the floor.
    val k = knee(hip, ankle)
    drawLine(Athlete, hip, k, w * 0.06f, StrokeCap.Round)
    drawLine(Athlete, k, ankle, w * 0.045f, StrokeCap.Round)
    drawLine(AthleteDark, ankle, ankle + Offset(w * 0.06f, 0f), w * 0.03f, StrokeCap.Round)
    // Shorts, torso, head.
    drawLine(Shorts, hip, hip + (k - hip) * 0.35f, w * 0.07f, StrokeCap.Round)
    drawLine(Athlete, hip, shoulder, w * 0.085f, StrokeCap.Round)
    drawLine(Peach.copy(alpha = 0.45f), hip + Offset(-w * 0.03f, 0f), shoulder + Offset(-w * 0.03f, 0f), w * 0.01f, StrokeCap.Round)
    drawCircle(Athlete, w * 0.048f, head)
    drawCircle(Peach.copy(alpha = 0.35f), w * 0.048f, head, style = Stroke(w * 0.008f))
    // Near arm.
    drawLine(Athlete, shoulder, hand, w * 0.042f, StrokeCap.Round)

    // The phone stands on the floor in front of him, its back camera on him.
    rotate(8f, at(0.88f, 0.86f)) {
        phone(at(0.84f, 0.52f), w * 0.09f, h * 0.32f, lens = false)
        drawCircle(Peach, w * 0.016f, at(0.85f, 0.58f))
    }
    drawLine(Metal, at(0.95f, 0.62f), at(0.99f, 0.86f), w * 0.014f, StrokeCap.Round)

    // Counter: a rep counts as he stands up again, with a beep.
    val count = (floor(p * reps).toInt() + if (phase >= 0.85f) 1 else 0).coerceIn(0, reps)
    label(tm, if (target != null) "$count / $target" else "$count", at(0.7f, 0.14f), w * 0.12f, Peach)
}

/** A glass in a photo frame, 📸, Bubo drinks (the level drops), 📸 again, ✓: any amount counts. */
private fun DrawScope.water(p: Float) {
    val w = size.width
    val h = size.height
    val tilt = 24f * ease(seg(p, 0.28f, 0.4f)) * (1 - ease(seg(p, 0.52f, 0.62f)))
    val level = 0.72f - 0.3f * seg(p, 0.34f, 0.54f)
    val top = h * 0.3f
    val bottom = h * 0.78f
    val glass = Path().apply {
        moveTo(w * 0.24f, top); lineTo(w * 0.52f, top); lineTo(w * 0.49f, bottom); lineTo(w * 0.27f, bottom); close()
    }
    rotate(tilt, at(0.38f, 0.78f)) {
        clipPath(glass) { drawRect(Water.copy(alpha = 0.85f), Offset(0f, bottom - (bottom - top) * level), Size(w, h)) }
        drawPath(glass, Color.White.copy(alpha = 0.85f), style = Stroke(w * 0.018f))
    }
    buboAt(w * 0.74f, h * 0.6f, w * 0.36f, if (p in 0.3f..0.56f) BuboMood.CHEERING else BuboMood.HAPPY, p)
    // Photo frame and flash, twice.
    for (shot in listOf(0.16f, 0.7f)) {
        val frame = seg(p, shot - 0.1f, shot - 0.05f) * (1 - seg(p, shot + 0.08f, shot + 0.12f))
        if (frame <= 0f) continue
        val c = Peach.copy(alpha = frame)
        val l = w * 0.16f
        val t = h * 0.24f
        val r = w * 0.6f
        val b = h * 0.84f
        val k = w * 0.07f
        val st = w * 0.016f
        for ((cx, cy, dx, dy) in listOf(listOf(l, t, 1f, 1f), listOf(r, t, -1f, 1f), listOf(l, b, 1f, -1f), listOf(r, b, -1f, -1f))) {
            drawLine(c, Offset(cx, cy), Offset(cx + dx * k, cy), st, StrokeCap.Round)
            drawLine(c, Offset(cx, cy), Offset(cx, cy + dy * k), st, StrokeCap.Round)
        }
        // A small camera glyph.
        val cam = at(0.2f, 0.12f)
        drawRoundRect(c, Offset(cam.x - w * 0.06f, cam.y - h * 0.035f), Size(w * 0.12f, h * 0.075f), CornerRadius(w * 0.015f))
        drawCircle(Panel, w * 0.022f, cam)
        val flash = (1 - abs(p - shot) / 0.035f).coerceIn(0f, 1f)
        if (flash > 0f) drawRoundRect(Color.White.copy(alpha = 0.6f * flash), cornerRadius = CornerRadius(w * 0.12f))
    }
    doneCheck(p, 0.84f)
}

/** The light turns on, then Bubo says the promise: speech bubble and mic waves. */
private fun DrawScope.promise(p: Float) {
    val w = size.width
    val h = size.height
    val on = ease(seg(p, 0.16f, 0.28f))
    // The room brightens around the bulb.
    drawRoundRect(Brush.radialGradient(listOf(Bulb.copy(alpha = 0.35f * on), Color.Transparent), center = at(0.5f, 0.18f), radius = w * 0.75f), cornerRadius = CornerRadius(w * 0.12f))
    drawLine(Metal, at(0.5f, 0f), at(0.5f, 0.1f), w * 0.012f)
    drawCircle(androidx.compose.ui.graphics.lerp(Color(0xFF59607A), Bulb, on), w * 0.07f, at(0.5f, 0.17f))
    if (on > 0f) for (k in 0 until 6) {
        val a = (k * 60f + 30f) * PI.toFloat() / 180f
        val c = at(0.5f, 0.17f)
        drawLine(Bulb.copy(alpha = on), c + Offset(kotlin.math.cos(a), kotlin.math.sin(a)) * (w * 0.1f), c + Offset(kotlin.math.cos(a), kotlin.math.sin(a)) * (w * 0.14f), w * 0.014f, StrokeCap.Round)
    }
    buboAt(w * 0.36f, h * 0.66f, w * 0.42f, if (on < 0.5f) BuboMood.SLEEPY else BuboMood.HAPPY, p)
    // Speech bubble with the words appearing.
    val talk = seg(p, 0.4f, 0.46f)
    if (talk > 0f) {
        val bx = w * 0.56f
        val by = h * 0.36f
        drawRoundRect(Color.White.copy(alpha = 0.92f * talk), Offset(bx, by), Size(w * 0.36f, h * 0.2f), CornerRadius(w * 0.05f))
        val tail = Path().apply { moveTo(bx + w * 0.04f, by + h * 0.18f); lineTo(bx - w * 0.04f, by + h * 0.27f); lineTo(bx + w * 0.11f, by + h * 0.2f); close() }
        drawPath(tail, Color.White.copy(alpha = 0.92f * talk))
        val words = seg(p, 0.46f, 0.8f)
        for (line in 0..2) {
            val len = (words * 3 - line).coerceIn(0f, 1f) * (if (line == 2) 0.16f else 0.26f)
            if (len > 0f) drawLine(Ink.copy(alpha = 0.7f), Offset(bx + w * 0.05f, by + h * (0.05f + line * 0.055f)), Offset(bx + w * (0.05f + len), by + h * (0.05f + line * 0.055f)), w * 0.02f, StrokeCap.Round)
        }
        // Mic waves from Bubo's mouth.
        val mouth = at(0.48f, 0.68f)
        for (k in 1..3) {
            val pulse = ((p * 6 - k * 0.25f) % 1f + 1f) % 1f
            drawArc(Peach.copy(alpha = talk * (1 - pulse) * (if (p < 0.9f) 1f else 0f)), -45f, 90f, false, Offset(mouth.x - w * 0.03f * k, mouth.y - w * 0.03f * k), Size(w * 0.06f * k, w * 0.06f * k), style = Stroke(w * 0.012f, cap = StrokeCap.Round))
        }
    }
    doneCheck(p, 0.9f, at(0.78f, 0.78f), w * 0.11f)
}

/** The door opens, Bubo walks out, a ring fills to 50 m. */
private fun DrawScope.runStart(p: Float, tm: TextMeasurer) {
    val w = size.width
    val h = size.height
    val ground = h * 0.86f
    drawLine(Line, Offset(w * 0.04f, ground), Offset(w * 0.96f, ground), w * 0.015f, StrokeCap.Round)
    // Door frame and the door swinging open.
    drawRect(Metal, at(0.08f, 0.36f), Size(w * 0.24f, ground - h * 0.36f), style = Stroke(w * 0.016f))
    val open = ease(seg(p, 0.02f, 0.18f))
    drawRect(Color(0xFF0E1530), at(0.09f, 0.37f), Size(w * 0.22f, ground - h * 0.37f))
    drawRect(Color(0xFFB8826A), at(0.09f, 0.37f), Size(w * 0.22f * (1 - 0.8f * open), ground - h * 0.37f))
    // Bubo walks out.
    val walk = seg(p, 0.2f, 0.82f)
    val s = w * 0.3f
    val bob = abs(sin(p * 30f)) * h * 0.02f * (if (walk in 0.01f..0.99f) 1f else 0f)
    buboAt(w * (0.2f + 0.42f * walk), ground - s * 0.38f - bob, s, if (p > 0.84f) BuboMood.CHEERING else BuboMood.HAPPY, p)
    // Distance ring.
    val c = at(0.78f, 0.24f)
    val r = w * 0.13f
    drawCircle(Line, r, c, style = Stroke(w * 0.03f))
    drawArc(Peach, -90f, 360f * walk, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(w * 0.03f, cap = StrokeCap.Round))
    label(tm, "${(50 * walk).toInt()} m", c, w * 0.065f)
    doneCheck(p, 0.86f, at(0.78f, 0.6f), w * 0.1f)
}

/** Every demo side by side, still and with settings, for review. */
@Preview(widthDp = 760, heightDp = 420, backgroundColor = 0xFF0B1026, showBackground = true)
@Composable
private fun ChallengeDemosPreview() {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (row in DemoKind.entries.chunked(4)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { k -> ChallengeDemo(k.type, 150.dp, animate = false, amount = if (k == DemoKind.PUSHUPS || k == DemoKind.SQUATS) 10 else null) }
            }
        }
    }
}
