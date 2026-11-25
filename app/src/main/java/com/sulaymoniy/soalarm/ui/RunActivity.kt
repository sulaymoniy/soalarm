package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.data.Run
import com.sulaymoniy.soalarm.run.ActivityPeriod
import com.sulaymoniy.soalarm.run.ActivityStats
import com.sulaymoniy.soalarm.run.RunStats
import com.sulaymoniy.soalarm.run.RunUnits
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.ui.theme.BigNumber
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.FrostedPanel
import com.sulaymoniy.soalarm.ui.theme.RaisedNavy
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The Activity page of the Run tab: W | M | Y | All, a big total, three stats, a bar chart and
 * the recent runs. [header] adds the achievements row and the run-level card; [runBadges]
 * gives the small achievement icons earned in a run.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ActivityPage(
    onOpenRun: (Long) -> Unit,
    onShoes: () -> Unit,
    header: @Composable () -> Unit = {},
    runBadges: (Run, List<Run>) -> List<com.sulaymoniy.soalarm.data.AchievementDef> = { _, _ -> emptyList() },
    onStartRun: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { AlarmDatabase.get(context).runDao() }
    val miles = remember { Prefs.get(context).runMiles }
    val runs by remember { dao.observeAll() }.collectAsStateWithLifecycle(emptyList())
    var period by rememberSaveable { mutableStateOf(ActivityPeriod.Month) }
    var anchor by remember { mutableStateOf(LocalDate.now()) }
    var picker by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Run?>(null) }
    val s = remember(runs, period, anchor) { ActivityStats.summarize(runs, period, anchor) }
    val unitDiv = if (miles) RunUnits.M_PER_MILE / 1000 else 1.0

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ActivityPeriod.entries.forEachIndexed { i, p ->
                    SegmentedButton(
                        selected = period == p,
                        onClick = { period = p; anchor = LocalDate.now() },
                        shape = SegmentedButtonDefaults.itemShape(i, ActivityPeriod.entries.size),
                        colors = SegmentedButtonDefaults.colors(activeContainerColor = FirstLight, activeContentColor = MaterialTheme.colorScheme.onPrimary),
                        label = { Text(p.short, maxLines = 1) },
                    )
                }
            }
        }
        item {
            Box {
                TextButton(onClick = { if (period != ActivityPeriod.All) picker = true }) {
                    Text(ActivityStats.periodLabel(period, anchor) + if (period != ActivityPeriod.All) "  ⌄" else "", fontSize = 18.sp, color = TextMain)
                }
                DropdownMenu(expanded = picker, onDismissRequest = { picker = false }) {
                    ActivityStats.choices(period, LocalDate.now()).forEach { d ->
                        DropdownMenuItem(text = { Text(ActivityStats.periodLabel(period, d)) }, onClick = { anchor = d; picker = false })
                    }
                }
            }
        }
        item {
            Column {
                BigNumber("%.2f".format(s.totalKm / unitDiv), fontSize = 72.sp)
                Text(if (miles) str(R.string.miles) else str(R.string.kilometres), color = TextSoft, fontSize = 18.sp)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat(str(R.string.runs), "${s.runs}")
                Stat(str(R.string.avg_pace_2), ActivityStats.paceQuote(s.avgPaceSec?.let { it * unitDiv }))
                Stat(str(R.string.time), ActivityStats.hms(s.movingMs))
            }
        }
        item { DistanceBars(s.bars.map { it.copy(km = it.km / unitDiv) }, if (miles) "mi" else "km") }
        item { header() }
        item { Text(str(R.string.recent_activity), style = MaterialTheme.typography.titleLarge) }
        if (runs.isEmpty()) item { BuboEmptyState(BuboMood.HAPPY, str(R.string.empty_runs), str(R.string.start_run), onStartRun) }
        items(runs.take(30), key = { it.id }) { run ->
            FrostedPanel(Modifier.fillMaxWidth()) {
                Row(
                    Modifier
                        .combinedClickable(onClick = { onOpenRun(run.id) }, onLongClick = { renaming = run }, onLongClickLabel = str(R.string.rename))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.foundation.layout.Box(Modifier.shared("run-route-${run.id}")) { MiniRoute(run) }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(RunStats.dateOf(run).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())), color = TextSoft, style = MaterialTheme.typography.labelMedium)
                        Text(ActivityStats.displayName(run), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            RunUnits.distance(run.distanceM, miles) + " · " + ActivityStats.paceQuote(run.averagePaceSecPerKm?.let { it * unitDiv }) + " · " + ActivityStats.hms(run.movingMs),
                            color = TextSoft,
                        )
                        val badges = runBadges(run, runs)
                        if (badges.isNotEmpty()) Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 4.dp).semantics { contentDescription = str(R.string.earned_2) + badges.joinToString { it.title } },
                        ) { badges.forEach { AchievementBadge(it, true, 30.dp) } }
                    }
                    Text("✎", color = TextSoft, modifier = Modifier.clickable(onClickLabel = str(R.string.rename)) { renaming = run }.padding(8.dp))
                }
            }
        }
        item { TextButton(onClick = onShoes) { Text(str(R.string.shoes)) } }
    }

    renaming?.let { run ->
        var name by remember(run.id) { mutableStateOf(ActivityStats.displayName(run)) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(str(R.string.rename_run)) },
            text = { OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val n = name.trim().takeIf { it != ActivityStats.generatedName(run.startedAt) }.orEmpty()
                    scope.launch(Dispatchers.IO) { dao.rename(run.id, n) }
                    renaming = null
                }) { Text(str(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(str(R.string.cancel)) } },
        )
    }
}

/**
 * Peach rounded bars, axis values on the right, a dashed average line with its value.
 * Tap a bar to see its value.
 */
@Composable
private fun DistanceBars(bars: List<ActivityStats.Bar>, unit: String) {
    val measurer = rememberTextMeasurer()
    var picked by remember(bars) { mutableIntStateOf(-1) }
    val values = bars.map { it.km }
    val active = values.filter { it > 0 }
    val avg = if (active.isEmpty()) 0.0 else active.average()
    val max = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    val axis = TextStyle(color = TextSoft, fontSize = 11.sp)
    Column {
        Text(
            if (picked in bars.indices) "${bars[picked].detail}: %.2f %s".format(bars[picked].km, unit) else str(R.string.average_pct_2f_pct_s_on).format(avg, unit),
            color = if (picked >= 0) FirstLight else TextSoft,
        )
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(170.dp)
                .padding(top = 8.dp)
                .semantics { contentDescription = str(R.string.distance_chart_average_pct_1f_pct).format(avg, unit) }
                .pointerInput(bars) {
                    detectTapGestures { p ->
                        val chartW = size.width - 40.dp.toPx()
                        val i = (p.x / (chartW / bars.size)).toInt()
                        picked = if (i in bars.indices && i != picked) i else -1
                    }
                },
        ) {
            val axisW = 40.dp.toPx()
            val labelH = 16.dp.toPx()
            val chartW = size.width - axisW
            val chartH = size.height - labelH
            val slot = chartW / bars.size
            val barW = (slot * 0.62f).coerceAtMost(22.dp.toPx())
            fun y(v: Double) = (chartH - v / max * chartH).toFloat()
            // Right-hand axis: max, half, 0.
            listOf(max, max / 2, 0.0).forEach { v ->
                drawLine(RaisedNavy, Offset(0f, y(v)), Offset(chartW, y(v)), strokeWidth = 1f)
                drawText(measurer, "%.0f".format(v), Offset(chartW + 6.dp.toPx(), y(v) - 7.dp.toPx()), axis)
            }
            bars.forEachIndexed { i, b ->
                val x = slot * i + (slot - barW) / 2
                if (b.km > 0) {
                    drawRoundRect(
                        if (i == picked) TextMain else FirstLight,
                        Offset(x, y(b.km)),
                        Size(barW, chartH - y(b.km)),
                        CornerRadius(barW / 2, barW / 2),
                    )
                }
                if (b.label.isNotEmpty()) drawText(measurer, b.label, Offset(slot * i + slot / 2 - 4.dp.toPx(), chartH + 2.dp.toPx()), axis)
            }
            if (avg > 0) {
                drawLine(TextMain.copy(alpha = 0.7f), Offset(0f, y(avg)), Offset(chartW, y(avg)), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
                drawText(measurer, str(R.string.avg_pct_1f).format(avg), Offset(chartW + 2.dp.toPx(), y(avg) + 2.dp.toPx()), axis.copy(color = TextMain))
            }
        }
    }
}

/** The route's shape, drawn small in a soft bubble tile (indoor runs show a treadmill dash). */
@Composable
fun MiniRoute(run: Run) {
    val points = remember(run.id) { run.routePoints() }
    Box(
        Modifier.size(64.dp).background(RaisedNavy, RoundedCornerShape(22.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(46.dp)) {
            if (points.size < 2) {
                drawLine(FirstLight, Offset(size.width * 0.2f, size.height / 2), Offset(size.width * 0.8f, size.height / 2), strokeWidth = 5f, cap = StrokeCap.Round)
                return@Canvas
            }
            val lats = points.map { it.first }
            val lons = points.map { it.second }
            val spanLat = (lats.max() - lats.min()).coerceAtLeast(1e-6)
            val spanLon = (lons.max() - lons.min()).coerceAtLeast(1e-6)
            val span = maxOf(spanLat, spanLon)
            val path = Path()
            points.forEachIndexed { i, (lat, lon, _) ->
                val x = ((lon - lons.min()) / span * size.width).toFloat() + ((span - spanLon) / span * size.width / 2).toFloat()
                val y = ((lats.max() - lat) / span * size.height).toFloat() + ((span - spanLat) / span * size.height / 2).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, FirstLight, style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
