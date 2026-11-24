package com.sulaymoniy.soalarm.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sulaymoniy.soalarm.run.RouteMap
import com.sulaymoniy.soalarm.run.RunService
import com.sulaymoniy.soalarm.run.RunTracker
import com.sulaymoniy.soalarm.run.RunUi
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.ui.theme.FrostedPanel

/** Goal levels (Easy → Holy moly); 0 = free run. */
val RUN_GOALS = listOf(1.0 to "Easy", 2.0 to "Medium", 3.0 to "Hard", 5.0 to "Very hard", 10.0 to "Holy moly")

/** Run setup, live run, and (after Stop) the summary. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RunScreen(onBack: () -> Unit, onOpenHistory: () -> Unit) {
    val ui by RunService.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Warmed-up GPS that never became a run is switched off when leaving this screen.
    DisposableEffect(Unit) {
        onDispose { if (RunService.state.value.status == RunUi.Status.WARMING) RunService.stop(context) }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Run") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
                actions = { TextButton(onClick = onOpenHistory) { Text("History") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (ui.status) {
                RunUi.Status.IDLE, RunUi.Status.WARMING -> RunSetup(ui)
                RunUi.Status.RUNNING -> LiveRun(ui)
                RunUi.Status.FINISHED -> RunSummaryScreen(runId = ui.savedRunId, onDone = { RunService.reset() })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RunSetup(ui: RunUi) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var indoor by rememberSaveable { mutableStateOf(false) }
    var goal by rememberSaveable { mutableStateOf(0.0) }
    var stride by rememberSaveable { mutableStateOf(prefs.strideM.toString()) }
    var height by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf<String?>(null) }

    fun begin() {
        val s = stride.replace(',', '.').toDoubleOrNull()?.coerceIn(0.3, 1.6) ?: RunTracker.DEFAULT_STRIDE_M
        prefs.strideM = s
        RunService.start(context, indoor, goal, s)
    }

    // Each permission is asked when it's needed, with a one-line reason; refusing only turns that mode off.
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r[Manifest.permission.ACCESS_FINE_LOCATION] == true) begin()
        else message = "Location is off, so outdoor runs are off. Treadmill mode still works."
    }
    val askSteps = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) begin() else message = "Activity recognition is off, so treadmill mode can't count steps."
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Where?", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !indoor, onClick = { indoor = false }, label = { Text("Outdoor (GPS)") })
            FilterChip(selected = indoor, onClick = { indoor = true }, label = { Text("Treadmill / indoor") })
        }
        Text("Goal", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = goal == 0.0, onClick = { goal = 0.0 }, label = { Text("Free run") })
            RUN_GOALS.forEach { (km, name) ->
                FilterChip(selected = goal == km, onClick = { goal = km }, label = { Text("$name · ${km.toInt()} km") })
            }
        }
        if (indoor) {
            Text("Distance comes from your steps × stride length.", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = stride,
                    onValueChange = { stride = it.take(5) },
                    label = { Text("Stride (m)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = height,
                    onValueChange = { v ->
                        height = v.filter(Char::isDigit).take(3)
                        height.toIntOrNull()?.takeIf { it in 100..230 }?.let { stride = "%.2f".format(RunTracker.strideFromHeightCm(it)) }
                    },
                    label = { Text("or height (cm)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            FrostedPanel(Modifier.fillMaxWidth()) {
                Text(
                    "Dark outside? Wear something bright and stay where people can see you.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp),
                )
            }
            if (ui.status == RunUi.Status.WARMING) {
                Text(
                    ui.gpsAccuracyM?.let { if (it <= 25f) "GPS ready ✓ (±${it.toInt()} m)" else "Finding GPS… (±${it.toInt()} m)" } ?: "Finding GPS…",
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                message = null
                if (indoor) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !Permissions.granted(context, Manifest.permission.ACTIVITY_RECOGNITION)) {
                        askSteps.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                    } else {
                        begin()
                    }
                } else if (!Permissions.granted(context, Manifest.permission.ACCESS_FINE_LOCATION)) {
                    askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                } else {
                    begin()
                }
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("Start run", fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        Text(
            "Location is used only while a run is active, with a notification showing. Routes stay on this phone.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LiveRun(ui: RunUi) {
    val context = LocalContext.current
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
            RouteMap(
                points = ui.route.map { Triple(it.lat, it.lon, it.speedMps) },
                follow = true,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
        Column(
            Modifier.fillMaxWidth().padding(16.dp).then(if (ui.indoor) Modifier.weight(1f) else Modifier),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "%.2f km".format(ui.distanceM / 1000),
                fontSize = 56.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.semantics { contentDescription = "%.2f kilometres".format(ui.distanceM / 1000) },
            )
            if (ui.goalKm > 0) Text("Goal ${ui.goalKm.toInt()} km", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Stat("Time", RunTracker.formatDuration(ui.movingMs))
                Stat("Pace", RunTracker.formatPace(ui.currentPace) + " /km")
                Stat("Average", RunTracker.formatPace(ui.averagePace) + " /km")
            }
            if (ui.paused) {
                Text(if (ui.autoPaused) "Auto-paused: start moving to resume" else "Paused", color = MaterialTheme.colorScheme.secondary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(onClick = { RunService.togglePause(context) }, modifier = Modifier.height(56.dp)) {
                    Text(if (ui.paused && !ui.autoPaused) "▶  Resume" else "❚❚  Pause", fontSize = 18.sp)
                }
                OutlinedButton(onClick = { confirmStop = true }, modifier = Modifier.height(56.dp)) {
                    Text("■  Stop", fontSize = 18.sp)
                }
            }
        }
    }
}

@Composable
fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Phase 2 placeholder replaced by the full summary in RunSummary.kt. */
@Composable
fun RunSummaryScreen(runId: Long, onDone: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (runId > 0) "Run saved." else "Run too short to save.", style = MaterialTheme.typography.titleLarge)
        Button(onClick = onDone) { Text("Done") }
    }
}

/** Phase 2 placeholder replaced by the full history in RunHistory.kt. */
@Composable
fun RunHistoryScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Text("Run history", style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = onBack) { Text("Back") }
    }
}
