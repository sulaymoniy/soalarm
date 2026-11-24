package com.sulaymoniy.soalarm.ui

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sulaymoniy.soalarm.ring.Wallpaper
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.AlarmSound
import com.sulaymoniy.soalarm.alarm.AlarmTime
import com.sulaymoniy.soalarm.data.Alarm
import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.data.Days
import com.sulaymoniy.soalarm.ring.MathGenerator
import com.sulaymoniy.soalarm.ring.MathLevel
import com.sulaymoniy.soalarm.ring.Challenges
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.ui.theme.rememberHaptics
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.sulaymoniy.soalarm.ring.NEEDS_REAR_CAMERA
import com.sulaymoniy.soalarm.ring.hasRearCamera
import com.sulaymoniy.soalarm.ring.StairsChallenge
import com.sulaymoniy.soalarm.ring.PushupChallenge
import com.sulaymoniy.soalarm.alarm.PromiseReminder
import com.sulaymoniy.soalarm.alarm.PromiseStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.sulaymoniy.soalarm.ring.Wallpapers
import java.time.LocalTime
import java.time.format.TextStyle
import kotlin.math.roundToInt

/** Add or edit one alarm. [initial] is null for a new alarm. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmEditorScreen(
    initial: Alarm?,
    onCancel: () -> Unit,
    onSave: (Alarm) -> Unit,
    onDelete: (Alarm) -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val start = initial ?: LocalTime.now().plusHours(1).let { Alarm(hour = it.hour, minute = 0) }
    val timeState = rememberTimePickerState(
        initialHour = start.hour,
        initialMinute = start.minute,
        is24Hour = DateFormat.is24HourFormat(context),
    )
    var days by rememberSaveable { mutableIntStateOf(start.days) }
    var label by rememberSaveable { mutableStateOf(start.label) }
    var soundUri by rememberSaveable { mutableStateOf(start.soundUri) }
    var challengeType by rememberSaveable {
        mutableStateOf(
            // No rear camera: camera challenges aren't offered, so start from math instead.
            if (!hasRearCamera(context) && start.challengeType in CAMERA_CHALLENGES) Challenge.MATH else start.challengeType,
        )
    }
    var mathLevel by rememberSaveable { mutableIntStateOf(start.mathLevel) }
    var mathCount by rememberSaveable { mutableIntStateOf(start.mathCount) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val preview = remember { SoundPreview(context) }
    var previewing by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { preview.release() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        preview.stop()
        previewing = false
    }
    var wallpaperType by rememberSaveable { mutableStateOf(start.wallpaperType) }
    var wallpaperId by rememberSaveable { mutableStateOf(start.wallpaperId) }
    var wallpaperUri by rememberSaveable { mutableStateOf(start.wallpaperUri) }
    var showWallpaperPicker by rememberSaveable { mutableStateOf(false) }
    var emoji by rememberSaveable { mutableStateOf(start.emoji) }
    var volume by rememberSaveable { mutableIntStateOf(start.volume) }
    var vibrate by rememberSaveable { mutableStateOf(start.vibrate) }
    var gentle by rememberSaveable { mutableIntStateOf(start.gentleWakeSeconds) }
    var snoozeMinutes by rememberSaveable { mutableIntStateOf(start.snoozeMinutes) }
    var snoozeMax by rememberSaveable { mutableIntStateOf(start.snoozeMaxCount) }
    var scanCode by rememberSaveable { mutableStateOf(start.scanCodeValue) }
    var stairsSteps by rememberSaveable { mutableIntStateOf(start.stairsSteps) }
    var pushupCount by rememberSaveable { mutableIntStateOf(start.pushupCount) }
    var smartWake by rememberSaveable { mutableIntStateOf(start.smartWakeMinutes) }
    var promise by rememberSaveable { mutableStateOf(PromiseReminder.current(context).orEmpty()) }
    val promiseBefore = remember { promise }
    var showScanRegister by rememberSaveable { mutableStateOf(false) }

    if (showScanRegister) {
        BackHandler { showScanRegister = false }
        ScanRegisterScreen(
            onDone = { scanCode = it; showScanRegister = false },
            onCancel = { showScanRegister = false },
        )
        return
    }

    if (showWallpaperPicker) {
        BackHandler { showWallpaperPicker = false }
        WallpaperPickerScreen(
            current = WallpaperChoice(wallpaperType, wallpaperId, wallpaperUri),
            onDone = {
                wallpaperType = it.type
                wallpaperId = it.id
                wallpaperUri = it.uri
                showWallpaperPicker = false
            },
            onCancel = { showWallpaperPicker = false },
        )
        return
    }

    if (showPicker) {
        BackHandler { showPicker = false }
        LaunchedEffect(Unit) { preview.stop(); previewing = false }
        SoundPickerScreen(
            current = soundUri,
            onDone = { soundUri = it; showPicker = false },
            onCancel = { showPicker = false },
        )
        return
    }

    val draft = (initial ?: Alarm(hour = 0, minute = 0)).copy(
        hour = timeState.hour,
        minute = timeState.minute,
        days = days,
        label = label.trim(),
        enabled = true,
        soundUri = soundUri,
        challengeType = challengeType,
        mathLevel = mathLevel,
        mathCount = mathCount,
        wallpaperType = wallpaperType,
        wallpaperId = wallpaperId,
        wallpaperUri = wallpaperUri,
        emoji = emoji.trim(),
        volume = volume,
        vibrate = vibrate,
        gentleWakeSeconds = gentle,
        snoozeMinutes = snoozeMinutes,
        snoozeMaxCount = snoozeMax,
        scanCodeValue = scanCode,
        stairsSteps = stairsSteps,
        pushupCount = pushupCount,
        smartWakeMinutes = smartWake,
    ).let { a ->
        // A changed time or repeat pattern makes an old "Skip once" meaningless.
        val sameSchedule = initial != null && a.hour == initial.hour && a.minute == initial.minute && a.days == initial.days
        if (sameSchedule) a else a.copy(skipNextUntil = 0)
    }
    val haptics = rememberHaptics()
    val canSave = challengeType != Challenge.SCAN || !scanCode.isNullOrEmpty()

    // Water ripple from the Save button (~600 ms), then the alarm is saved.
    val reduceMotion = rememberReduceMotion()
    var saveCenter by remember { mutableStateOf(Offset.Zero) }
    var rippleFrom by remember { mutableStateOf<Offset?>(null) }
    val ripple = remember { Animatable(0f) }
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (initial == null) "New alarm" else "Edit alarm") },
                navigationIcon = { TextButton(onClick = onCancel) { Text("Cancel") } },
            )
        },
        bottomBar = {
            // Sticky Save, always reachable however far the form is scrolled.
            Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
                Button(
                    onClick = {
                        // The promise belongs to the day, not the alarm: save it on its own.
                        if (promise.isNotBlank() && promise != promiseBefore) {
                            val text = promise
                            val app = context.applicationContext
                            PromiseStore.save(app, PromiseReminder.targetDate(), text)
                            CoroutineScope(Dispatchers.IO).launch { runCatching { PromiseReminder.savePromise(app, text) } }
                        }
                        if (rippleFrom == null) {
                            haptics.ripple()
                            if (reduceMotion) {
                                onSave(draft)
                            } else {
                                rippleFrom = saveCenter
                                val saved = draft
                                scope.launch {
                                    ripple.animateTo(1f, tween(600))
                                    onSave(saved)
                                }
                            }
                        }
                    },
                    enabled = canSave,
                    modifier = Modifier
                        .onGloballyPositioned { saveCenter = it.boundsInRoot().center }
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .height(52.dp),
                ) {
                    Text(if (canSave) "Save" else "Register a code to save", fontWeight = FontWeight.Bold)
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Optional water clock (Settings → Look & feel); the standard picker otherwise.
            val waterClock = remember { Prefs.get(context).waterClock }
            if (waterClock) {
                WaterClockPicker(timeState.hour, timeState.minute) { h, m ->
                    timeState.hour = h
                    timeState.minute = m
                }
            } else {
                TimePicker(state = timeState)
            }

            Text(
                AlarmTime.ringsInText(AlarmTime.nextTrigger(draft)),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )

            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Repeat: ${AlarmTime.daysText(days)}", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Days.ORDER.forEach { day ->
                        DayToggle(
                            letter = day.getDisplayName(TextStyle.NARROW, locale),
                            description = day.getDisplayName(TextStyle.FULL, locale),
                            selected = Days.has(days, day),
                            onClick = { days = Days.toggle(days, day) },
                        )
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = emoji,
                    onValueChange = { emoji = it.take(8) },
                    label = { Text("Emoji") },
                    placeholder = { Text("☀️") },
                    singleLine = true,
                    modifier = Modifier.width(96.dp),
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(40) },
                    label = { Text("Label (optional)") },
                    placeholder = { Text("e.g. Work") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Surface(
                onClick = { showPicker = true },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.sound_row_title), style = MaterialTheme.typography.labelMedium)
                        Text(
                            AlarmSound.name(context, soundUri),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    FilledTonalIconButton(
                        onClick = {
                            if (previewing) {
                                preview.stop()
                                previewing = false
                            } else {
                                previewing = true
                                preview.volume = volume / 100f
                                scope.launch { preview.play(soundUri) { previewing = false } }
                            }
                        },
                    ) { Text(if (previewing) "■" else "▶", fontWeight = FontWeight.Bold) }
                    Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            SoundSettings(
                volume = volume,
                onVolume = { volume = it; preview.volume = it / 100f },
                vibrate = vibrate,
                onVibrate = { vibrate = it },
                gentle = gentle,
                onGentle = { gentle = it },
            )

            SmartWakeSettings(
                minutes = smartWake,
                onMinutes = { smartWake = it },
                hour = timeState.hour,
                minute = timeState.minute,
            )

            SnoozeSettings(
                minutes = snoozeMinutes,
                onMinutes = { snoozeMinutes = it },
                maxCount = snoozeMax,
                onMaxCount = { snoozeMax = it },
            )

            Surface(
                onClick = { showWallpaperPicker = true },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(width = 45.dp, height = 80.dp)
                            .clip(MaterialTheme.shapes.small),
                    ) {
                        if (wallpaperType == Wallpapers.NONE) {
                            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
                        } else {
                            Wallpaper(wallpaperType, wallpaperId, wallpaperUri, thumbnail = true)
                        }
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text("Ring wallpaper", style = MaterialTheme.typography.labelMedium)
                        Text(
                            Wallpapers.name(wallpaperType, wallpaperId),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            ChallengeSection(
                challengeType = challengeType,
                mathLevel = mathLevel,
                mathCount = mathCount,
                onType = { challengeType = it },
                onLevel = { mathLevel = it },
                onCount = { mathCount = it },
                scanCode = scanCode,
                onRegisterScan = { showScanRegister = true },
                stairsSteps = stairsSteps,
                onStairsSteps = { stairsSteps = it },
                pushupCount = pushupCount,
                onPushupCount = { pushupCount = it },
                promise = promise,
                onPromise = { promise = it },
            )

            if (initial != null) {
                OutlinedButton(
                    onClick = { onDelete(initial) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
                    Text("Delete alarm", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
    SaveRipple(rippleFrom, ripple.value)
    }
}

/** Rings of water spreading from [from] across the screen; [progress] 0..1. Decorative only. */
@Composable
private fun SaveRipple(from: Offset?, progress: Float) {
    if (from == null || progress <= 0f) return
    val color = MaterialTheme.colorScheme.primaryContainer
    Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        val far = maxOf(
            (from - Offset(0f, 0f)).getDistance(),
            (from - Offset(size.width, 0f)).getDistance(),
            (from - Offset(0f, size.height)).getDistance(),
            (from - Offset(size.width, size.height)).getDistance(),
        )
        val fade = 1f - progress
        drawCircle(color.copy(alpha = 0.18f * fade), radius = far * progress, center = from)
        for (k in 0 until 3) {
            val p = (progress - k * 0.12f).coerceAtLeast(0f)
            if (p > 0f) {
                drawCircle(
                    color.copy(alpha = 0.55f * fade),
                    radius = far * p,
                    center = from,
                    style = Stroke(width = 6.dp.toPx() * (1f - p * 0.6f)),
                )
            }
        }
    }
}

@Composable
private fun DayToggle(letter: String, description: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        // Screen readers read the full day name instead of one letter.
        modifier = Modifier
            .size(42.dp)
            .semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(letter, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** How the alarm is stopped: wash hands (camera) or a math challenge with level and count. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChallengeSection(
    challengeType: String,
    mathLevel: Int,
    mathCount: Int,
    onType: (String) -> Unit,
    onLevel: (Int) -> Unit,
    onCount: (Int) -> Unit,
    scanCode: String?,
    onRegisterScan: () -> Unit,
    stairsSteps: Int,
    onStairsSteps: (Int) -> Unit,
    pushupCount: Int,
    onPushupCount: (Int) -> Unit,
    promise: String,
    onPromise: (String) -> Unit,
) {
    val context = LocalContext.current
    // Permissions are asked for here, when the challenge is picked, never while ringing.
    var permissionTick by remember { mutableIntStateOf(0) }
    val askPermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionTick++
    }
    // Camera challenges use only the rear camera; a phone without one doesn't get them.
    val rearCamera = remember { hasRearCamera(context) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("To stop the alarm", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (rearCamera) {
                FilterChip(
                    selected = challengeType == Challenge.WASH,
                    onClick = { onType(Challenge.WASH) },
                    label = { Text("Wash hands") },
                )
            }
            FilterChip(
                selected = challengeType == Challenge.MATH,
                onClick = { onType(Challenge.MATH) },
                label = { Text("Math") },
            )
            if (rearCamera) {
                FilterChip(
                    selected = challengeType == Challenge.SCAN,
                    onClick = { onType(Challenge.SCAN) },
                    label = { Text("Scan code") },
                )
            }
            Challenges.NEW.filterNot { it.hiddenOn(context) }.forEach { kind ->
                val unavailable = remember(kind) { kind.unavailableReason(context) }
                FilterChip(
                    selected = challengeType == kind.type,
                    enabled = unavailable == null,
                    onClick = {
                        onType(kind.type)
                        val missing = kind.missingPermissions(context)
                        if (missing.isNotEmpty()) askPermissions.launch(missing.toTypedArray())
                    },
                    label = { Text(kind.title) },
                )
            }
        }
        if (!rearCamera) {
            Text(
                "Wash hands, Scan code, Push-ups, Drink water: $NEEDS_REAR_CAMERA.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Short explanation for challenges this phone can't do.
        Challenges.NEW.filterNot { it.hiddenOn(context) }.forEach { kind ->
            kind.unavailableReason(context)?.let {
                Text("${kind.title}: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Challenges.byType(challengeType)?.let { kind ->
            kind.note(context)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
            }
            val missing = remember(kind, permissionTick) { kind.missingPermissions(context) }
            if (missing.isNotEmpty()) {
                Text(
                    "Permission needed, otherwise the alarm will switch to math.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                OutlinedButton(onClick = { askPermissions.launch(missing.toTypedArray()) }) { Text("Allow") }
            }
            Text(
                "Can't do it when the alarm rings? After 3 minutes you can switch to math.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (challengeType == Challenge.STAIRS) {
            AmountChips(StairsChallenge.LEVELS, stairsSteps, onStairsSteps) { "$it steps" }
        }
        if (challengeType == Challenge.PUSHUPS) {
            AmountChips(PushupChallenge.LEVELS, pushupCount, onPushupCount) { "$it" }
        }
        if (challengeType == Challenge.PROMISE) {
            OutlinedTextField(
                value = promise,
                onValueChange = { onPromise(it.replace("\n", " ").take(PromiseStore.MAX_LENGTH)) },
                label = { Text("Tomorrow's promise") },
                placeholder = { Text("e.g. Run 5 km before work") },
                supportingText = { Text("You'll say it out loud to stop the alarm. ${promise.length}/${PromiseStore.MAX_LENGTH}") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (challengeType == Challenge.SCAN) {
            Text(
                if (scanCode.isNullOrEmpty()) "No code registered yet." else "Registered: ${scanCode.take(40)}",
                style = MaterialTheme.typography.bodyMedium,
                color = if (scanCode.isNullOrEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = onRegisterScan) {
                Text(if (scanCode.isNullOrEmpty()) "Register a code" else "Register a different code")
            }
            Text(
                "Can't find it when the alarm rings? After 3 minutes you can switch to hard math.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (challengeType == Challenge.MATH) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MathLevel.entries.forEach { level ->
                    FilterChip(
                        selected = mathLevel == level.ordinal,
                        onClick = { onLevel(level.ordinal) },
                        label = { Text(level.title) },
                    )
                }
            }
            Text(
                MathLevel.of(mathLevel).hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                if (mathCount == 1) "1 problem" else "$mathCount problems",
                style = MaterialTheme.typography.labelLarge,
            )
            Slider(
                value = mathCount.toFloat(),
                onValueChange = { onCount(it.roundToInt()) },
                valueRange = MathGenerator.MIN_COUNT.toFloat()..MathGenerator.MAX_COUNT.toFloat(),
                steps = MathGenerator.MAX_COUNT - MathGenerator.MIN_COUNT - 1,
            )
        }
    }
}

/** Volume, vibration and gentle wake-up (volume rising from low to the set level). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoundSettings(
    volume: Int,
    onVolume: (Int) -> Unit,
    vibrate: Boolean,
    onVibrate: (Boolean) -> Unit,
    gentle: Int,
    onGentle: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Volume: $volume%", style = MaterialTheme.typography.labelLarge)
        Slider(
            value = volume.toFloat(),
            onValueChange = { onVolume(it.roundToInt()) },
            valueRange = 10f..100f,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = vibrate, onCheckedChange = onVibrate)
            Text("Vibrate", style = MaterialTheme.typography.bodyLarge)
        }
        Text("Gentle wake-up", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 15, 30, 60).forEach { seconds ->
                FilterChip(
                    selected = gentle == seconds,
                    onClick = { onGentle(seconds) },
                    label = { Text(if (seconds == 0) "Off" else "$seconds s") },
                )
            }
        }
    }
}

/** Snooze interval and how many snoozes are allowed (0 = snooze off). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SnoozeSettings(minutes: Int, onMinutes: (Int) -> Unit, maxCount: Int, onMaxCount: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Snooze", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (0..5).forEach { n ->
                FilterChip(
                    selected = maxCount == n,
                    onClick = { onMaxCount(n) },
                    label = { Text(if (n == 0) "Off" else "${n}×") },
                )
            }
        }
        if (maxCount > 0) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 3, 5, 10).forEach { m ->
                    FilterChip(
                        selected = minutes == m,
                        onClick = { onMinutes(m) },
                        label = { Text("$m min") },
                    )
                }
            }
        }
    }
}

/** Level chips for a challenge amount: "Easy · 10 steps" and so on. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AmountChips(levels: List<Pair<Int, String>>, value: Int, onValue: (Int) -> Unit, unit: (Int) -> String) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        levels.forEach { (amount, name) ->
            FilterChip(
                selected = value == amount,
                onClick = { onValue(amount) },
                label = { Text("$name · ${unit(amount)}") },
            )
        }
    }
}

private val CAMERA_CHALLENGES = setOf(Challenge.WASH, Challenge.SCAN, Challenge.PUSHUPS, Challenge.WATER)

/** "Smart wake: ring up to N min early if you're sleeping lightly". Off by default. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartWakeSettings(minutes: Int, onMinutes: (Int) -> Unit, hour: Int, minute: Int) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Smart wake: ring up to this many minutes early if you're sleeping lightly", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.sulaymoniy.soalarm.alarm.SmartWake.OPTIONS.forEach { m ->
                FilterChip(selected = minutes == m, onClick = { onMinutes(m) }, label = { Text(if (m == 0) "Off" else "$m min") })
            }
        }
        val window = if (minutes > 0) minutes else 20
        val to = java.time.LocalTime.of(hour, minute)
        val from = to.minusMinutes(window.toLong())
        Text(
            com.sulaymoniy.soalarm.alarm.SmartWake.explanation(
                window,
                AlarmTime.formatTime(context, from.hour, from.minute),
                AlarmTime.formatTime(context, to.hour, to.minute),
            ) + " It only works while a sleep session (Good night) is on.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
