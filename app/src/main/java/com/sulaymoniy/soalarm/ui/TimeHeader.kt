package com.sulaymoniy.soalarm.ui

import android.text.format.DateFormat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.text.DateFormatSymbols
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Soft cream for the time header. */
private val Cream = Color(0xFFF3E9DC)

/** Cormorant Garamond Medium (SIL OFL 1.1, bundled): the elegant serif of the time. */
val TimeSerif = FontFamily(
    Font(R.font.cormorant_garamond, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
)

private enum class Part { HOURS, MINUTES }

/**
 * The alarm time, calm and large: a water-drop ornament, the time in a thin serif, a starred
 * divider, a "Rings in …" pill, quick chips, and a slow ripple on dark water at the bottom.
 *
 * [onChange] null = read-only. Tap the hours or minutes for an in-place wheel; swipe up/down on
 * them to change without the wheel. Only drags that START on a number change it, so the page
 * always scrolls from anywhere else. TalkBack: the numbers are adjustable, and "Type time" opens
 * keyboard input. "Remove animations": the drip and the ripple stand still.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TimeHeader(
    hour: Int,
    minute: Int,
    ringsIn: String,
    onChange: ((Int, Int) -> Unit)?,
    modifier: Modifier = Modifier,
    timeModifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val is24 = remember { DateFormat.is24HourFormat(context) }
    val reduce = rememberReduceMotion()
    val t: State<Float> = if (reduce) {
        remember { mutableFloatStateOf(0.3f) }
    } else {
        rememberInfiniteTransition(label = "dawn").animateFloat(0f, 1f, infiniteRepeatable(tween(4_500, easing = LinearEasing), RepeatMode.Restart), label = "t")
    }
    val editable = onChange != null
    val change by rememberUpdatedState(onChange)
    var open by remember { mutableStateOf<Part?>(null) }
    var lastTouch by remember { mutableIntStateOf(0) }
    var typing by rememberSaveable { mutableStateOf(false) }
    fun set(h: Int, m: Int) = change?.invoke(((h % 24) + 24) % 24, ((m % 60) + 60) % 60)
    /** Moves the time by [d] minutes, across hours and midnight. */
    fun shift(d: Int) = Math.floorMod(hour * 60 + minute + d, 24 * 60).let { set(it / 60, it % 60) }

    // The wheel closes by itself after a few quiet seconds.
    LaunchedEffect(open, lastTouch) {
        if (open != null) {
            delay(5_000)
            open = null
        }
    }

    val pm = hour >= 12
    val shownHour = if (is24) hour else (hour % 12).let { if (it == 0) 12 else it }
    val amPm = remember { DateFormatSymbols.getInstance(Locale.getDefault()).amPmStrings }
    // Big, but not scaled again by the font-size setting (it would no longer fit).
    val big = with(LocalDensity.current) { 76.dp.toSp() }
    val timeStyle = TextStyle(fontFamily = TimeSerif, fontWeight = FontWeight.Medium, fontSize = big, color = Cream, fontFeatureSettings = "lnum, tnum")

    Box(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0x000B1026), Color(0x661A2448))))
            // A tap anywhere else in the header closes an open wheel.
            .then(if (open != null) Modifier.pointerInput(Unit) { detectTapGestures { open = null } } else Modifier)
            .semantics {
                if (editable) customActions = listOf(CustomAccessibilityAction(str(R.string.time_type)) { typing = true; true })
            },
    ) {
        Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(width = 64.dp, height = 40.dp).clearAndSetSemantics { }) { ornament(t.value) }

            Row(timeModifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                TimeNumber(
                    value = shownHour,
                    range = if (is24) 0..23 else 1..12,
                    part = Part.HOURS,
                    open = open == Part.HOURS,
                    style = timeStyle,
                    editable = editable,
                    reduce = reduce,
                    onOpen = { open = it; lastTouch++ },
                    onTouch = { lastTouch++ },
                    onStep = { d -> set(hour + d, minute) },
                    onValue = { v -> set(if (is24) v else (v % 12) + if (pm) 12 else 0, minute) },
                )
                Text(":", style = timeStyle.copy(color = Cream.copy(alpha = 0.7f)), modifier = Modifier.padding(horizontal = 2.dp).clearAndSetSemantics { })
                TimeNumber(
                    value = minute,
                    range = 0..59,
                    part = Part.MINUTES,
                    open = open == Part.MINUTES,
                    style = timeStyle,
                    editable = editable,
                    reduce = reduce,
                    onOpen = { open = it; lastTouch++ },
                    onTouch = { lastTouch++ },
                    onStep = { d -> shift(d) },
                    onValue = { v -> set(hour, v) },
                )
                if (!is24) {
                    Text(
                        if (pm) amPm[1] else amPm[0],
                        style = TextStyle(fontFamily = TimeSerif, fontSize = with(LocalDensity.current) { 22.dp.toSp() }, color = Cream.copy(alpha = 0.8f)),
                        modifier = Modifier
                            .padding(start = 6.dp, top = 22.dp)
                            .then(if (editable) Modifier.clickable(onClickLabel = str(R.string.time_toggle_am_pm)) { set(hour + 12, minute) } else Modifier)
                            .padding(6.dp),
                    )
                }
            }

            // A thin line with a small four-point star.
            Canvas(Modifier.fillMaxWidth(0.62f).height(14.dp).clearAndSetSemantics { }) {
                val y = size.height / 2
                drawLine(Cream.copy(alpha = 0.45f), Offset(0f, y), Offset(size.width / 2 - 12.dp.toPx(), y), 1.dp.toPx())
                drawLine(Cream.copy(alpha = 0.45f), Offset(size.width / 2 + 12.dp.toPx(), y), Offset(size.width, y), 1.dp.toPx())
                sparkle(Offset(size.width / 2, y), 6.dp.toPx(), Cream.copy(alpha = 0.85f))
            }

            // The pill: bell | Rings in 7 h 30 min (updates live).
            Row(
                Modifier
                    .padding(top = 8.dp)
                    .border(BorderStroke(1.dp, Cream.copy(alpha = 0.55f)), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("🔔", fontSize = 14.sp, modifier = Modifier.clearAndSetSemantics { })
                Box(Modifier.padding(horizontal = 10.dp).width(1.dp).height(16.dp).background(Cream.copy(alpha = 0.45f)))
                Text(ringsIn, color = Cream, fontSize = 15.sp, maxLines = 1)
            }

            if (editable) {
                // Quick chips, then "Type time".
                FlowRow(
                    Modifier.padding(top = 10.dp, start = 16.dp, end = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val chip = @Composable { text: String, desc: String, action: () -> Unit ->
                        Surface(
                            onClick = { open = null; action() },
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, Cream.copy(alpha = 0.3f)),
                            modifier = Modifier.semantics { contentDescription = desc },
                        ) { Text(text, color = Cream.copy(alpha = 0.9f), fontSize = 14.sp, maxLines = 1, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) }
                    }
                    for ((h, m) in listOf(6 to 0, 6 to 30, 7 to 0)) {
                        val text = "%d:%02d".format(h, m)
                        chip(text, str(R.string.time_set_to, text)) { set(h, m) }
                    }
                    chip("+" + str(R.string.x_min, 15), "+" + str(R.string.x_min, 15)) { shift(15) }
                    chip("−" + str(R.string.x_min, 15), "−" + str(R.string.x_min, 15)) { shift(-15) }
                    chip("⌨ " + str(R.string.time_type), str(R.string.time_type)) { typing = true }
                }
            }

            // Dark water with a slow ripple.
            Canvas(Modifier.fillMaxWidth().height(22.dp).padding(top = 6.dp).clearAndSetSemantics { }) { water(t.value) }
        }
    }

    if (typing && onChange != null) {
        val state = rememberTimePickerState(hour, minute, is24)
        AlertDialog(
            onDismissRequest = { typing = false },
            title = { Text(str(R.string.time_type)) },
            text = { TimeInput(state = state) },
            confirmButton = { TextButton(onClick = { typing = false; set(state.hour, state.minute) }) { Text(stringResource(android.R.string.ok)) } },
            dismissButton = { TextButton(onClick = { typing = false }) { Text(str(R.string.cancel)) } },
        )
    }
}

/**
 * One number of the time. Closed: the big serif digits; a tap opens the wheel, a clear vertical
 * swipe that starts on it steps the value (up = more). Open: an in-place looping wheel.
 */
@Composable
private fun TimeNumber(
    value: Int,
    range: IntRange,
    part: Part,
    open: Boolean,
    style: TextStyle,
    editable: Boolean,
    reduce: Boolean,
    onOpen: (Part?) -> Unit,
    onTouch: () -> Unit,
    onStep: (Int) -> Unit,
    onValue: (Int) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val label = str(if (part == Part.HOURS) R.string.time_hours else R.string.time_minutes)
    val text = "%02d".format(value)
    if (open && editable) {
        Wheel(value, range, style, onValue = { onTouch(); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onValue(it) }, onClose = { onOpen(null) })
        return
    }
    val step by rememberUpdatedState(onStep)
    val current by rememberUpdatedState(value)
    Text(
        text,
        style = style,
        modifier = Modifier
            .then(
                if (!editable) Modifier else Modifier
                    // Only a drag that starts here, past the touch slop, changes the value.
                    .pointerInput(Unit) {
                        var acc = 0f
                        val stepPx = 26.dp.toPx()
                        detectVerticalDragGestures(onDragStart = { acc = 0f }) { change, dy ->
                            change.consume()
                            acc += dy
                            while (acc <= -stepPx) { acc += stepPx; step(1); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                            while (acc >= stepPx) { acc -= stepPx; step(-1); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                        }
                    }
                    .clickable(onClickLabel = str(R.string.time_change_x, label)) { onOpen(part) },
            )
            .semantics {
                contentDescription = label
                stateDescription = text
                if (editable) {
                    progressBarRangeInfo = ProgressBarRangeInfo(current.toFloat(), range.first.toFloat()..range.last.toFloat(), steps = range.count() - 2)
                    setProgress { v -> onValue(v.roundToInt().coerceIn(range)); true }
                    onClick(str(R.string.time_change_x, label)) { onOpen(part); true }
                }
            },
    )
}

/** Three rows: the centre value large and bright, the neighbours small and faded; loops, snaps. */
@Composable
private fun Wheel(value: Int, range: IntRange, style: TextStyle, onValue: (Int) -> Unit, onClose: () -> Unit) {
    val n = range.count()
    val rowH = 50.dp
    val rowPx = with(LocalDensity.current) { rowH.toPx() }
    val mid = Int.MAX_VALUE / 2
    val centerStart = mid - mid % n + (value - range.first)
    val state = rememberLazyListState(centerStart - 1)
    val fling = rememberSnapFlingBehavior(state)
    val scope = rememberCoroutineScope()
    val center by remember { derivedStateOf { state.firstVisibleItemIndex + 1 + if (state.firstVisibleItemScrollOffset > rowPx / 2) 1 else 0 } }
    val latest by rememberUpdatedState(onValue)
    LaunchedEffect(state) {
        snapshotFlow { center }.distinctUntilChanged().drop(1).collect { latest(range.first + Math.floorMod(it, n)) }
    }
    LazyColumn(
        state = state,
        flingBehavior = fling,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.height(rowH * 3).width(with(LocalDensity.current) { (style.fontSize.toPx() * 1.15f).toDp() }),
    ) {
        items(Int.MAX_VALUE) { i ->
            val v = range.first + Math.floorMod(i, n)
            val isCenter = i == center
            Box(
                Modifier
                    .height(rowH)
                    .fillMaxWidth()
                    .clickable { if (isCenter) onClose() else scope.launch { state.animateScrollToItem(i - 1) } },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "%02d".format(v),
                    style = if (isCenter) style.copy(fontSize = style.fontSize * 0.78f) else style.copy(fontSize = style.fontSize * 0.38f, color = style.color.copy(alpha = 0.4f)),
                    maxLines = 1,
                )
            }
        }
    }
}

/** A four-point sparkle centred on [c]. */
private fun DrawScope.sparkle(c: Offset, r: Float, color: Color) {
    val k = r * 0.28f
    val p = Path().apply {
        moveTo(c.x, c.y - r)
        quadraticTo(c.x + k * 0.3f, c.y - k * 0.3f, c.x + r, c.y)
        quadraticTo(c.x + k * 0.3f, c.y + k * 0.3f, c.x, c.y + r)
        quadraticTo(c.x - k * 0.3f, c.y + k * 0.3f, c.x - r, c.y)
        quadraticTo(c.x - k * 0.3f, c.y - k * 0.3f, c.x, c.y - r)
        close()
    }
    drawPath(p, color)
}

/** A water drop in a thin ~120° arc with three sparkles; a drip forms and falls inside the drop. */
private fun DrawScope.ornament(t: Float) {
    val w = size.width
    val h = size.height
    val cream = Cream.copy(alpha = 0.7f)
    val c = Offset(w / 2, h * 0.95f)
    val r = h * 0.85f
    drawArc(cream, 210f, 120f, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(1.dp.toPx(), cap = StrokeCap.Round))
    for (deg in listOf(225f, 270f, 315f)) {
        val a = deg * PI.toFloat() / 180f
        sparkle(Offset(c.x + r * cos(a), c.y + r * sin(a)), if (deg == 270f) 3.2.dp.toPx() else 2.4.dp.toPx(), cream)
    }
    // The drop.
    val top = Offset(w / 2, h * 0.3f)
    val dr = h * 0.2f
    val bottom = Offset(w / 2, h * 0.88f)
    val drop = Path().apply {
        moveTo(top.x, top.y)
        cubicTo(top.x + dr * 0.4f, top.y + dr * 0.9f, bottom.x + dr, bottom.y - dr * 1.4f, bottom.x + dr, bottom.y - dr)
        cubicTo(bottom.x + dr, bottom.y - dr * 0.45f, bottom.x + dr * 0.55f, bottom.y, bottom.x, bottom.y)
        cubicTo(bottom.x - dr * 0.55f, bottom.y, bottom.x - dr, bottom.y - dr * 0.45f, bottom.x - dr, bottom.y - dr)
        cubicTo(bottom.x - dr, bottom.y - dr * 1.4f, top.x - dr * 0.4f, top.y + dr * 0.9f, top.x, top.y)
        close()
    }
    drawPath(drop, cream, style = Stroke(1.dp.toPx()))
    // The drip: forms near the top, falls, fades at the bottom (most of the loop it rests).
    val fall = ((t - 0.55f) / 0.35f).coerceIn(0f, 1f)
    val form = (t / 0.55f).coerceIn(0f, 1f)
    clipPath(drop) {
        val y = top.y + dr * 0.8f + (bottom.y - top.y - dr * 1.1f) * fall * fall
        drawCircle(cream.copy(alpha = 0.8f * (1 - fall * 0.6f)), dr * 0.16f * (0.4f + 0.6f * form), Offset(top.x, y))
    }
}

/** A dark water surface with a soft ripple spreading every few seconds. */
private fun DrawScope.water(t: Float) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color(0x00060B1E), Color(0x99060B1E))))
    drawLine(Cream.copy(alpha = 0.12f), Offset(w * 0.1f, h * 0.35f), Offset(w * 0.9f, h * 0.35f), 1.dp.toPx())
    for (k in 0..1) {
        val p = (t + k * 0.5f) % 1f
        val rw = w * (0.08f + 0.5f * p)
        drawOval(Cream.copy(alpha = 0.22f * (1 - p)), Offset(w / 2 - rw / 2, h * 0.35f - rw * 0.06f), Size(rw, rw * 0.12f), style = Stroke(1.dp.toPx()))
    }
}
