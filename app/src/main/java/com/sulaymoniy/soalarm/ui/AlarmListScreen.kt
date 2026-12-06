package com.sulaymoniy.soalarm.ui

import androidx.compose.animation.SharedTransitionLayout

import androidx.compose.animation.AnimatedContent

import com.sulaymoniy.soalarm.i18n.str
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.sulaymoniy.soalarm.ring.ChallengeLabActivity
import com.sulaymoniy.soalarm.ring.Challenges
import com.sulaymoniy.soalarm.alarm.StreakStore
import com.sulaymoniy.soalarm.alarm.SoapStore
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.KeyboardType
import com.sulaymoniy.soalarm.alarm.AlarmService
import com.sulaymoniy.soalarm.alarm.QuickAlarm
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.geometry.Offset
import com.sulaymoniy.soalarm.settings.Prefs
import android.content.Intent
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import com.sulaymoniy.soalarm.ring.WashConfig
import com.sulaymoniy.soalarm.ring.WashTestActivity
import com.sulaymoniy.soalarm.ui.theme.FrostedPanel
import com.sulaymoniy.soalarm.ui.theme.rememberHaptics
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.AlarmSound
import com.sulaymoniy.soalarm.alarm.AlarmTime
import com.sulaymoniy.soalarm.data.Alarm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime

private const val NEW_ALARM = 0L

/** Top of the app: the alarm list, or the editor when one is open. */
@Composable
fun SoAlarmRoot(
    vm: AlarmViewModel = viewModel(),
    openPromise: Boolean = false,
    onPromiseOpened: () -> Unit = {},
    openRun: Boolean = false,
    onRunOpened: () -> Unit = {},
    openSleep: Boolean = false,
    onSleepOpened: () -> Unit = {},
) {
    val context = LocalContext.current
    val alarms by vm.alarms.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undo = LocalUndo.current
    fun deleteWithUndo(alarm: Alarm) {
        vm.delete(alarm)
        undo?.offer(str(R.string.alarm_deleted), onUndo = { vm.restore(alarm) })
    }

    val prefs = remember { com.sulaymoniy.soalarm.settings.Prefs.get(context) }
    var showIntro by rememberSaveable { mutableStateOf(false) }
    var allSet by remember { mutableStateOf(false) }
    var testOffer by remember { mutableStateOf<Alarm?>(null) }
    var showStory by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(alarms) {
        val list = alarms ?: return@LaunchedEffect
        if (!prefs.onboardingDone) {
            if (list.isNotEmpty()) {
                prefs.onboardingDone = true
                com.sulaymoniy.soalarm.alarm.PromiseReminder.onOnboardingDone(context)
            } else {
                showIntro = true
            }
        }
        // People who were already set up see the "Why SoAlarm" story once after this update.
        if (prefs.onboardingDone && !prefs.storySeen) showStory = true
    }
    if (showStory) {
        WhyStory(onboarding = false) {
            prefs.storySeen = true
            showStory = false
        }
        return
    }
    if (showIntro) {
        OnboardingScreen(onFinish = { alarm ->
            prefs.onboardingDone = true
            com.sulaymoniy.soalarm.alarm.PromiseReminder.onOnboardingDone(context)
            showIntro = false
            if (alarm != null) {
                vm.save(alarm) { }
                allSet = true
                testOffer = alarm
            }
        })
        return
    }
    if (allSet) AllSetCelebration(onDone = { allSet = false })
    // "Test it now" after the first alarm, so it's trusted before tomorrow.
    testOffer?.takeIf { !allSet }?.let { first ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { testOffer = null },
            title = { Text(str(R.string.test_offer_title)) },
            text = { Text(str(R.string.test_offer_body)) },
            confirmButton = {
                TextButton(onClick = {
                    com.sulaymoniy.soalarm.alarm.AlarmScheduler.scheduleTest(context, first)
                    testOffer = null
                    scope.launch { snackbar.showSnackbar(str(R.string.test_scheduled)) }
                }) { Text(str(R.string.test_offer_go)) }
            },
            dismissButton = { TextButton(onClick = { testOffer = null }) { Text(str(R.string.not_now)) } },
        )
    }

    // null = list, 0 = new alarm, otherwise the id being edited.
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    // A duplicated alarm opens in the editor as soon as it's in the list.
    var openAfterSave by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(alarms, openAfterSave) {
        val id = openAfterSave ?: return@LaunchedEffect
        if (alarms?.any { it.id == id } == true) {
            editingId = id
            openAfterSave = null
        }
    }
    // Bottom navigation: Alarm | Sleep | Run | Report | Settings.
    var tab by rememberSaveable { mutableStateOf(Tab.Alarm) }
    var showBreathe by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openSleep) {
        if (openSleep) {
            tab = Tab.Sleep
            onSleepOpened()
        }
    }
    var showRunHistory by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openRun) {
        if (openRun) {
            tab = Tab.Run
            onRunOpened()
        }
    }
    var showPromise by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openPromise) {
        if (openPromise) {
            showPromise = true
            onPromiseOpened()
        }
    }
    if (showPromise) PromiseDialog(onDismiss = { showPromise = false })
    var showReliability by rememberSaveable { mutableStateOf(false) }

    // --- Permissions: re-checked every time the app comes back to the front. ---
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val missing = remember(refresh, alarms) { Permissions.missing(context, Permissions.needsCamera(alarms.orEmpty())) }

    var askedAt by remember { mutableLongStateOf(0L) }
    var askCameraNext by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        refresh++
        // An instant "no" means Android won't show the pop-up again: open Settings instead.
        if (!ok && SystemClock.elapsedRealtime() - askedAt < 400) openSettings(context, Need.Camera)
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        refresh++
        if (!ok && !askCameraNext && SystemClock.elapsedRealtime() - askedAt < 400) {
            openSettings(context, Need.Notifications)
        }
        if (askCameraNext) {
            askCameraNext = false
            if (Need.Camera in Permissions.missing(context)) {
                askedAt = SystemClock.elapsedRealtime()
                cameraLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    fun request(need: Need) {
        askedAt = SystemClock.elapsedRealtime()
        when (need) {
            Need.Notifications -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            Need.Camera -> cameraLauncher.launch(Manifest.permission.CAMERA)
            else -> openSettings(context, need)
        }
    }

    /** The right moment: right after the first alarm is saved, ask for the two pop-up permissions. */
    fun askEssentialsAfterSave(saved: Alarm) {
        val now = Permissions.missing(context, Permissions.needsCamera(alarms.orEmpty().filter { it.id != saved.id } + saved))
        when {
            Need.Notifications in now -> {
                askCameraNext = Need.Camera in now
                request(Need.Notifications)
            }
            Need.Camera in now -> request(Need.Camera)
        }
    }

    val showRingsIn: (ZonedDateTime?) -> Unit = { trigger ->
        if (trigger != null) scope.launch { snackbar.showSnackbar(AlarmTime.ringsInText(trigger)) }
    }

    val editing = editingId
    // The "+" menu is drawn over the whole screen (tabs included), so its state lives up here.
    var fabMenuOpen by remember { mutableStateOf(false) }
    var showQuick by rememberSaveable { mutableStateOf(false) }
    var tabsBottom by remember { mutableStateOf(0.dp) }
    val reduceMotion = com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion()
    // Full-screen sub-pages hide the tabs; everything else lives in a tab.
    if (showBreathe) {
        BackHandler { showBreathe = false }
        BreathingScreen(onDone = { showBreathe = false })
    } else if (showRunHistory) {
        BackHandler { showRunHistory = false }
        RunHistoryScreen(onBack = { showRunHistory = false })
    } else if (showReliability) {
        BackHandler { showReliability = false }
        ReliabilityScreen(onBack = { showReliability = false })
    } else {
      SharedTransitionLayout {
        AnimatedContent(targetState = editing, transitionSpec = { screenFade(reduceMotion) }, label = "editor") { target ->
          ProvideShared(this@SharedTransitionLayout, this) {
            if (target != null) {
        BackHandler { editingId = null }
        AlarmEditorScreen(
            initial = if (target == NEW_ALARM) null else alarms?.firstOrNull { it.id == target },
            onCancel = { editingId = null },
            onSave = { alarm ->
                editingId = null
                vm.save(alarm) { trigger ->
                    showRingsIn(trigger)
                    askEssentialsAfterSave(alarm)
                }
            },
            onDelete = { alarm ->
                editingId = null
                deleteWithUndo(alarm)
            },
        )
            } else {
      if (tab != Tab.Alarm) BackHandler { tab = Tab.Alarm }
      Box(Modifier.fillMaxSize()) {
      Scaffold(
        containerColor = Color.Transparent,
        bottomBar = { BottomTabs(tab) { tab = it } },
      ) { navPadding ->
       val bottom = navPadding.calculateBottomPadding()
       SideEffect { tabsBottom = bottom }
       Box(Modifier.fillMaxSize().padding(navPadding).consumeWindowInsets(navPadding)) {
        AnimatedContent(targetState = tab, transitionSpec = { tabSlide(initialState.ordinal, targetState.ordinal, reduceMotion) }, label = "tabs") { shown ->
        when (shown) {
        Tab.Sleep -> SleepScreen(onBack = null, onBreathe = { showBreathe = true })
        Tab.Run -> RunScreen(onBack = null, onOpenHistory = { showRunHistory = true })
        Tab.Report -> ReportScreen(onTrackSleep = { tab = Tab.Sleep })
        Tab.Settings -> SettingsScreen(onBack = null, onOpenReliability = { showReliability = true }, onShowIntro = { showIntro = true })
        Tab.Alarm -> AlarmListScreen(
            alarms = alarms,
            missing = missing,
            snackbar = snackbar,
            onAdd = { editingId = NEW_ALARM },
            fabMenuOpen = fabMenuOpen,
            onFabMenu = { fabMenuOpen = it },
            showQuick = showQuick,
            onShowQuick = { showQuick = it },
            onCardAction = { alarm, action ->
                when (action) {
                    CardAction.Delete -> deleteWithUndo(alarm)
                    CardAction.Preview -> AlarmService.preview(context, alarm)
                    CardAction.Test -> {
                        com.sulaymoniy.soalarm.alarm.AlarmScheduler.scheduleTest(context, alarm)
                        scope.launch { snackbar.showSnackbar(str(R.string.test_scheduled)) }
                    }
                    CardAction.SkipOnce -> vm.skipOnce(alarm) { showRingsIn(it) }
                    CardAction.UndoSkip -> vm.undoSkip(alarm) { showRingsIn(it) }
                    CardAction.Duplicate -> vm.duplicate(alarm) { openAfterSave = it }
                }
            },
            onQuick = { minutes ->
                val quick = QuickAlarm.create(minutes)
                vm.save(quick) { trigger ->
                    showRingsIn(trigger)
                    askEssentialsAfterSave(quick)
                }
            },
            onEdit = { editingId = it.id },
            onToggle = { alarm, on -> vm.setEnabled(alarm, on) { if (on) showRingsIn(it) } },
            onAllow = ::request,
            onOpenSleep = { tab = Tab.Sleep },
            onSaveQuietly = { vm.save(it) {} },
        )
        }
        }
       }
      }
      if (fabMenuOpen && tab == Tab.Alarm) {
          FabMenuOverlay(
              options = listOf(
                  FabOption(R.drawable.ms_bolt, FabAmber, str(R.string.quick_alarm)) { showQuick = true },
                  FabOption(R.drawable.ms_alarm, FabRed, str(R.string.alarm)) { editingId = NEW_ALARM },
              ),
              fabBottom = tabsBottom + 16.dp,
              onClose = { fabMenuOpen = false },
          )
      }
      }
            }
          }
        }
      }
    }
}

private fun openSettings(context: Context, need: Need) {
    val intent = Permissions.settingsIntent(context, need) ?: return
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Some phones hide this screen; nothing else we can do.
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun AlarmListScreen(
    alarms: List<Alarm>?,
    missing: List<Need>,
    snackbar: SnackbarHostState,
    onAdd: () -> Unit,
    fabMenuOpen: Boolean,
    onFabMenu: (Boolean) -> Unit,
    showQuick: Boolean,
    onShowQuick: (Boolean) -> Unit,
    onCardAction: (Alarm, CardAction) -> Unit,
    onQuick: (Int) -> Unit,
    onEdit: (Alarm) -> Unit,
    onToggle: (Alarm, Boolean) -> Unit,
    onAllow: (Need) -> Unit,
    onOpenSleep: () -> Unit,
    onSaveQuietly: (Alarm) -> Unit = {},
) {
    var showLab by remember { mutableStateOf(false) }
    var adviceVersion by remember { mutableIntStateOf(0) }
    val labContext = LocalContext.current
    var streakNow by remember { mutableIntStateOf(StreakStore.current(labContext)) }
    var soapTotal by remember { mutableIntStateOf(SoapStore.total(labContext)) }
    var showSoaps by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        streakNow = StreakStore.current(labContext)
        soapTotal = SoapStore.total(labContext)
    }
    if (showSoaps) SoapCollectionDialog(soapTotal, onDismiss = { showSoaps = false })
    if (showLab) {
        AlertDialog(
            onDismissRequest = { showLab = false },
            title = { Text(str(R.string.challenge_test_mode)) },
            text = {
                Column {
                    Challenges.NEW.forEach { kind ->
                        TextButton(onClick = {
                            showLab = false
                            labContext.startActivity(ChallengeLabActivity.intent(labContext, kind.type))
                        }) { Text(kind.title) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showLab = false }) { Text(str(R.string.close)) } },
        )
    }
    if (showQuick) {
        QuickAlarmDialog(
            onStart = { onShowQuick(false); onQuick(it) },
            onDismiss = { onShowQuick(false) },
        )
    }
    // Refresh "rings in" texts every 30 seconds.
    // Ticks on each new minute: the sky, the sun and the "rings in" texts update once a minute.
    val now by produceState(ZonedDateTime.now()) {
        while (true) {
            val t = ZonedDateTime.now()
            delay(60_000L - t.second * 1000L - t.nano / 1_000_000L + 50L)
            value = ZonedDateTime.now()
        }
    }
    val onSky = MaterialTheme.colorScheme.onBackground
    // "Simple list" in Settings shows the classic cards instead of bubbles.
    val simpleList = remember { Prefs.get(labContext).simpleList }
    // Bubbles drift a little with the phone's tilt (off for Simple list and "Remove animations").
    val tilt = rememberTilt(enabled = !simpleList && !rememberReduceMotion())
    val nextAlarm = alarms.orEmpty().filter { it.enabled }.minOfOrNull { AlarmTime.nextTrigger(it, now) }

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = onSky,
                    actionIconContentColor = onSky,
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Long-press the title: hidden test mode for the sensor/camera challenges.
                        Text(
                            str(R.string.app_name),
                            fontWeight = FontWeight.Bold,
                            modifier = if (com.sulaymoniy.soalarm.BuildConfig.DEBUG) Modifier.combinedClickable(onClick = {}, onLongClick = { showLab = true }) else Modifier,
                        )
                        // Small steam badge with the streak (wisps + number); its own dim "0" look when there is none yet.
                        Spacer(Modifier.width(10.dp))
                        SteamStreak(count = streakNow, size = 40.dp)
                        // The soap sits next to the streak; it counts every finished alarm.
                        Spacer(Modifier.width(10.dp))
                        SoapBar(total = soapTotal, tint = onSky, onClick = { showSoaps = true })
                    }
                },
            )
        },
        floatingActionButton = {
            // The open menu (cards, scrim and the "×") is drawn over the whole screen, a level up.
            FloatingActionButton(
                onClick = { onFabMenu(true) },
                modifier = Modifier.graphicsLayer { alpha = if (fabMenuOpen) 0f else 1f },
            ) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = str(R.string.add))
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        // The title bar is see-through, so the list starts below it (clipped there) instead of
        // scrolling underneath, with a short fade at its top edge.
        // Adaptive difficulty: one suggestion at a time, for alarms that opted in.
        val advice = remember(alarms, adviceVersion) {
            alarms.orEmpty().filter { it.enabled && it.adaptiveLevel }.firstNotNullOfOrNull { a ->
                com.sulaymoniy.soalarm.data.ChallengeSteps.of(a)
                    .firstNotNullOfOrNull { s -> com.sulaymoniy.soalarm.stats.ChallengeStats.adviceFor(labContext, s) }?.let { a to it }
            }
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .clipToBounds()
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val fade = 12.dp.toPx() // same as the top padding, so nothing is dimmed at rest
                    drawRect(
                        androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = 0f, endY = fade),
                        size = androidx.compose.ui.geometry.Size(size.width, fade),
                        blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                    )
                },
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = padding.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (alarms != null) {
                item(key = "next") {
                    // A small glass of water: how long until the next alarm (on a frosted panel).
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        NextAlarmGlass(NextAlarmHeader.triggerFor(alarms.orEmpty(), now), now)
                    }
                }
            }
            item(key = "goodnight") { GoodNightRow(onOpenSleep) }
            if (missing.isNotEmpty()) {
                item(key = "permissions") { PermissionsCard(missing, onAllow) }
            }
            advice?.let { (alarm, adv) ->
                item(key = "advice") {
                    AdviceCard(
                        adv,
                        onChange = {
                            val steps = com.sulaymoniy.soalarm.data.ChallengeSteps.of(alarm).map { if (it.type == adv.type && it.amount == adv.from) it.copy(amount = adv.to) else it }
                            onSaveQuietly(
                                alarm.copy(
                                    challenges = com.sulaymoniy.soalarm.data.ChallengeSteps.encode(steps),
                                    mathLevel = steps.firstOrNull { it.type == com.sulaymoniy.soalarm.data.Challenge.MATH }?.amount ?: alarm.mathLevel,
                                    stairsSteps = steps.firstOrNull { it.type == com.sulaymoniy.soalarm.data.Challenge.STAIRS }?.amount ?: alarm.stairsSteps,
                                    pushupCount = steps.firstOrNull { it.type == com.sulaymoniy.soalarm.data.Challenge.PUSHUPS }?.amount ?: alarm.pushupCount,
                                ),
                            )
                            com.sulaymoniy.soalarm.stats.ChallengeStats.setBaseline(labContext, adv.type, adv.to)
                            adviceVersion++
                        },
                        onNotNow = {
                            com.sulaymoniy.soalarm.stats.ChallengeStats.setBaseline(labContext, adv.type, adv.from)
                            adviceVersion++
                        },
                    )
                }
            }
            when {
                alarms == null -> Unit
                alarms.isEmpty() -> item(key = "empty") { BuboEmptyState(BuboMood.SLEEPY, str(R.string.empty_alarms), str(R.string.add_alarm), onAdd) }
                simpleList -> items(alarms, key = { it.id }) { alarm ->
                    val skipping = alarm.enabled && AlarmTime.isSkipping(alarm, now)
                    SwipeActionsRow(
                        startIcon = if (alarm.enabled) "⏸" else "▶",
                        startLabel = if (alarm.enabled) str(R.string.turn_off) else str(R.string.turn_on),
                        startColor = if (alarm.enabled) Color(0xFF4A5578) else Color(0xFF2F7D6E),
                        onStart = { onToggle(alarm, !alarm.enabled) },
                        endIcon = if (skipping) "↺" else "⏭",
                        endLabel = if (skipping) str(R.string.undo_skip) else str(R.string.skip_once),
                        endColor = Color(0xFF8A5A3C),
                        onEnd = { onCardAction(alarm, if (skipping) CardAction.UndoSkip else CardAction.SkipOnce) },
                    ) {
                        AlarmCard(
                            alarm,
                            now,
                            onClick = { onEdit(alarm) },
                            onToggle = { onToggle(alarm, it) },
                            onAction = { onCardAction(alarm, it) },
                        )
                    }
                }
                else -> {
                    // Soap bubbles: soonest first; the next alarm is the biggest bubble.
                    val sizes = bubbleSizes(alarms, now)
                    val ordered = alarms.sortedWith(
                        compareBy<Alarm>({ !it.enabled }, { if (it.enabled) AlarmTime.nextTrigger(it, now) else null }, { it.hour * 60 + it.minute }),
                    )
                    items(ordered, key = { it.id }) { alarm ->
                        AlarmBubble(
                            alarm = alarm,
                            sizeFactor = sizes[alarm.id] ?: 0f,
                            now = now,
                            tilt = tilt,
                            onEdit = { onEdit(alarm) },
                            onToggle = { onToggle(alarm, it) },
                            onAction = { onCardAction(alarm, it) },
                            // Inserts, deletes and reorders glide instead of jumping.
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
            // Free plan, builds with ads: one small banner after the alarms (never above them).
            if (!alarms.isNullOrEmpty()) item(key = "ad") { com.sulaymoniy.soalarm.ads.AdSlot(com.sulaymoniy.soalarm.ads.AdPlace.ALARMS) }
        }
    }
    }
}

@Composable
private fun AlarmCard(
    alarm: Alarm,
    now: ZonedDateTime,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onAction: (CardAction) -> Unit,
) {
    val context = LocalContext.current
    val dim = if (alarm.enabled) 1f else 0.5f
    var cardMenu by remember { mutableStateOf(false) }
    val skipping = alarm.enabled && AlarmTime.isSkipping(alarm, now)
    val haptics = rememberHaptics()
    FrostedPanel(modifier = Modifier.fillMaxWidth(), onClick = { haptics.bloop(); onClick() }) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    AlarmTime.formatTime(context, alarm.hour, alarm.minute),
                    modifier = Modifier.shared("alarm-time-${alarm.id}"),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = dim),
                )
                val subtitle = listOf(listOf(alarm.emoji, alarm.label.trim()).filter { it.isNotEmpty() }.joinToString(" "), AlarmTime.daysText(alarm.days))
                    .filter { it.isNotEmpty() }
                    .joinToString(" · ")
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = dim),
                )
                if (alarm.soundUri != null) {
                    // Resolving a sound's name reads a cursor, so do it off the main thread.
                    val soundName by produceState("", alarm.soundUri) {
                        value = withContext(Dispatchers.IO) { AlarmSound.name(context, alarm.soundUri) }
                    }
                    if (soundName.isNotEmpty()) {
                        Text(
                            "♪ $soundName",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = dim),
                        )
                    }
                }
                if (skipping) {
                    Text(
                        str(R.string.skipping) + AlarmTime.skippedText(context, alarm) + str(R.string.undo),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clickable(onClickLabel = str(R.string.undo_skip)) { onAction(CardAction.UndoSkip) },
                    )
                }
                if (alarm.enabled) {
                    Text(
                        AlarmTime.ringsInText(AlarmTime.nextTrigger(alarm, now), now),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            Switch(checked = alarm.enabled, onCheckedChange = { haptics.bloop(); onToggle(it) })
            Box {
                IconButton(onClick = { cardMenu = true }) {
                    Icon(painterResource(R.drawable.ic_more_vert), contentDescription = str(R.string.alarm_options))
                }
                DropdownMenu(expanded = cardMenu, onDismissRequest = { cardMenu = false }) {
                    fun pick(action: CardAction) {
                        cardMenu = false
                        onAction(action)
                    }
                    AlarmMenuItems(enabled = alarm.enabled, skipping = skipping, onPick = ::pick)
                }
            }
        }
    }
}

enum class CardAction { Delete, Preview, Test, SkipOnce, UndoSkip, Duplicate }

/** When the soonest enabled alarm rings, or null when none is on. */
private object NextAlarmHeader {
    fun triggerFor(alarms: List<Alarm>, now: ZonedDateTime): ZonedDateTime? =
        alarms.filter { it.enabled }.minOfOrNull { AlarmTime.nextTrigger(it, now) }
}

/** "5 quick mornings with Math · Medium. Try Math · Hard?" — the user decides. */
@Composable
private fun AdviceCard(advice: com.sulaymoniy.soalarm.stats.LevelAdvice.Advice, onChange: () -> Unit, onNotNow: () -> Unit) {
    val now = com.sulaymoniy.soalarm.data.ChallengeSteps.label(com.sulaymoniy.soalarm.data.ChallengeStep(advice.type, advice.from))
    val next = com.sulaymoniy.soalarm.data.ChallengeSteps.label(com.sulaymoniy.soalarm.data.ChallengeStep(advice.type, advice.to))
    val harder = advice.direction == com.sulaymoniy.soalarm.stats.LevelAdvice.Direction.HARDER
    SettingsCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                str(if (harder) R.string.advice_harder else R.string.advice_easier, now, next),
                color = com.sulaymoniy.soalarm.ui.theme.TextMain, fontSize = 15.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.material3.Button(onClick = onChange) { Text(str(R.string.advice_change)) }
                TextButton(onClick = onNotNow) { Text(str(R.string.not_now)) }
            }
        }
    }
}

@Composable
private fun PermissionsCard(missing: List<Need>, onAllow: (Need) -> Unit) {
    FrostedPanel(
        tint = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                str(R.string.a_few_settings_so_your_alarms),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            missing.forEach { need ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(need.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text(need.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    Spacer(Modifier.width(12.dp))
                    FilledTonalButton(onClick = { onAllow(need) }) { Text(str(R.string.allow)) }
                }
            }
        }
    }
}


/** One-off alarm in N minutes that deletes itself after ringing. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAlarmDialog(onStart: (Int) -> Unit, onDismiss: () -> Unit) {
    var custom by rememberSaveable { mutableStateOf("") }
    val customMinutes = custom.toIntOrNull()?.takeIf { it in 1..QuickAlarm.MAX_MINUTES }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str(R.string.quick_alarm)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // The same calm time header, read-only: when it would ring.
                val minutes = customMinutes ?: QuickAlarm.PRESETS_MINUTES.first()
                // The same rounding as the alarm itself, so the time shown is the time it rings.
                val at = QuickAlarm.ringTime(minutes)
                TimeHeader(at.hour, at.minute, AlarmTime.ringsInText(at), onChange = null)
                Text(str(R.string.rings_once_then_deletes_itself), style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickAlarm.PRESETS_MINUTES.forEach { minutes ->
                        AssistChip(onClick = { onStart(minutes) }, label = { Text("+" + str(R.string.x_min, minutes), maxLines = 1) })
                    }
                }
                OutlinedTextField(
                    value = custom,
                    onValueChange = { v -> custom = v.filter { it.isDigit() }.take(4) },
                    label = { Text(str(R.string.custom_minutes), maxLines = 1) },
                    singleLine = true,
                    isError = custom.isNotEmpty() && customMinutes == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = customMinutes != null, onClick = { customMinutes?.let(onStart) }) {
                Text(str(R.string.start))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(str(R.string.cancel)) } },
    )
}

/** "Good night" on the alarm list: starts a sleep session, or shows it's running. */
@Composable
private fun GoodNightRow(onOpenSleep: () -> Unit) {
    val active by com.sulaymoniy.soalarm.sleep.SleepService.active.collectAsStateWithLifecycle()
    val goodNight = rememberGoodNight()
    val context = LocalContext.current
    // This morning: one sentence and one picture, for ~10 hours after waking.
    val lastNight by produceState<com.sulaymoniy.soalarm.data.SleepSession?>(null, active) {
        value = withContext(Dispatchers.IO) {
            com.sulaymoniy.soalarm.sleep.SleepStore.flush(context)
            com.sulaymoniy.soalarm.data.AlarmDatabase.get(context).sleepDao().latest()
        }?.takeIf { System.currentTimeMillis() - it.endedAt < 10 * 60 * 60 * 1000L }
    }
    if (!active) lastNight?.let { MorningCard(it, onDetails = onOpenSleep) }
    FrostedPanel(Modifier.fillMaxWidth().padding(top = if (!active && lastNight != null) 12.dp else 0.dp), onClick = if (active) onOpenSleep else goodNight) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (active) str(R.string.sleeping_tap_for_i_m_up) else str(R.string.good_night_2),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text("›", style = MaterialTheme.typography.titleLarge)
        }
    }
}
