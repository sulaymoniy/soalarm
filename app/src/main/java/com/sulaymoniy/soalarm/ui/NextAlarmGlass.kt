package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sulaymoniy.soalarm.alarm.AlarmTime
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.FrostedPanel
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/** Full glass = 12 hours or more until the alarm. */
private const val FULL_MINUTES = 12 * 60

/**
 * The time until the next alarm as a small glass of water (full = 12 h or more, nearly empty
 * = about to ring) with "7 h 30 min" next to it. Tap for the exact time. Empty glass and
 * "No alarm set" when nothing is on.
 */
@Composable
fun NextAlarmGlass(trigger: ZonedDateTime?, now: ZonedDateTime) {
    val context = LocalContext.current
    var tip by remember { mutableStateOf(false) }
    LaunchedEffect(tip) {
        if (tip) {
            delay(3000)
            tip = false
        }
    }
    val minutes = trigger?.let { Duration.between(now, it).toMinutes().coerceAtLeast(0) }
    val level = minutes?.let { (it.toFloat() / FULL_MINUTES).coerceIn(0.04f, 1f) } ?: 0f
    val text = trigger?.let { AlarmTime.untilText(it, now) } ?: str(R.string.no_alarm_set)
    val spoken = trigger?.let { str(R.string.next_alarm_in) + AlarmTime.untilSpoken(it, now) } ?: str(R.string.no_alarm_set)
    val exact = trigger?.let {
        str(R.string.next_alarm) + it.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault())) + " " + AlarmTime.formatTime(context, it.hour, it.minute)
    }
    FrostedPanel(shape = MaterialTheme.shapes.extraLarge) {
        Column(
            Modifier
                .clickable(enabled = exact != null, onClickLabel = str(R.string.show_the_exact_time)) { tip = !tip }
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = spoken
                    role = Role.Button
                },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WaterGlass(level)
                Text(
                    text,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (trigger != null) TextMain else TextSoft,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
            if (tip && exact != null) Text(exact, color = FirstLight, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 50.dp, bottom = 4.dp))
        }
    }
}

/** A ~40 dp glass, filled to [level] (0..1), with a gentle wave on the surface. */
@Composable
private fun WaterGlass(level: Float) {
    val reduce = rememberReduceMotion()
    val phase: State<Float> = if (reduce || level <= 0f) {
        remember { mutableStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "glass").animateFloat(
            0f, (2 * PI).toFloat(),
            infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
            label = "wave",
        )
    }
    Canvas(Modifier.size(40.dp)) {
        val w = size.width
        val h = size.height
        // A tumbler: slightly wider at the top.
        val glass = Path().apply {
            moveTo(w * 0.18f, h * 0.08f)
            lineTo(w * 0.82f, h * 0.08f)
            lineTo(w * 0.72f, h * 0.94f)
            lineTo(w * 0.28f, h * 0.94f)
            close()
        }
        if (level > 0f) {
            val top = h * 0.94f - (h * 0.86f) * level
            val amp = h * 0.035f
            val p = phase.value // read in draw only: the wave redraws without recomposing
            val water = Path().apply {
                moveTo(0f, h)
                lineTo(0f, top)
                var x = 0f
                while (x <= w) {
                    lineTo(x, top + amp * sin(p + x / w * 2 * PI.toFloat()))
                    x += w / 16
                }
                lineTo(w, h)
                close()
            }
            clipPath(glass) {
                drawPath(water, Color(0xFF7CCAD8).copy(alpha = 0.9f))
                drawPath(water, Color.White.copy(alpha = 0.12f), style = Stroke(1.dp.toPx()))
            }
        }
        drawPath(glass, Color.White.copy(alpha = 0.85f), style = Stroke(1.6.dp.toPx()))
        drawLine(Color.White.copy(alpha = 0.35f), Offset(w * 0.3f, h * 0.2f), Offset(w * 0.34f, h * 0.7f), strokeWidth = 1.5.dp.toPx())
    }
}
