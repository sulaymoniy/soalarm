package com.sulaymoniy.soalarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sulaymoniy.soalarm.data.AchievementDef
import com.sulaymoniy.soalarm.data.AchievementKind
import com.sulaymoniy.soalarm.data.Achievements
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.data.Earned
import com.sulaymoniy.soalarm.data.PersonalRecord
import com.sulaymoniy.soalarm.data.RecordUnit
import com.sulaymoniy.soalarm.run.RunUnits
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.NightGradient
import com.sulaymoniy.soalarm.ui.theme.RogerWordmark
import com.sulaymoniy.soalarm.ui.theme.SurfaceNavy
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Everything the achievement screens show, computed from the runs and the wake log. */
class AchievementData(
    val wake: List<Earned>,
    val run: List<Earned>,
    val wakeRecords: List<PersonalRecord>,
    val runRecords: List<PersonalRecord>,
    val miles: Boolean,
)

@Composable
fun rememberAchievementData(): AchievementData? {
    val context = LocalContext.current
    val db = remember { AlarmDatabase.get(context) }
    val prefs = remember { Prefs.get(context) }
    val runs by remember { db.runDao().observeAll() }.collectAsStateWithLifecycle(null)
    val logs by remember { db.wakeLogDao().observeAll() }.collectAsStateWithLifecycle(null)
    val r = runs ?: return null
    val l = logs ?: return null
    val weekly = prefs.runGoalKm.toDouble().let { if (prefs.runGoalMonthly) it / 4 else it }
    return remember(r, l, weekly) {
        AchievementData(Achievements.wake(l), Achievements.run(r, l, weekly), Achievements.wakeRecords(l), Achievements.runRecords(r), prefs.runMiles)
    }
}

fun AchievementDef.shape(): BadgeShape = when {
    kind == AchievementKind.RUN -> BadgeShape.DROP
    bubble -> BadgeShape.BUBBLE
    else -> BadgeShape.SOAP
}

@Composable
fun AchievementBadge(def: AchievementDef, earned: Boolean, size: Dp) =
    ShapeBadge(def.shape(), Color(def.color), locked = !earned, size = size, label = def.label)

private val DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
private fun fmt(d: LocalDate) = d.format(DATE)

/** "New" = earned in the last two weeks. */
private fun isNew(e: Earned) = e.date?.let { !it.isBefore(LocalDate.now().minusDays(14)) } == true

fun recordValue(r: PersonalRecord, miles: Boolean): String = when (r.unit) {
    RecordUnit.DISTANCE_M -> RunUnits.distance(r.value, miles)
    RecordUnit.DURATION_MS -> (r.value / 1000).toLong().let { s -> if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60) }
    RecordUnit.SECONDS -> "${r.value.toInt()} s"
    RecordUnit.CLOCK_MINUTES -> "%d:%02d".format(r.value.toInt() / 60, r.value.toInt() % 60)
    RecordUnit.DAYS -> "${r.value.toInt()} days"
}

/** Achievements: Wake | Run tabs, "New" cards, records and the full grid. */
@Composable
fun AchievementsScreen(start: AchievementKind, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(start) }
    var filter by rememberSaveable { mutableStateOf(0) } // 0 all, 1 earned, 2 locked
    var open by remember { mutableStateOf<Earned?>(null) }
    val data = rememberAchievementData()
    RunPageScaffold("Achievements", onBack = onBack) {
        Column(Modifier.fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = tab.ordinal, containerColor = Color.Transparent) {
                AchievementKind.entries.forEach { k ->
                    Tab(selected = tab == k, onClick = { tab = k }, text = { Text(if (k == AchievementKind.WAKE) "Wake" else "Run", fontSize = 17.sp) })
                }
            }
            if (data == null) return@Column
            val list = if (tab == AchievementKind.WAKE) data.wake else data.run
            val records = if (tab == AchievementKind.WAKE) data.wakeRecords else data.runRecords
            val newOnes = list.filter(::isNew).sortedByDescending { it.date }
            val shown = when (filter) {
                1 -> list.filter { it.earned }
                2 -> list.filter { !it.earned }
                else -> list
            }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Text("${list.count { it.earned }} of ${list.size} earned", color = TextSoft)
                }
                if (newOnes.isNotEmpty()) {
                    item { SectionTitle("New") }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(newOnes) { e -> NewCard(e) { open = e } }
                        }
                    }
                }
                if (records.isNotEmpty()) {
                    item { SectionTitle("Records") }
                    item { RecordsRow(records, data.miles, if (tab == AchievementKind.RUN) BadgeShape.DROP else BadgeShape.SOAP) }
                }
                item { SectionTitle("All achievements") }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("All", "Earned", "Locked").forEachIndexed { i, t ->
                            FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(t) })
                        }
                    }
                }
                items(shown.chunked(3)) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { e -> GridTile(e, Modifier.weight(1f)) { open = e } }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
    open?.let { AchievementDetail(it) { open = null } }
}

@Composable
private fun SectionTitle(t: String) = Text(t, color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.Bold)

@Composable
private fun NewCard(e: Earned, onClick: () -> Unit) {
    Column(
        Modifier
            .width(170.dp)
            .background(Color(e.def.color).copy(alpha = 0.22f), RoundedCornerShape(24.dp))
            .clickable(onClickLabel = "Open", onClick = onClick)
            .padding(16.dp)
            .semantics(mergeDescendants = true) { contentDescription = "New: ${e.def.title}, earned ${e.date?.let(::fmt)}" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("New", color = FirstLight, fontWeight = FontWeight.Bold)
        AchievementBadge(e.def, true, 96.dp)
        Text(e.def.title, color = TextMain, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        e.date?.let { Text(fmt(it), color = TextSoft, fontSize = 13.sp) }
    }
}

@Composable
private fun GridTile(e: Earned, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .background(if (e.earned) SurfaceNavy else Color.Transparent, RoundedCornerShape(20.dp))
            .clickable(onClickLabel = "Open", onClick = onClick)
            .padding(10.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = e.def.title + if (e.earned) ", earned ${e.date?.let(::fmt)}" else ", locked. ${e.def.how}"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AchievementBadge(e.def, e.earned, 72.dp)
        Text(e.def.title, color = if (e.earned) TextMain else TextSoft, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        if (!e.earned) Text(e.def.how, color = TextSoft, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 3)
    }
}

/** Drop-shaped (run) or soap (wake) record badges with the value and date. */
@Composable
fun RecordsRow(records: List<PersonalRecord>, miles: Boolean, shape: BadgeShape) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(records) { r ->
            val value = recordValue(r, miles)
            Column(
                Modifier
                    .width(120.dp)
                    .background(SurfaceNavy, RoundedCornerShape(20.dp))
                    .padding(12.dp)
                    .semantics(mergeDescendants = true) { contentDescription = "${r.title}: $value, ${fmt(r.date)}" },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    ShapeBadge(shape, if (shape == BadgeShape.DROP) Color(0xFF4FA6C8) else FirstLight, locked = false, size = 64.dp)
                }
                Text(value, color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(r.title, color = TextSoft, fontSize = 13.sp, textAlign = TextAlign.Center)
                Text(fmt(r.date), color = TextSoft, fontSize = 12.sp)
            }
        }
    }
}

/** One achievement, big, with the wordmark. */
@Composable
fun AchievementDetail(e: Earned, onDone: () -> Unit) {
    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(NightGradient).clickable(onClickLabel = "Close", onClick = onDone), contentAlignment = Alignment.Center) {
            Column(
                Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RogerWordmark(fontSize = 30.sp)
                AchievementBadge(e.def, e.earned, 180.dp)
                Text(e.def.title, color = TextMain, fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(e.def.how, color = TextSoft, fontSize = 17.sp, textAlign = TextAlign.Center)
                Text(e.date?.let { "Earned ${fmt(it)}" } ?: "Not yet", color = if (e.earned) FirstLight else TextSoft, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onDone) { Text("Close") }
            }
        }
    }
}

/** Activity: latest run achievements, the "View all" link, and run records. */
@Composable
fun AchievementsPreview(onViewAll: () -> Unit) {
    val data = rememberAchievementData() ?: return
    var open by remember { mutableStateOf<Earned?>(null) }
    val latest = Achievements.latest(data.run, 3)
    Column(
        Modifier.fillMaxWidth().background(SurfaceNavy, RoundedCornerShape(24.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Achievements", color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onViewAll) { Text("View all", color = FirstLight) }
        }
        if (latest.isEmpty()) {
            Text("Finish a run to earn your first drop.", color = TextSoft)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                latest.forEach { e ->
                    Column(
                        Modifier.weight(1f).clickable(onClickLabel = "Open") { open = e },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AchievementBadge(e.def, true, 64.dp)
                        Text(e.def.title, color = TextMain, fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
                repeat(3 - latest.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (data.runRecords.isNotEmpty()) {
            Text("Records", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            RecordsRow(data.runRecords, data.miles, BadgeShape.DROP)
        }
    }
    open?.let { AchievementDetail(it) { open = null } }
}
