package com.sulaymoniy.soalarm.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.run.RouteMap
import com.sulaymoniy.soalarm.run.RunMode
import com.sulaymoniy.soalarm.run.RunPlan
import com.sulaymoniy.soalarm.run.RunService
import com.sulaymoniy.soalarm.run.RunStats
import com.sulaymoniy.soalarm.run.RunTracker
import com.sulaymoniy.soalarm.run.RunUi
import com.sulaymoniy.soalarm.run.RunUnits
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.FrostedPanel
import com.sulaymoniy.soalarm.ui.theme.NightGradient
import com.sulaymoniy.soalarm.ui.theme.RaisedNavy
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import com.sulaymoniy.soalarm.ui.theme.rememberHaptics
import com.sulaymoniy.soalarm.ui.theme.BigNumber
import com.sulaymoniy.soalarm.ui.theme.NumberStyle
import com.sulaymoniy.soalarm.ui.theme.RogerWordmark
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

private enum class RunPage { Home, Setup, Countdown, Activity, Achievements, Shoes }

/** The Run tab: home → setup → 3-2-1 → live → summary. Works at any time, apart from alarms. */
@Composable
fun RunScreen(onBack: (() -> Unit)?, onOpenHistory: () -> Unit) {
    val ui by RunService.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var page by rememberSaveable { mutableStateOf(RunPage.Home) }
    var plan by remember { mutableStateOf(RunPlan()) }
    var indoor by rememberSaveable { mutableStateOf(false) }
    // Warmed-up GPS that never became a run is switched off when leaving this screen.
    DisposableEffect(Unit) {
        onDispose { if (RunService.state.value.status == RunUi.Status.WARMING) RunService.stop(context) }
    }
    val busy = ui.status == RunUi.Status.RUNNING || ui.status == RunUi.Status.FINISHED
    if (page != RunPage.Home && !busy) BackHandler { page = RunPage.Home }

    when {
        ui.status == RunUi.Status.RUNNING -> LiveRun(ui)
        ui.status == RunUi.Status.FINISHED -> RunPageScaffold("Run summary", onBack = null) {
            RunSummaryScreen(runId = ui.savedRunId, onDone = { RunService.reset(); page = RunPage.Home })
        }
        page == RunPage.Countdown -> Countdown(onDone = {
            RunService.start(context, indoor, Prefs.get(context).strideM, plan)
            page = RunPage.Home
        })
        page == RunPage.Setup -> RunPageScaffold("New run", onBack = { page = RunPage.Home }) {
            RunSetup(ui, plan, indoor, onPlan = { plan = it }, onIndoor = { indoor = it }, onGo = { page = RunPage.Countdown })
        }
        page == RunPage.Activity -> RunHistoryScreen(onBack = { page = RunPage.Home })
        page == RunPage.Achievements -> RunPageScaffold("Achievements", onBack = { page = RunPage.Home }) { AchievementsList() }
        page == RunPage.Shoes -> RunPageScaffold("Shoes", onBack = { page = RunPage.Home }) { ShoesList() }
        else -> RunPageScaffold("Run", onBack = onBack) {
            RunHome(
                onStart = { page = RunPage.Setup },
                onActivity = { page = RunPage.Activity },
                onAchievements = { page = RunPage.Achievements },
                onShoes = { page = RunPage.Shoes },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RunPageScaffold(title: String, onBack: (() -> Unit)?, content: @Composable () -> Unit) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = { onBack?.let { TextButton(onClick = it) { Text("Back") } } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { p -> Box(Modifier.fillMaxSize().padding(p)) { content() } }
}

/** Only the Start button, this week's distance (and goal ring), and the last run. */
@Composable
private fun RunHome(onStart: () -> Unit, onActivity: () -> Unit, onAchievements: () -> Unit, onShoes: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val miles = prefs.runMiles
    val runs by remember { AlarmDatabase.get(context).runDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val today = LocalDate.now()
    val weekStart = today.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
    val weekM = runs.filter { RunStats.dateOf(it) >= weekStart }.sumOf { it.distanceM }
    var goalKm by remember { mutableIntStateOf(prefs.runGoalKm) }
    var monthly by remember { mutableStateOf(prefs.runGoalMonthly) }
    var editGoal by remember { mutableStateOf(false) }
    val periodM = if (monthly) runs.filter { RunStats.dateOf(it) >= today.withDayOfMonth(1) }.sumOf { it.distanceM } else weekM

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Button(onClick = onStart, modifier = Modifier.size(180.dp), shape = CircleShape) {
            RogerWordmark(fontSize = 30.sp, color = Color(0xFF0B1330), modifier = Modifier.semantics { contentDescription = "Roger that. Start a run" })
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (goalKm > 0) GoalRing((periodM / 1000 / goalKm).toFloat())
            Column {
                BigNumber(RunUnits.distance(weekM, miles), fontSize = 40.sp)
                Text("this week", color = TextSoft)
                TextButton(onClick = { editGoal = true }) {
                    Text(if (goalKm > 0) "Goal: $goalKm km a ${if (monthly) "month" else "week"} · change" else "Set a distance goal")
                }
            }
        }
        runs.firstOrNull()?.let { last ->
            FrostedPanel(Modifier.fillMaxWidth(), onClick = onActivity) {
                Column(Modifier.padding(16.dp)) {
                    Text("Last run", style = MaterialTheme.typography.labelLarge, color = TextSoft)
                    Text(
                        RunUnits.distance(last.distanceM, miles) + " · " + RunTracker.formatDuration(last.movingMs) + " · " + RunUnits.pace(last.averagePaceSecPerKm, miles),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onActivity) { Text("Activity") }
            TextButton(onClick = onAchievements) { Text("Achievements") }
            TextButton(onClick = onShoes) { Text("Shoes") }
        }
    }
    if (editGoal) {
        var value by remember { mutableStateOf(if (goalKm > 0) goalKm.toString() else "") }
        var m by remember { mutableStateOf(monthly) }
        AlertDialog(
            onDismissRequest = { editGoal = false },
            title = { Text("Distance goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !m, onClick = { m = false }, label = { Text("Weekly") })
                        FilterChip(selected = m, onClick = { m = true }, label = { Text("Monthly") })
                    }
                    OutlinedTextField(
                        value = value,
                        onValueChange = { value = it.filter(Char::isDigit).take(4) },
                        label = { Text("Kilometres (empty = no goal)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    goalKm = value.toIntOrNull() ?: 0
                    monthly = m
                    prefs.runGoalKm = goalKm
                    prefs.runGoalMonthly = m
                    editGoal = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editGoal = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun GoalRing(progress: Float) {
    val fill = FirstLight
    Box(Modifier.size(96.dp).semantics { contentDescription = "${(progress * 100).toInt()} percent of your goal" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(96.dp)) {
            val s = 10.dp.toPx()
            val arc = Size(size.width - s, size.height - s)
            drawArc(RaisedNavy, 0f, 360f, false, Offset(s / 2, s / 2), arc, style = Stroke(s))
            drawArc(fill, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(s / 2, s / 2), arc, style = Stroke(s, cap = StrokeCap.Round))
        }
        Text("${(progress * 100).toInt().coerceAtMost(999)}%", fontWeight = FontWeight.Bold)
    }
}

/** Free run / Distance / Time / Pace goal / Intervals, outdoor or indoor. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RunSetup(ui: RunUi, plan: RunPlan, indoor: Boolean, onPlan: (RunPlan) -> Unit, onIndoor: (Boolean) -> Unit, onGo: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var stride by rememberSaveable { mutableStateOf(prefs.strideM.toString()) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    // A short safety tip, once, the first time a run is set up at night.
    val night = LocalTime.now().let { it.hour >= 20 || it.hour < 6 }
    var nightTip by remember { mutableStateOf(night && !prefs.nightRunTipShown) }

    fun go() {
        prefs.strideM = stride.replace(',', '.').toDoubleOrNull()?.coerceIn(0.3, 1.6) ?: RunTracker.DEFAULT_STRIDE_M
        onGo()
    }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r[Manifest.permission.ACCESS_FINE_LOCATION] == true) go()
        else message = "Location is off, so outdoor runs are off. Indoor still works."
    }
    val askSteps = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) go() else message = "Activity permission is off, so indoor runs can't count steps."
    }

    if (nightTip) {
        AlertDialog(
            onDismissRequest = { nightTip = false; prefs.nightRunTipShown = true },
            title = { Text("Running in the dark") },
            text = { Text("Wear something bright, take a lit route and tell someone where you're going.") },
            confirmButton = { TextButton(onClick = { nightTip = false; prefs.nightRunTipShown = true }) { Text("Got it") } },
        )
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RunMode.entries.forEach { m -> FilterChip(selected = plan.mode == m, onClick = { onPlan(plan.copy(mode = m)) }, label = { Text(m.title) }) }
        }
        when (plan.mode) {
            RunMode.FREE -> Text("Run as far and as long as you like.", color = TextSoft)
            RunMode.DISTANCE -> NumberSlider("Distance", plan.distanceKm.toFloat(), 1f..42f, { "%.0f km".format(it) }) { onPlan(plan.copy(distanceKm = it.toInt().toDouble())) }
            RunMode.TIME -> NumberSlider("Time", plan.minutes.toFloat(), 5f..180f, { "%.0f min".format(it) }) { onPlan(plan.copy(minutes = it.toInt())) }
            RunMode.PACE -> NumberSlider("Pace", plan.paceSecPerKm.toFloat(), 180f..600f, { RunTracker.formatPace(it.toDouble()) + " /km" }) { onPlan(plan.copy(paceSecPerKm = it.toInt())) }
            RunMode.INTERVALS -> {
                NumberSlider("Fast", plan.fastSec.toFloat(), 30f..300f, { "%.0f s".format(it) }) { onPlan(plan.copy(fastSec = (it / 15).toInt() * 15)) }
                NumberSlider("Easy", plan.easySec.toFloat(), 30f..300f, { "%.0f s".format(it) }) { onPlan(plan.copy(easySec = (it / 15).toInt() * 15)) }
                NumberSlider("Rounds", plan.reps.toFloat(), 1f..15f, { "× %.0f".format(it) }) { onPlan(plan.copy(reps = it.toInt())) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !indoor, onClick = { onIndoor(false) }, label = { Text("Outdoor (GPS)") })
            FilterChip(selected = indoor, onClick = { onIndoor(true) }, label = { Text("Indoor / treadmill") })
        }
        if (indoor) {
            OutlinedTextField(
                value = stride,
                onValueChange = { stride = it.take(5) },
                label = { Text("Stride length (m)") },
                supportingText = { Text("Distance = steps × stride.") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        } else {
            Text("Dark outside? Wear something bright and stay where people can see you.", color = TextSoft)
            if (ui.status == RunUi.Status.WARMING) {
                Text(ui.gpsAccuracyM?.let { if (it <= 25f) "GPS ready ✓" else "Finding GPS…" } ?: "Finding GPS…", color = FirstLight)
            }
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                message = null
                when {
                    indoor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !Permissions.granted(context, Manifest.permission.ACTIVITY_RECOGNITION) ->
                        askSteps.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                    !indoor && !Permissions.granted(context, Manifest.permission.ACCESS_FINE_LOCATION) ->
                        askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    else -> go()
                }
            },
            modifier = Modifier.fillMaxWidth().height(60.dp),
        ) { Text("Go", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun NumberSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, display: (Float) -> String, onValue: (Float) -> Unit) {
    Column {
        Text("$label: ${display(value)}", style = MaterialTheme.typography.titleMedium)
        Slider(value = value.coerceIn(range), onValueChange = onValue, valueRange = range)
    }
}

/** 3-2-1 before the run starts. */
@Composable
private fun Countdown(onDone: () -> Unit) {
    val haptics = rememberHaptics()
    var n by remember { mutableIntStateOf(3) }
    LaunchedEffect(Unit) {
        while (n > 0) {
            haptics.bloop()
            delay(1000)
            n--
        }
        onDone()
    }
    Box(Modifier.fillMaxSize().background(NightGradient), contentAlignment = Alignment.Center) {
        Text(
            if (n > 0) "$n" else "Go!",
            fontSize = 140.sp,
            fontWeight = FontWeight.Black,
            color = FirstLight,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        )
    }
}

@Composable
private fun LiveRun(ui: RunUi) {
    val context = LocalContext.current
    val miles = remember { Prefs.get(context).runMiles }
    var confirmStop by remember { mutableStateOf(false) }
    if (confirmStop) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text("Finish this run?") },
            confirmButton = { TextButton(onClick = { confirmStop = false; RunService.stop(context) }) { Text("Finish") } },
            dismissButton = { TextButton(onClick = { confirmStop = false }) { Text("Keep running") } },
        )
    }
    Column(Modifier.fillMaxSize()) {
        if (!ui.indoor) {
            RouteMap(points = ui.route.map { Triple(it.lat, it.lon, it.speedMps) }, follow = true, modifier = Modifier.fillMaxWidth().weight(1f))
        }
        Column(
            Modifier.fillMaxWidth().padding(16.dp).then(if (ui.indoor) Modifier.weight(1f) else Modifier),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BigNumber(RunUnits.distance(ui.distanceM, miles), fontSize = 72.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Stat("Time", RunTracker.formatDuration(ui.movingMs))
                Stat("Pace", RunUnits.pace(ui.currentPace, miles))
                Stat("Average", RunUnits.pace(ui.averagePace, miles))
            }
            if (ui.plan.mode != RunMode.FREE) Text("Goal: " + ui.plan.describe(), color = TextSoft)
            ui.interval?.let { i ->
                Text(
                    if (i.finished) "Intervals done" else "${if (i.fast) "FAST" else "Easy"} · ${i.msLeft / 1000} s · round ${i.rep}/${ui.plan.reps}",
                    color = if (i.fast) FirstLight else TextSoft,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (ui.paused) Text(if (ui.autoPaused) "Auto-paused: start moving to resume" else "Paused", color = FirstLight)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(onClick = { RunService.togglePause(context) }, modifier = Modifier.height(60.dp)) {
                    Text(if (ui.paused && !ui.autoPaused) "▶  Resume" else "❚❚  Pause", fontSize = 18.sp)
                }
                OutlinedButton(onClick = { confirmStop = true }, modifier = Modifier.height(60.dp)) { Text("■  Stop", fontSize = 18.sp) }
            }
        }
    }
}

@Composable
fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.semantics(mergeDescendants = true) {}) {
        // Big numbers use the brand font (Run and Report).
        Text(value, style = NumberStyle.copy(fontSize = 26.sp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
