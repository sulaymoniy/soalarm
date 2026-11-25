package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.plural
import com.sulaymoniy.soalarm.i18n.str
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.data.ChallengeMetric
import com.sulaymoniy.soalarm.data.ChallengePeriod
import com.sulaymoniy.soalarm.data.ChallengeProgress
import com.sulaymoniy.soalarm.data.CustomChallenge
import com.sulaymoniy.soalarm.data.RunChallenge
import com.sulaymoniy.soalarm.data.RunChallenges
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.NightGradient
import com.sulaymoniy.soalarm.ui.theme.RogerWordmark
import com.sulaymoniy.soalarm.ui.theme.SurfaceNavy
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import com.sulaymoniy.soalarm.ui.theme.rememberHaptics
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

private fun amount(c: RunChallenge, v: Double) = when (c.metric) {
    ChallengeMetric.DISTANCE_KM -> str(R.string.pct_1f_pct_0f_km).format(v, c.target)
    ChallengeMetric.DAYS -> str(R.string.pct_0f_pct_0f_days).format(v, c.target)
    else -> str(R.string.pct_0f_pct_0f_runs).format(v, c.target)
}

private fun left(c: RunChallenge, today: LocalDate): String = RunChallenges.daysLeft(c, today).let { d ->
    if (d == 1L) str(R.string.last_day) else plural(R.plurals.pl_days_left, d.toInt(), d)
}

/** The Run tab's third page: this week's and month's challenges, your own, and history. */
@Composable
fun ChallengesPage() {
    val context = LocalContext.current
    val db = remember { AlarmDatabase.get(context) }
    val prefs = remember { Prefs.get(context) }
    val scope = rememberCoroutineScope()
    val runs by remember { db.runDao().observeAll() }.collectAsStateWithLifecycle(null)
    val logs by remember { db.wakeLogDao().observeAll() }.collectAsStateWithLifecycle(null)
    val customs by remember { db.runDao().observeCustomChallenges() }.collectAsStateWithLifecycle(null)
    var hidden by remember { mutableStateOf(prefs.hiddenChallenges) }
    var showHidden by remember { mutableStateOf(false) }
    var create by remember { mutableStateOf(false) }
    var celebrate by remember { mutableStateOf<RunChallenge?>(null) }
    val r = runs ?: return
    val l = logs ?: return
    val c = customs ?: return
    val today = LocalDate.now()
    val current = remember(r, l, c, today) { RunChallenges.current(today, c).map { RunChallenges.progress(it, r, l) } }
    val past = remember(r, l, c, today) {
        val first = r.minOfOrNull { it.startedAt }?.let { Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }
        RunChallenges.past(today, first, c).map { RunChallenges.progress(it, r, l) }
    }

    // A celebration for each newly completed challenge; the first visit only remembers.
    LaunchedEffect(current) {
        val done = current.filter { it.done }.map { it.challenge.key }.toSet()
        val seen = prefs.celebratedChallenges
        if (seen == null) {
            prefs.celebratedChallenges = done + past.filter { it.done }.map { it.challenge.key }
        } else {
            current.firstOrNull { it.done && it.challenge.key !in seen && it.challenge.templateId !in hidden }?.let { celebrate = it.challenge }
            prefs.celebratedChallenges = seen + done
        }
    }

    fun setHidden(id: String, hide: Boolean) {
        hidden = if (hide) hidden + id else hidden - id
        prefs.hiddenChallenges = hidden
    }

    val visible = current.filter { showHidden || it.challenge.templateId !in hidden }
    val featured = visible.firstOrNull { it.challenge.featured }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        featured?.let { f -> item { FeaturedCard(f, today, hidden = f.challenge.templateId in hidden) { setHidden(f.challenge.templateId, it) } } }
        item {
            Button(onClick = { create = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(str(R.string.create_a_challenge), fontSize = 17.sp) }
        }
        val groups = listOf(
            str(R.string.this_week) to visible.filter { it.challenge.period == ChallengePeriod.WEEK },
            str(R.string.this_month) to visible.filter { it.challenge.period == ChallengePeriod.MONTH && !it.challenge.featured },
            str(R.string.your_challenges) to visible.filter { it.challenge.period == ChallengePeriod.CUSTOM },
        )
        groups.forEach { (title, list) ->
            if (list.isNotEmpty()) {
                item { Text(title, color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
                items(list, key = { it.challenge.key }) { p ->
                    ChallengeRow(
                        p, today,
                        hidden = p.challenge.templateId in hidden,
                        onHide = { setHidden(p.challenge.templateId, it) },
                        onDelete = p.challenge.customId?.let { id -> { scope.launch { db.runDao().deleteChallenge(id) } } },
                    )
                }
            }
        }
        val hiddenCount = current.count { it.challenge.templateId in hidden }
        if (hiddenCount > 0 || showHidden) {
            item {
                TextButton(onClick = { showHidden = !showHidden }) {
                    Text(if (showHidden) str(R.string.hide_the_hidden_ones) else str(R.string.show_hidden_x, hiddenCount), color = FirstLight)
                }
            }
        }
        if (past.isNotEmpty()) {
            item { Text(str(R.string.history), color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
            items(past.take(30), key = { "past:" + it.challenge.key }) { p -> HistoryRow(p) }
        }
    }
    if (create) CreateChallengeDialog(onDismiss = { create = false }) { new ->
        create = false
        scope.launch { db.runDao().insertChallenge(new) }
    }
    celebrate?.let { ChallengeDone(it) { celebrate = null } }
}

/** The month's main challenge: big badge, progress ring and days left. */
@Composable
private fun FeaturedCard(p: ChallengeProgress, today: LocalDate, hidden: Boolean, onHide: (Boolean) -> Unit) {
    val c = p.challenge
    val color = Color(c.color)
    var menu by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .background(color.copy(alpha = 0.3f), RoundedCornerShape(28.dp))
            .padding(20.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = str(R.string.featured_x_x_x, c.title, c.description, amount(c, p.value)) + if (p.done) str(R.string.completed) else left(c, today)
            },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(YearMonth.from(c.start).month.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault()) + str(R.string.challenge_2), color = FirstLight, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Box {
                TextButton(onClick = { menu = true }) { Text("⋯", color = TextSoft, fontSize = 20.sp) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(if (hidden) str(R.string.show) else str(R.string.hide)) }, onClick = { menu = false; onHide(!hidden) })
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                // Progress ring around the badge.
                Canvas(Modifier.fillMaxSize()) {
                    val w = 8.dp.toPx()
                    drawArc(Color.White.copy(alpha = 0.15f), 0f, 360f, false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w))
                    drawArc(FirstLight, -90f, 360f * p.fraction, false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
                }
                ChallengeBadge(color, locked = false, size = 84.dp, label = c.label)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(c.title, color = TextMain, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(c.description, color = TextSoft)
                Text(amount(c, p.value), color = TextMain, fontWeight = FontWeight.SemiBold)
                Text(if (p.done) str(R.string.completed_x, p.completedOn!!.format(SHORT)) else left(c, today), color = FirstLight, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChallengeRow(p: ChallengeProgress, today: LocalDate, hidden: Boolean, onHide: (Boolean) -> Unit, onDelete: (() -> Unit)?) {
    val c = p.challenge
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .background(SurfaceNavy.copy(alpha = if (hidden) 0.5f else 1f), RoundedCornerShape(22.dp))
            .combinedClickable(onClick = {}, onLongClick = { menu = true }, onLongClickLabel = str(R.string.more_options_2))
            .padding(14.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "${c.title}. ${c.description}. ${amount(c, p.value)}. " + if (p.done) str(R.string.completed) else left(c, today)
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChallengeBadge(Color(c.color), locked = hidden, size = 60.dp, label = c.label)
        Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(c.title, color = TextMain, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Text(c.description, color = TextSoft, fontSize = 13.sp, maxLines = 1)
            LinearProgressIndicator(
                progress = { p.fraction },
                color = Color(c.color),
                trackColor = Color.White.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth().height(6.dp).padding(top = 2.dp),
            )
            Row {
                Text(amount(c, p.value), color = TextSoft, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(if (p.done) str(R.string.done_3) else left(c, today), color = if (p.done) FirstLight else TextSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Box {
            TextButton(onClick = { menu = true }) { Text("⋯", color = TextSoft, fontSize = 20.sp) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(if (hidden) str(R.string.show) else str(R.string.hide)) }, onClick = { menu = false; onHide(!hidden) })
                if (onDelete != null) DropdownMenuItem(text = { Text(str(R.string.delete), color = androidx.compose.material3.MaterialTheme.colorScheme.error) }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

@Composable
private fun HistoryRow(p: ChallengeProgress) {
    val c = p.challenge
    val period = when (c.period) {
        ChallengePeriod.MONTH -> YearMonth.from(c.start).month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()) + " ${c.start.year}"
        else -> "${c.start.format(SHORT)} – ${c.end.format(SHORT)}"
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChallengeBadge(Color(c.color), locked = !p.done, size = 40.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(c.title, color = if (p.done) TextMain else TextSoft)
            Text(period, color = TextSoft, fontSize = 12.sp)
        }
        Text(if (p.done) str(R.string.completed) else str(R.string.missed), color = if (p.done) FirstLight else TextSoft, fontSize = 13.sp)
    }
}

/** Distance or runs, a period (this week, this month or custom dates) and a name. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateChallengeDialog(onDismiss: () -> Unit, onCreate: (CustomChallenge) -> Unit) {
    var name by remember { mutableStateOf("") }
    var runsMetric by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf("20") }
    var period by remember { mutableIntStateOf(1) } // 0 week, 1 month, 2 custom
    var pickDates by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    var custom by remember { mutableStateOf(today to today.plusDays(13)) }
    val (start, end) = when (period) {
        0 -> RunChallenges.monday(today) to RunChallenges.monday(today).plusDays(6)
        1 -> today.withDayOfMonth(1) to YearMonth.from(today).atEndOfMonth()
        else -> custom
    }
    val value = target.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str(R.string.create_a_challenge)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(str(R.string.distance), str(R.string.runs)).forEachIndexed { i, t ->
                        SegmentedButton(selected = runsMetric == (i == 1), onClick = { runsMetric = i == 1 }, shape = SegmentedButtonDefaults.itemShape(i, 2)) { FitText(t) }
                    }
                }
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(5) },
                    label = { Text(if (runsMetric) str(R.string.number_of_runs) else str(R.string.kilometres), maxLines = 1) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(str(R.string.week), str(R.string.month), str(R.string.dates)).forEachIndexed { i, t ->
                        SegmentedButton(selected = period == i, onClick = { period = i; if (i == 2) pickDates = true }, shape = SegmentedButtonDefaults.itemShape(i, 3)) { FitText(t) }
                    }
                }
                Text(
                    "${start.format(SHORT)} – ${end.format(SHORT)}",
                    color = TextSoft,
                    modifier = Modifier.clickable(enabled = period == 2, onClickLabel = str(R.string.change_the_dates)) { pickDates = true },
                )
                OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, label = { Text(str(R.string.name_optional), maxLines = 1) }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(enabled = value != null, onClick = {
                onCreate(
                    CustomChallenge(
                        name = name.trim(),
                        metric = if (runsMetric) ChallengeMetric.RUNS.name else ChallengeMetric.DISTANCE_KM.name,
                        target = if (runsMetric) Math.ceil(value!!) else value!!,
                        startDate = start.toString(),
                        endDate = end.toString(),
                        createdAt = System.currentTimeMillis(),
                    ),
                )
            }) { Text(str(R.string.create)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(str(R.string.cancel)) } },
    )
    if (pickDates) {
        val state = rememberDateRangePickerState(
            initialSelectedStartDateMillis = custom.first.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            initialSelectedEndDateMillis = custom.second.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDates = false },
            confirmButton = {
                TextButton(onClick = {
                    val s = state.selectedStartDateMillis
                    val e = state.selectedEndDateMillis ?: s
                    if (s != null && e != null) {
                        custom = Instant.ofEpochMilli(s).atZone(ZoneOffset.UTC).toLocalDate() to Instant.ofEpochMilli(e).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    pickDates = false
                }) { Text(androidx.compose.ui.res.stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pickDates = false }) { Text(str(R.string.cancel)) } },
        ) {
            DateRangePicker(state = state, modifier = Modifier.height(480.dp))
        }
    }
}

/** A short "challenge complete" moment with the wordmark. */
@Composable
private fun ChallengeDone(c: RunChallenge, onDone: () -> Unit) {
    val haptics = rememberHaptics()
    LaunchedEffect(Unit) { haptics.success() }
    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(NightGradient).clickable(onClickLabel = str(R.string.close), onClick = onDone), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(32.dp)) {
                RogerWordmark(fontSize = 30.sp)
                ChallengeBadge(Color(c.color), locked = false, size = 160.dp, label = c.label)
                Text(str(R.string.challenge_complete), color = TextSoft, fontSize = 18.sp)
                Text(c.title, color = TextMain, fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                if (c.period != ChallengePeriod.WEEK) Text(str(R.string.a_trophy_is_waiting_in_achievements), color = FirstLight)
                com.sulaymoniy.soalarm.share.ShareCardButton(card = {
                    com.sulaymoniy.soalarm.share.ShareCards.Card.Badge(
                        kicker = str(R.string.challenge_complete),
                        title = c.title,
                        subtitle = c.description,
                        label = c.label,
                        color = c.color.toInt(),
                        shape = com.sulaymoniy.soalarm.share.ShareCards.Shape.HEX,
                    )
                })
                TextButton(onClick = onDone) { Text(str(R.string.continue_text)) }
            }
        }
    }
}
