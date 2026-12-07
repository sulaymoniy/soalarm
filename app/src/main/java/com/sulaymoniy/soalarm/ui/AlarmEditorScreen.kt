package com.sulaymoniy.soalarm.ui

import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import com.sulaymoniy.soalarm.ui.theme.TextMain
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextOverflow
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
            // Free plan: a new alarm starts without the Pro defaults (they would not ring anyway).
            soundUri = com.sulaymoniy.soalarm.pro.ProFeatures.soundFor(prefs.defaultSoundUri, com.sulaymoniy.soalarm.pro.ProStatus.isPro(context)),
            volume = prefs.defaultVolume,
            snoozeMaxCount = prefs.defaultSnoozeMax,
            gentleWakeSeconds = prefs.defaultGentle,
            smartWakeMinutes = com.sulaymoniy.soalarm.pro.ProFeatures.minutesFor(prefs.defaultSmartWake, com.sulaymoniy.soalarm.pro.ProStatus.isPro(context)),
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
    var adaptive by rememberSaveable { mutableStateOf(start.adaptiveLevel) }
    var surprise by rememberSaveable { mutableStateOf(start.surpriseMe) }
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

    // Challenge screens: "pick", "edit:<index>" or "new:<type>"; [draftStep] is the one being set up.
    var flow by rememberSaveable { mutableStateOf("") }
    var draftStep by rememberSaveable { mutableStateOf("") }
    // Kept up here, outside the sub-pages below, so closing a challenge's settings (or the
    // picker) returns to the same place in the form instead of the top.
    val formScroll = rememberSaveable(saver = androidx.compose.foundation.ScrollState.Saver) { androidx.compose.foundation.ScrollState(0) }
    val askPermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    if (flow == "pick" || flow.startsWith("swap:")) {
        // "swap:<index>": the picked challenge replaces that one (same place in the list).
        val swapIndex = flow.removePrefix("swap:").toIntOrNull()
        BackHandler { flow = if (swapIndex != null) "edit:$swapIndex" else "" }
        val rear = hasRearCamera(context)
        val types = (listOf(Challenge.MATH, Challenge.WASH, Challenge.SCAN) + Challenges.NEW.filterNot { it.hiddenOn(context) }.map { it.type })
            .filter { rear || it !in CAMERA_CHALLENGES }
        ChallengePickerScreen(
            types = types,
            unavailable = { Challenges.byType(it)?.unavailableReason(context) },
            onPick = { type ->
                if (com.sulaymoniy.soalarm.pro.ProFeatures.challengeLocked(type, com.sulaymoniy.soalarm.pro.ProStatus.isPro(context))) {
                    com.sulaymoniy.soalarm.pro.Paywall.open()
                    return@ChallengePickerScreen
                }
                Challenges.byType(type)?.missingPermissions(context)?.takeIf { it.isNotEmpty() }?.let { askPermissions.launch(it.toTypedArray()) }
                if (type == Challenge.WASH && !Permissions.granted(context, android.Manifest.permission.CAMERA)) askPermissions.launch(arrayOf(android.Manifest.permission.CAMERA))
                draftStep = ChallengeSteps.encode(listOf(ChallengeStep(type, ChallengeSteps.defaultAmount(type))))
                flow = if (swapIndex != null) "edit:$swapIndex" else "new"
            },
            onBack = { flow = if (swapIndex != null) "edit:$swapIndex" else "" },
        )
        return
    }
    if (flow == "new" || flow.startsWith("edit:")) {
        val index = flow.removePrefix("edit:").toIntOrNull()
        val step = ChallengeSteps.decode(draftStep).firstOrNull() ?: index?.let { steps.getOrNull(it) }
        if (step != null && step.type == Challenge.PROMISE) {
            PromiseEditorScreen(
                initial = promise,
                onDone = { text ->
                    promise = text
                    if (index == null) stepsText = ChallengeSteps.encode(steps + step)
                    flow = ""
                    draftStep = ""
                },
                onCancel = { flow = ""; draftStep = "" },
            )
            return
        }
        if (step != null) {
            fun close() { flow = ""; draftStep = "" }
            fun done() {
                stepsText = ChallengeSteps.encode(if (index != null) steps.mapIndexed { j, s -> if (j == index) step else s } else steps + step)
                close()
            }
            BackHandler { close() }
            ChallengeSettingsScreen(
                step = step,
                onStep = { draftStep = ChallengeSteps.encode(listOf(it)) },
                mathCount = mathCount,
                onMathCount = { mathCount = it },
                onDone = ::done,
                onBack = ::close,
                extra = {
                    if (step.type == Challenge.SCAN) {
                        SettingsButton(if (scanCode.isNullOrEmpty()) str(R.string.register_the_code_to_scan) else str(R.string.code_registered_change)) { showScanRegister = true }
                    }
                    // A quick swap for another challenge, in the same place.
                    if (index != null) SettingsButton(str(R.string.swap_challenge)) { draftStep = ""; flow = "swap:$index" }
                },
            )
            return
        }
        flow = ""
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
        adaptiveLevel = adaptive,
        surpriseMe = surprise,
    ).let { a ->
        // A changed time or repeat pattern makes an old "Skip once" meaningless.
        val sameSchedule = initial != null && a.hour == initial.hour && a.minute == initial.minute && a.days == initial.days
        if (sameSchedule) a else a.copy(skipNextUntil = 0)
    }
    val haptics = rememberHaptics()
    val pro = com.sulaymoniy.soalarm.pro.rememberPro()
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
        var sheet by remember { mutableStateOf("") }
        val reveal = rememberReveal()
        // Website-style: the big time header scrolls away (its parts fade, the water lags behind)
        // and a compact sticky bar takes over; all driven by the scroll offset, no jumps.
        var headerH by remember { mutableIntStateOf(1) }
        val ringsIn = AlarmTime.ringsInText(AlarmTime.nextTrigger(draft))
        val barShown by remember { derivedStateOf { formScroll.value > headerH * 0.34f } }
        // Clipped, so the sticky bar can slide in from under the title bar.
        Box(Modifier.fillMaxSize().padding(padding).clipToBounds()) {
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(formScroll)
                // Room under the last card so nothing hides behind Save.
                .padding(bottom = 32.dp),
        ) {
            // The time, large and calm: tap or swipe the numbers, or use the quick chips.
            TimeHeader(
                hour = timeState.hour,
                minute = timeState.minute,
                ringsIn = ringsIn,
                onChange = { h, m -> timeState.hour = h; timeState.minute = m },
                timeModifier = Modifier.shared("alarm-time-${initial?.id ?: 0L}"),
                modifier = Modifier.onSizeChanged { headerH = it.height.coerceAtLeast(1) },
                collapse = { (formScroll.value / (headerH * 0.9f)).coerceIn(0f, 1f) },
                parallax = { formScroll.value.coerceAtMost(headerH) * 0.3f },
            )

            // A live preview of the ringing screen; it fades away as the form scrolls up.
            EditorPreview(
                draft = draft,
                promise = promise,
                soundName = remember(soundUri) { AlarmSound.name(context, soundUri) },
                previewing = previewing,
                onPlay = {
                    if (previewing) {
                        preview.stop()
                        previewing = false
                    } else {
                        previewing = true
                        preview.volume = volume / 100f
                        scope.launch { preview.play(soundUri) { previewing = false } }
                    }
                },
                onOpenPreview = { com.sulaymoniy.soalarm.alarm.AlarmService.preview(context, draft) },
                modifier = Modifier.revealOnScroll(reveal),
            )

            // The optional water-glass time picker (Settings), as a second way to set the time.
            val waterClock = remember { Prefs.get(context).waterClock }
            if (waterClock) {
                SectionHeader(str(R.string.time))
                SettingsCard {
                    Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        WaterClockPicker(timeState.hour, timeState.minute) { h, m ->
                            timeState.hour = h
                            timeState.minute = m
                        }
                    }
                }
            }

            // Repeat
            SectionHeader(str(R.string.repeat), Modifier.revealOnScroll(reveal))
            SettingsCard(Modifier.revealOnScroll(reveal)) { Box(Modifier.padding(12.dp)) { RepeatDays(days) { days = it } } }

            // Wake-up challenges: the row of tiles.
            // Free plan, alarm set up with Pro options: say how it will ring.
            if (!pro && com.sulaymoniy.soalarm.pro.ProFeatures.usesPro(steps, wakeCheck, smartWake, soundUri)) {
                Text(
                    str(R.string.pro_editor_note), color = TextSoft, fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp).clickable { com.sulaymoniy.soalarm.pro.Paywall.open() },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionHeader(str(R.string.wake_up_challenges), Modifier.weight(1f).revealOnScroll(reveal))
                Text("${steps.size}/${ChallengeSteps.MAX}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(end = 20.dp, top = 14.dp))
            }
            SettingsCard(Modifier.revealOnScroll(reveal)) {
                ChallengeSlots(
                    steps = steps,
                    onOpen = { i -> draftStep = ""; flow = "edit:$i" },
                    // Free plan: one challenge per alarm; more slots open the paywall.
                    onAdd = { if (!pro && steps.size >= com.sulaymoniy.soalarm.pro.ProFeatures.FREE_CHALLENGE_SLOTS) com.sulaymoniy.soalarm.pro.Paywall.open() else flow = "pick" },
                    lockedFrom = if (pro) Int.MAX_VALUE else com.sulaymoniy.soalarm.pro.ProFeatures.FREE_CHALLENGE_SLOTS,
                    onRemove = { i ->
                        if (steps.size <= 1) {
                            android.widget.Toast.makeText(context, str(R.string.needs_one_challenge), android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            stepsText = ChallengeSteps.encode(steps.filterIndexed { j, _ -> j != i })
                        }
                    },
                )
            }
            // "Surprise me" (2+ challenges) and adaptive difficulty (challenges with levels): both opt-in.
            val hasLevels = steps.any { com.sulaymoniy.soalarm.stats.LevelAdvice.levels(it.type).isNotEmpty() }
            if (steps.size >= 2 || hasLevels) {
                SettingsCard(Modifier.padding(top = 8.dp)) {
                    if (steps.size >= 2) SwitchRow(str(R.string.surprise_title), surprise, { surprise = it }, str(R.string.surprise_desc))
                    if (steps.size >= 2 && hasLevels) CardDivider()
                    if (hasLevels) SwitchRow(str(R.string.adaptive_title), adaptive, { adaptive = it }, str(R.string.adaptive_desc))
                }
            }
            // Time budget: a challenge that usually takes this user over 3 minutes gets a gentle hint.
            val slow = remember(steps) {
                steps.withIndex().firstNotNullOfOrNull { (i, s) ->
                    com.sulaymoniy.soalarm.stats.ChallengeStats.get(context, s.type)
                        .takeIf { com.sulaymoniy.soalarm.stats.ChallengeStats.overBudget(it) }?.let { i to it }
                }
            }
            slow?.let { (i, s) ->
                val minutes = ((s.typicalMs + 30_000) / 60_000).toInt()
                val hasLevels = s.type == com.sulaymoniy.soalarm.data.Challenge.MATH ||
                    s.type == com.sulaymoniy.soalarm.data.Challenge.PUSHUPS || s.type == com.sulaymoniy.soalarm.data.Challenge.SQUATS ||
                    s.type == com.sulaymoniy.soalarm.data.Challenge.STAIRS
                Text(
                    str(if (hasLevels) R.string.time_budget_level else R.string.time_budget_swap, ChallengeSteps.title(s.type), minutes),
                    color = TextSoft, fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp).clickable { draftStep = ""; flow = "edit:$i" },
                )
            }

            // Wake-up check, prevent power-off
            SectionHeader(str(R.string.after_it_rings), Modifier.revealOnScroll(reveal))
            SettingsCard(Modifier.revealOnScroll(reveal)) {
                ValueRow(
                    str(R.string.wake_up_check),
                    if (pro) offOr(wakeCheck) { str(R.string.x_min, it) } else str(R.string.pro_badge),
                    onClick = { if (pro) sheet = "check" else com.sulaymoniy.soalarm.pro.Paywall.open() },
                )
                if (com.sulaymoniy.soalarm.Features.POWER_GUARD) {
                    CardDivider()
                    PowerOffRow(checked = powerOff, onChecked = { powerOff = it })
                }
            }

            // Sound
            SectionHeader(str(R.string.sound), Modifier.revealOnScroll(reveal))
            SettingsCard(Modifier.revealOnScroll(reveal)) {
                Row(
                    Modifier.fillMaxWidth().clickable { showPicker = true }.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(AlarmSound.name(context, soundUri), color = TextMain, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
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
                    Text(" ›", color = TextSoft, fontSize = 20.sp)
                }
                CardDivider()
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(str(R.string.volume), color = TextMain, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text("$volume%", color = TextSoft, fontSize = 15.sp)
                    }
                    Slider(
                        value = volume.toFloat(),
                        onValueChange = { volume = it.roundToInt(); preview.volume = volume / 100f },
                        valueRange = 10f..100f,
                        colors = quietSlider(),
                    )
                }
                CardDivider()
                SwitchRow(str(R.string.vibrate), vibrate, { vibrate = it })
                CardDivider()
                ValueRow(str(R.string.gentle_wake_up), offOr(gentle) { str(R.string.unit_s, it) }, onClick = { sheet = "gentle" })
                CardDivider()
                ValueRow(
                    str(R.string.snooze),
                    if (snoozeMax == 0) str(R.string.off_2) else str(R.string.snooze_value, snoozeMinutes, snoozeMax),
                    onClick = { sheet = "snooze" },
                )
            }

            // Wallpaper
            SectionHeader(str(R.string.wallpaper), Modifier.revealOnScroll(reveal))
            SettingsCard(Modifier.revealOnScroll(reveal)) {
                Row(
                    Modifier.fillMaxWidth().clickable { showWallpaperPicker = true }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(width = 30.dp, height = 52.dp).clip(MaterialTheme.shapes.extraSmall)) {
                        if (wallpaperType == Wallpapers.NONE) {
                            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
                        } else {
                            Wallpaper(wallpaperType, wallpaperId, wallpaperUri, thumbnail = true)
                        }
                    }
                    Text(str(R.string.wallpaper), color = TextMain, fontSize = 16.sp, modifier = Modifier.weight(1f).padding(start = 14.dp))
                    Text(Wallpapers.name(wallpaperType, wallpaperId), color = TextSoft, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp))
                    Text("  ›", color = TextSoft, fontSize = 20.sp)
                }
            }

            // More options
            SectionHeader(str(R.string.more_options_2), Modifier.revealOnScroll(reveal))
            SettingsCard(Modifier.revealOnScroll(reveal)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = emoji,
                            onValueChange = { emoji = it.take(8) },
                            label = { Text(str(R.string.emoji), maxLines = 1) },
                            placeholder = { Text("☀️") },
                            singleLine = true,
                            modifier = Modifier.width(96.dp),
                        )
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it.take(40) },
                            label = { Text(str(R.string.label), maxLines = 1) },
                            placeholder = { Text(str(R.string.e_g_work)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                CardDivider()
                ValueRow(
                    str(R.string.smart_wake),
                    if (pro) offOr(smartWake) { str(R.string.x_min, it) } else str(R.string.pro_badge),
                    onClick = { if (pro) sheet = "smart" else com.sulaymoniy.soalarm.pro.Paywall.open() },
                )
                if (initial != null) {
                    CardDivider()
                    ValueRow(str(R.string.delete_alarm), null, titleColor = Danger, chevron = false, onClick = { onDelete(initial) })
                }
            }
        }
        // The compact sticky bar fades in as the header leaves; a tap scrolls back up to it.
        if (barShown) {
            TimeBar(
                timeState.hour, timeState.minute, ringsIn,
                // Solid, sliding down with the scroll (no half-transparent overlap with the header).
                modifier = Modifier.graphicsLayer {
                    val k = ((formScroll.value - headerH * 0.34f) / (headerH * 0.14f)).coerceIn(0f, 1f)
                    translationY = (k - 1f) * size.height
                },
                onClick = { scope.launch { formScroll.animateScrollTo(0) } },
            )
        }
        }

        when (sheet) {
            "check" -> ChoiceSheet(
                str(R.string.wake_up_check), str(R.string.a_few_minutes_after_your_alarm),
                listOf(0, 3, 5, 10).map { it to offOr(it) { m -> str(R.string.x_min, m) } }, wakeCheck, { wakeCheck = it }, { sheet = "" },
            )
            "gentle" -> ChoiceSheet(
                str(R.string.gentle_wake_up), str(R.string.volume_rises_slowly_over_this_time),
                listOf(0, 15, 30, 60).map { it to offOr(it) { s -> str(R.string.unit_s, s) } }, gentle, { gentle = it }, { sheet = "" },
            )
            "snooze" -> SettingSheet(str(R.string.snooze), str(R.string.snooze_desc), onDismiss = { sheet = "" }) {
                SectionHeader(str(R.string.snooze_how_many))
                (0..5).forEach { n -> ChoiceLine(offOr(n) { "$it×" }, snoozeMax == n) { snoozeMax = n } }
                if (snoozeMax > 0) {
                    SectionHeader(str(R.string.snooze_for))
                    listOf(1, 3, 5, 10).forEach { m -> ChoiceLine(str(R.string.x_min, m), snoozeMinutes == m) { snoozeMinutes = m } }
                }
            }
            "smart" -> {
                val window = if (smartWake > 0) smartWake else 20
                val to = java.time.LocalTime.of(timeState.hour, timeState.minute)
                val from = to.minusMinutes(window.toLong())
                ChoiceSheet(
                    str(R.string.smart_wake),
                    com.sulaymoniy.soalarm.alarm.SmartWake.explanation(
                        window,
                        AlarmTime.formatTime(context, from.hour, from.minute),
                        AlarmTime.formatTime(context, to.hour, to.minute),
                    ) + str(R.string.it_only_works_while_a_sleep),
                    com.sulaymoniy.soalarm.alarm.SmartWake.OPTIONS.map { it to offOr(it) { m -> str(R.string.x_min, m) } }, smartWake, { smartWake = it }, { sheet = "" },
                )
            }
        }
    }
    SaveRipple(rippleFrom, ripple.value)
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
                label = { Text(str(R.string.daily), maxLines = 1) },
            )
            Text(AlarmTime.daysText(days), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}


/**
 * "Prevent power-off" for this alarm, showing the REAL state:
 * - the accessibility service isn't on → "Needs setup", opens the setup page;
 * - on in Settings for all alarms → "On · all alarms", a sheet that points to Settings;
 * - otherwise a per-alarm switch ("On · this alarm" / "Off").
 * (PowerGuardService protects when the global setting OR this alarm's own switch is on.)
 */
@Composable
private fun PowerOffRow(checked: Boolean, onChecked: (Boolean) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var open by remember { mutableStateOf(false) }
    var setup by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val serviceOn = remember(refresh) { Protection.isPowerGuardServiceEnabled(context) }
    val globalOn = remember(refresh) { prefs.preventPowerOff }
    ValueRow(
        str(R.string.prevent_power_off),
        when {
            !serviceOn -> str(R.string.po_needs_setup)
            globalOn -> str(R.string.po_on_all)
            checked -> str(R.string.po_on_this)
            else -> str(R.string.off_2)
        },
        onClick = { if (!serviceOn) setup = true else open = true },
    )
    if (open) {
        if (globalOn) {
            SettingSheet(str(R.string.prevent_power_off), str(R.string.po_global_on_sheet), onDismiss = { open = false }) {
                SettingsButton(str(R.string.po_open_settings)) { open = false; setup = true }
            }
        } else {
            SettingSheet(str(R.string.prevent_power_off), str(R.string.closes_the_power_menu_while_this), onDismiss = { open = false }) {
                SwitchRow(str(R.string.prevent_power_off), checked, onChecked)
            }
        }
    }
    if (setup) {
        PowerOffScreen { on ->
            setup = false
            refresh++
            if (on && !prefs.preventPowerOff) onChecked(true)
        }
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



private val CAMERA_CHALLENGES = setOf(Challenge.WASH, Challenge.SCAN, Challenge.PUSHUPS, Challenge.SQUATS, Challenge.WATER)

