package com.sulaymoniy.soalarm.ring

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.alarm.StreakResult
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Full-screen streak moment after a real alarm is dismissed (~3 s; tap or "Continue" closes).
 * A drawn flame grows in and flickers, the number counts up from N−1 to N, and a row shows
 * which days of this week were done. A broken streak gets a grey flame.
 */
@Composable
fun StreakCelebration(result: StreakResult, promise: String?, onClose: () -> Unit) {
    val broken = result.broken
    val grow = remember { Animatable(0.2f) }
    var shown by remember { mutableIntStateOf(if (result.counted && !broken) result.previous else result.current) }

    LaunchedEffect(Unit) {
        grow.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    LaunchedEffect(Unit) {
        delay(500)
        shown = result.current
        delay(if (promise != null) 3_500 else 2_800)
        onClose()
    }
    val flicker = rememberInfiniteTransition(label = "flame")
    val sway by flicker.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "sway",
    )
    val pulse by flicker.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(310, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse",
    )

    val accent = if (broken) Color(0xFF9E9E9E) else Color(0xFFFF9A3C)
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF14100C), Color(0xFF2A1A10))))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Canvas(
                Modifier
                    .size(170.dp)
                    .semantics { contentDescription = if (broken) "Grey flame" else "Flame" },
            ) {
                scale(grow.value) { drawFlame(broken, sway, pulse) }
            }
            Text(
                "$shown",
                fontSize = 88.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
            )
            Text(
                if (broken) "Start again today. Day 1." else "Day ${result.current} streak!",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                textAlign = TextAlign.Center,
            )
            if (promise != null) {
                Text(
                    "Today you promised: $promise",
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            result.newSoap?.let {
                Text(
                    "🧼 Bar used up! New soap unlocked: $it",
                    color = Color(0xFFBFF3F6),
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            Spacer(Modifier.height(28.dp))
            WeekRow(result.week, accent)
            Spacer(Modifier.height(36.dp))
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF1A1008)),
                modifier = Modifier.fillMaxWidth().height(54.dp),
            ) { Text("Continue", fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        }
    }
}

/** Mon..Sun of this week: filled = done, ring = today. */
@Composable
private fun WeekRow(done: List<Boolean>, accent: Color) {
    val today = LocalDate.now().dayOfWeek
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DayOfWeek.entries.forEachIndexed { i, day ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(day.getDisplayName(TextStyle.NARROW, Locale.getDefault()), color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                Box(
                    Modifier
                        .padding(top = 4.dp)
                        .size(30.dp)
                        .background(if (done.getOrElse(i) { false }) accent else Color.White.copy(alpha = 0.12f), CircleShape)
                        .then(if (day == today) Modifier.border(2.dp, Color.White, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done.getOrElse(i) { false }) Text("✓", color = Color(0xFF1A1008), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** A flame of three layered teardrops; [sway] bends the tip, [pulse] stretches it. */
private fun DrawScope.drawFlame(grey: Boolean, sway: Float, pulse: Float) {
    val w = size.width
    val h = size.height
    val layers = if (grey) {
        listOf(Color(0xFF616161), Color(0xFF8A8A8A), Color(0xFFBDBDBD))
    } else {
        listOf(Color(0xFFE8452C), Color(0xFFFF9A3C), Color(0xFFFFE07A))
    }
    listOf(1f, 0.72f, 0.45f).forEachIndexed { i, k ->
        val baseY = h * 0.95f
        val halfW = w * 0.36f * k
        val tipX = w / 2 + sway * w * 0.06f * (1 + i * 0.6f)
        val tipY = baseY - h * 0.88f * k * pulse
        val path = Path().apply {
            moveTo(w / 2, baseY)
            cubicTo(w / 2 - halfW * 1.25f, baseY, w / 2 - halfW, baseY - (baseY - tipY) * 0.55f, tipX, tipY)
            cubicTo(w / 2 + halfW, baseY - (baseY - tipY) * 0.55f, w / 2 + halfW * 1.25f, baseY, w / 2, baseY)
            close()
        }
        drawPath(path, layers[i])
    }
    if (!grey) drawCircle(Color.White.copy(alpha = 0.25f), radius = w * 0.06f, center = Offset(w / 2, h * 0.8f))
}
