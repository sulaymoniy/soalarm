package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.plural
import com.sulaymoniy.soalarm.i18n.str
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
    /** One per completed monthly challenge (see Challenges). */
    val trophies: List<Trophy> = emptyList(),
)

/** A completed monthly challenge, with its month. */
data class Trophy(val title: String, val month: java.time.YearMonth, val color: Long, val date: LocalDate)

@Composable
private fun TrophyCard(t: Trophy) {
    val month = t.month.month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()).uppercase(Locale.getDefault())
    Column(
        Modifier
            .width(120.dp)
            .background(SurfaceNavy, RoundedCornerShape(20.dp))
            .padding(12.dp)
            .semantics(mergeDescendants = true) { contentDescription = str(R.string.trophy_x_x, t.title, t.month) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ChallengeBadge(Color(t.color), false, 72.dp, month)
        Text(t.title, color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2)
        Text("${t.month.year}", color = TextSoft, fontSize = 12.sp)
    }
}

@Composable
fun rememberAchievementData(): AchievementData? {
    val context = LocalContext.current
    val db = remember { AlarmDatabase.get(context) }
    val prefs = remember { Prefs.get(context) }
    val runs by remember { db.runDao().observeAll() }.collectAsStateWithLifecycle(null)
    val logs by remember { db.wakeLogDao().observeAll() }.collectAsStateWithLifecycle(null)
    val customs by remember { db.runDao().observeCustomChallenges() }.collectAsStateWithLifecycle(emptyList())
    val r = runs ?: return null
    val l = logs ?: return null
    val weekly = prefs.runGoalKm.toDouble().let { if (prefs.runGoalMonthly) it / 4 else it }
    return remember(r, l, customs, weekly) {
        AchievementData(Achievements.wake(l), Achievements.run(r, l, weekly), Achievements.wakeRecords(l), Achievements.runRecords(r), prefs.runMiles, trophies(r, l, customs))
    }
}

/** A trophy for every completed monthly (and own) challenge, newest first. */
private fun trophies(runs: List<com.sulaymoniy.soalarm.data.Run>, logs: List<com.sulaymoniy.soalarm.data.WakeLog>, customs: List<com.sulaymoniy.soalarm.data.CustomChallenge>): List<Trophy> {
    val today = LocalDate.now()
    val first = runs.minOfOrNull { it.startedAt }?.let { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate() } ?: return emptyList()
    val all = com.sulaymoniy.soalarm.data.RunChallenges.current(today, customs) + com.sulaymoniy.soalarm.data.RunChallenges.past(today, first, customs)
    return all.filter { it.period != com.sulaymoniy.soalarm.data.ChallengePeriod.WEEK }
        .map { com.sulaymoniy.soalarm.data.RunChallenges.progress(it, runs, logs) }
        .mapNotNull { p -> p.completedOn?.let { Trophy(p.challenge.title, java.time.YearMonth.from(p.challenge.start), p.challenge.color, it) } }
        .sortedByDescending { it.date }
}

fun AchievementDef.shape(): BadgeShape = when {
    kind == AchievementKind.RUN -> BadgeShape.DROP
    bubble -> BadgeShape.BUBBLE
    else -> BadgeShape.SOAP
}

/** The section's name in the app's language (the constants stay English keys). */
fun sectionTitle(section: String): String = when (section) {
    Achievements.S_MORNINGS -> str(R.string.sec_mornings)
    Achievements.S_MONTHLY_MORNINGS -> str(R.string.sec_monthly_mornings)
    Achievements.S_FIRST -> str(R.string.sec_first_steps)
    Achievements.S_MONTHLY_KM -> str(R.string.sec_monthly_distance)
    Achievements.S_WEEKS -> str(R.string.sec_week_streaks)
    Achievements.S_WEEKEND -> str(R.string.sec_weekend_runs)
    Achievements.S_MORE -> str(R.string.sec_more)
    else -> section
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
    RecordUnit.DAYS -> plural(R.plurals.pl_days, r.value.toInt(), r.value.toInt())
}

/** Achievements: Wake | Run tabs, "New" cards, records and the full grid. */
@Composable
fun AchievementsScreen(start: AchievementKind, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(start) }
    var filter by rememberSaveable { mutableStateOf(0) } // 0 all, 1 earned, 2 locked
    var open by remember { mutableStateOf<Earned?>(null) }
    val data = rememberAchievementData()
    RunPageScaffold(str(R.string.achievements), onBack = onBack) {
        Column(Modifier.fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = tab.ordinal, containerColor = Color.Transparent) {
                AchievementKind.entries.forEach { k ->
                    Tab(selected = tab == k, onClick = { tab = k }, text = { FitText(if (k == AchievementKind.WAKE) str(R.string.wake) else str(R.string.run), maxSize = 17.sp, minSize = 12.sp) })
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
                    Text(str(R.string.x_of_x_earned, list.count { it.earned }, list.size), color = TextSoft)
                    if (list.none { it.earned }) BuboEmptyState(BuboMood.THINKING, str(R.string.empty_badges))
                }
                if (newOnes.isNotEmpty()) {
                    item { SectionTitle(str(R.string.new_text)) }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(newOnes) { e -> NewCard(e) { open = e } }
                        }
                    }
                }
                item { SectionTitle(if (tab == AchievementKind.RUN) str(R.string.personal_records) else str(R.string.records)) }
                item {
                    RecordsRow(
                        records, data.miles, if (tab == AchievementKind.RUN) BadgeShape.DROP else BadgeShape.SOAP,
                        titles = if (tab == AchievementKind.RUN) Achievements.RUN_RECORD_TITLES else Achievements.WAKE_RECORD_TITLES,
                    )
                }
                if (tab == AchievementKind.RUN && data.trophies.isNotEmpty()) {
                    item { SectionTitle(str(R.string.trophies)) }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(data.trophies) { t -> TrophyCard(t) }
                        }
                    }
                }
                item { SectionTitle(str(R.string.all_achievements)) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(str(R.string.all), str(R.string.earned), str(R.string.locked)).forEachIndexed { i, t ->
                            FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(t, maxLines = 1) })
                        }
                    }
                }
                shown.groupBy { it.def.section }.forEach { (section, group) ->
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(sectionTitle(section), color = TextSoft, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            group.firstNotNullOfOrNull { it.note }?.let { Text(it, color = FirstLight, fontSize = 14.sp) }
                        }
                    }
                    items(group.chunked(3)) { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { e -> GridTile(e, Modifier.weight(1f)) { open = e } }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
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
            .clickable(onClickLabel = str(R.string.open), onClick = onClick)
            .padding(16.dp)
            .semantics(mergeDescendants = true) { contentDescription = str(R.string.new_x_earned_x, e.def.title, e.date?.let(::fmt)) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(str(R.string.new_text), color = FirstLight, fontWeight = FontWeight.Bold)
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
            .clickable(onClickLabel = str(R.string.open), onClick = onClick)
            .padding(10.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = e.def.title + when {
                    !e.earned -> str(R.string.locked_x, e.def.how)
                    e.def.repeatable -> plural(R.plurals.pl_earned_times_last, e.times, e.times, e.date?.let(::fmt))
                    else -> str(R.string.earned_x, e.date?.let(::fmt))
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AchievementBadge(e.def, e.earned, 72.dp)
        Text(e.def.title, color = if (e.earned) TextMain else TextSoft, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        when {
            !e.earned -> Text(e.def.how, color = TextSoft, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 3)
            e.def.repeatable -> {
                Text(plural(R.plurals.pl_times, e.times, e.times), color = FirstLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                e.date?.let { Text(fmt(it), color = TextSoft, fontSize = 11.sp) }
            }
            else -> e.date?.let { Text(fmt(it), color = TextSoft, fontSize = 11.sp) }
        }
    }
}

/** Drop-shaped (run) or soap (wake) record badges with the value and date. */
@Composable
fun RecordsRow(records: List<PersonalRecord>, miles: Boolean, shape: BadgeShape, titles: List<String> = records.map { it.title }) {
    val byTitle = records.associateBy { it.title }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(titles) { title ->
            val r = byTitle[title]
            val value = r?.let { recordValue(it, miles) } ?: "–"
            Column(
                Modifier
                    .width(120.dp)
                    .background(if (r != null) SurfaceNavy else Color.Transparent, RoundedCornerShape(20.dp))
                    .padding(12.dp)
                    .semantics(mergeDescendants = true) { contentDescription = if (r != null) "$title: $value, ${fmt(r.date)}" else str(R.string.x_not_yet, title) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ShapeBadge(shape, if (shape == BadgeShape.DROP) Color(0xFF4FA3D9) else FirstLight, locked = r == null, size = 64.dp)
                Text(value, color = if (r != null) TextMain else TextSoft, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(title, color = TextSoft, fontSize = 13.sp, textAlign = TextAlign.Center)
                Text(r?.let { fmt(it.date) } ?: str(R.string.not_yet), color = TextSoft, fontSize = 12.sp)
            }
        }
    }
}

/** One achievement, big, with the wordmark. */
@Composable
fun AchievementDetail(e: Earned, onDone: () -> Unit) {
    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(NightGradient).clickable(onClickLabel = str(R.string.close), onClick = onDone), contentAlignment = Alignment.Center) {
            Column(
                Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RogerWordmark(fontSize = 30.sp)
                AchievementBadge(e.def, e.earned, 180.dp)
                Text(e.def.title, color = TextMain, fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(e.def.how, color = TextSoft, fontSize = 17.sp, textAlign = TextAlign.Center)
                Text(
                    when {
                        !e.earned -> str(R.string.not_yet)
                        e.def.repeatable -> plural(R.plurals.pl_earned_times_last_dot, e.times, e.times, fmt(e.date!!))
                        else -> str(R.string.earned_x_2, fmt(e.date!!))
                    },
                    color = if (e.earned) FirstLight else TextSoft,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                e.note?.let { Text(it, color = TextSoft) }
                if (e.earned) {
                    com.sulaymoniy.soalarm.share.ShareCardButton(card = {
                        com.sulaymoniy.soalarm.share.ShareCards.Card.Badge(
                            kicker = str(R.string.share_achievement),
                            title = e.def.title,
                            subtitle = e.def.how,
                            label = e.def.label,
                            color = e.def.color.toInt(),
                            shape = when (e.def.shape()) {
                                BadgeShape.DROP -> com.sulaymoniy.soalarm.share.ShareCards.Shape.DROP
                                BadgeShape.SOAP -> com.sulaymoniy.soalarm.share.ShareCards.Shape.SOAP
                                BadgeShape.HEX -> com.sulaymoniy.soalarm.share.ShareCards.Shape.HEX
                                BadgeShape.BUBBLE -> com.sulaymoniy.soalarm.share.ShareCards.Shape.BUBBLE
                            },
                        )
                    })
                }
                TextButton(onClick = onDone) { Text(str(R.string.close)) }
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
            Text(str(R.string.achievements), color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onViewAll) { Text(str(R.string.view_all), color = FirstLight) }
        }
        if (latest.isEmpty()) {
            BuboEmptyState(BuboMood.THINKING, str(R.string.empty_badges), size = 72.dp)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                latest.forEach { e ->
                    Column(
                        Modifier.weight(1f).clickable(onClickLabel = str(R.string.open)) { open = e },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AchievementBadge(e.def, true, 64.dp)
                        Text(e.def.title, color = TextMain, fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
                repeat(3 - latest.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text(str(R.string.records), color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        RecordsRow(data.runRecords, data.miles, BadgeShape.DROP, Achievements.RUN_RECORD_TITLES)
    }
    open?.let { AchievementDetail(it) { open = null } }
}
