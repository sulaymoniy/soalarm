package com.sulaymoniy.soalarm.ring

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Fog comes back this long after the last wipe. */
private const val FOG_RETURN_AFTER_MS = 10_000L
private const val FOG_RETURN_DURATION_MS = 4_000L

/**
 * Like a steamy bathroom mirror: the [time] sits behind fog until the user wipes it with a
 * finger, which leaves a clear trail. ~10 s after the last wipe the fog slowly returns.
 * Only this composable is fogged; nothing around it is covered or delayed. With
 * [reduceMotion] the fog returns at once instead of fading in.
 */
@Composable
fun FoggedTime(timeText: String, fogged: Boolean, reduceMotion: Boolean, content: @Composable () -> Unit) {
    if (!fogged) {
        content()
        return
    }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var lastWipeAt by remember { mutableLongStateOf(0L) }
    var regain by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(lastWipeAt) {
        if (lastWipeAt == 0L) return@LaunchedEffect
        regain = 0f
        delay(FOG_RETURN_AFTER_MS)
        if (!reduceMotion) {
            val start = SystemClock.elapsedRealtime()
            while (regain < 1f) {
                regain = ((SystemClock.elapsedRealtime() - start) / FOG_RETURN_DURATION_MS.toFloat()).coerceIn(0f, 1f)
                delay(50)
            }
        }
        strokes.clear()
        regain = 0f
    }

    Box(
        Modifier.semantics(mergeDescendants = true) {
            contentDescription = "Time $timeText, behind fog. Wipe it with a finger to see it."
        },
    ) {
        Box(Modifier.padding(horizontal = 8.dp)) { content() }
        Canvas(
            Modifier
                .matchParentSize()
                .clearAndSetSemantics { }
                // Offscreen so the wipe can cut through the fog layer only.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { current = listOf(it) },
                        onDrag = { change, _ ->
                            current = current + change.position
                            lastWipeAt = SystemClock.elapsedRealtime()
                        },
                        onDragEnd = {
                            strokes += current
                            current = emptyList()
                        },
                        onDragCancel = {
                            strokes += current
                            current = emptyList()
                        },
                    )
                },
        ) {
            // The fog itself: a pale, slightly uneven film.
            drawRect(Brush.verticalGradient(listOf(Color(0xF2E9F1F5), Color(0xF5DDE8EE))))
            val drop = Color(0x33FFFFFF)
            for (i in 0 until 18) {
                val x = size.width * ((i * 37 % 100) / 100f)
                val y = size.height * ((i * 61 % 100) / 100f)
                drawCircle(drop, radius = 2.5.dp.toPx() + (i % 3).dp.toPx(), center = Offset(x, y))
            }
            val width = 34.dp.toPx()
            val clearAlpha = 1f - regain
            (strokes + listOf(current)).forEach { points ->
                if (points.isEmpty()) return@forEach
                val path = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    points.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(
                    path,
                    Color.Black.copy(alpha = clearAlpha),
                    style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    blendMode = BlendMode.DstOut,
                )
                if (points.size == 1) {
                    drawCircle(Color.Black.copy(alpha = clearAlpha), radius = width / 2, center = points.first(), blendMode = BlendMode.DstOut)
                }
            }
        }
    }
}
