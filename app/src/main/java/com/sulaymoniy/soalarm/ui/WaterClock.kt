package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.text.format.DateFormat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.alarm.AlarmTime
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion

/**
 * Optional time picker: a glass of water. Drag up/down to fill it (the level sets the hour),
 * drag sideways to make ripples (they set the minutes). The time floats on the water; tap
 * it to type an exact time. Always whole minutes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaterClockPicker(hour: Int, minute: Int, onChange: (hour: Int, minute: Int) -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val reduce = rememberReduceMotion()
    var typing by rememberSaveable { mutableStateOf(false) }
    val current by rememberUpdatedState(hour to minute)
    val currentOnChange by rememberUpdatedState(onChange)
    // Fractional drag leftovers, so slow drags still move by whole steps.
    var hourAcc by remember { mutableFloatStateOf(0f) }
    var minuteAcc by remember { mutableFloatStateOf(0f) }
    val wobble = if (reduce) 0f else {
        val t = rememberInfiniteTransition(label = "water")
        val v by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "w")
        v
    }
    val timeText = AlarmTime.formatTime(context, hour, minute)

    if (typing) {
        val state = rememberTimePickerState(hour, minute, DateFormat.is24HourFormat(context))
        AlertDialog(
            onDismissRequest = { typing = false },
            title = { Text(str(R.string.type_a_time)) },
            text = { TimeInput(state = state) },
            confirmButton = { TextButton(onClick = { onChange(state.hour, state.minute); typing = false }) { Text(androidx.compose.ui.res.stringResource(android.R.string.ok)) } },
            dismissButton = { TextButton(onClick = { typing = false }) { Text(str(R.string.cancel)) } },
        )
    }

    BoxWithConstraints(
        Modifier
            .size(width = 240.dp, height = 300.dp)
            .semantics {
                contentDescription = str(R.string.water_clock_x_drag_up_or, timeText)
                customActions = listOf(
                    CustomAccessibilityAction(str(R.string.hour_later)) { onChange((hour + 1) % 24, minute); true },
                    CustomAccessibilityAction(str(R.string.hour_earlier)) { onChange((hour + 23) % 24, minute); true },
                    CustomAccessibilityAction(str(R.string.minute_later)) { onChange(hour, (minute + 1) % 60); true },
                    CustomAccessibilityAction(str(R.string.minute_earlier)) { onChange(hour, (minute + 59) % 60); true },
                )
            }
            .pointerInput(Unit) {
                val hourStep = size.height / 24f
                val minuteStep = with(density) { 6.dp.toPx() }
                detectDragGestures { change, drag ->
                    change.consume()
                    hourAcc -= drag.y / hourStep
                    minuteAcc += drag.x / minuteStep
                    var (h, m) = current
                    val dh = hourAcc.toInt()
                    val dm = minuteAcc.toInt()
                    if (dh != 0 || dm != 0) {
                        hourAcc -= dh
                        minuteAcc -= dm
                        h = ((h + dh) % 24 + 24) % 24
                        m = ((m + dm) % 60 + 60) % 60
                        currentOnChange(h, m)
                    }
                }
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        val level = (hour + minute / 60f) / 24f // 0 = empty at midnight, almost full at 23:59
        val glassH = maxHeight
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
            val inset = size.width * 0.12f
            val glass = Path().apply {
                moveTo(inset * 0.4f, 0f)
                lineTo(size.width - inset * 0.4f, 0f)
                lineTo(size.width - inset, size.height)
                lineTo(inset, size.height)
                close()
            }
            val surfaceY = size.height * (1f - (0.06f + 0.88f * level))
            drawPath(glass, Color(0x22FFFFFF))
            // Water body.
            val water = Path().apply {
                moveTo(0f, surfaceY)
                lineTo(size.width, surfaceY)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            clipPathSafe(glass) {
                drawPath(water, Brush.verticalGradient(listOf(Color(0xCC3FC1C9), Color(0xEE1D7F86)), startY = surfaceY, endY = size.height))
            }
            // Minute ripples on the surface: one ring per 10 minutes, the last one partial.
            val rings = minute / 10 + 1
            for (k in 0 until rings) {
                val w = (k + 1f) / 7f + wobble * 0.04f
                drawOval(
                    Color.White.copy(alpha = 0.5f - k * 0.06f),
                    topLeft = Offset(size.width / 2 - size.width * w / 2, surfaceY - size.height * 0.012f * (k + 1)),
                    size = Size(size.width * w, size.height * 0.024f * (k + 1)),
                    style = Stroke(2f),
                )
            }
            drawPath(glass, Color.White.copy(alpha = 0.8f), style = Stroke(3f))
        }
        // The time floats on the water. Tap it to type.
        val surfaceDp = glassH * (1f - (0.06f + 0.88f * level))
        Column(
            Modifier
                .offset(y = (surfaceDp - 64.dp).coerceIn(0.dp, glassH - 64.dp))
                .clickable(onClickLabel = str(R.string.type_the_time)) { typing = true }
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(timeText, fontSize = 52.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Clip drawing to [path] (a small helper so the water stays inside the glass). */
private inline fun androidx.compose.ui.graphics.drawscope.DrawScope.clipPathSafe(
    path: Path,
    block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit,
) {
    drawContext.canvas.save()
    drawContext.canvas.clipPath(path)
    block()
    drawContext.canvas.restore()
}
