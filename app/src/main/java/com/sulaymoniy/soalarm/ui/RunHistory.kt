package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.plural
import com.sulaymoniy.soalarm.i18n.str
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
import androidx.compose.material3.ButtonDefaults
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
            Text(str(R.string.this_run_was_too_short_to), style = MaterialTheme.typography.titleLarge)
            Button(onClick = onDone) { Text(str(R.string.done)) }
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
    val undo = LocalUndo.current
    val kmTimes = run.kmTimes()
    val fastest = kmTimes.minOrNull()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val points = run.routePoints()
        if (points.size >= 2) item { RouteMap(points, follow = false, modifier = Modifier.fillMaxWidth().height(240.dp).shared("run-route-${run.id}")) }
        if (records.isNotEmpty()) {
            item {
                FrostedPanel(Modifier.fillMaxWidth(), tint = MaterialTheme.colorScheme.primaryContainer) {
                    Text(str(R.string.new_record) + records.joinToString(", ") { it.title }, fontWeight = FontWeight.Bold, modifier = Modifier.padding(14.dp))
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Stat(str(R.string.distance), RunUnits.distance(run.distanceM, miles))
                Stat(str(R.string.time), RunTracker.formatDuration(run.movingMs))
                Stat(str(R.string.avg_pace), RunUnits.pace(run.averagePaceSecPerKm, miles))
            }
        }
        item {
            Text(
                str(R.string.x_kcal_estimate, run.calories) + if (run.elevationGainM >= 1) str(R.string.x_m_climb, run.elevationGainM.toInt()) else "",
                color = TextSoft,
            )
        }
        // Pace over the run, from the route's speeds (faster = higher).
        val paces = points.map { it.third }.chunked(maxOf(1, points.size / 30)).map { c -> c.average() }
            .filter { it > 0.5 }.map { 1000 / it }
        if (paces.size >= 2) {
            item {
                Text(str(R.string.pace_over_the_run), style = MaterialTheme.typography.titleMedium)
                LineChart(paces, Modifier.fillMaxWidth().height(100.dp).padding(top = 8.dp), str(R.string.pace_over_the_run))
            }
        }
        val alts = run.altitudes()
        if (alts.size >= 2 && run.elevationGainM >= 1) {
            item {
                Text(str(R.string.elevation), style = MaterialTheme.typography.titleMedium)
                LineChart(alts.map { -it }, Modifier.fillMaxWidth().height(80.dp).padding(top = 8.dp), str(R.string.elevation_along_the_route))
            }
        }
        if (kmTimes.isNotEmpty()) {
            item { Text(str(R.string.splits), style = MaterialTheme.typography.titleMedium) }
            items(kmTimes.withIndex().toList()) { (i, ms) ->
                val best = ms == fastest
                Row(
                    Modifier.fillMaxWidth()
                        .background(if (best) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(str(R.string.km_x, i + 1), modifier = Modifier.weight(1f))
                    Text(RunTracker.formatDuration(ms) + if (best) str(R.string.fastest) else "", fontWeight = if (best) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        item {
            Text(str(R.string.how_did_it_feel), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FEELS.forEachIndexed { i, e ->
                    Text(
                        e,
                        fontSize = if (feel == i + 1) 38.sp else 28.sp,
                        modifier = Modifier
                            .clickable(onClickLabel = str(R.string.felt_x_of_5, i + 1)) { feel = i + 1 }
                            .background(if (feel == i + 1) RaisedNavy else androidx.compose.ui.graphics.Color.Transparent, CircleShape)
                            .padding(6.dp),
                    )
                }
            }
        }
        item {
            OutlinedTextField(value = note, onValueChange = { note = it.take(300) }, label = { Text(str(R.string.note_optional), maxLines = 1) }, modifier = Modifier.fillMaxWidth())
        }
        val shoes = loaded.third.filter { !it.retired }
        if (shoes.isNotEmpty()) {
            item {
                Text(str(R.string.shoes), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    shoes.forEach { s -> FilterChip(selected = shoeId == s.id, onClick = { shoeId = if (shoeId == s.id) null else s.id }, label = { Text(s.name, maxLines = 1) }) }
                }
            }
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = ::saveAndClose) { Text(str(R.string.done), maxLines = 1) }
                com.sulaymoniy.soalarm.share.ShareCardButton(card = {
                    com.sulaymoniy.soalarm.share.ShareCards.Card.RunCard(
                        run = run,
                        title = com.sulaymoniy.soalarm.run.ActivityStats.displayName(run),
                        distance = RunUnits.distance(run.distanceM, miles),
                        time = RunTracker.formatDuration(run.movingMs),
                        pace = RunUnits.pace(run.averagePaceSecPerKm, miles),
                        date = RunStats.dateOf(run).format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)),
                    )
                })
                OutlinedButton(onClick = {
                    // Gone at once; "Undo" puts it back (no "Are you sure?").
                    val removed = run
                    scope.launch {
                        withContext(Dispatchers.IO) { dao.delete(removed.id) }
                        undo?.offer(str(R.string.run_deleted), onUndo = { kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch { dao.insert(removed) } })
                        onDone()
                    }
                }, colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(str(R.string.delete_run), maxLines = 1) }
            }
        }
        item { Text(str(R.string.routes_are_stored_only_on_this), style = MaterialTheme.typography.bodySmall, color = TextSoft) }
    }
}

private enum class Period(val label: String) { Week(str(R.string.weekly)), Month(str(R.string.monthly)), Year(str(R.string.yearly)) }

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
        RunPageScaffold(str(R.string.run), onBack = { openRun = 0L }) { RunSummaryScreen(runId = openRun, onDone = { openRun = 0L }) }
        return
    }
    RunPageScaffold(str(R.string.activity), onBack = onBack) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Period.entries.forEach { p -> FilterChip(selected = period == p, onClick = { period = p }, label = { Text(p.label, maxLines = 1) }) }
                }
            }
            item {
                val totals = when (period) {
                    Period.Week -> RunStats.weeklyTotals(runs, today, 8).map { (d, m) -> d.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())) to m }
                    Period.Month -> RunStats.monthlyTotals(runs, today, 12).map { (d, m) -> d.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()) to m }
                    Period.Year -> (4 downTo 0).map { y -> val year = today.year - y; "$year" to runs.filter { RunStats.dateOf(it).year == year }.sumOf { it.distanceM } }
                }
                Text(str(R.string.x_total, period.label) + RunUnits.distance(totals.last().second, miles), style = MaterialTheme.typography.titleMedium)
                BarChart(totals.map { it.second / 1000 }, Modifier.fillMaxWidth().height(120.dp).padding(top = 8.dp), str(R.string.x_distance, period.label))
                Row(Modifier.fillMaxWidth()) {
                    totals.forEach { Text(it.first, style = MaterialTheme.typography.labelSmall, color = TextSoft, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1) }
                }
            }
            item {
                val r = RunStats.records(runs)
                FrostedPanel(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(str(R.string.personal_records), style = MaterialTheme.typography.titleMedium)
                        Text(str(R.string.fastest_1_km_2) + (r.fastest1kMs?.let(RunTracker::formatDuration) ?: "–"))
                        Text(str(R.string.fastest_5_km_2) + (r.fastest5kMs?.let(RunTracker::formatDuration) ?: "–"))
                        Text(str(R.string.longest_run_2) + (r.longestM?.let { RunUnits.distance(it, miles) } ?: "–"))
                    }
                }
            }
            item {
                val streak = RunStats.weeklyStreak(runs, perWeek, today)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(plural(R.plurals.pl_weeks_in_row_runs, streak, streak, perWeek), style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..5).forEach { n -> FilterChip(selected = perWeek == n, onClick = { perWeek = n; prefs.runsPerWeek = n }, label = { Text("$n", maxLines = 1) }) }
                    }
                    Text(str(R.string.rest_days_are_part_of_training), style = MaterialTheme.typography.bodySmall, color = TextSoft)
                }
            }
            item { HorizontalDivider() }
            if (runs.isEmpty()) item { Text(str(R.string.no_runs_yet)) }
            items(runs, key = { it.id }) { run ->
                Row(Modifier.fillMaxWidth().clickable { openRun = run.id }.padding(vertical = 10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(RunStats.dateOf(run).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())), fontWeight = FontWeight.SemiBold)
                        Text((if (run.indoor) (if (run.route.isNotBlank()) str(R.string.gps_steps) else str(R.string.indoor)) else "") + RunTracker.formatDuration(run.movingMs) + (if (run.feel > 0) "  " + FEELS[run.feel - 1] else ""), color = TextSoft)
                    }
                    Text(RunUnits.distance(run.distanceM, miles), fontWeight = FontWeight.Bold)
                }
            }
            item { Text(str(R.string.routes_are_stored_only_on_this_2), style = MaterialTheme.typography.bodySmall, color = TextSoft) }
            // Free plan, builds with ads: one small banner at the end of the run history.
            if (runs.isNotEmpty()) item { com.sulaymoniy.soalarm.ads.AdSlot(com.sulaymoniy.soalarm.ads.AdPlace.RUNS) }
        }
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
        item { Text(str(R.string.new_runs_use_the_shoe_marked), color = TextSoft) }
        items(shoes, key = { it.id }) { s ->
            val km = runs.filter { it.shoeId == s.id }.sumOf { it.distanceM } / 1000
            FrostedPanel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(str(R.string.pct_0f_km).format(km), fontWeight = FontWeight.Bold)
                    }
                    if (km >= RunUnits.SHOE_REMINDER_KM) Text(str(R.string.over_600_km_these_may_be), color = FirstLight)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (s.retired) {
                            Text(str(R.string.retired), color = TextSoft)
                        } else {
                            FilterChip(selected = active == s.id, onClick = { active = s.id; prefs.activeShoeId = s.id }, label = { Text(if (active == s.id) str(R.string.soap_in_use) else str(R.string.use_these), maxLines = 1) })
                            TextButton(onClick = { scope.launch(Dispatchers.IO) { dao.retireShoe(s.id, true) } }) { Text(str(R.string.retire)) }
                        }
                    }
                }
            }
        }
        item { Button(onClick = { adding = true }) { Text(str(R.string.add_shoes)) } }
    }
    if (adding) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(str(R.string.add_shoes)) },
            text = { OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, label = { Text(str(R.string.name_label), maxLines = 1) }, singleLine = true) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    adding = false
                    val n = name.trim()
                    scope.launch {
                        val id = withContext(Dispatchers.IO) { dao.insertShoe(Shoe(name = n, addedAt = System.currentTimeMillis())) }
                        active = id
                        prefs.activeShoeId = id
                    }
                }) { Text(str(R.string.add)) }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text(str(R.string.cancel)) } },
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
