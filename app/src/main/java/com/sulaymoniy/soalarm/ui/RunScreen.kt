package com.sulaymoniy.soalarm.ui

import androidx.compose.animation.SharedTransitionLayout

import androidx.compose.animation.AnimatedContent

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ui.theme.TextMain
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Surface
import androidx.compose.foundation.combinedClickable
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import com.sulaymoniy.soalarm.ui.theme.NightTop
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.foundation.clickable
import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.run.RouteMap
import com.sulaymoniy.soalarm.run.RunMode
import com.sulaymoniy.soalarm.run.RunPlan
import com.sulaymoniy.soalarm.run.RunService
import com.sulaymoniy.soalarm.run.RunStats
import com.sulaymoniy.soalarm.run.RunTracker
import com.sulaymoniy.soalarm.run.RunUi
import com.sulaymoniy.soalarm.run.RunUnits
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.FrostedPanel
import com.sulaymoniy.soalarm.ui.theme.NightGradient
import com.sulaymoniy.soalarm.ui.theme.RaisedNavy
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import com.sulaymoniy.soalarm.ui.theme.rememberHaptics
import com.sulaymoniy.soalarm.ui.theme.BigNumber
import com.sulaymoniy.soalarm.ui.theme.NumberStyle
import com.sulaymoniy.soalarm.ui.theme.RogerWordmark
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

private enum class RunPage { Home, Countdown, Achievements, Shoes, Run, Levels }

/**
 * The Run tab: top tabs Run | Activity. Run = map start screen → (3-2-1) → live → a short
 * "ROGER THAT" celebration → summary. Works at any time, apart from alarms.
 */
@Composable
fun RunScreen(onBack: (() -> Unit)?, onOpenHistory: () -> Unit) {
    val ui by RunService.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var page by rememberSaveable { mutableStateOf(RunPage.Home) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var plan by remember { mutableStateOf(RunPlan(mode = RunMode.DISTANCE, distanceKm = 1.0)) }
    var openRun by rememberSaveable { mutableLongStateOf(0L) }
    var celebrated by rememberSaveable { mutableLongStateOf(0L) }
    var nightTip by remember { mutableStateOf(false) }
    var batteryAsk by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { RunService.resumeIfSaved(context) }
    var message by remember { mutableStateOf<String?>(null) }
    // Warmed-up GPS that never became a run is switched off when leaving this screen.
    DisposableEffect(Unit) {
        onDispose { if (RunService.state.value.status == RunUi.Status.WARMING) RunService.stop(context) }
    }

    fun go() {
        // GPS warms up during the 3-2-1 so the run starts with a fix.
        if (prefs.runCountdown && prefs.runTrackMode != RunService.TRACK_STEPS) RunService.warmUp(context)
        page = if (prefs.runCountdown) RunPage.Countdown else RunPage.Home
        if (!prefs.runCountdown) RunService.start(context, prefs.strideM, plan)
    }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        val gps = Permissions.granted(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val steps = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Permissions.granted(context, Manifest.permission.ACTIVITY_RECOGNITION)
        when {
            !gps && !steps -> message = str(R.string.location_and_activity_are_both_off)
            prefs.runTrackMode == RunService.TRACK_GPS && !gps -> message = str(R.string.location_is_off_allow_it_or)
            prefs.runTrackMode == RunService.TRACK_STEPS && !steps -> message = str(R.string.activity_permission_is_off_so_steps)
            else -> go()
        }
    }
    /** Permissions the chosen tracking mode still needs (both for Auto). */
    fun needed(): List<String> = buildList {
        val mode = prefs.runTrackMode
        if (mode != RunService.TRACK_STEPS && !Permissions.granted(context, Manifest.permission.ACCESS_FINE_LOCATION)) {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        if (mode != RunService.TRACK_GPS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !Permissions.granted(context, Manifest.permission.ACTIVITY_RECOGNITION)) {
            add(Manifest.permission.ACTIVITY_RECOGNITION)
        }
    }
    fun start() {
        // Before the first run: screen-off tracking needs the battery exemption.
        if (!prefs.runBatteryAsked && !context.getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)) {
            batteryAsk = true
            return
        }
        // A short safety tip, once, the first time a run starts at night.
        val night = LocalTime.now().let { it.hour >= 20 || it.hour < 6 }
        if (night && !prefs.nightRunTipShown) {
            nightTip = true
            return
        }
        when {
            needed().isNotEmpty() -> askLocation.launch(needed().toTypedArray())
            else -> go()
        }
    }
    if (nightTip) {
        AlertDialog(
            onDismissRequest = { nightTip = false; prefs.nightRunTipShown = true },
            title = { Text(str(R.string.running_in_the_dark)) },
            text = { Text(str(R.string.dark_outside_wear_something_bright_and)) },
            confirmButton = { TextButton(onClick = { nightTip = false; prefs.nightRunTipShown = true; start() }) { Text(str(R.string.got_it)) } },
        )
    }
    if (batteryAsk) {
        val samsung = Build.MANUFACTURER.equals("samsung", ignoreCase = true)
        AlertDialog(
            onDismissRequest = { batteryAsk = false; prefs.runBatteryAsked = true },
            title = { Text(str(R.string.track_with_the_screen_off)) },
            text = {
                Text(
                    str(R.string.to_track_runs_with_the_screen) +
                        if (samsung) str(R.string.on_samsung_also_add_soalarm_to) else "",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    batteryAsk = false
                    prefs.runBatteryAsked = true
                    runCatching {
                        context.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:" + context.packageName)),
                        )
                    }
                }) { Text(str(R.string.allow)) }
            },
            dismissButton = { TextButton(onClick = { batteryAsk = false; prefs.runBatteryAsked = true; start() }) { Text(str(R.string.not_now)) } },
        )
    }
    message?.let { m ->
        AlertDialog(onDismissRequest = { message = null }, text = { Text(m) }, confirmButton = { TextButton(onClick = { message = null }) { Text(androidx.compose.ui.res.stringResource(android.R.string.ok)) } })
    }
    if (page != RunPage.Home && ui.status != RunUi.Status.RUNNING) BackHandler { page = RunPage.Home }
    if (openRun != 0L) BackHandler { openRun = 0L }

    val screen = when {
        ui.status == RunUi.Status.RUNNING -> "live"
        ui.status == RunUi.Status.FINISHED && celebrated != ui.savedRunId && ui.savedRunId > 0 -> "celebrate"
        ui.status == RunUi.Status.FINISHED -> "finished"
        page == RunPage.Countdown -> "countdown"
        openRun != 0L -> "run:$openRun"
        page == RunPage.Achievements -> "achievements"
        page == RunPage.Shoes -> "shoes"
        page == RunPage.Levels -> "levels"
        else -> "home"
    }
    val reduceMotion = com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion()
    SharedTransitionLayout {
      AnimatedContent(targetState = screen, transitionSpec = { screenFade(reduceMotion) }, label = "run") { shown ->
        ProvideShared(this@SharedTransitionLayout, this) {
    when {
        shown == "live" -> LiveRun(ui)
        shown == "celebrate" ->
            RunFinished(ui.distanceM, prefs.runMiles, onDone = { celebrated = ui.savedRunId })
        shown == "finished" -> RunPageScaffold(str(R.string.run_summary), onBack = null) {
            RunSummaryScreen(runId = ui.savedRunId, onDone = { RunService.reset(); page = RunPage.Home })
        }
        shown == "countdown" -> Countdown(onDone = {
            RunService.start(context, prefs.strideM, plan)
            page = RunPage.Home
        })
        shown.startsWith("run:") -> RunPageScaffold(str(R.string.run), onBack = { openRun = 0L }) { RunSummaryScreen(runId = shown.removePrefix("run:").toLong(), onDone = { openRun = 0L }) }
        shown == "achievements" -> AchievementsScreen(com.sulaymoniy.soalarm.data.AchievementKind.RUN, onBack = { page = RunPage.Home })
        shown == "shoes" -> RunPageScaffold(str(R.string.shoes), onBack = { page = RunPage.Home }) { ShoesList() }
        shown == "levels" -> LevelListScreen(LevelKind.RUN, onBack = { page = RunPage.Home })
        else -> Column(Modifier.fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = tab, containerColor = com.sulaymoniy.soalarm.ui.theme.NightTop, modifier = Modifier.zIndex(1f)) {
                listOf(str(R.string.run), str(R.string.activity), str(R.string.challenges)).forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { FitText(t, maxSize = 17.sp, minSize = 12.sp) })
                }
            }
            if (tab == 2) {
                ChallengesPage()
            } else if (tab == 0) {
                RunStartPage(plan = plan, onPlan = { plan = it }, onStart = ::start)
            } else {
                ActivityPage(
                    onOpenRun = { openRun = it },
                    onShoes = { page = RunPage.Shoes },
                    header = { RunActivityHeader(onAchievements = { page = RunPage.Achievements }, onLevels = { page = RunPage.Levels }) },
                    runBadges = runBadges(),
                    onStartRun = { tab = 0 },
                )
            }
        }
    }
        }
      }
    }
}

/** Shown above "Recent activity": the weekly/monthly goal ring (later: level card, achievements). */
@Composable
fun RunActivityHeader(onAchievements: () -> Unit, onLevels: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        LevelSection(LevelKind.RUN, onViewLevels = onLevels)
        AchievementsPreview(onViewAll = onAchievements)
        WeeklyGoalCard()
    }
}

/** Achievements each run earned, for the small icons on activity cards. */
@Composable
private fun runBadges(): (com.sulaymoniy.soalarm.data.Run, List<com.sulaymoniy.soalarm.data.Run>) -> List<com.sulaymoniy.soalarm.data.AchievementDef> {
    val data = rememberAchievementData()
    val byRun = remember(data) { data?.run.orEmpty().filter { it.runId != null }.groupBy({ it.runId!! }, { it.def }) }
    return { run, _ -> byRun[run.id].orEmpty() }
}

/** A short water-ripple moment with the wordmark after a run, then the summary. */
@Composable
private fun RunFinished(distanceM: Double, miles: Boolean, onDone: () -> Unit) {
    val reduce = com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion()
    val ripple = remember { androidx.compose.animation.core.Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduce) ripple.animateTo(1f, androidx.compose.animation.core.tween(1600))
        delay(if (reduce) 2500 else 1000)
        onDone()
    }
    Box(
        Modifier.fillMaxSize().background(NightGradient).clickable(onClickLabel = str(R.string.show_the_summary), onClick = onDone),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val p = ripple.value
            for (k in 0 until 3) {
                val q = (p - k * 0.18f).coerceIn(0f, 1f)
                drawCircle(FirstLight.copy(alpha = 0.5f * (1f - q)), radius = size.minDimension * 0.6f * q, center = center, style = Stroke(3.dp.toPx()))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            RogerWordmark(fontSize = 44.sp)
            BigNumber(RunUnits.distance(distanceM, miles), fontSize = 64.sp, modifier = Modifier.padding(top = 8.dp))
            Text(str(R.string.run_complete), color = TextSoft, fontSize = 18.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RunPageScaffold(title: String, onBack: (() -> Unit)?, content: @Composable () -> Unit) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = { onBack?.let { TextButton(onClick = it) { Text(str(R.string.back)) } } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { p -> Box(Modifier.fillMaxSize().padding(p)) { content() } }
}

/** This week's (or month's) distance against the goal, with a ring; tap to set the goal. */
@Composable
private fun WeeklyGoalCard() {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val miles = prefs.runMiles
    val runs by remember { AlarmDatabase.get(context).runDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val today = LocalDate.now()
    val weekStart = today.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
    var goalKm by remember { mutableIntStateOf(prefs.runGoalKm) }
    var monthly by remember { mutableStateOf(prefs.runGoalMonthly) }
    var editGoal by remember { mutableStateOf(false) }
    val periodM = runs.filter { RunStats.dateOf(it) >= if (monthly) today.withDayOfMonth(1) else weekStart }.sumOf { it.distanceM }
    FrostedPanel(Modifier.fillMaxWidth(), onClick = { editGoal = true }) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (goalKm > 0) GoalRing((periodM / 1000 / goalKm).toFloat())
            Column {
                BigNumber(RunUnits.distance(periodM, miles), fontSize = 34.sp)
                Text(
                    if (goalKm > 0) str(if (monthly) R.string.of_x_km_this_month_tap else R.string.of_x_km_this_week_tap, goalKm) else str(R.string.this_week_tap_to_set_a),
                    color = TextSoft,
                )
            }
        }
    }
    if (editGoal) {
        var value by remember { mutableStateOf(if (goalKm > 0) goalKm.toString() else "") }
        var m by remember { mutableStateOf(monthly) }
        AlertDialog(
            onDismissRequest = { editGoal = false },
            title = { Text(str(R.string.distance_goal)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !m, onClick = { m = false }, label = { Text(str(R.string.weekly), maxLines = 1) })
                        FilterChip(selected = m, onClick = { m = true }, label = { Text(str(R.string.monthly), maxLines = 1) })
                    }
                    OutlinedTextField(
                        value = value,
                        onValueChange = { value = it.filter(Char::isDigit).take(4) },
                        label = { Text(str(R.string.km_goal_hint), maxLines = 1) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    goalKm = value.toIntOrNull() ?: 0
                    monthly = m
                    prefs.runGoalKm = goalKm
                    prefs.runGoalMonthly = m
                    editGoal = false
                }) { Text(str(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { editGoal = false }) { Text(str(R.string.cancel)) } },
        )
    }
}

@Composable
private fun GoalRing(progress: Float) {
    val fill = FirstLight
    Box(Modifier.size(96.dp).semantics { contentDescription = str(R.string.x_percent_of_your_goal, (progress * 100).toInt()) }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(96.dp)) {
            val s = 10.dp.toPx()
            val arc = Size(size.width - s, size.height - s)
            drawArc(RaisedNavy, 0f, 360f, false, Offset(s / 2, s / 2), arc, style = Stroke(s))
            drawArc(fill, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(s / 2, s / 2), arc, style = Stroke(s, cap = StrokeCap.Round))
        }
        Text("${(progress * 100).toInt().coerceAtMost(999)}%", fontWeight = FontWeight.Bold)
    }
}

/** 3-2-1 before the run starts. */
/** Peach full screen: a huge 3 → 2 → 1 → GO!, each scaling in and fading out, tap to skip. */
@Composable
private fun Countdown(onDone: () -> Unit) {
    val haptics = rememberHaptics()
    val reduce = com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion()
    var step by remember { mutableIntStateOf(0) } // 0..2 = 3,2,1; 3 = GO!
    var done by remember { mutableStateOf(false) }
    val scale = remember { androidx.compose.animation.core.Animatable(1f) }
    val alpha = remember { androidx.compose.animation.core.Animatable(1f) }
    val tone = remember { runCatching { android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 70) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { tone?.release() } }
    fun finish() {
        if (!done) {
            done = true
            onDone()
        }
    }
    LaunchedEffect(Unit) {
        for (i in 0..3) {
            step = i
            haptics.bloop()
            tone?.startTone(if (i == 3) android.media.ToneGenerator.TONE_PROP_ACK else android.media.ToneGenerator.TONE_PROP_BEEP, if (i == 3) 300 else 120)
            if (reduce) {
                delay(1000)
            } else {
                scale.snapTo(0.4f)
                alpha.snapTo(1f)
                launch { scale.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 300f)) }
                delay(650)
                alpha.animateTo(0f, androidx.compose.animation.core.tween(350))
            }
        }
        finish()
    }
    Box(
        Modifier.fillMaxSize().background(FirstLight).clickable(onClickLabel = str(R.string.skip_the_countdown)) { finish() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (step < 3) "${3 - step}" else str(R.string.go),
            style = NumberStyle.copy(fontSize = if (step < 3) 260.sp else 150.sp),
            color = NightTop,
            modifier = Modifier
                .graphicsLayer { scaleX = scale.value; scaleY = scale.value; this.alpha = alpha.value }
                .semantics { liveRegion = LiveRegionMode.Assertive },
        )
        Text(str(R.string.tap_to_skip), color = NightTop.copy(alpha = 0.75f), fontSize = 16.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 48.dp))
    }
}

/** A number whose digits roll up when they change (plain text with "Remove animations"). */
@Composable
fun RollingNumber(text: String, fontSize: androidx.compose.ui.unit.TextUnit, color: Color = TextMain) {
    val reduce = com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion()
    if (reduce) {
        Text(text, style = NumberStyle.copy(fontSize = fontSize), color = color)
        return
    }
    Row(Modifier.semantics(mergeDescendants = true) { contentDescription = text }) {
        text.forEachIndexed { i, ch ->
            // Keyed by position from the right, so the decimals stay put as the number grows.
            androidx.compose.runtime.key(text.length - i) {
                androidx.compose.animation.AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        (androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(350)) { it } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(350)))
                            .togetherWith(androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(350)) { -it } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(350)))
                    },
                    label = "digit",
                ) { c -> Text("$c", style = NumberStyle.copy(fontSize = fontSize), color = color) }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun LiveRun(ui: RunUi) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val miles = remember { Prefs.get(context).runMiles }
    val value = if (miles) ui.distanceM / RunUnits.M_PER_MILE else ui.distanceM / 1000
    Column(Modifier.fillMaxSize()) {
        if (!ui.indoor) {
            RouteMap(points = ui.route.map { Triple(it.lat, it.lon, it.speedMps) }, follow = true, modifier = Modifier.fillMaxWidth().weight(1f))
        }
        Column(
            Modifier.fillMaxWidth().padding(16.dp).then(if (ui.indoor) Modifier.weight(1f) else Modifier),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RollingNumber("%.2f".format(value), fontSize = 96.sp)
            Text(if (miles) str(R.string.miles) else str(R.string.kilometres), color = TextSoft, fontSize = 18.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.padding(top = 6.dp)) {
                Stat(str(R.string.time), RunTracker.formatDuration(ui.movingMs))
                Stat(str(R.string.pace), RunUnits.pace(ui.currentPace, miles))
                Stat(str(R.string.avg_pace_2), RunUnits.pace(ui.averagePace, miles))
            }
            if (ui.indoor) {
                Text(
                    str(R.string.indoor_counting_steps),
                    color = TextMain,
                    fontSize = 14.sp,
                    modifier = Modifier.background(com.sulaymoniy.soalarm.ui.theme.RaisedNavy, CircleShape).padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
            if (ui.plan.mode != RunMode.FREE) Text(str(R.string.goal) + ui.plan.describe(), color = TextSoft)
            ui.interval?.let { i ->
                Text(
                    if (i.finished) str(R.string.intervals_done) else str(R.string.x_x_s_round_x_x, if (i.fast) str(R.string.fast).uppercase() else str(R.string.easy), i.msLeft / 1000, i.rep, ui.plan.reps),
                    color = if (i.fast) FirstLight else TextSoft,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (ui.paused) Text(if (ui.autoPaused) str(R.string.auto_paused_start_moving_to_resume) else str(R.string.paused), color = FirstLight)
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = { RunService.togglePause(context) },
                    shape = CircleShape,
                    color = FirstLight,
                    modifier = Modifier.size(84.dp).semantics { contentDescription = if (ui.paused && !ui.autoPaused) str(R.string.resume) else str(R.string.pause) },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(if (ui.paused && !ui.autoPaused) "▶" else "❚❚", color = NightTop, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    }
                }
                // Stop needs a long press, so a bump in a pocket can't end the run.
                Box(
                    Modifier
                        .size(84.dp)
                        .background(com.sulaymoniy.soalarm.ui.theme.RaisedNavy, CircleShape)
                        .combinedClickable(
                            onClickLabel = str(R.string.hold_to_stop),
                            onClick = { android.widget.Toast.makeText(context, str(R.string.hold_to_stop), android.widget.Toast.LENGTH_SHORT).show() },
                            onLongClickLabel = str(R.string.stop_the_run),
                            onLongClick = { haptics.success(); RunService.stop(context) },
                        )
                        .semantics { contentDescription = str(R.string.stop_press_and_hold_to_finish) },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("■", color = TextMain, fontSize = 26.sp)
                        Text(str(R.string.hold), color = TextSoft, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.semantics(mergeDescendants = true) {}) {
        // Big numbers use the brand font (Run and Report).
        Text(value, style = NumberStyle.copy(fontSize = 26.sp), maxLines = 1, softWrap = false)
        FitText(label, maxSize = 12.sp, minSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
