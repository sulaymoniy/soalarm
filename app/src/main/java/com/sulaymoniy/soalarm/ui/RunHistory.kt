package com.sulaymoniy.soalarm.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.data.Run
import com.sulaymoniy.soalarm.data.Shoe
import com.sulaymoniy.soalarm.run.Achievement
import com.sulaymoniy.soalarm.run.RouteMap
import com.sulaymoniy.soalarm.run.RunStats
import com.sulaymoniy.soalarm.run.RunTracker
import com.sulaymoniy.soalarm.run.RunUnits
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.FrostedPanel
import com.sulaymoniy.soalarm.ui.theme.RaisedNavy
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val FEELS = listOf("😫", "😕", "🙂", "😀", "🤩")

/** After a run: map, numbers, splits, pace chart, elevation, records, note and feel. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RunSummaryScreen(runId: Long, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { AlarmDatabase.get(context).runDao() }
    val miles = remember { Prefs.get(context).runMiles }
    val data by produceState<Triple<Run?, List<Run>, List<Shoe>>?>(null, runId) {
        value = withContext(Dispatchers.IO) { Triple(dao.get(runId), dao.getAll(), dao.shoes()) }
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
    var note by rememberSaveable(run.id) { mutableStateOf(run.note) }
    var feel by rememberSaveable(run.id) { mutableIntStateOf(run.feel) }
    var shoeId by rememberSaveable(run.id) { mutableStateOf(run.shoeId) }
    val records = remember(run) { RunStats.newRecords(run, loaded.second) }
    fun saveAndClose() {
        scope.launch {
            withContext(Dispatchers.IO) { dao.updateNote(run.id, note.trim(), feel, shoeId) }
            onDone()
        }
    }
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val points = run.routePoints()
        if (!run.indoor && points.size >= 2) item { RouteMap(points, follow = false, modifier = Modifier.fillMaxWidth().height(240.dp)) }
        if (records.isNotEmpty()) {
            item {
                FrostedPanel(Modifier.fillMaxWidth(), tint = MaterialTheme.colorScheme.primaryContainer) {
                    Text("🏅 New record! " + records.joinToString(", ") { it.title }, fontWeight = FontWeight.Bold, modifier = Modifier.padding(14.dp))
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Stat("Distance", RunUnits.distance(run.distanceM, miles))
                Stat("Time", RunTracker.formatDuration(run.movingMs))
                Stat("Avg pace", RunUnits.pace(run.averagePaceSecPerKm, miles))
            }
        }
        item {
            Text(
                "~${run.calories} kcal (estimate)" + if (run.elevationGainM >= 1) " · ↑ ${run.elevationGainM.toInt()} m climb" else "",
                color = TextSoft,
            )
        }
        // Pace over the run, from the route's speeds (faster = higher).
        val paces = points.map { it.third }.chunked(maxOf(1, points.size / 30)).map { c -> c.average() }
            .filter { it > 0.5 }.map { 1000 / it }
        if (paces.size >= 2) {
            item {
                Text("Pace over the run", style = MaterialTheme.typography.titleMedium)
                LineChart(paces, Modifier.fillMaxWidth().height(100.dp).padding(top = 8.dp), "Pace over the run")
            }
        }
        val alts = run.altitudes()
        if (alts.size >= 2 && run.elevationGainM >= 1) {
            item {
                Text("Elevation", style = MaterialTheme.typography.titleMedium)
                LineChart(alts.map { -it }, Modifier.fillMaxWidth().height(80.dp).padding(top = 8.dp), "Elevation along the route")
            }
        }
        if (kmTimes.isNotEmpty()) {
            item { Text("Splits", style = MaterialTheme.typography.titleMedium) }
            items(kmTimes.withIndex().toList()) { (i, ms) ->
                val best = ms == fastest
                Row(
                    Modifier.fillMaxWidth()
                        .background(if (best) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text("Km ${i + 1}", modifier = Modifier.weight(1f))
                    Text(RunTracker.formatDuration(ms) + if (best) "  ⚡ fastest" else "", fontWeight = if (best) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        item {
            Text("How did it feel?", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FEELS.forEachIndexed { i, e ->
                    Text(
                        e,
                        fontSize = if (feel == i + 1) 38.sp else 28.sp,
                        modifier = Modifier
                            .clickable(onClickLabel = "Felt ${i + 1} of 5") { feel = i + 1 }
                            .background(if (feel == i + 1) RaisedNavy else androidx.compose.ui.graphics.Color.Transparent, CircleShape)
                            .padding(6.dp),
                    )
                }
            }
        }
        item {
            OutlinedTextField(value = note, onValueChange = { note = it.take(300) }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth())
        }
        val shoes = loaded.third.filter { !it.retired }
        if (shoes.isNotEmpty()) {
            item {
                Text("Shoes", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    shoes.forEach { s -> FilterChip(selected = shoeId == s.id, onClick = { shoeId = if (shoeId == s.id) null else s.id }, label = { Text(s.name) }) }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = ::saveAndClose) { Text("Done") }
                OutlinedButton(onClick = { confirmDelete = true }) { Text("Delete run") }
            }
        }
        item { Text("Routes are stored only on this phone.", style = MaterialTheme.typography.bodySmall, color = TextSoft) }
    }
}

private enum class Period(val label: String) { Week("Weekly"), Month("Monthly"), Year("Yearly") }

/** Activity: totals with charts, records, weekly streak and every past run. */
@Composable
fun RunHistoryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val miles = prefs.runMiles
    val runs by remember { AlarmDatabase.get(context).runDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    var perWeek by remember { mutableIntStateOf(prefs.runsPerWeek) }
    var period by rememberSaveable { mutableStateOf(Period.Week) }
    var openRun by rememberSaveable { mutableLongStateOf(0L) }
    val today = LocalDate.now()

    if (openRun != 0L) {
        BackHandler { openRun = 0L }
        RunPageScaffold("Run", onBack = { openRun = 0L }) { RunSummaryScreen(runId = openRun, onDone = { openRun = 0L }) }
        return
    }
    RunPageScaffold("Activity", onBack = onBack) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Period.entries.forEach { p -> FilterChip(selected = period == p, onClick = { period = p }, label = { Text(p.label) }) }
                }
            }
            item {
                val totals = when (period) {
                    Period.Week -> RunStats.weeklyTotals(runs, today, 8).map { (d, m) -> d.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())) to m }
                    Period.Month -> RunStats.monthlyTotals(runs, today, 12).map { (d, m) -> d.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()) to m }
                    Period.Year -> (4 downTo 0).map { y -> val year = today.year - y; "$year" to runs.filter { RunStats.dateOf(it).year == year }.sumOf { it.distanceM } }
                }
                Text("${period.label} total: " + RunUnits.distance(totals.last().second, miles), style = MaterialTheme.typography.titleMedium)
                BarChart(totals.map { it.second / 1000 }, Modifier.fillMaxWidth().height(120.dp).padding(top = 8.dp), "${period.label} distance")
                Row(Modifier.fillMaxWidth()) {
                    totals.forEach { Text(it.first, style = MaterialTheme.typography.labelSmall, color = TextSoft, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1) }
                }
            }
            item {
                val r = RunStats.records(runs)
                FrostedPanel(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Personal records", style = MaterialTheme.typography.titleMedium)
                        Text("Fastest 1 km: " + (r.fastest1kMs?.let(RunTracker::formatDuration) ?: "–"))
                        Text("Fastest 5 km: " + (r.fastest5kMs?.let(RunTracker::formatDuration) ?: "–"))
                        Text("Longest run: " + (r.longestM?.let { RunUnits.distance(it, miles) } ?: "–"))
                    }
                }
            }
            item {
                val streak = RunStats.weeklyStreak(runs, perWeek, today)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("$streak ${if (streak == 1) "week" else "weeks"} in a row with $perWeek+ runs", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..5).forEach { n -> FilterChip(selected = perWeek == n, onClick = { perWeek = n; prefs.runsPerWeek = n }, label = { Text("$n") }) }
                    }
                    Text("Rest days are part of training, so your streak counts weeks, not days.", style = MaterialTheme.typography.bodySmall, color = TextSoft)
                }
            }
            item { HorizontalDivider() }
            if (runs.isEmpty()) item { Text("No runs yet.") }
            items(runs, key = { it.id }) { run ->
                Row(Modifier.fillMaxWidth().clickable { openRun = run.id }.padding(vertical = 10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(RunStats.dateOf(run).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())), fontWeight = FontWeight.SemiBold)
                        Text((if (run.indoor) "Indoor · " else "") + RunTracker.formatDuration(run.movingMs) + (if (run.feel > 0) "  " + FEELS[run.feel - 1] else ""), color = TextSoft)
                    }
                    Text(RunUnits.distance(run.distanceM, miles), fontWeight = FontWeight.Bold)
                }
            }
            item { Text("Routes are stored only on this phone. Open a run to delete it.", style = MaterialTheme.typography.bodySmall, color = TextSoft) }
        }
    }
}

/** Original badges: earned in peach, the rest dimmed with how to earn them. */
@Composable
fun AchievementsList() {
    val context = LocalContext.current
    val runs by remember { AlarmDatabase.get(context).runDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val earned = remember(runs) { Achievement.earned(runs, LocalDate.now()) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(Achievement.entries.toList()) { a ->
            val got = a in earned
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = "${a.title}: ${if (got) "earned" else "not yet. ${a.how}"}"
            }) {
                Badge(a.emoji, got)
                Column(Modifier.padding(start = 14.dp)) {
                    Text(a.title, style = MaterialTheme.typography.titleMedium, color = if (got) FirstLight else MaterialTheme.colorScheme.onSurface)
                    Text(a.how, color = TextSoft)
                }
            }
        }
    }
}

/** A drawn medallion: a ring with little rays, the badge's symbol in the middle. */
@Composable
private fun Badge(symbol: String, earned: Boolean) {
    val ring = if (earned) FirstLight else RaisedNavy
    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(64.dp)) {
            val r = size.minDimension / 2
            for (k in 0 until 12) {
                val a = Math.toRadians(k * 30.0)
                val from = Offset(center.x + (r * 0.82f * Math.cos(a)).toFloat(), center.y + (r * 0.82f * Math.sin(a)).toFloat())
                val to = Offset(center.x + (r * Math.cos(a)).toFloat(), center.y + (r * Math.sin(a)).toFloat())
                drawLine(ring.copy(alpha = 0.7f), from, to, strokeWidth = 3f)
            }
            drawCircle(ring, r * 0.74f, style = Stroke(4.dp.toPx()))
            drawCircle(ring.copy(alpha = if (earned) 0.18f else 0.08f), r * 0.66f)
        }
        Text(symbol, fontSize = 24.sp, modifier = Modifier.graphicsLayer { alpha = if (earned) 1f else 0.35f })
    }
}

/** Optional: shoes and their kilometres, with a reminder at 600 km. */
@Composable
fun ShoesList() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { Prefs.get(context) }
    val dao = remember { AlarmDatabase.get(context).runDao() }
    val shoes by remember { dao.observeShoes() }.collectAsStateWithLifecycle(emptyList())
    val runs by remember { dao.observeAll() }.collectAsStateWithLifecycle(emptyList())
    var active by remember { mutableLongStateOf(prefs.activeShoeId) }
    var adding by remember { mutableStateOf(false) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("New runs use the shoe marked “in use”. Change it on a run's summary.", color = TextSoft) }
        items(shoes, key = { it.id }) { s ->
            val km = runs.filter { it.shoeId == s.id }.sumOf { it.distanceM } / 1000
            FrostedPanel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text("%.0f km".format(km), fontWeight = FontWeight.Bold)
                    }
                    if (km >= RunUnits.SHOE_REMINDER_KM) Text("Over 600 km: these may be worn out. Time to check them.", color = FirstLight)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (s.retired) {
                            Text("Retired", color = TextSoft)
                        } else {
                            FilterChip(selected = active == s.id, onClick = { active = s.id; prefs.activeShoeId = s.id }, label = { Text(if (active == s.id) "In use" else "Use these") })
                            TextButton(onClick = { scope.launch(Dispatchers.IO) { dao.retireShoe(s.id, true) } }) { Text("Retire") }
                        }
                    }
                }
            }
        }
        item { Button(onClick = { adding = true }) { Text("Add shoes") } }
    }
    if (adding) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Add shoes") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, label = { Text("Name") }, singleLine = true) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    adding = false
                    val n = name.trim()
                    scope.launch {
                        val id = withContext(Dispatchers.IO) { dao.insertShoe(Shoe(name = n, addedAt = System.currentTimeMillis())) }
                        active = id
                        prefs.activeShoeId = id
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("Cancel") } },
        )
    }
}

/** Simple bar chart drawn with Canvas. */
@Composable
fun BarChart(values: List<Double>, modifier: Modifier, description: String) {
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.semantics { contentDescription = description }) {
        if (values.isEmpty()) return@Canvas
        val max = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
        val slot = size.width / values.size
        values.forEachIndexed { i, v ->
            val h = (v / max * size.height).toFloat()
            drawRect(track, Offset(i * slot + slot * 0.15f, size.height - 2f), Size(slot * 0.7f, 2f))
            if (v > 0) drawRect(color, Offset(i * slot + slot * 0.15f, size.height - h), Size(slot * 0.7f, h))
        }
    }
}

/** Simple line chart drawn with Canvas. A lower value is drawn higher (so a faster pace is higher). */
@Composable
fun LineChart(values: List<Double>, modifier: Modifier, description: String) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier.semantics { contentDescription = description }) {
        if (values.size < 2) return@Canvas
        val min = values.min()
        val max = values.max().coerceAtLeast(min + 1)
        val step = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { i, v ->
            val p = Offset(i * step, ((v - min) / (max - min) * size.height).toFloat())
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(path, color, style = Stroke(3.dp.toPx()))
    }
}
