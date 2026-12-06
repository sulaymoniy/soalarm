package com.sulaymoniy.soalarm.ui

import androidx.compose.foundation.horizontalScroll
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.plural
import com.sulaymoniy.soalarm.i18n.str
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

private enum class ReportPart(val label: String) { Wake(str(R.string.wake_up_2)), Sleep(str(R.string.sleep)), Run(str(R.string.run)), Habit(str(R.string.habit)) }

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

    var habitPage by rememberSaveable { mutableStateOf("") }
    if (daily) {
        BackHandler { daily = false }
        DailyWakeReport(onBack = { daily = false })
        return
    }
    if (habitPage.isNotEmpty()) BackHandler { habitPage = "" }
    val reduceMotion = com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion()
    androidx.compose.animation.SharedTransitionLayout {
      androidx.compose.animation.AnimatedContent(targetState = habitPage, transitionSpec = { screenFade(reduceMotion) }, label = "report") { shown ->
        ProvideShared(this@SharedTransitionLayout, this) {
          when (shown) {
            "levels" -> LevelListScreen(LevelKind.WAKE, onBack = { habitPage = "" })
            "achievements" -> AchievementsScreen(com.sulaymoniy.soalarm.data.AchievementKind.WAKE, onBack = { habitPage = "" })
            else -> ReportMain(part, { part = it }, weekOffset, { weekOffset = it }, weekStart, weekDays, fmt, onTrackSleep, onDaily = { daily = true }, onHabitPage = { habitPage = it })
          }
        }
      }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportMain(
    part: ReportPart,
    onPart: (ReportPart) -> Unit,
    weekOffset: Int,
    onWeekOffset: (Int) -> Unit,
    weekStart: LocalDate,
    weekDays: List<LocalDate>,
    fmt: DateTimeFormatter,
    onTrackSleep: () -> Unit,
    onDaily: () -> Unit,
    onHabitPage: (String) -> Unit,
) {

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { TopAppBar(title = { Text(str(R.string.report)) }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportPart.entries.forEach { p -> FilterChip(selected = part == p, onClick = { onPart(p) }, label = { Text(p.label, maxLines = 1, softWrap = false) }) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onWeekOffset(weekOffset - 1) }) { Text("‹", fontSize = 22.sp) }
                Text(
                    (if (weekOffset == 0) str(R.string.this_week_2) else "") + "${weekStart.format(fmt)} – ${weekDays.last().format(fmt)}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onWeekOffset(weekOffset + 1) }, enabled = weekOffset < 0) { Text("›", fontSize = 22.sp) }
            }
            when (part) {
                ReportPart.Wake -> WakeReport(weekDays, onDaily = onDaily)
                ReportPart.Sleep -> SleepReport(weekDays, onTrackSleep)
                ReportPart.Run -> RunReport(weekDays)
                ReportPart.Habit -> HabitReport(weekDays, onLevels = { onHabitPage("levels") }, onAchievements = { onHabitPage("achievements") })
            }
            // Free plan, builds with ads: one small banner at the end of the report.
            com.sulaymoniy.soalarm.ads.AdSlot(com.sulaymoniy.soalarm.ads.AdPlace.REPORT)
        }
    }
}

/** "Mon 24 Nov" */
private fun dayName(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))

private fun statusText(s: DayStatus): String = when (s) {
    DayStatus.CLEAN -> str(R.string.no_snooze)
    DayStatus.SNOOZED -> str(R.string.snoozed)
    DayStatus.MISSED -> str(R.string.not_finished)
    DayStatus.NONE -> str(R.string.no_alarm)
}

/** Day by day, under a chart: the day on the left, its value in grey on the right. */
@Composable
private fun DailyList(rows: List<Pair<String, String>>, title: String? = str(R.string.day_by_day)) {
    if (title != null) Text(title, color = TextSoft, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    Column(Modifier.fillMaxWidth().background(CardNavy, androidx.compose.foundation.shape.RoundedCornerShape(16.dp))) {
        rows.forEachIndexed { i, (day, value) ->
            if (i > 0) HorizontalDivider(Modifier.padding(start = 16.dp), color = DividerNavy)
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(day, modifier = Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(value, color = TextSoft, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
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
        Text("ⓘ", fontSize = 20.sp, color = TextSoft, modifier = Modifier.clickable(onClickLabel = str(R.string.about_this_chart)) { open = !open }.padding(8.dp))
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
    if (done.isEmpty()) {
        BuboEmptyState(BuboMood.THINKING, str(R.string.empty_week))
        Button(onClick = onDaily, modifier = Modifier.fillMaxWidth()) { Text(str(R.string.view_daily_report)) }
        return
    }
    BigNumbers(
        str(R.string.avg_wake_up) to (avgWake?.let(::clock) ?: "–"),
        str(R.string.avg_time_to_wake) to (avgToWake?.let { str(R.string.pct_0f_min).format(it) } ?: "–"),
    )
    ChartTitle(str(R.string.wake_up_times), str(R.string.each_dot_is_when_you_finished))
    DotChart(weekDays.map { d -> week[d]?.let { minutesOfDay(it.dismissedAt) } }, avgWake, weekDays)
    DailyList(weekDays.map { d ->
        val l = week[d]
        dayName(d) to (l?.let { timeOf(it.dismissedAt) + " · " + (if (it.snoozesUsed == 0) str(R.string.no_snooze) else str(R.string.snoozed)) } ?: "–")
    })
    Button(onClick = onDaily, modifier = Modifier.fillMaxWidth()) { Text(str(R.string.view_daily_report)) }
    YourChallenges()
}

/** Report → Wake up: how each challenge goes on real alarms (from the phone's own stats). */
@Composable
private fun YourChallenges() {
    val context = LocalContext.current
    val stats = remember { com.sulaymoniy.soalarm.stats.ChallengeStats.all(context).filter { it.completed > 0 } }
    if (stats.isEmpty()) return
    ChartTitle(str(R.string.your_challenges), str(R.string.your_challenges_info))
    val fastest = stats.minByOrNull { it.typicalMs }
    val slowest = stats.maxByOrNull { it.typicalMs }
    if (stats.size > 1 && fastest != null && slowest != null) {
        BigNumbers(
            str(R.string.fastest_challenge) to ChallengeSteps.title(fastest.type),
            str(R.string.slowest_challenge) to ChallengeSteps.title(slowest.type),
        )
    }
    // Under its own "Your challenges" title (not "Day by day": these aren't days).
    DailyList(title = null, rows = stats.sortedBy { it.typicalMs }.map { s ->
        val rates = buildList {
            if (s.fallback > 0) add(str(R.string.fallback_pct, (s.fallbackRate * 100).toInt()))
            if (s.abandoned > 0) add(str(R.string.gave_up_pct, (s.abandonRate * 100).toInt()))
        }
        ChallengeSteps.title(s.type) to (listOf(durationText(s.typicalMs)) + rates).joinToString(" · ")
    })
}

/** "45 s" or "2 min 10 s". */
@Composable
private fun durationText(ms: Long): String {
    val s = (ms / 1000).toInt()
    return if (s < 60) str(R.string.dur_s, s) else str(R.string.dur_min_s, s / 60, s % 60)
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
                contentDescription = str(R.string.wake_up_times_this_week) + (average?.let { str(R.string.average_x, clock(it)) } ?: "")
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
        topBar = { TopAppBar(title = { Text(str(R.string.daily_report)) }, navigationIcon = { TextButton(onClick = onBack) { Text(str(R.string.back)) } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)) },
    ) { p ->
        Column(Modifier.fillMaxSize().padding(p).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (logs.isEmpty()) Text(str(R.string.no_wake_ups_yet))
            logs.sortedByDescending { it.ringAt }.forEach { l: WakeLog ->
                FrostedPanel(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(LocalDate.parse(l.date).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())), fontWeight = FontWeight.Bold)
                        Text(str(R.string.rang_x_off_x_x, timeOf(l.ringAt), timeOf(l.dismissedAt), if (l.snoozesUsed == 0) str(R.string.no_snooze) else str(R.string.snoozed)))
                        Text(if (l.completed) ChallengeSteps.title(l.challengeType) else str(R.string.not_finished), color = TextSoft)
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
        BuboEmptyState(BuboMood.SLEEPY, str(R.string.empty_sleep), str(R.string.good_night_3), onTrackSleep)
        return
    }
    if (nights.isEmpty()) {
        BuboEmptyState(BuboMood.THINKING, str(R.string.empty_week))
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
        str(R.string.avg_sleep) to (avg?.let { str(R.string.x_h_x_min, it / 60, it % 60) } ?: "–"),
        str(R.string.avg_to_fall_asleep) to (toSleep?.let { str(R.string.x_min, it) } ?: "–"),
    )
    ChartTitle(str(R.string.sleep_per_night), str(R.string.how_long_you_slept_each_night))
    val perDay = weekDays.map { d -> nights.filter { dateOf(it.endedAt) == d }.sumOf { it.sleepMinutes } / 60.0 }
    BarChart(perDay, Modifier.fillMaxWidth().height(120.dp), description = str(R.string.hours_of_sleep_per_night_this))
    DailyList(weekDays.map { d ->
        val m = nights.filter { dateOf(it.endedAt) == d }.sumOf { it.sleepMinutes }
        dayName(d) to (if (m > 0) str(R.string.x_h_x_min, m / 60, m % 60) else "–")
    })
    val weekSounds = sounds.filter { dateOf(it.at) in weekDays }
    ChartTitle(str(R.string.night_sounds), str(R.string.loud_moments_the_optional_sounds_diary))
    if (weekSounds.isEmpty()) Text(str(R.string.no_sounds_noticed), color = TextSoft)
    weekSounds.sortedByDescending { it.peakDb }.take(3).forEach { Text("${dateOf(it.at).format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))} ${timeOf(it.at)} · ${it.label}") }
    Text(str(R.string.sleep_tracking_can_t_see_sleep), style = MaterialTheme.typography.bodySmall, color = TextSoft)
}

// ---- Run ----

@Composable
private fun RunReport(weekDays: List<LocalDate>) {
    val context = LocalContext.current
    val runs by remember { AlarmDatabase.get(context).runDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val week = runs.filter { RunStats.dateOf(it) in weekDays }
    val dist = week.sumOf { it.distanceM }
    val moving = week.sumOf { it.movingMs }
    if (week.isEmpty()) BuboEmptyState(BuboMood.THINKING, str(R.string.empty_week)) else BigNumbers(
        str(R.string.distance) to str(R.string.pct_1f_km).format(dist / 1000),
        str(R.string.runs) to "${week.size}",
        str(R.string.avg_pace) to (if (dist > 50) RunTracker.formatPace(moving / 1000.0 / (dist / 1000)) else "–:––"),
    )
    if (week.isNotEmpty()) {
        ChartTitle(str(R.string.distance_per_day), str(R.string.kilometres_you_ran_each_day_this))
        BarChart(weekDays.map { d -> week.filter { RunStats.dateOf(it) == d }.sumOf { it.distanceM } / 1000 }, Modifier.fillMaxWidth().height(120.dp), str(R.string.kilometres_per_day_this_week))
        DailyList(weekDays.map { d ->
            val day = week.filter { RunStats.dateOf(it) == d }
            dayName(d) to (if (day.isEmpty()) "–" else str(R.string.pct_1f_km).format(day.sumOf { it.distanceM } / 1000) + " · " + str(R.string.widget_runs_x, day.size))
        })
    }
    val r = RunStats.records(runs)
    ChartTitle(str(R.string.personal_records), str(R.string.your_best_ever_across_all_runs))
    Text(str(R.string.fastest_1_km_2) + (r.fastest1kMs?.let(RunTracker::formatDuration) ?: "–"))
    Text(str(R.string.fastest_5_km_2) + (r.fastest5kMs?.let(RunTracker::formatDuration) ?: "–"))
    Text(str(R.string.longest_run_2) + (r.longestM?.let { str(R.string.pct_2f_km).format(it / 1000) } ?: "–"))
}

// ---- Habit ----

@Composable
private fun HabitReport(weekDays: List<LocalDate>, onLevels: () -> Unit, onAchievements: () -> Unit) {
    val context = LocalContext.current
    LevelSection(LevelKind.WAKE, onViewLevels = onLevels)
    TextButton(onClick = onAchievements) { Text(str(R.string.achievements), color = com.sulaymoniy.soalarm.ui.theme.FirstLight, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) }
    val logs by remember { AlarmDatabase.get(context).wakeLogDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val summary = remember(logs) { Streaks.summarize(logs, LocalDate.now()) }
    val current = StreakStore.current(context)
    val total = remember { SoapStore.total(context) }
    if (current == 0 && summary.best > 0) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Bubo(BuboMood.SAD, 64.dp)
            Text(str(R.string.start_again_today), style = MaterialTheme.typography.titleMedium)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        StreakBadge(current)
        Column {
            Text(maxOf(summary.best, current).let { plural(R.plurals.pl_best_streak_days, it, it) }, style = MaterialTheme.typography.titleMedium)
            Text(str(R.string.your_first_alarm_each_day_counts), style = MaterialTheme.typography.bodySmall, color = TextSoft)
        }
    }
    ChartTitle(str(R.string.this_week), str(R.string.done_first_alarm_finished_without_snooze))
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
                    ).semantics { contentDescription = dayName(d) + ": " + statusText(status) },
                )
            }
        }
    }
    DailyList(weekDays.map { d -> dayName(d) to statusText(summary.days[d] ?: DayStatus.NONE) })
    ChartTitle(str(R.string.soap_collection), str(R.string.every_30_finished_alarms_wear_a))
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
    Text(str(R.string.x_of_x_soaps_current_x, unlocked, SoapStore.CATALOG.size, SoapStore.current(total).name))
    TextButton(onClick = { open = true }) { Text(str(R.string.see_the_collection)) }
    if (open) NoSharedTransitions { SoapCollectionDialog(total, onDismiss = { open = false }) }
}
