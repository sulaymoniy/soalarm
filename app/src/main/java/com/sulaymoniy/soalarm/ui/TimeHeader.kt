package com.sulaymoniy.soalarm.ui

import android.text.format.DateFormat
import androidx.compose.ui.draw.clipToBounds
import kotlin.math.abs
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.draggable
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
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
    /** 0 = fully shown, 1 = scrolled away (ornament, chips and ripple fade out). Read while drawing only. */
    collapse: () -> Float = { 0f },
    /** Pixels the ripple is pushed down while the page scrolls, so it moves slower (parallax). */
    parallax: () -> Float = { 0f },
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
            // The parallax water (and an open wheel) never draw outside the header.
            .clipToBounds()
            // A tap anywhere else in the header closes an open wheel.
            .then(if (open != null) Modifier.pointerInput(Unit) { detectTapGestures { open = null } } else Modifier)
            .semantics {
                if (editable) customActions = listOf(CustomAccessibilityAction(str(R.string.time_type)) { typing = true; true })
            },
    ) {
        Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(width = 64.dp, height = 40.dp).graphicsLayer { alpha = (1f - collapse() * 1.5f).coerceIn(0f, 1f) }.clearAndSetSemantics { }) { ornament(t.value) }

            // Both numbers sit in identical cells measured from "00", so they share one baseline
            // and centre line; each wheel turns inside its own column.
            val tm = rememberTextMeasurer()
            val digits = remember(timeStyle) { tm.measure("00", timeStyle) }
            val cellW = with(LocalDensity.current) { (digits.size.width * 1.06f).toDp() }
            val cellH = with(LocalDensity.current) { digits.size.height.toDp() }
            Row(timeModifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                NumberWheel(
                    value = shownHour,
                    range = if (is24) 0..23 else 1..12,
                    label = str(R.string.time_hours),
                    open = open == Part.HOURS,
                    style = timeStyle,
                    cellW = cellW,
                    cellH = cellH,
                    editable = editable,
                    reduce = reduce,
                    onToggleOpen = { open = if (open == Part.HOURS) null else Part.HOURS; lastTouch++ },
                    onTouch = { lastTouch++ },
                    onValue = { v -> set(if (is24) v else (v % 12) + if (pm) 12 else 0, minute) },
                )
                // The colon, centred on the digits (a serif colon sits a little low on its own).
                Text(
                    ":",
                    style = timeStyle.copy(color = Cream.copy(alpha = 0.7f)),
                    modifier = Modifier.padding(horizontal = 4.dp).offset(y = -(cellH * 0.05f)).clearAndSetSemantics { },
                )
                NumberWheel(
                    value = minute,
                    range = 0..59,
                    label = str(R.string.time_minutes),
                    open = open == Part.MINUTES,
                    style = timeStyle,
                    cellW = cellW,
                    cellH = cellH,
                    editable = editable,
                    reduce = reduce,
                    onToggleOpen = { open = if (open == Part.MINUTES) null else Part.MINUTES; lastTouch++ },
                    onTouch = { lastTouch++ },
                    onValue = { v -> set(hour, v) },
                )
                if (!is24) {
                    Text(
                        if (pm) amPm[1] else amPm[0],
                        style = TextStyle(fontFamily = TimeSerif, fontSize = with(LocalDensity.current) { 22.dp.toSp() }, color = Cream.copy(alpha = 0.8f)),
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .offset(y = cellH * 0.18f)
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
                    .graphicsLayer { alpha = (1f - collapse()).coerceIn(0f, 1f) }
                    .border(BorderStroke(1.dp, Cream.copy(alpha = 0.55f)), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("🔔", fontSize = 14.sp, modifier = Modifier.clearAndSetSemantics { })
                Box(Modifier.padding(horizontal = 10.dp).width(1.dp).height(16.dp).background(Cream.copy(alpha = 0.45f)))
                Text(ringsIn, color = Cream, fontSize = 15.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }

            if (editable) {
                // Quick chips, then "Type time".
                FlowRow(
                    Modifier.padding(top = 10.dp, start = 16.dp, end = 16.dp).graphicsLayer { alpha = (1f - collapse() * 1.2f).coerceIn(0f, 1f) },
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
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .padding(top = 6.dp)
                    // Parallax: the water lags behind the content as the page scrolls.
                    .graphicsLayer { translationY = parallax(); alpha = (1f - collapse()).coerceIn(0f, 1f) }
                    .clearAndSetSemantics { },
            ) { water(t.value) }
        }
    }

    if (typing && onChange != null) {
        TypeTimeDialog(hour, minute, is24, onDone = { h, m -> typing = false; set(h, m) }, onDismiss = { typing = false })
    }
}

/**
 * "Type time": hour and minute fields. The field you move to is selected, so typing replaces it
 * (Material's TimeInput kept the old minutes after the hour auto-advanced, so typing 0715 gave
 * 07:00). An hour that can't take a second digit moves on at once; OK waits for a valid time.
 */
@Composable
private fun TypeTimeDialog(hour: Int, minute: Int, is24: Boolean, onDone: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    val initH = if (is24) hour else (hour + 11) % 12 + 1
    fun all(s: String) = androidx.compose.ui.text.input.TextFieldValue(s, androidx.compose.ui.text.TextRange(0, s.length))
    var h by remember { mutableStateOf(all("%02d".format(initH))) }
    var m by remember { mutableStateOf(all("%02d".format(minute))) }
    var pm by remember { mutableStateOf(hour >= 12) }
    val hFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val mFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { hFocus.requestFocus() }
    val hours = if (is24) 0..23 else 1..12
    val hv = h.text.toIntOrNull()
    val mv = m.text.toIntOrNull()
    val valid = hv != null && mv != null && hv in hours && mv in 0..59
    fun confirm() {
        if (!valid) return
        val h24 = if (is24) hv!! else hv!! % 12 + if (pm) 12 else 0
        onDone(h24, mv!!)
    }
    val numberStyle = MaterialTheme.typography.displaySmall.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    val digitsOnly = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str(R.string.time_type)) },
        text = {
            androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = h,
                        onValueChange = { v ->
                            val d = v.text.filter(Char::isDigit).take(2)
                            h = androidx.compose.ui.text.input.TextFieldValue(d, androidx.compose.ui.text.TextRange(d.length))
                            // Two digits, or a first digit no hour can follow ("3"+ in 24 h, "2"+ in 12 h).
                            if (d.length == 2 || (d.length == 1 && d[0].digitToInt() > hours.last / 10)) {
                                m = all(m.text)
                                mFocus.requestFocus()
                            }
                        },
                        textStyle = numberStyle,
                        singleLine = true,
                        keyboardOptions = digitsOnly.copy(imeAction = androidx.compose.ui.text.input.ImeAction.Next),
                        supportingText = { Text(str(R.string.time_hour)) },
                        modifier = Modifier.width(104.dp).focusRequester(hFocus)
                            .onFocusChanged { if (it.isFocused) h = all(h.text) },
                    )
                    Text(":", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(bottom = 22.dp))
                    androidx.compose.material3.OutlinedTextField(
                        value = m,
                        onValueChange = { v ->
                            val d = v.text.filter(Char::isDigit).take(2)
                            m = androidx.compose.ui.text.input.TextFieldValue(d, androidx.compose.ui.text.TextRange(d.length))
                        },
                        textStyle = numberStyle,
                        singleLine = true,
                        keyboardOptions = digitsOnly.copy(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { confirm() }),
                        supportingText = { Text(str(R.string.time_minute)) },
                        modifier = Modifier.width(104.dp).focusRequester(mFocus)
                            .onFocusChanged { if (it.isFocused) m = all(m.text) },
                    )
                }
                if (!is24) {
                    val ampm = java.text.DateFormatSymbols.getInstance().amPmStrings
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.FilterChip(selected = !pm, onClick = { pm = false }, label = { Text(ampm[0]) })
                        androidx.compose.material3.FilterChip(selected = pm, onClick = { pm = true }, label = { Text(ampm[1]) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = ::confirm, enabled = valid) { Text(stringResource(android.R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(str(R.string.cancel)) } },
    )
}

/**
 * One number of the time, always in the same box (same size, baseline and centre for hours and
 * minutes). Closed: only the selected value. A vertical drag that starts on it (past the touch
 * slop) spins it like a wheel (up = more) and shows the neighbours while it moves; a tap opens
 * it (neighbours stay visible, tap one to step). The selected value is never clipped or faded.
 */
@Composable
private fun NumberWheel(
    value: Int,
    range: IntRange,
    label: String,
    open: Boolean,
    style: TextStyle,
    cellW: Dp,
    cellH: Dp,
    editable: Boolean,
    reduce: Boolean,
    onToggleOpen: () -> Unit,
    onTouch: () -> Unit,
    onValue: (Int) -> Unit,
) {
    val n = range.count()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val stepPx = with(density) { (cellH * 0.6f).toPx() }
    val scope = rememberCoroutineScope()
    // Continuous position on the wheel; the selected value is round(pos).
    var pos by remember { mutableFloatStateOf((value - range.first).toFloat()) }
    var moving by remember { mutableStateOf(false) }
    var settle by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val emit by rememberUpdatedState(onValue)
    var lastIndex by remember { mutableIntStateOf(Math.floorMod(value - range.first, n)) }

    fun selectedIndex() = Math.floorMod(pos.roundToInt(), n)
    fun publish() {
        val i = selectedIndex()
        if (i != lastIndex) {
            lastIndex = i
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            emit(range.first + i)
        }
    }
    fun settleTo(target: Float) {
        settle?.cancel()
        if (reduce) { pos = target; publish(); moving = false; return }
        settle = scope.launch {
            androidx.compose.animation.core.animate(pos, target, animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 500f)) { v, _ -> pos = v; publish() }
            moving = false
        }
    }
    // The value changed elsewhere (chips, typing, AM/PM): turn the wheel the short way round.
    LaunchedEffect(value) {
        val want = Math.floorMod(value - range.first, n)
        if (want != selectedIndex() && !moving) {
            val base = pos.roundToInt()
            var d = Math.floorMod(want - Math.floorMod(base, n), n)
            if (d > n / 2) d -= n
            lastIndex = want
            pos = (base + d).toFloat()
        }
    }

    val dragState = androidx.compose.foundation.gestures.rememberDraggableState { dy ->
        pos -= dy / stepPx
        publish()
        onTouch()
    }
    val showNeighbours = open || moving
    val text = "%02d".format(value)
    Box(
        Modifier
            .size(cellW, cellH)
            .then(
                if (!editable) Modifier else Modifier
                    .draggable(
                        dragState,
                        androidx.compose.foundation.gestures.Orientation.Vertical,
                        onDragStarted = { settle?.cancel(); moving = true },
                        onDragStopped = { velocity ->
                            // A flick carries on a few values, then snaps.
                            val carry = (-velocity / stepPx * 0.18f).coerceIn(-12f, 12f)
                            settleTo((pos + carry).roundToInt().toFloat())
                        },
                    )
                    // No ripple circle: the wheel itself is the feedback.
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        onClickLabel = str(R.string.time_change_x, label),
                    ) { onToggleOpen() },
            )
            .clearAndSetSemantics {
                contentDescription = label
                stateDescription = text
                if (editable) {
                    progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), range.first.toFloat()..range.last.toFloat(), steps = n - 2)
                    setProgress { v -> emit(v.roundToInt().coerceIn(range)); true }
                    onClick(str(R.string.time_change_x, label)) { onToggleOpen(); true }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (showNeighbours) {
            // Two thin lines just above and below the selected value, only under this number.
            Canvas(Modifier.size(cellW, cellH)) {
                val inset = size.width * 0.08f
                drawLine(Cream.copy(alpha = 0.25f), Offset(inset, 1.dp.toPx()), Offset(size.width - inset, 1.dp.toPx()), 1.dp.toPx())
                drawLine(Cream.copy(alpha = 0.25f), Offset(inset, size.height - 1.dp.toPx()), Offset(size.width - inset, size.height - 1.dp.toPx()), 1.dp.toPx())
            }
        }
        val base = pos.roundToInt()
        for (k in if (showNeighbours) -2..2 else 0..0) {
            val i = base + k
            val d = i - pos // in steps; + = below the centre
            val far = abs(d)
            // Selected: full size, never faded. Neighbours: smaller and faded; a third one only
            // fades in while it's turning into view.
            val scale = 1f - 0.68f * far.coerceAtMost(1f)
            val alpha = (if (far <= 0.5f) 1f else 1f - 0.65f * (far - 0.5f)) * ((1.6f - far) / 0.2f).coerceIn(0f, 1f)
            Text(
                "%02d".format(range.first + Math.floorMod(i, n)),
                style = style,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .wrapContentSize(unbounded = true)
                    .graphicsLayer {
                        translationY = d * stepPx
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha.coerceIn(0f, 1f)
                    },
            )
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

/** The compact sticky bar the header collapses into: "07:30 · Rings in 2 h 11 min". */
@Composable
fun TimeBar(hour: Int, minute: Int, ringsIn: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val context = LocalContext.current
    val is24 = remember { DateFormat.is24HourFormat(context) }
    val time = remember(hour, minute, is24) {
        java.time.LocalTime.of(hour, minute).format(java.time.format.DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a", Locale.getDefault()))
    }
    Row(
        modifier
            .fillMaxWidth()
            .background(Color(0xFF0B1026))
            .clickable(onClickLabel = str(R.string.time_change_x, str(R.string.time)), onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(time, style = TextStyle(fontFamily = TimeSerif, fontWeight = FontWeight.Medium, fontSize = 26.sp, color = Cream, fontFeatureSettings = "lnum, tnum"), maxLines = 1)
        Text("  ·  ", color = Cream.copy(alpha = 0.5f), maxLines = 1)
        Text(ringsIn, color = Cream.copy(alpha = 0.85f), fontSize = 14.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    }
}
