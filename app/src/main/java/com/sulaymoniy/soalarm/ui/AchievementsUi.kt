package com.sulaymoniy.soalarm.ui

import kotlinx.coroutines.launch

import com.sulaymoniy.soalarm.data.ProgressUnit

import com.sulaymoniy.soalarm.data.BadgeProgress

import com.sulaymoniy.soalarm.data.AchievementProgress

import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.ui.graphics.toArgb

import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.runtime.rememberCoroutineScope

import androidx.compose.runtime.LaunchedEffect

import androidx.compose.material3.ModalBottomSheet

import androidx.compose.material3.ExperimentalMaterial3Api

import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.layout.height

import androidx.compose.foundation.gestures.detectDragGestures

import androidx.compose.animation.core.spring

import androidx.compose.animation.core.Animatable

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
    val progress: Map<String, BadgeProgress> = emptyMap(),
)

/** A completed monthly challenge, with its month. */
data class Trophy(val title: String, val month: java.time.YearMonth, val color: Long, val date: LocalDate)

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
        AchievementData(
            Achievements.wake(l), Achievements.run(r, l, weekly), Achievements.wakeRecords(l), Achievements.runRecords(r), prefs.runMiles,
            trophies(r, l, customs), AchievementProgress.wake(l) + AchievementProgress.run(r, l, weekly),
        )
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

/** Kept for the share card's simple shapes. */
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

/** An achievement's badge in its category's own design (used everywhere badges appear). */
@Composable
fun AchievementBadge(def: AchievementDef, earned: Boolean, size: Dp, isNew: Boolean = false, progress: Float? = null) =
    AchievementArt(designFor(def), earned, size, isNew = isNew, progress = progress)

private val DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
private fun fmt(d: LocalDate) = d.format(DATE)

fun recordValue(r: PersonalRecord, miles: Boolean): String = when (r.unit) {
    RecordUnit.DISTANCE_M -> RunUnits.distance(r.value, miles)
    RecordUnit.DURATION_MS -> (r.value / 1000).toLong().let { s -> if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60) }
    RecordUnit.SECONDS -> "${r.value.toInt()} s"
    RecordUnit.CLOCK_MINUTES -> "%d:%02d".format(r.value.toInt() / 60, r.value.toInt() % 60)
    RecordUnit.DAYS -> plural(R.plurals.pl_days, r.value.toInt(), r.value.toInt())
}

/** "3.2 / 5 km", "4 / 7 mornings". */
fun progressText(p: BadgeProgress): String {
    fun n(v: Double) = if (p.unit == ProgressUnit.KM) String.format(Locale.getDefault(), "%.1f", v).removeSuffix(".0").removeSuffix(",0") else "${v.toInt()}"
    val unit = str(
        when (p.unit) {
            ProgressUnit.KM -> R.string.unit_word_km
            ProgressUnit.RUNS -> R.string.unit_word_runs
            ProgressUnit.MORNINGS -> R.string.unit_word_mornings
            ProgressUnit.WEEKS -> R.string.unit_word_weeks
            ProgressUnit.TIMES -> R.string.unit_word_times
            ProgressUnit.DAYS -> R.string.unit_word_days
            ProgressUnit.WEEKENDS -> R.string.unit_word_weekends
        },
    )
    return str(R.string.progress_x_of_y, n(p.current), n(p.target), unit)
}

/** Earned badges first, then the locked ones, each in definition order. */
private fun ordered(list: List<Earned>) = list.filter { it.earned } + list.filter { !it.earned }

/** Achievements: Wake | Run, then records, trophies and one grid per category. */
@Composable
fun AchievementsScreen(start: AchievementKind, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var tab by rememberSaveable { mutableStateOf(start) }
    var open by remember { mutableStateOf<Earned?>(null) }
    val data = rememberAchievementData()
    // "New" = earned since this screen was last opened (nothing on the very first visit).
    val seenBefore = remember { prefs.achievementsSeen }
    val newIds = remember(data, seenBefore) {
        if (data == null || seenBefore == null) emptySet() else (data.wake + data.run).filter { it.earned && it.def.id !in seenBefore }.map { it.def.id }.toSet()
    }
    LaunchedEffect(data) {
        data?.let { d -> prefs.achievementsSeen = (d.wake + d.run).filter { it.earned }.map { it.def.id }.toSet() }
    }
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
            val titles = if (tab == AchievementKind.WAKE) Achievements.WAKE_RECORD_TITLES else Achievements.RUN_RECORD_TITLES
            val newOnes = list.filter { it.def.id in newIds }
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text(str(R.string.x_of_x_earned, list.count { it.earned }, list.size), color = TextSoft)
                    if (list.none { it.earned }) BuboEmptyState(BuboMood.THINKING, str(R.string.empty_badges))
                }
                if (newOnes.isNotEmpty()) {
                    item { SectionHeaderCount(str(R.string.new_text), newOnes.size, newOnes.size) }
                    items(newOnes.chunked(3)) { row -> BadgeRow(row.map { e -> { m -> EarnedCard(e, data.progress[e.def.id], true, m) { open = e } } }) }
                }
                // Personal records: medals on ribbons, with the value.
                val byTitle = records.associateBy { it.title }
                item { SectionHeaderCount(if (tab == AchievementKind.RUN) str(R.string.personal_records) else str(R.string.records), records.size, titles.size) }
                items(titles.sortedBy { if (byTitle[it] != null) 0 else 1 }.chunked(3)) { row ->
                    BadgeRow(row.map { title -> { m -> RecordCard(title, byTitle[title], data.miles, m) } })
                }
                if (tab == AchievementKind.RUN && data.trophies.isNotEmpty()) {
                    item { SectionHeaderCount(str(R.string.trophies), data.trophies.size, data.trophies.size) }
                    items(data.trophies.chunked(3)) { row -> BadgeRow(row.map { t -> { m -> TrophyCard(t, m) } }) }
                }
                list.groupBy { it.def.section }.forEach { (section, group) ->
                    item { SectionHeaderCount(sectionTitle(section), group.count { it.earned }, group.size, group.firstNotNullOfOrNull { it.note }) }
                    items(ordered(group).chunked(3)) { row ->
                        BadgeRow(row.map { e -> { m -> EarnedCard(e, data.progress[e.def.id], e.def.id in newIds, m) { open = e } } })
                    }
                }
            }
        }
    }
    open?.let { e -> AchievementSheet(e, data?.progress?.get(e.def.id)) { open = null } }
}

/** A section header with "3 / 8" earned (and an optional note such as the best streak). */
@Composable
private fun SectionHeaderCount(title: String, earned: Int, total: Int, note: String? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        note?.let { Text(it, color = TextSoft, fontSize = 13.sp, modifier = Modifier.padding(end = 10.dp), maxLines = 1) }
        Text("$earned / $total", color = TextSoft, fontSize = 14.sp)
    }
}

/** Three equal cards in a row (empty places keep the grid even). */
@Composable
private fun BadgeRow(cards: List<@Composable (Modifier) -> Unit>) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        cards.forEach { it(Modifier.weight(1f)) }
        repeat(3 - cards.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** A grid card: badge on top, name (2 lines), then a short grey line or two. */
@Composable
private fun BadgeCard(modifier: Modifier, description: String, onClick: (() -> Unit)?, art: @Composable () -> Unit, title: String, line1: String?, line2: String? = null, highlight: Boolean = false) {
    Column(
        modifier
            .height(196.dp)
            .background(CardNavy, RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClickLabel = str(R.string.open), onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        art()
        Text(title, color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        line1?.let { Text(it, color = if (highlight) FirstLight else TextSoft, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        line2?.let { Text(it, color = TextSoft, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

@Composable
private fun EarnedCard(e: Earned, p: BadgeProgress?, isNew: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val line1 = when {
        !e.earned -> p?.let(::progressText) ?: e.def.how
        e.def.repeatable -> plural(R.plurals.pl_times, e.times, e.times)
        else -> e.date?.let(::fmt)
    }
    val line2 = if (e.earned && e.def.repeatable) e.date?.let(::fmt) else null
    BadgeCard(
        modifier,
        description = e.def.title + when {
            !e.earned -> str(R.string.locked_x, e.def.how) + (p?.let { ", " + progressText(it) } ?: "")
            e.def.repeatable -> plural(R.plurals.pl_earned_times_last, e.times, e.times, e.date?.let(::fmt))
            else -> str(R.string.earned_x, e.date?.let(::fmt))
        },
        onClick = onClick,
        art = { AchievementBadge(e.def, e.earned, 76.dp, isNew = isNew, progress = if (e.earned) null else p?.fraction) },
        title = e.def.title,
        line1 = line1,
        line2 = line2,
        highlight = e.earned && e.def.repeatable,
    )
}

@Composable
private fun RecordCard(title: String, r: PersonalRecord?, miles: Boolean, modifier: Modifier) {
    val value = r?.let { recordValue(it, miles) }
    BadgeCard(
        modifier,
        description = if (r != null) "$title: $value, ${fmt(r.date)}" else str(R.string.x_not_yet, title),
        onClick = null,
        art = { AchievementArt(designForRecord(title), earned = r != null, size = 76.dp) },
        title = title,
        line1 = value ?: str(R.string.not_yet),
        line2 = r?.let { fmt(it.date) },
        highlight = r != null,
    )
}

@Composable
private fun TrophyCard(t: Trophy, modifier: Modifier) {
    val month = t.month.month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()).uppercase(Locale.getDefault())
    BadgeCard(
        modifier,
        description = str(R.string.trophy_x_x, t.title, t.month),
        onClick = null,
        art = { AchievementArt(designForTrophy(month, t.month.monthValue), earned = true, size = 76.dp) },
        title = t.title,
        line1 = "${t.month.year}",
    )
}

/**
 * The badge large (drag to tilt it a little in 3D), its name, how to earn it, when it was
 * earned or how far along, and Share.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementSheet(e: Earned, p: BadgeProgress?, onDone: () -> Unit) {
    val rx = remember { Animatable(0f) }
    val ry = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    NoSharedTransitions {
        ModalBottomSheet(onDismissRequest = onDone, containerColor = SurfaceNavy) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier
                        .graphicsLayer {
                            rotationX = rx.value
                            rotationY = ry.value
                            cameraDistance = 12f * density
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = { scope.launch { rx.animateTo(0f, spring(0.5f)) }; scope.launch { ry.animateTo(0f, spring(0.5f)) } },
                            ) { _, d ->
                                scope.launch { rx.snapTo((rx.value - d.y * 0.15f).coerceIn(-20f, 20f)) }
                                scope.launch { ry.snapTo((ry.value + d.x * 0.15f).coerceIn(-20f, 20f)) }
                            }
                        },
                ) {
                    AchievementBadge(e.def, e.earned, 180.dp, progress = if (e.earned) null else p?.fraction)
                }
                Text(e.def.title, color = TextMain, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(e.def.how, color = TextSoft, fontSize = 16.sp, textAlign = TextAlign.Center)
                Text(
                    when {
                        !e.earned -> p?.let(::progressText) ?: str(R.string.not_yet)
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
                            color = designFor(e.def).color.toArgb(),
                            shape = when (e.def.shape()) {
                                BadgeShape.DROP -> com.sulaymoniy.soalarm.share.ShareCards.Shape.DROP
                                BadgeShape.SOAP -> com.sulaymoniy.soalarm.share.ShareCards.Shape.SOAP
                                BadgeShape.HEX -> com.sulaymoniy.soalarm.share.ShareCards.Shape.HEX
                                BadgeShape.BUBBLE -> com.sulaymoniy.soalarm.share.ShareCards.Shape.BUBBLE
                            },
                        )
                    })
                }
            }
        }
    }
}

/** Kept for callers that showed one achievement full screen: now the same bottom sheet. */
@Composable
fun AchievementDetail(e: Earned, onDone: () -> Unit) = AchievementSheet(e, null, onDone)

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
                        Text(e.def.title, color = TextMain, fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(3 - latest.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text(str(R.string.records), color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        RecordsRow(data.runRecords, data.miles, Achievements.RUN_RECORD_TITLES)
    }
    open?.let { e -> AchievementSheet(e, data.progress[e.def.id]) { open = null } }
}

/** Records in a scrolling row: medals with the value and date. */
@Composable
fun RecordsRow(records: List<PersonalRecord>, miles: Boolean, titles: List<String> = records.map { it.title }) {
    val byTitle = records.associateBy { it.title }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(titles) { title -> RecordCard(title, byTitle[title], miles, Modifier.width(112.dp)) }
    }
}
