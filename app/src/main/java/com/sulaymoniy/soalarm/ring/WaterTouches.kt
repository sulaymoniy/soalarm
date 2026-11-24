package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion

/*
 * Lightweight water decorations for the challenge screens. They only draw on the UI layer:
 * nothing here touches camera frames or sensor data, so challenge accuracy is unchanged.
 * With "Remove animations" they show the same information without moving.
 */

private val Water = Color(0xFF9FB4E8) // silver-blue water on the pre-dawn theme

/**
 * Hand washing: foam bubbles collect along the screen edges (a thin band only, so the
 * camera view stays clear) as washing is detected, and slide off while the hand is away/rinsing.
 */
@Composable
fun FoamEdges(amount: Float, rinsing: Boolean) {
    val reduce = rememberReduceMotion()
    val shown by animateFloatAsState(amount, if (reduce) snap() else tween(600), label = "foam")
    val slide by animateFloatAsState(if (rinsing) 1f else 0f, if (reduce) snap() else tween(900), label = "slide")
    Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        val band = 22.dp.toPx()
        val count = (48 * shown).toInt()
        val drop = slide * size.height * 0.35f
        val alpha = 0.85f * (1f - slide * 0.8f)
        for (i in 0 until count) {
            val r = band * (0.25f + 0.3f * ((i * 53 % 10) / 10f))
            val along = ((i * 37) % 100) / 100f
            val c = when (i % 3) {
                0 -> Offset(r, size.height * along)
                1 -> Offset(size.width - r, size.height * along)
                else -> Offset(size.width * along, size.height - r)
            }
            val center = c + Offset(0f, drop)
            drawCircle(Color.White.copy(alpha = alpha * 0.7f), radius = r, center = center)
            drawCircle(Color.White.copy(alpha = alpha), radius = r, center = center, style = Stroke(1.5f))
        }
    }
}

/** Water glass: a small glass that empties in step with the three stages. */
@Composable
fun EmptyingGlass(stagesDone: Int) {
    val reduce = rememberReduceMotion()
    val target = when (stagesDone) {
        0 -> 0.9f
        1 -> 0.5f
        2 -> 0.15f
        else -> 0f
    }
    val level by animateFloatAsState(target, if (reduce) snap() else tween(700), label = "glass")
    Canvas(
        Modifier
            .size(width = 44.dp, height = 60.dp)
            .semantics { contentDescription = str(R.string.glass_x_percent_full, (level * 100).toInt()) },
    ) {
        val top = size.width * 0.1f
        val glass = Path().apply {
            moveTo(top, 0f)
            lineTo(size.width - top, 0f)
            lineTo(size.width * 0.8f, size.height)
            lineTo(size.width * 0.2f, size.height)
            close()
        }
        val waterTop = size.height * (1f - level)
        val inset = (size.width * 0.1f) * (waterTop / size.height)
        if (level > 0f) {
            drawPath(
                Path().apply {
                    moveTo(top + inset, waterTop)
                    lineTo(size.width - top - inset, waterTop)
                    lineTo(size.width * 0.8f, size.height)
                    lineTo(size.width * 0.2f, size.height)
                    close()
                },
                Water.copy(alpha = 0.8f),
            )
        }
        drawPath(glass, Color.White, style = Stroke(3f))
    }
}

/** Push-ups: every rep drops a drop into a jar; a full jar means done. */
@Composable
fun DropJar(count: Int, target: Int) {
    val reduce = rememberReduceMotion()
    val level by animateFloatAsState((count / target.toFloat()).coerceIn(0f, 1f), if (reduce) snap() else tween(500), label = "jar")
    val fall = remember { Animatable(1f) }
    LaunchedEffect(count) {
        if (count > 0 && !reduce) {
            fall.snapTo(0f)
            fall.animateTo(1f, tween(450))
        }
    }
    Canvas(
        Modifier
            .size(width = 56.dp, height = 76.dp)
            .semantics { contentDescription = str(R.string.jar_x_of_x_drops, count, target) },
    ) {
        val jarTop = size.height * 0.2f
        val jar = Size(size.width * 0.8f, size.height - jarTop)
        val jarLeft = size.width * 0.1f
        val waterH = jar.height * level
        drawRoundRect(Water.copy(alpha = 0.85f), Offset(jarLeft, size.height - waterH), Size(jar.width, waterH), CornerRadius(8f))
        drawRoundRect(Color.White, Offset(jarLeft, jarTop), jar, CornerRadius(10f), style = Stroke(3f))
        if (fall.value < 1f) {
            val y = size.height * 0.05f + (size.height - waterH - size.height * 0.05f) * fall.value
            drawCircle(Water, radius = size.width * 0.07f, center = Offset(size.width / 2, y))
        }
    }
}

/** Stairs: a column of water that rises on the way up and falls on the way down. */
@Composable
fun WaterColumn(level: Float) {
    val reduce = rememberReduceMotion()
    val shown by animateFloatAsState(level.coerceIn(0f, 1f), if (reduce) snap() else tween(400), label = "column")
    Canvas(
        Modifier
            .size(width = 30.dp, height = 150.dp)
            .semantics { contentDescription = str(R.string.water_level_x_percent, (shown * 100).toInt()) },
    ) {
        val r = CornerRadius(size.width / 2)
        drawRoundRect(Color.White.copy(alpha = 0.15f), cornerRadius = r)
        val h = size.height * shown
        drawRoundRect(Water, Offset(0f, size.height - h), Size(size.width, h), r)
        drawRoundRect(Color.White.copy(alpha = 0.6f), cornerRadius = r, style = Stroke(2f))
    }
}

/** Math and promise: very faint ripples behind the text. Static with "Remove animations". */
@Composable
fun SubtleRipples(modifier: Modifier = Modifier) {
    val reduce = rememberReduceMotion()
    val color = MaterialTheme.colorScheme.primary
    val phase = if (reduce) {
        0.35f
    } else {
        val t = rememberInfiniteTransition(label = "ripples")
        val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart), label = "p")
        p
    }
    Canvas(modifier.fillMaxSize().clearAndSetSemantics { }) {
        val center = Offset(size.width / 2, size.height * 0.45f)
        val max = size.maxDimension * 0.7f
        for (k in 0 until 3) {
            val p = (phase + k / 3f) % 1f
            drawCircle(color.copy(alpha = 0.07f * (1f - p)), radius = max * p, center = center, style = Stroke(2.dp.toPx()))
        }
    }
}
