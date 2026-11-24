package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.i18n.plural
import com.sulaymoniy.soalarm.i18n.str
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.data.ChallengeStep
import com.sulaymoniy.soalarm.data.ChallengeSteps
import com.sulaymoniy.soalarm.settings.Protection
import java.time.DayOfWeek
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
    val start = initial ?: LocalTime.now().plusHours(1).let {
        val prefs = Prefs.get(context)
        Alarm(
            hour = it.hour,
            minute = 0,
            soundUri = prefs.defaultSoundUri,
            volume = prefs.defaultVolume,
            snoozeMaxCount = prefs.defaultSnoozeMax,
            gentleWakeSeconds = prefs.defaultGentle,
            smartWakeMinutes = prefs.defaultSmartWake,
        )
    }
    val timeState = rememberTimePickerState(
        initialHour = start.hour,
        initialMinute = start.minute,
        is24Hour = DateFormat.is24HourFormat(context),
    )
    var days by rememberSaveable { mutableIntStateOf(start.days) }
    var label by rememberSaveable { mutableStateOf(start.label) }
    var soundUri by rememberSaveable { mutableStateOf(start.soundUri) }
    // The challenge list, run in order. No rear camera: camera challenges are left out.
    var stepsText by rememberSaveable {
        mutableStateOf(
            ChallengeSteps.encode(
                ChallengeSteps.of(start).filter { hasRearCamera(context) || it.type !in CAMERA_CHALLENGES }
                    .ifEmpty { listOf(ChallengeStep(Challenge.MATH, 1)) },
            ),
        )
    }
    val steps = ChallengeSteps.decode(stepsText)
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
    var smartWake by rememberSaveable { mutableIntStateOf(start.smartWakeMinutes) }
    var wakeCheck by rememberSaveable { mutableIntStateOf(start.wakeCheckMinutes) }
    var powerOff by rememberSaveable { mutableStateOf(start.preventPowerOff) }
    var moreOptions by rememberSaveable { mutableStateOf(false) }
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

    // The first step also fills the older single-challenge fields, so every path agrees.
    val first = steps.firstOrNull() ?: ChallengeStep(Challenge.MATH, 1)
    val draft = (initial ?: Alarm(hour = 0, minute = 0)).copy(
        hour = timeState.hour,
        minute = timeState.minute,
        days = days,
        label = label.trim(),
        enabled = true,
        soundUri = soundUri,
        challenges = stepsText,
        challengeType = first.type,
        mathLevel = steps.firstOrNull { it.type == Challenge.MATH }?.amount ?: start.mathLevel,
        stairsSteps = steps.firstOrNull { it.type == Challenge.STAIRS }?.amount ?: start.stairsSteps,
        pushupCount = steps.firstOrNull { it.type == Challenge.PUSHUPS }?.amount ?: start.pushupCount,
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
        smartWakeMinutes = smartWake,
        wakeCheckMinutes = wakeCheck,
        preventPowerOff = powerOff,
    ).let { a ->
        // A changed time or repeat pattern makes an old "Skip once" meaningless.
        val sameSchedule = initial != null && a.hour == initial.hour && a.minute == initial.minute && a.days == initial.days
        if (sameSchedule) a else a.copy(skipNextUntil = 0)
    }
    val haptics = rememberHaptics()
    val needsCode = steps.any { it.type == Challenge.SCAN } && scanCode.isNullOrEmpty()
    val canSave = steps.isNotEmpty() && !needsCode

    // Water ripple from the Save button (~600 ms), then the alarm is saved.
    val reduceMotion = rememberReduceMotion()
    var saveCenter by remember { mutableStateOf(Offset.Zero) }
    var rippleFrom by remember { mutableStateOf<Offset?>(null) }
    val ripple = remember { Animatable(0f) }
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text(if (initial == null) str(R.string.new_alarm) else str(R.string.edit_alarm)) },
                navigationIcon = { TextButton(onClick = onCancel) { Text(str(R.string.cancel)) } },
            )
        },
        bottomBar = {
            // Sticky Save, always reachable however far the form is scrolled.
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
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
                        .height(56.dp),
                ) {
                    Text(if (needsCode) str(R.string.register_a_code_to_save) else str(R.string.save), fontWeight = FontWeight.Bold, fontSize = 18.sp)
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
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // 1. Time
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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // 2. Repeat days
            Section(str(R.string.repeat)) { RepeatDays(days) { days = it } }

            // 3. Wake-up challenges
            Section(str(R.string.wake_up_challenges)) {
                ChallengeTiles(
                    steps = steps,
                    onChange = { stepsText = ChallengeSteps.encode(it) },
                    scanCode = scanCode,
                    onRegisterScan = { showScanRegister = true },
                    mathCount = mathCount,
                    onMathCount = { mathCount = it },
                    promise = promise,
                    onPromise = { promise = it },
                )
            }

            // 4. Wake-up check
            Section(str(R.string.wake_up_check)) { WakeCheckSettings(wakeCheck) { wakeCheck = it } }

            // 5. Prevent power-off
            PowerOffSwitch(checked = powerOff, onChecked = { powerOff = it })

            // 6. Sound, gentle wake-up, snooze
            Section(str(R.string.sound)) {
                Surface(
                    onClick = { showPicker = true },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(AlarmSound.name(context, soundUri), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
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
                SnoozeSettings(
                    minutes = snoozeMinutes,
                    onMinutes = { snoozeMinutes = it },
                    maxCount = snoozeMax,
                    onMaxCount = { snoozeMax = it },
                )
            }

            // 7. Wallpaper
            Surface(
                onClick = { showWallpaperPicker = true },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(width = 45.dp, height = 80.dp).clip(MaterialTheme.shapes.small)) {
                        if (wallpaperType == Wallpapers.NONE) {
                            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
                        } else {
                            Wallpaper(wallpaperType, wallpaperId, wallpaperUri, thumbnail = true)
                        }
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(str(R.string.wallpaper), style = MaterialTheme.typography.labelMedium)
                        Text(Wallpapers.name(wallpaperType, wallpaperId), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    }
                    Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // 8. More options
            TextButton(onClick = { moreOptions = !moreOptions }, modifier = Modifier.fillMaxWidth()) {
                Text(if (moreOptions) str(R.string.hide_more_options) else str(R.string.more_options), fontSize = 16.sp)
            }
            if (moreOptions) {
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
                        label = { Text("Label") },
                        placeholder = { Text(str(R.string.e_g_work)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                SmartWakeSettings(minutes = smartWake, onMinutes = { smartWake = it }, hour = timeState.hour, minute = timeState.minute)
                if (initial != null) {
                    OutlinedButton(
                        onClick = { onDelete(initial) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
                        Text(str(R.string.delete_alarm), modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
    SaveRipple(rippleFrom, ripple.value)
    }
}

/** A titled block in the editor. */
@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        content()
    }
}

/** S M T W T F S chips (Sunday first) plus "Daily". */
@Composable
private fun RepeatDays(days: Int, onDays: (Int) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val order = listOf(DayOfWeek.SUNDAY) + DayOfWeek.entries.filter { it != DayOfWeek.SUNDAY }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            order.forEach { day ->
                DayToggle(
                    letter = day.getDisplayName(TextStyle.NARROW, locale),
                    description = day.getDisplayName(TextStyle.FULL, locale),
                    selected = Days.has(days, day),
                    onClick = { onDays(Days.toggle(days, day)) },
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(
                selected = days == Days.EVERY_DAY,
                onClick = { onDays(if (days == Days.EVERY_DAY) 0 else Days.EVERY_DAY) },
                label = { Text("Daily") },
            )
            Text(AlarmTime.daysText(days), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "Wake-up check": Off / 3 / 5 / 10 min. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WakeCheckSettings(minutes: Int, onMinutes: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0, 3, 5, 10).forEach { m ->
            FilterChip(selected = minutes == m, onClick = { onMinutes(m) }, label = { Text(if (m == 0) "Off" else "$m min") })
        }
    }
    Text(
        str(R.string.a_few_minutes_after_your_alarm),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * "Prevent power-off" for this alarm. Uses the existing PowerGuardService; if its
 * accessibility service isn't on yet, explains why and opens the system setting.
 */
@Composable
private fun PowerOffSwitch(checked: Boolean, onChecked: (Boolean) -> Unit) {
    val context = LocalContext.current
    var explain by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val serviceOn = remember(refresh) { Protection.isPowerGuardServiceEnabled(context) }
    if (explain) {
        AlertDialog(
            onDismissRequest = { explain = false },
            title = { Text(str(R.string.prevent_power_off)) },
            text = {
                Text(str(R.string.while_this_alarm_rings_soalarm_closes))
            },
            confirmButton = {
                TextButton(onClick = {
                    explain = false
                    onChecked(true)
                    runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }) { Text(str(R.string.open_accessibility_settings)) }
            },
            dismissButton = { TextButton(onClick = { explain = false }) { Text(str(R.string.not_now)) } },
        )
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(str(R.string.prevent_power_off), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                if (checked && !serviceOn) str(R.string.not_active_yet_allow_soalarm_in) else str(R.string.closes_the_power_menu_while_this),
                style = MaterialTheme.typography.bodySmall,
                color = if (checked && !serviceOn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { want -> if (want && !serviceOn) explain = true else onChecked(want) },
        )
    }
}

/**
 * Up to 5 challenge tiles, run in order. Each tile shows an icon and a short setting;
 * tap = change it, "×" = remove, "+" = add. Permissions are asked here, when picked.
 */
@Composable
private fun ChallengeTiles(
    steps: List<ChallengeStep>,
    onChange: (List<ChallengeStep>) -> Unit,
    scanCode: String?,
    onRegisterScan: () -> Unit,
    mathCount: Int,
    onMathCount: (Int) -> Unit,
    promise: String,
    onPromise: (String) -> Unit,
) {
    val context = LocalContext.current
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Int?>(null) }
    val askPermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    fun add(type: String) {
        onChange(steps + ChallengeStep(type, ChallengeSteps.defaultAmount(type)))
        Challenges.byType(type)?.missingPermissions(context)?.takeIf { it.isNotEmpty() }?.let { askPermissions.launch(it.toTypedArray()) }
        if (type == Challenge.WASH) {
            if (!Permissions.granted(context, android.Manifest.permission.CAMERA)) askPermissions.launch(arrayOf(android.Manifest.permission.CAMERA))
        }
        if (type == Challenge.SCAN && scanCode.isNullOrEmpty()) onRegisterScan()
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        steps.forEachIndexed { i, step ->
            Surface(
                onClick = { editing = i },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.size(width = 112.dp, height = 104.dp).semantics {
                    contentDescription = str(R.string.challenge_x_x_tap_to_change, i + 1, ChallengeSteps.label(step))
                },
            ) {
                Box {
                    Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(ChallengeSteps.icon(step.type), fontSize = 28.sp)
                        Text(ChallengeSteps.label(step), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2)
                    }
                    if (steps.size > 1) {
                        Text(
                            "×",
                            fontSize = 20.sp,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clickable(onClickLabel = str(R.string.remove)) { onChange(steps.filterIndexed { j, _ -> j != i }) }
                                .padding(horizontal = 8.dp),
                        )
                    }
                }
            }
        }
        if (steps.size < ChallengeSteps.MAX) {
            Surface(
                onClick = { adding = true },
                shape = MaterialTheme.shapes.medium,
                color = Color.Transparent,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.size(width = 80.dp, height = 104.dp).semantics { contentDescription = str(R.string.add_a_challenge) },
            ) {
                Box(contentAlignment = Alignment.Center) { Text("+", fontSize = 34.sp, color = MaterialTheme.colorScheme.primary) }
            }
        }
    }
    Text(
        if (steps.size > 1) str(R.string.they_run_in_this_order_the) else str(R.string.add_more_to_do_them_one),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (steps.any { it.type == Challenge.SCAN }) {
        OutlinedButton(onClick = onRegisterScan) {
            Text(if (scanCode.isNullOrEmpty()) str(R.string.register_the_code_to_scan) else str(R.string.code_registered_change))
        }
    }
    if (steps.any { it.type == Challenge.PROMISE }) {
        OutlinedTextField(
            value = promise,
            onValueChange = { onPromise(it.replace("\n", " ").take(PromiseStore.MAX_LENGTH)) },
            label = { Text("Tomorrow's promise") },
            supportingText = { Text(str(R.string.you_ll_say_it_out_loud, promise.length, PromiseStore.MAX_LENGTH)) },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (adding) {
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(str(R.string.add_a_challenge)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    val rear = hasRearCamera(context)
                    val types = listOf(Challenge.MATH, Challenge.WASH, Challenge.SCAN) + Challenges.NEW.filterNot { it.hiddenOn(context) }.map { it.type }
                    types.filter { rear || it !in CAMERA_CHALLENGES }.forEach { type ->
                        val reason = Challenges.byType(type)?.unavailableReason(context)
                        TextButton(
                            onClick = { adding = false; add(type) },
                            enabled = reason == null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("${ChallengeSteps.icon(type)}  ${ChallengeSteps.title(type)}" + (reason?.let { " — $it" } ?: ""), modifier = Modifier.fillMaxWidth())
                        }
                    }
                    if (!rear) Text(str(R.string.camera_challenges_need_a_rear_camera), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { adding = false }) { Text(str(R.string.cancel)) } },
        )
    }
    editing?.let { i ->
        val step = steps.getOrNull(i) ?: return@let
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("${ChallengeSteps.icon(step.type)} ${ChallengeSteps.title(step.type)}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    fun set(amount: Int) = onChange(steps.mapIndexed { j, s -> if (j == i) s.copy(amount = amount) else s })
                    when (step.type) {
                        Challenge.MATH -> {
                            AmountChips(MathLevel.entries.map { it.ordinal to it.title }, step.amount, ::set) { "" }
                            Text(plural(R.plurals.pl_problems, mathCount, mathCount), style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = mathCount.toFloat(),
                                onValueChange = { onMathCount(it.roundToInt()) },
                                valueRange = MathGenerator.MIN_COUNT.toFloat()..MathGenerator.MAX_COUNT.toFloat(),
                                steps = MathGenerator.MAX_COUNT - MathGenerator.MIN_COUNT - 1,
                            )
                        }
                        Challenge.STAIRS -> AmountChips(StairsChallenge.LEVELS, step.amount, ::set) { plural(R.plurals.pl_steps, it, it) }
                        Challenge.PUSHUPS -> AmountChips(PushupChallenge.LEVELS, step.amount, ::set) { "$it" }
                        else -> Text(Challenges.byType(step.type)?.note(context) ?: str(R.string.no_settings_for_this_one))
                    }
                    Text(
                        str(R.string.can_t_do_it_when_the),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { editing = null }) { Text(str(R.string.done)) } },
        )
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
        Text(str(R.string.volume_x_pct_pct, volume), style = MaterialTheme.typography.labelLarge)
        Slider(
            value = volume.toFloat(),
            onValueChange = { onVolume(it.roundToInt()) },
            valueRange = 10f..100f,
            colors = quietSlider(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = vibrate, onCheckedChange = onVibrate)
            Text(str(R.string.vibrate), style = MaterialTheme.typography.bodyLarge)
        }
        Text(str(R.string.gentle_wake_up), style = MaterialTheme.typography.labelLarge)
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
        Text(str(R.string.snooze), style = MaterialTheme.typography.labelLarge)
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
        Text(str(R.string.smart_wake_ring_up_to_this), style = MaterialTheme.typography.labelLarge)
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
            ) + str(R.string.it_only_works_while_a_sleep),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
