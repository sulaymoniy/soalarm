package com.sulaymoniy.soalarm.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.alarm.AlarmTime
import com.sulaymoniy.soalarm.data.Alarm
import com.sulaymoniy.soalarm.ui.theme.BorderNavy
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.rememberHaptics
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Bubble sizes: the next alarm is the biggest; others shrink the further away they ring;
 * alarms that are off are small. Returns a 0..1 size factor per alarm id.
 */
fun bubbleSizes(alarms: List<Alarm>, now: ZonedDateTime): Map<Long, Float> {
    val next = alarms.filter { it.enabled }.minByOrNull { AlarmTime.nextTrigger(it, now) }
    return alarms.associate { a ->
        a.id to when {
            !a.enabled -> 0f
            a.id == next?.id -> 1f
            else -> {
                val hours = Duration.between(now, AlarmTime.nextTrigger(a, now)).toMinutes() / 60f
                (0.75f - 0.6f * (hours / 48f)).coerceIn(0.15f, 0.75f)
            }
        }
    }
}

private val MinBubble = 176.dp
private val MaxBubble = 284.dp

/**
 * One alarm as a soap bubble: iridescent rim, large time, label and switch. Tap = edit;
 * long-press = the options menu (also exposed to TalkBack as custom actions). Off alarms are
 * matte and slightly deflated. "Delete" pops the bubble with a splash first.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlarmBubble(
    alarm: Alarm,
    index: Int,
    sizeFactor: Float,
    now: ZonedDateTime,
    tilt: Offset,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onAction: (CardAction) -> Unit,
) {
    val context = LocalContext.current
    val reduce = rememberReduceMotion()
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    val pop = remember { Animatable(0f) }
    val on = alarm.enabled
    val skipping = on && AlarmTime.isSkipping(alarm, now)

    // Slow float, each bubble on its own rhythm; amplitude stays inside the cell padding.
    val drift = if (reduce) 0f else {
        val t = rememberInfiniteTransition(label = "float$index")
        val v by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(5200 + index % 4 * 900, easing = LinearEasing)), label = "d")
        v
    }
    val shimmer = if (reduce || !on) 0f else {
        val t = rememberInfiniteTransition(label = "shimmer$index")
        val v by t.animateFloat(0f, 360f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart), label = "s")
        v
    }

    fun doAction(action: CardAction) {
        menu = false
        if (action == CardAction.Delete && !reduce) {
            scope.launch {
                pop.animateTo(1f, tween(320))
                onAction(CardAction.Delete)
            }
        } else {
            onAction(action)
        }
    }

    val timeText = AlarmTime.formatTime(context, alarm.hour, alarm.minute)
    val label = listOf(alarm.emoji, alarm.label.trim()).filter { it.isNotEmpty() }.joinToString(" ")
    val description = buildString {
        append("Alarm $timeText")
        if (label.isNotEmpty()) append(", $label")
        append(", ${AlarmTime.daysText(alarm.days)}")
        append(if (on) ", on" else ", off")
        if (skipping) append(", skipping next")
    }

    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        val diameter: Dp = (if (on) MinBubble + (MaxBubble - MinBubble) * sizeFactor else MinBubble - 16.dp)
            .coerceAtMost(maxWidth - 24.dp)
        // Zig-zag left / centre / right so the column feels like floating bubbles.
        val align = when (index % 3) {
            0 -> Alignment.CenterStart
            1 -> Alignment.CenterEnd
            else -> Alignment.Center
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp), contentAlignment = align) {
            Box(
                Modifier
                    .size(diameter)
                    .graphicsLayer {
                        translationX = (sin(drift) * 4.dp.toPx()) + tilt.x * 10.dp.toPx()
                        translationY = (cos(drift * 0.8f) * 6.dp.toPx()) + tilt.y * 8.dp.toPx()
                        val p = pop.value
                        scaleX = (if (on) 1f else 1.03f) * (1f + 0.25f * p)
                        scaleY = (if (on) 1f else 0.93f) * (1f + 0.25f * p)
                        alpha = 1f - p
                    }
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = { haptics.bloop(); onEdit() },
                        onLongClick = { haptics.bloop(); menu = true },
                        onLongClickLabel = "Alarm options",
                    )
                    .semantics(mergeDescendants = true) {
                        customActions = listOf(
                            CustomAccessibilityAction("Preview alarm") { doAction(CardAction.Preview); true },
                            CustomAccessibilityAction(if (skipping) "Don't skip" else "Skip once") {
                                doAction(if (skipping) CardAction.UndoSkip else CardAction.SkipOnce); true
                            },
                            CustomAccessibilityAction("Duplicate alarm") { doAction(CardAction.Duplicate); true },
                            CustomAccessibilityAction("Delete") { doAction(CardAction.Delete); true },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                BubbleFilm(on = on, shimmerDeg = shimmer, next = on && sizeFactor >= 1f)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(diameter * 0.14f).semantics { this.contentDescription = description },
                ) {
                    Text(
                        timeText,
                        fontSize = if (sizeFactor >= 1f && on) 46.sp else 36.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    if (label.isNotEmpty()) {
                        Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Text(
                        if (skipping) "Skipping " + AlarmTime.skippedText(context, alarm) + " · Undo" else AlarmTime.daysText(alarm.days),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (skipping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = if (skipping) Modifier.clickable(onClickLabel = "Undo skip") { doAction(CardAction.UndoSkip) } else Modifier,
                    )
                    // "⋮" also opens the menu (long-press does too).
                    Text(
                        "⋮",
                        fontSize = 22.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable(onClickLabel = "Alarm options") { menu = true }.padding(horizontal = 10.dp),
                    )
                    Switch(checked = on, onCheckedChange = { haptics.bloop(); onToggle(it) })
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Preview alarm") }, onClick = { doAction(CardAction.Preview) })
                    if (on) {
                        DropdownMenuItem(
                            text = { Text(if (skipping) "Don't skip" else "Skip once") },
                            onClick = { doAction(if (skipping) CardAction.UndoSkip else CardAction.SkipOnce) },
                        )
                    }
                    DropdownMenuItem(text = { Text("Duplicate alarm") }, onClick = { doAction(CardAction.Duplicate) })
                    DropdownMenuItem(text = { Text("Delete", color = MaterialTheme.colorScheme.error) }, onClick = { doAction(CardAction.Delete) })
                }
            }
            if (pop.value > 0f) Splash(diameter, pop.value)
        }
    }
}

/** Subtle glass: navy body, a gentle navy-to-silver sheen, a faint peach rim on the next alarm. */
@Composable
private fun BubbleFilm(on: Boolean, shimmerDeg: Float, next: Boolean) {
    val surface = MaterialTheme.colorScheme.surface
    val matte = MaterialTheme.colorScheme.surfaceVariant
    Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        val r = size.minDimension / 2
        val c = center
        // Body: opaque enough that the time keeps ≥ 4.5:1 contrast over any sky.
        drawCircle(
            Brush.radialGradient(
                if (on) listOf(surface.copy(alpha = 0.84f), surface.copy(alpha = 0.92f)) else listOf(matte.copy(alpha = 0.9f), matte.copy(alpha = 0.95f)),
                center = c,
                radius = r,
            ),
            radius = r,
            center = c,
        )
        if (on) {
            rotate(shimmerDeg, c) {
                drawCircle(
                    Brush.sweepGradient(
                        listOf(Color(0xFF2A3A6A), Color(0xFFC9D2EA), Color(0xFF2A3A6A), Color(0xFF8C9BC4), Color(0xFF2A3A6A)),
                        center = c,
                    ),
                    radius = r - 4.dp.toPx(),
                    center = c,
                    style = Stroke(4.dp.toPx()),
                )
            }
            if (next) drawCircle(FirstLight.copy(alpha = 0.75f), radius = r - 1.5.dp.toPx(), center = c, style = Stroke(2.dp.toPx()))
            drawOval(Color.White.copy(alpha = 0.18f), topLeft = Offset(c.x - r * 0.55f, c.y - r * 0.78f), size = Size(r * 0.5f, r * 0.22f))
        } else {
            drawCircle(BorderNavy, radius = r - 2.dp.toPx(), center = c, style = Stroke(2.dp.toPx()))
        }
    }
}

/** Droplets flying out when a bubble pops. */
@Composable
private fun Splash(diameter: Dp, progress: Float) {
    Canvas(Modifier.size(diameter).clearAndSetSemantics { }) {
        val r = size.minDimension / 2
        for (k in 0 until 12) {
            val a = 2 * PI * k / 12
            val d = r * (0.8f + 0.6f * progress)
            drawCircle(
                Color(0xFFC9D2EA).copy(alpha = 1f - progress),
                radius = 5.dp.toPx() * (1f - progress * 0.5f),
                center = Offset(center.x + (d * cos(a)).toFloat(), center.y + (d * sin(a)).toFloat()),
            )
        }
    }
}
