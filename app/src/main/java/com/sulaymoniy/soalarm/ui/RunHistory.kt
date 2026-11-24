package com.sulaymoniy.soalarm.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.data.Run
import com.sulaymoniy.soalarm.run.RouteMap
import com.sulaymoniy.soalarm.run.RunStats
import com.sulaymoniy.soalarm.run.RunTracker
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.ui.theme.FrostedPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Summary of one run: map, numbers, splits (fastest highlighted), records, delete. */
@Composable
fun RunSummaryScreen(runId: Long, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { AlarmDatabase.get(context).runDao() }
    val data by produceState<Pair<Run?, List<Run>>?>(null, runId) {
        value = withContext(Dispatchers.IO) { dao.get(runId) to dao.getAll() }
    }
    var confirmDelete by remember { mutableStateOf(false) }
    val loaded = data ?: return
    val run = loaded.first
    if (run == null) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("This run was too short to save.", style = MaterialTheme.typography.titleLarge)
            Button(onClick = onDone) { Text("Done") }
        }
        return
    }
    val records = remember(run) { RunStats.newRecords(run, loaded.second) }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this run?") },
            text = { Text("The run and its route are removed from this phone. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        withContext(Dispatchers.IO) { dao.delete(run.id) }
                        onDone()
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
    val kmTimes = run.kmTimes()
    val fastest = kmTimes.minOrNull()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val points = run.routePoints()
        if (!run.indoor && points.size >= 2) {
            item { RouteMap(points, follow = false, modifier = Modifier.fillMaxWidth().height(260.dp)) }
        }
        if (records.isNotEmpty()) {
            item {
                FrostedPanel(Modifier.fillMaxWidth(), tint = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        "🏅 New record! " + records.joinToString(", ") { it.title },
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Stat("Distance", "%.2f km".format(run.distanceM / 1000))
                Stat("Time", RunTracker.formatDuration(run.movingMs))
                Stat("Avg pace", RunTracker.formatPace(run.averagePaceSecPerKm) + " /km")
            }
        }
        item {
            Text("~${run.calories} kcal (estimate, assumes ~70 kg)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (kmTimes.isNotEmpty()) {
            item { Text("Splits", style = MaterialTheme.typography.titleMedium) }
            items(kmTimes.withIndex().toList()) { (i, ms) ->
                val best = ms == fastest
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(if (best) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .semantics(mergeDescendants = true) { if (best) contentDescription = "Kilometre ${i + 1}, ${RunTracker.formatDuration(ms)}, fastest" },
                ) {
                    Text("Km ${i + 1}", modifier = Modifier.weight(1f), color = if (best) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                    Text(
                        RunTracker.formatDuration(ms) + if (best) "  ⚡ fastest" else "",
                        fontWeight = if (best) FontWeight.Bold else FontWeight.Normal,
                        color = if (best) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onDone) { Text("Done") }
                OutlinedButton(onClick = { confirmDelete = true }) { Text("Delete run") }
            }
        }
        item {
            Text("Routes are stored only on this phone.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Weekly streak, charts, totals and the list of past runs. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RunHistoryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val runs by remember { AlarmDatabase.get(context).runDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    var perWeek by remember { mutableIntStateOf(prefs.runsPerWeek) }
    var openRun by rememberSaveable { mutableLongStateOf(0L) }
    val today = LocalDate.now()

    if (openRun != 0L) {
        BackHandler { openRun = 0L }
        Scaffold(topBar = { TopAppBar(title = { Text("Run") }, navigationIcon = { TextButton(onClick = { openRun = 0L }) { Text("Back") } }) }) { p ->
            Column(Modifier.padding(p)) { RunSummaryScreen(runId = openRun, onDone = { openRun = 0L }) }
        }
        return
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Run history") }, navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                val streak = RunStats.weeklyStreak(runs, perWeek, today)
                FrostedPanel(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("🔥 $streak ${if (streak == 1) "week" else "weeks"} in a row", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("Goal: at least $perWeek runs a week.", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (1..5).forEach { n ->
                                FilterChip(selected = perWeek == n, onClick = { perWeek = n; prefs.runsPerWeek = n }, label = { Text("$n") })
                            }
                        }
                        Text(
                            "Rest days are part of training, so your streak counts weeks, not days.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                val daily = RunStats.dailyDistance(runs, today)
                Text("Last 30 days", style = MaterialTheme.typography.titleMedium)
                BarChart(daily.map { it.second / 1000 }, Modifier.fillMaxWidth().height(120.dp).padding(top = 8.dp),
                    description = "Daily distance over the last 30 days, total %.1f kilometres".format(daily.sumOf { it.second } / 1000))
            }
            item {
                val weeks = RunStats.weeklyTotals(runs, today)
                val months = RunStats.monthlyTotals(runs, today)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("This week: %.1f km · Last week: %.1f km".format(weeks.last().second / 1000, weeks[weeks.size - 2].second / 1000))
                    Text("This month: %.1f km · Last month: %.1f km".format(months.last().second / 1000, months[months.size - 2].second / 1000))
                }
            }
            val trend = RunStats.paceTrend(runs)
            if (trend.size >= 2) {
                item {
                    Text("Pace trend (lower is faster)", style = MaterialTheme.typography.titleMedium)
                    LineChart(trend, Modifier.fillMaxWidth().height(110.dp).padding(top = 8.dp),
                        description = "Average pace of your last ${trend.size} runs, from ${RunTracker.formatPace(trend.first())} to ${RunTracker.formatPace(trend.last())} per kilometre")
                }
            }
            item { HorizontalDivider() }
            if (runs.isEmpty()) item { Text("No runs yet.") }
            items(runs, key = { it.id }) { run ->
                Row(
                    Modifier.fillMaxWidth().clickable { openRun = run.id }.padding(vertical = 10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(RunStats.dateOf(run).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())), fontWeight = FontWeight.SemiBold)
                        Text((if (run.indoor) "Treadmill · " else "") + RunTracker.formatDuration(run.movingMs), style = MaterialTheme.typography.bodySmall)
                    }
                    Text("%.2f km".format(run.distanceM / 1000), fontWeight = FontWeight.Bold)
                }
            }
            item {
                Text("Routes are stored only on this phone. Open a run to delete it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Simple bar chart drawn with Canvas. */
@Composable
fun BarChart(values: List<Double>, modifier: Modifier, description: String) {
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.semantics { contentDescription = description }) {
        val max = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
        val slot = size.width / values.size
        values.forEachIndexed { i, v ->
            val h = (v / max * size.height).toFloat()
            drawRect(track, Offset(i * slot + slot * 0.15f, size.height - 2f), Size(slot * 0.7f, 2f))
            if (v > 0) drawRect(color, Offset(i * slot + slot * 0.15f, size.height - h), Size(slot * 0.7f, h))
        }
    }
}

/** Simple line chart drawn with Canvas. For pace, a lower value (faster) is drawn higher. */
@Composable
fun LineChart(values: List<Double>, modifier: Modifier, description: String) {
    val color = MaterialTheme.colorScheme.secondary
    Canvas(modifier.semantics { contentDescription = description }) {
        val min = values.min()
        val max = values.max().coerceAtLeast(min + 1)
        val step = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { i, v ->
            val p = Offset(i * step, ((v - min) / (max - min) * size.height).toFloat())
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            drawCircle(color, 4.dp.toPx(), p)
        }
        drawPath(path, color, style = Stroke(3.dp.toPx()))
    }
}
