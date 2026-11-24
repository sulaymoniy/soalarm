package com.sulaymoniy.soalarm.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sulaymoniy.soalarm.alarm.SoapStore
import com.sulaymoniy.soalarm.alarm.StreakStore
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.data.ChallengeSteps
import com.sulaymoniy.soalarm.data.DayStatus
import com.sulaymoniy.soalarm.data.SleepSession
import com.sulaymoniy.soalarm.data.SoundEvent
import com.sulaymoniy.soalarm.data.Streaks
import com.sulaymoniy.soalarm.data.WakeLog
import com.sulaymoniy.soalarm.run.RunStats
import com.sulaymoniy.soalarm.run.RunTracker
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.FrostedPanel
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private enum class ReportPart(val label: String) { Wake("Wake up"), Sleep("Sleep"), Run("Run"), Habit("Habit") }

/** The Report tab: Wake up | Sleep | Run | Habit, one week at a time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(onTrackSleep: () -> Unit = {}) {
    var part by rememberSaveable { mutableStateOf(ReportPart.Wake) }
    var weekOffset by rememberSaveable { mutableIntStateOf(0) }
    var daily by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    // Weeks run Sunday to Saturday, like the repeat-day chips.
    val weekStart = today.minusDays((today.dayOfWeek.value % 7).toLong()).plusWeeks(weekOffset.toLong())
    val weekDays = (0L..6L).map { weekStart.plusDays(it) }
    val fmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

    if (daily) {
        BackHandler { daily = false }
        DailyWakeReport(onBack = { daily = false })
        return
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { TopAppBar(title = { Text("Report") }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportPart.entries.forEach { p -> FilterChip(selected = part == p, onClick = { part = p }, label = { Text(p.label) }) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { weekOffset-- }) { Text("‹", fontSize = 22.sp) }
                Text(
                    (if (weekOffset == 0) "This week  " else "") + "${weekStart.format(fmt)} – ${weekDays.last().format(fmt)}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { weekOffset++ }, enabled = weekOffset < 0) { Text("›", fontSize = 22.sp) }
            }
            when (part) {
                ReportPart.Wake -> WakeReport(weekDays, onDaily = { daily = true })
                ReportPart.Sleep -> SleepReport(weekDays, onTrackSleep)
                ReportPart.Run -> RunReport(weekDays)
                ReportPart.Habit -> HabitReport(weekDays)
            }
        }
    }
}

private fun dateOf(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
private fun minutesOfDay(ms: Long): Int = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).let { it.hour * 60 + it.minute }
private fun clock(minutes: Int) = "%d:%02d".format(minutes / 60, minutes % 60)

/** A chart title with an ⓘ that shows one plain line about it. */
@Composable
private fun ChartTitle(title: String, info: String) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text("ⓘ", fontSize = 20.sp, color = TextSoft, modifier = Modifier.clickable(onClickLabel = "About this chart") { open = !open }.padding(8.dp))
    }
    if (open) Text(info, style = MaterialTheme.typography.bodySmall, color = TextSoft)
}

@Composable
private fun BigNumbers(vararg pairs: Pair<String, String>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        pairs.forEach { (label, value) -> Stat(label, value) }
    }
}

// ---- Wake up ----

@Composable
private fun WakeReport(weekDays: List<LocalDate>, onDaily: () -> Unit) {
    val context = LocalContext.current
    val logs by remember { AlarmDatabase.get(context).wakeLogDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    // The first real wake-up of each day.
    val week = weekDays.associateWith { d -> logs.filter { it.completed && LocalDate.parse(it.date) == d }.minByOrNull { it.ringAt } }
    val done = week.values.filterNotNull()
    val avgWake = done.map { minutesOfDay(it.dismissedAt) }.takeIf { it.isNotEmpty() }?.average()?.toInt()
    val avgToWake = done.map { (it.dismissedAt - it.ringAt) / 60_000.0 }.takeIf { it.isNotEmpty() }?.average()
    BigNumbers(
        "Avg wake-up" to (avgWake?.let(::clock) ?: "–"),
        "Avg time to wake" to (avgToWake?.let { "%.0f min".format(it) } ?: "–"),
    )
    ChartTitle("Wake-up times", "Each dot is when you finished your first alarm that day. The line is your average.")
    DotChart(weekDays.map { d -> week[d]?.let { minutesOfDay(it.dismissedAt) } }, avgWake, weekDays)
    Button(onClick = onDaily, modifier = Modifier.fillMaxWidth()) { Text("View daily report") }
}

/** Wake-up time per day as dots, earlier = higher, with a dashed average line. */
@Composable
private fun DotChart(values: List<Int?>, average: Int?, days: List<LocalDate>) {
    val known = values.filterNotNull()
    val lo = ((known.minOrNull() ?: 360) - 30).coerceAtLeast(0)
    val hi = ((known.maxOrNull() ?: 540) + 30).coerceAtMost(24 * 60)
    val dot = FirstLight
    val line = TextSoft
    Column {
        Canvas(
            Modifier.fillMaxWidth().height(140.dp).semantics {
                contentDescription = "Wake-up times this week" + (average?.let { ", average ${clock(it)}" } ?: "")
            },
        ) {
            fun y(m: Int) = (m - lo).toFloat() / (hi - lo) * size.height
            val slot = size.width / values.size
            average?.let { a ->
                drawLine(line, Offset(0f, y(a)), Offset(size.width, y(a)), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
            }
            values.forEachIndexed { i, v -> v?.let { drawCircle(dot, 7.dp.toPx(), Offset(slot * i + slot / 2, y(it))) } }
        }
        Row(Modifier.fillMaxWidth()) {
            days.forEach { d ->
                Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), color = TextSoft, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DailyWakeReport(onBack: () -> Unit) {
    val context = LocalContext.current
    val logs by remember { AlarmDatabase.get(context).wakeLogDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    Scaffold(
        containerColor = Color.Transparent,
        topBar = { TopAppBar(title = { Text("Daily report") }, navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)) },
    ) { p ->
        Column(Modifier.fillMaxSize().padding(p).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (logs.isEmpty()) Text("No wake-ups yet.")
            logs.sortedByDescending { it.ringAt }.forEach { l: WakeLog ->
                FrostedPanel(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(LocalDate.parse(l.date).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())), fontWeight = FontWeight.Bold)
                        Text("Rang ${timeOf(l.ringAt)} · off ${timeOf(l.dismissedAt)} · ${if (l.snoozesUsed == 0) "no snooze" else "${l.snoozesUsed} snooze"}")
                        Text(if (l.completed) ChallengeSteps.title(l.challengeType) else "Not finished", color = TextSoft)
                    }
                }
            }
        }
    }
}

// ---- Sleep ----

@Composable
private fun SleepReport(weekDays: List<LocalDate>, onTrackSleep: () -> Unit) {
    val context = LocalContext.current
    val data by produceState<Pair<List<SleepSession>, List<SoundEvent>>?>(null) {
        value = withContext(Dispatchers.IO) {
            val dao = AlarmDatabase.get(context).sleepDao()
            dao.getAll() to dao.allSounds()
        }
    }
    val (all, sounds) = data ?: return
    val nights = all.filter { dateOf(it.endedAt) in weekDays }
    if (all.isEmpty()) {
        Column(Modifier.fillMaxWidth().padding(top = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("No sleep yet", style = MaterialTheme.typography.titleLarge)
            Button(onClick = onTrackSleep) { Text("Track my sleep") }
        }
        return
    }
    val avg = nights.map { it.sleepMinutes }.takeIf { it.isNotEmpty() }?.average()?.toInt()
    // Time to fall asleep: from "Good night" to the first calm stretch (only when movement data exists).
    val toSleep = nights.mapNotNull { n ->
        val slots = n.slotValues()
        val i = slots.windowed(3).indexOfFirst { w -> w.all { it in 0 until 50 } }
        if (i < 0 || slots.all { it < 0 }) null else i * 5
    }.takeIf { it.isNotEmpty() }?.average()?.toInt()
    BigNumbers(
        "Avg sleep" to (avg?.let { "${it / 60} h ${it % 60} min" } ?: "–"),
        "Avg to fall asleep" to (toSleep?.let { "$it min" } ?: "–"),
    )
    ChartTitle("Sleep per night", "How long you slept each night this week, from movement and the Sleep API.")
    val perDay = weekDays.map { d -> nights.filter { dateOf(it.endedAt) == d }.sumOf { it.sleepMinutes } / 60.0 }
    BarChart(perDay, Modifier.fillMaxWidth().height(120.dp), description = "Hours of sleep per night this week")
    val weekSounds = sounds.filter { dateOf(it.at) in weekDays }
    ChartTitle("Night sounds", "Loud moments the optional sounds diary kept this week (clips are deleted after 7 days).")
    if (weekSounds.isEmpty()) Text("No sounds noticed.", color = TextSoft)
    weekSounds.sortedByDescending { it.peakDb }.take(3).forEach { Text("${dateOf(it.at).format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))} ${timeOf(it.at)} · ${it.label}") }
    Text("Sleep tracking can't see sleep stages; it shows patterns only.", style = MaterialTheme.typography.bodySmall, color = TextSoft)
}

// ---- Run ----

@Composable
private fun RunReport(weekDays: List<LocalDate>) {
    val context = LocalContext.current
    val runs by remember { AlarmDatabase.get(context).runDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val week = runs.filter { RunStats.dateOf(it) in weekDays }
    val dist = week.sumOf { it.distanceM }
    val moving = week.sumOf { it.movingMs }
    BigNumbers(
        "Distance" to "%.1f km".format(dist / 1000),
        "Runs" to "${week.size}",
        "Avg pace" to (if (dist > 50) RunTracker.formatPace(moving / 1000.0 / (dist / 1000)) else "–:––"),
    )
    ChartTitle("Distance per day", "Kilometres you ran each day this week.")
    BarChart(weekDays.map { d -> week.filter { RunStats.dateOf(it) == d }.sumOf { it.distanceM } / 1000 }, Modifier.fillMaxWidth().height(120.dp), "Kilometres per day this week")
    val r = RunStats.records(runs)
    ChartTitle("Personal records", "Your best ever, across all runs.")
    Text("Fastest 1 km: " + (r.fastest1kMs?.let(RunTracker::formatDuration) ?: "–"))
    Text("Fastest 5 km: " + (r.fastest5kMs?.let(RunTracker::formatDuration) ?: "–"))
    Text("Longest run: " + (r.longestM?.let { "%.2f km".format(it / 1000) } ?: "–"))
}

// ---- Habit ----

@Composable
private fun HabitReport(weekDays: List<LocalDate>) {
    val context = LocalContext.current
    var levels by remember { mutableStateOf(false) }
    if (levels) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { levels = false }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(com.sulaymoniy.soalarm.ui.theme.NightGradient)) { LevelListScreen(LevelKind.WAKE, onBack = { levels = false }) }
        }
    }
    var achievements by remember { mutableStateOf(false) }
    if (achievements) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { achievements = false }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(com.sulaymoniy.soalarm.ui.theme.NightGradient)) {
                AchievementsScreen(com.sulaymoniy.soalarm.data.AchievementKind.WAKE, onBack = { achievements = false })
            }
        }
    }
    LevelSection(LevelKind.WAKE, onViewLevels = { levels = true })
    TextButton(onClick = { achievements = true }) { Text("Achievements", color = com.sulaymoniy.soalarm.ui.theme.FirstLight, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) }
    val logs by remember { AlarmDatabase.get(context).wakeLogDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val summary = remember(logs) { Streaks.summarize(logs, LocalDate.now()) }
    val current = StreakStore.current(context)
    val total = remember { SoapStore.total(context) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        StreakBadge(current)
        Column {
            Text("Best streak: ${maxOf(summary.best, current)} days", style = MaterialTheme.typography.titleMedium)
            Text("Your first alarm each day counts: finish it without snoozing.", style = MaterialTheme.typography.bodySmall, color = TextSoft)
        }
    }
    ChartTitle("This week", "Done = first alarm finished without snooze. Missed = snoozed or not finished. Grey = no alarm.")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        weekDays.forEach { d ->
            val status = summary.days[d] ?: DayStatus.NONE
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), color = TextSoft)
                Box(
                    Modifier.size(32.dp).background(
                        when (status) {
                            DayStatus.CLEAN -> FirstLight
                            DayStatus.SNOOZED, DayStatus.MISSED -> Color(0xFF6B3A4A)
                            DayStatus.NONE -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        CircleShape,
                    ).semantics { contentDescription = "$d: ${if (status == DayStatus.CLEAN) "done" else if (status == DayStatus.NONE) "no alarm" else "missed"}" },
                )
            }
        }
    }
    HorizontalDivider()
    ChartTitle("Soap collection", "Every 30 finished alarms wear a soap bar down and unlock a new one.")
    SoapCollectionInline(total)
}

/** Medium steam badge with the streak, next to the best streak. */
@Composable
fun StreakBadge(count: Int) {
    SteamStreak(count = count, size = 120.dp)
}

@Composable
private fun SoapCollectionInline(total: Int) {
    var open by remember { mutableStateOf(false) }
    val unlocked = SoapStore.unlockedCount(total)
    Text("$unlocked of ${SoapStore.CATALOG.size} soaps · current: ${SoapStore.current(total).name}")
    TextButton(onClick = { open = true }) { Text("See the collection") }
    if (open) SoapCollectionDialog(total, onDismiss = { open = false })
}
