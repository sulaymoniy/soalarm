package com.sulaymoniy.soalarm.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Shared by the cards of one screen visit: staggers cards that come into view together. */
class Reveal internal constructor(internal val reduce: Boolean) {
    internal var nextAt = 0L
}

@Composable
fun rememberReveal(): Reveal {
    val reduce = rememberReduceMotion()
    return remember { Reveal(reduce) }
}

/**
 * The card fades in and slides up ~16 dp the first time it comes into view (300 ms, a small
 * stagger between cards). Only once per screen visit, never when scrolling back up; nothing
 * with "Remove animations".
 */
fun Modifier.revealOnScroll(reveal: Reveal): Modifier = composed {
    if (reveal.reduce) return@composed this
    val progress = remember { Animatable(0f) }
    var started by remember { mutableStateOf(false) }
    val windowH = LocalWindowInfo.current.containerSize.height
    val shift = with(LocalDensity.current) { 16.dp.toPx() }
    val scope = rememberCoroutineScope()
    this
        .onGloballyPositioned { c ->
            if (!started && c.boundsInWindow().top < windowH) {
                started = true
                val now = SystemClock.uptimeMillis()
                val at = maxOf(now, reveal.nextAt)
                reveal.nextAt = at + STAGGER_MS
                scope.launch {
                    delay(at - now)
                    progress.animateTo(1f, tween(300))
                }
            }
        }
        .graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * shift
        }
}

private const val STAGGER_MS = 70L
