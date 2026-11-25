package com.sulaymoniy.soalarm.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---- Shared elements ----

val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalSharedAnim = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Makes the shared-transition scopes available to the screens below. */
@Composable
fun ProvideShared(shared: SharedTransitionScope, anim: AnimatedVisibilityScope, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalSharedScope provides shared, LocalSharedAnim provides anim, content = content)

/**
 * For Dialog / Popup / bottom-sheet content: another window, so shared elements there would
 * crash ("layouts are not part of the same hierarchy"). Inside, [shared] does nothing.
 */
@Composable
fun NoSharedTransitions(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalSharedScope provides null, LocalSharedAnim provides null, content = content)

/**
 * Marks something that moves between two screens (an alarm's time, a run's route, a level
 * badge). Does nothing without the scopes or with "Remove animations".
 */
@Composable
fun Modifier.shared(key: String): Modifier {
    val s = LocalSharedScope.current ?: return this
    val a = LocalSharedAnim.current ?: return this
    if (rememberReduceMotion()) return this
    return with(s) {
        this@shared.sharedBounds(
            rememberSharedContentState(key),
            a,
            boundsTransform = { _, _ -> tween(350) },
        )
    }
}

/** Screen to screen: a short cross-fade (none with "Remove animations"). */
fun screenFade(reduce: Boolean): ContentTransform =
    if (reduce) EnterTransition.None togetherWith ExitTransition.None else fadeIn(tween(300)) togetherWith fadeOut(tween(250))

/** Tab to tab: a quick cross-fade with a slight slide towards the new tab. */
fun <T> AnimatedContentTransitionScope<T>.tabSlide(from: Int, to: Int, reduce: Boolean): ContentTransform {
    if (reduce) return EnterTransition.None togetherWith ExitTransition.None
    val dir = if (to > from) 1 else -1
    return (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { dir * it / 12 }) togetherWith
        (fadeOut(tween(160)) + slideOutHorizontally(tween(260)) { -dir * it / 12 })
}

// ---- Tab icons ----

/**
 * The bottom-tab icons, drawn in code. Each plays once (~400 ms) when its tab is picked:
 * the clock rings, the moon rises with a twinkling star, the runner takes a step, the bars
 * grow, the gear turns. Still with "Remove animations".
 */
@Composable
fun AnimatedTabIcon(tab: Tab, selected: Boolean, color: Color) {
    val reduce = rememberReduceMotion()
    val p = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected && !reduce) {
            p.snapTo(0f)
            p.animateTo(1f, tween(400))
        } else {
            p.snapTo(1f)
        }
    }
    Canvas(Modifier.size(24.dp)) {
        val t = p.value
        val w = size.width
        val line = Stroke(w * 0.085f, cap = StrokeCap.Round)
        val c = center
        when (tab) {
            Tab.Alarm -> rotate((sin(t * 6 * PI) * 14 * (1 - t)).toFloat(), c) {
                drawCircle(color, w * 0.33f, c + Offset(0f, w * 0.04f), style = line)
                drawLine(color, c + Offset(0f, w * 0.04f), c + Offset(0f, -w * 0.14f), line.width, StrokeCap.Round)
                drawLine(color, c + Offset(0f, w * 0.04f), c + Offset(w * 0.12f, w * 0.1f), line.width, StrokeCap.Round)
                drawArc(color, 200f, 70f, false, Offset(w * 0.06f, w * 0.04f), Size(w * 0.3f, w * 0.3f), style = line)
                drawArc(color, 270f, 70f, false, Offset(w * 0.64f, w * 0.04f), Size(w * 0.3f, w * 0.3f), style = line)
            }
            Tab.Sleep -> {
                translate(0f, (1 - t) * w * 0.22f) {
                    val moon = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c + Offset(-w * 0.06f, w * 0.04f), w * 0.3f)) }
                    val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c + Offset(w * 0.08f, -w * 0.06f), w * 0.26f)) }
                    drawPath(Path.combine(PathOperation.Difference, moon, bite), color)
                }
                val twinkle = if (t < 1f) 0.5f + 0.5f * sin(t * 4 * PI).toFloat() else 1f
                val s = Offset(w * 0.78f, w * 0.2f)
                val k = w * 0.09f * twinkle
                drawLine(color, s - Offset(k, 0f), s + Offset(k, 0f), w * 0.06f, StrokeCap.Round)
                drawLine(color, s - Offset(0f, k), s + Offset(0f, k), w * 0.06f, StrokeCap.Round)
            }
            Tab.Run -> {
                // A small runner; the legs and arms swap once (one step).
                val swing = cos(t * PI).toFloat()
                val hip = Offset(w * 0.48f, w * 0.58f)
                val neck = Offset(w * 0.56f, w * 0.32f)
                drawCircle(color, w * 0.09f, Offset(w * 0.62f, w * 0.14f))
                drawLine(color, neck, hip, line.width, StrokeCap.Round)
                drawLine(color, hip, hip + Offset(w * 0.2f * swing, w * 0.34f), line.width, StrokeCap.Round)
                drawLine(color, hip, hip + Offset(-w * 0.2f * swing, w * 0.34f), line.width, StrokeCap.Round)
                drawLine(color, neck + Offset(0f, w * 0.06f), neck + Offset(-w * 0.22f * swing, w * 0.2f), line.width, StrokeCap.Round)
                drawLine(color, neck + Offset(0f, w * 0.06f), neck + Offset(w * 0.22f * swing, w * 0.16f), line.width, StrokeCap.Round)
            }
            Tab.Report -> {
                val base = w * 0.86f
                listOf(0.35f to 0.2f, 0.6f to 0.42f, 0.85f to 0.64f).forEachIndexed { i, (hgt, x) ->
                    val grow = ((t - i * 0.12f) / 0.76f).coerceIn(0f, 1f)
                    val bh = w * hgt * grow
                    drawRoundRect(color, Offset(w * x - w * 0.09f, base - bh), Size(w * 0.18f, bh), CornerRadius(w * 0.04f))
                }
                drawLine(color, Offset(w * 0.06f, base), Offset(w * 0.94f, base), w * 0.06f, StrokeCap.Round)
            }
            Tab.Settings -> rotate(90f * t, c) {
                for (i in 0 until 8) {
                    rotate(i * 45f, c) {
                        drawRoundRect(color, Offset(c.x - w * 0.07f, w * 0.04f), Size(w * 0.14f, w * 0.18f), CornerRadius(w * 0.03f))
                    }
                }
                drawCircle(color, w * 0.3f, c, style = Stroke(w * 0.11f))
                drawCircle(color, w * 0.09f, c, style = Stroke(w * 0.07f))
            }
        }
    }
}
