package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.ui.BiasAlignment
import kotlinx.coroutines.delay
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
 * One alarm as a soap bubble: glassy rim, large time, label and switch. Tap = edit;
 * long-press or "⋮" = the options menu (also TalkBack custom actions). Off alarms are matte
 * and slightly deflated. "Delete" pops the bubble with a splash first.
 *
 * Motion never recomposes the bubble: the float, shimmer, tilt and pop are read only inside
 * graphicsLayer { } / draw lambdas. The loops use whole-number frequencies of one base cycle,
 * so the end of a loop equals its start (no snap).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlarmBubble(
    alarm: Alarm,
    sizeFactor: Float,
    now: ZonedDateTime,
    tilt: State<Offset>,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onAction: (CardAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reduce = rememberReduceMotion()
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    val pop = remember { Animatable(0f) }
    val on = alarm.enabled
    val next = on && sizeFactor >= 1f
    val skipping = on && AlarmTime.isSkipping(alarm, now)
    // A stable phase per alarm (not per position), so a delete doesn't change anyone's rhythm.
    val phase = remember(alarm.id) { ((alarm.id * 2654435761L) and 0xFFFF).toFloat() / 0xFFFF * (2 * PI).toFloat() }

    // Always created; their effect is scaled to 0 for "Remove animations" or an off alarm.
    val transition = rememberInfiniteTransition(label = "bubble")
    val drift = transition.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(DRIFT_MS, easing = LinearEasing)), label = "drift")
    val shimmer = transition.animateFloat(0f, 360f, infiniteRepeatable(tween(SHIMMER_MS, easing = LinearEasing), RepeatMode.Restart), label = "shimmer")
    val motion = animateFloatAsState(if (reduce) 0f else 1f, snap(), label = "motion")
    val shimmerStrength = animateFloatAsState(if (reduce || !on) 0f else 1f, tween(500), label = "shimmerStrength")

    // Smooth size changes (no bounce) when the order or on/off changes.
    val glide: AnimationSpec<Float> = if (reduce) snap() else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow)
    val factor by animateFloatAsState(if (on) sizeFactor else -1f, glide, label = "size")
    val timeSize by animateFloatAsState(if (next) 46f else 36f, glide, label = "font")
    val squash by animateFloatAsState(if (on) 1f else 0f, glide, label = "squash")

    // Left / right / centre from the alarm's id (stable), gliding when it changes.
    val bias by animateFloatAsState(
        when ((alarm.id % 3).toInt()) {
            0 -> -1f
            1 -> 1f
            else -> 0f
        },
        glide,
        label = "side",
    )

    // A popped bubble whose delete didn't go through (undo, error) comes back whole.
    LaunchedEffect(alarm.id, alarm.enabled) { if (pop.value > 0f) pop.snapTo(0f) }

    fun doAction(action: CardAction) {
        menu = false
        if (action == CardAction.Delete && !reduce) {
            scope.launch {
                pop.animateTo(1f, tween(320))
                onAction(CardAction.Delete)
                // Still here after a moment? The delete was cancelled: reset.
                delay(800)
                pop.snapTo(0f)
            }
        } else {
            onAction(action)
        }
    }

    val timeText = AlarmTime.formatTime(context, alarm.hour, alarm.minute)
    val label = listOf(alarm.emoji, alarm.label.trim()).filter { it.isNotEmpty() }.joinToString(" ")
    val description = buildString {
        append(str(R.string.alarm_x, timeText))
        if (label.isNotEmpty()) append(", $label")
        append(", ${AlarmTime.daysText(alarm.days)}")
        append(if (on) str(R.string.on) else str(R.string.off))
        if (skipping) append(str(R.string.skipping_next))
    }

    BoxWithConstraints(modifier.fillMaxWidth().padding(vertical = CELL_PADDING_V)) {
        val target = if (factor < 0f) MinBubble - 16.dp else MinBubble + (MaxBubble - MinBubble) * factor.coerceIn(0f, 1f)
        val diameter = target.coerceAtMost(maxWidth - CELL_PADDING_H * 2)
        Box(Modifier.fillMaxWidth().padding(horizontal = CELL_PADDING_H), contentAlignment = BiasAlignment(bias, 0f)) {
            Box(
                Modifier
                    .size(diameter)
                    .graphicsLayer {
                        // Deferred reads: only this layer updates each frame.
                        val m = motion.value
                        val d = drift.value
                        val t = tilt.value
                        translationX = (sin(d + phase) * DRIFT_X.toPx() + t.x * TILT_X.toPx()) * m
                        translationY = (sin(2 * d + phase) * DRIFT_Y.toPx() + t.y * TILT_Y.toPx()) * m
                        val p = pop.value
                        scaleX = (1f + 0.03f * (1f - squash)) * (1f + 0.25f * p)
                        scaleY = (1f - 0.07f * (1f - squash)) * (1f + 0.25f * p)
                        alpha = 1f - p
                    }
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = { haptics.bloop(); onEdit() },
                        onLongClick = { haptics.bloop(); menu = true },
                        onLongClickLabel = str(R.string.alarm_options),
                    )
                    .semantics(mergeDescendants = true) {
                        customActions = listOf(
                            CustomAccessibilityAction(str(R.string.preview_alarm)) { doAction(CardAction.Preview); true },
                            CustomAccessibilityAction(if (skipping) str(R.string.don_t_skip) else str(R.string.skip_once)) {
                                doAction(if (skipping) CardAction.UndoSkip else CardAction.SkipOnce); true
                            },
                            CustomAccessibilityAction(str(R.string.duplicate_alarm)) { doAction(CardAction.Duplicate); true },
                            CustomAccessibilityAction(str(R.string.delete)) { doAction(CardAction.Delete); true },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                BubbleFilm(on = on, next = next, shimmer = shimmer, strength = shimmerStrength)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(diameter * 0.14f).semantics { this.contentDescription = description },
                ) {
                    Text(timeText, fontSize = timeSize.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, modifier = Modifier.shared("alarm-time-${alarm.id}"))
                    if (label.isNotEmpty()) {
                        Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Text(
                        if (skipping) str(R.string.skipping) + AlarmTime.skippedText(context, alarm) + str(R.string.undo) else AlarmTime.daysText(alarm.days),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (skipping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = if (skipping) Modifier.clickable(onClickLabel = str(R.string.undo_skip)) { doAction(CardAction.UndoSkip) } else Modifier,
                    )
                    // "⋮" also opens the menu (long-press does too).
                    Text(
                        "⋮",
                        fontSize = 22.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable(onClickLabel = str(R.string.alarm_options)) { menu = true }.padding(horizontal = 10.dp),
                    )
                    Switch(checked = on, onCheckedChange = { haptics.bloop(); onToggle(it) })
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(str(R.string.preview_alarm)) }, onClick = { doAction(CardAction.Preview) })
                    if (on) {
                        DropdownMenuItem(
                            text = { Text(if (skipping) str(R.string.don_t_skip) else str(R.string.skip_once)) },
                            onClick = { doAction(if (skipping) CardAction.UndoSkip else CardAction.SkipOnce) },
                        )
                    }
                    DropdownMenuItem(text = { Text(str(R.string.duplicate_alarm)) }, onClick = { doAction(CardAction.Duplicate) })
                    DropdownMenuItem(text = { Text(str(R.string.delete), color = MaterialTheme.colorScheme.error) }, onClick = { doAction(CardAction.Delete) })
                }
            }
            Splash(diameter, pop)
        }
    }
}

// The float loop: x uses 1×, y 2× the base frequency, so both return exactly to the start.
private const val DRIFT_MS = 7000
private const val SHIMMER_MS = 14000

// Drift + tilt stay inside the cell padding, so bubbles never touch each other or the edge.
private val DRIFT_X = 4.dp
private val DRIFT_Y = 4.dp
private val TILT_X = 8.dp
private val TILT_Y = 4.dp
private val CELL_PADDING_V = 12.dp
private val CELL_PADDING_H = 16.dp

/** Subtle glass: navy body, a gentle navy-to-silver sheen, a faint peach rim on the next alarm. */
@Composable
private fun BubbleFilm(on: Boolean, next: Boolean, shimmer: State<Float>, strength: State<Float>) {
    val surface = MaterialTheme.colorScheme.surface
    val matte = MaterialTheme.colorScheme.surfaceVariant
    Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        val r = size.minDimension / 2
        val c = center
        // Body: opaque enough that the time keeps ≥ 4.5:1 contrast.
        drawCircle(
            Brush.radialGradient(
                if (on) listOf(surface.copy(alpha = 0.84f), surface.copy(alpha = 0.92f)) else listOf(matte.copy(alpha = 0.9f), matte.copy(alpha = 0.95f)),
                center = c,
                radius = r,
            ),
            radius = r,
            center = c,
        )
        val s = strength.value
        if (on || s > 0f) {
            // Deferred read: the sheen turns in the draw phase only; its strength fades in/out.
            rotate(shimmer.value * s, c) {
                drawCircle(
                    Brush.sweepGradient(
                        listOf(Color(0xFF2A3A6A), Color(0xFFC9D2EA), Color(0xFF2A3A6A), Color(0xFF8C9BC4), Color(0xFF2A3A6A)),
                        center = c,
                    ),
                    radius = r - 4.dp.toPx(),
                    center = c,
                    alpha = if (on) 1f else s,
                    style = Stroke(4.dp.toPx()),
                )
            }
        }
        if (on) {
            if (next) drawCircle(FirstLight.copy(alpha = 0.75f), radius = r - 1.5.dp.toPx(), center = c, style = Stroke(2.dp.toPx()))
            drawOval(Color.White.copy(alpha = 0.18f), topLeft = Offset(c.x - r * 0.55f, c.y - r * 0.78f), size = Size(r * 0.5f, r * 0.22f))
        } else {
            drawCircle(BorderNavy, radius = r - 2.dp.toPx(), center = c, style = Stroke(2.dp.toPx()))
        }
    }
}

/** Droplets flying out when a bubble pops (reads the pop progress while drawing). */
@Composable
private fun Splash(diameter: Dp, pop: Animatable<Float, *>) {
    Canvas(Modifier.size(diameter).clearAndSetSemantics { }) {
        val progress = pop.value
        if (progress <= 0f) return@Canvas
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
