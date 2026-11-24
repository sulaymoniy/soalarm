package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sulaymoniy.soalarm.ui.theme.rememberHaptics
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One breathing step: what to say, how long, and how big the bubble ends up. */
private data class BreathStep(val cue: String, val seconds: Int, val target: Float)

private val STEPS = listOf(
    BreathStep(str(R.string.breathe_in), 4, 1f),
    BreathStep(str(R.string.hold), 7, 1f),
    BreathStep(str(R.string.breathe_out), 8, 0.45f),
)

/**
 * A full-screen soap bubble to breathe with: grows (in, 4 s), holds (7 s), shrinks (out, 8 s),
 * 4 cycles by default, with a light vibration on each change. With "Remove animations" it's
 * a plain text countdown. Leaving the screen stops it. Can start "Good night" at the end.
 */
@Composable
fun BreathingScreen(onDone: () -> Unit) {
    val reduce = rememberReduceMotion()
    val haptics = rememberHaptics()
    val goodNight = rememberGoodNight(onStarted = onDone)
    var thenSleep by rememberSaveable { mutableStateOf(true) }
    var cycles by rememberSaveable { mutableIntStateOf(4) }
    var running by rememberSaveable { mutableStateOf(false) }
    var finished by rememberSaveable { mutableStateOf(false) }
    var cue by remember { mutableStateOf("") }
    var secondsLeft by remember { mutableIntStateOf(0) }
    var cycle by remember { mutableIntStateOf(0) }
    val size = remember { Animatable(0.45f) }

    // Not visible any more: stop (no animation or timers in the background).
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { running = false }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        for (c in 1..cycles) {
            cycle = c
            for (step in STEPS) {
                cue = step.cue
                haptics.bloop()
                val anim = if (!reduce) launch { size.animateTo(step.target, tween(step.seconds * 1000, easing = if (step.cue == str(R.string.hold)) LinearEasing else FastOutSlowInEasing)) } else null
                for (s in step.seconds downTo 1) {
                    secondsLeft = s
                    delay(1000)
                }
                anim?.cancel()
            }
        }
        haptics.success()
        running = false
        finished = true
        if (thenSleep) goodNight() else onDone()
    }

    Box(Modifier.fillMaxSize().background(com.sulaymoniy.soalarm.ui.theme.NightGradient), contentAlignment = Alignment.Center) {
        if (!reduce) {
            Canvas(Modifier.size(320.dp).clearAndSetSemantics { }) {
                val r = this.size.minDimension / 2 * size.value
                val c = center
                drawCircle(Brush.radialGradient(listOf(Color(0x33C9D2EA), Color(0x1A1D3A8A)), center = c, radius = r), r, c)
                drawCircle(
                    Brush.sweepGradient(listOf(Color(0xFF3B4C80), Color(0xFFC9D2EA), Color(0xFFF4B183), Color(0xFFC9D2EA), Color(0xFF3B4C80)), center = c),
                    r,
                    c,
                    style = Stroke(5.dp.toPx()),
                )
                drawOval(Color.White.copy(alpha = 0.4f), Offset(c.x - r * 0.5f, c.y - r * 0.75f), Size(r * 0.45f, r * 0.2f))
            }
        }
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.fillMaxWidth()) {
                TextButton(onClick = { running = false; onDone() }) { Text(str(R.string.close), color = Color.White) }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                if (running) {
                    Text(cue, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.SemiBold)
                    Text("$secondsLeft", color = Color.White, fontSize = if (reduce) 96.sp else 48.sp, fontWeight = FontWeight.Bold)
                    Text(str(R.string.round_x_of_x, cycle, cycles), color = Color.White.copy(alpha = 0.8f))
                } else if (!finished) {
                    Text(str(R.string.breathe_with_the_bubble), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    Text(str(R.string.in_for_4_hold_for_7), color = Color.White.copy(alpha = 0.85f))
                }
            }
            if (!running) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(str(R.string.rounds), color = Color.White)
                        listOf(2, 4, 6).forEach { n ->
                            TextButton(onClick = { cycles = n }) {
                                Text(if (cycles == n) "[$n]" else "$n", color = Color.White, fontWeight = if (cycles == n) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = thenSleep, onCheckedChange = { thenSleep = it })
                        Text(str(R.string.then_start_good_night), color = Color.White)
                    }
                    Button(onClick = { finished = false; running = true }, modifier = Modifier.fillMaxWidth()) { Text(str(R.string.start)) }
                }
            }
        }
    }
}
