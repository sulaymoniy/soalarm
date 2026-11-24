package com.sulaymoniy.soalarm.ui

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
import androidx.compose.foundation.layout.Arrangement
import com.sulaymoniy.soalarm.ring.ChallengeLabActivity
import com.sulaymoniy.soalarm.ring.Challenges
import com.sulaymoniy.soalarm.alarm.StreakStore
import com.sulaymoniy.soalarm.alarm.SoapStore
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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

    // null = list, 0 = new alarm, otherwise the id being edited.
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showStreak by rememberSaveable { mutableStateOf(false) }
    var showRun by rememberSaveable { mutableStateOf(false) }
    var showSleep by rememberSaveable { mutableStateOf(false) }
    var showBreathe by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openSleep) {
        if (openSleep) {
            showSleep = true
            onSleepOpened()
        }
    }
    var showRunHistory by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openRun) {
        if (openRun) {
            showRun = true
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
    val missing = remember(refresh) { Permissions.missing(context) }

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
    fun askEssentialsAfterSave() {
        val now = Permissions.missing(context)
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
    if (showBreathe) {
        BackHandler { showBreathe = false }
        BreathingScreen(onDone = { showBreathe = false })
    } else if (showSleep) {
        BackHandler { showSleep = false }
        SleepScreen(onBack = { showSleep = false }, onBreathe = { showBreathe = true })
    } else if (showRunHistory) {
        BackHandler { showRunHistory = false }
        RunHistoryScreen(onBack = { showRunHistory = false })
    } else if (showRun) {
        BackHandler { showRun = false }
        RunScreen(onBack = { showRun = false }, onOpenHistory = { showRunHistory = true })
    } else if (showStreak) {
        BackHandler { showStreak = false }
        StreakScreen(onBack = { showStreak = false })
    } else if (showReliability) {
        BackHandler { showReliability = false }
        ReliabilityScreen(onBack = { showReliability = false })
    } else if (showSettings) {
        BackHandler { showSettings = false }
        SettingsScreen(
            onBack = { showSettings = false },
            onOpenReliability = { showReliability = true },
        )
    } else if (editing != null) {
        BackHandler { editingId = null }
        AlarmEditorScreen(
            initial = if (editing == NEW_ALARM) null else alarms?.firstOrNull { it.id == editing },
            onCancel = { editingId = null },
            onSave = { alarm ->
                editingId = null
                vm.save(alarm) { trigger ->
                    showRingsIn(trigger)
                    askEssentialsAfterSave()
                }
            },
            onDelete = { alarm ->
                editingId = null
                vm.delete(alarm)
            },
        )
    } else {
        AlarmListScreen(
            alarms = alarms,
            missing = missing,
            snackbar = snackbar,
            onAdd = { editingId = NEW_ALARM },
            onCardAction = { alarm, action ->
                when (action) {
                    CardAction.Delete -> vm.delete(alarm)
                    CardAction.Preview -> AlarmService.preview(context, alarm)
                    CardAction.SkipOnce -> vm.skipOnce(alarm) { showRingsIn(it) }
                    CardAction.UndoSkip -> vm.undoSkip(alarm) { showRingsIn(it) }
                    CardAction.Duplicate -> vm.duplicate(alarm) { showRingsIn(it) }
                }
            },
            onQuick = { minutes ->
                vm.save(QuickAlarm.create(minutes)) { trigger ->
                    showRingsIn(trigger)
                    askEssentialsAfterSave()
                }
            },
            onEdit = { editingId = it.id },
            onToggle = { alarm, on -> vm.setEnabled(alarm, on) { if (on) showRingsIn(it) } },
            onAllow = ::request,
            onTestWash = { context.startActivity(Intent(context, WashTestActivity::class.java)) },
            onOpenSettings = { showSettings = true },
            onOpenStreak = { showStreak = true },
            onOpenRun = { showRun = true },
            onOpenSleep = { showSleep = true },
            onOpenPromise = { showPromise = true },
        )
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
    onCardAction: (Alarm, CardAction) -> Unit,
    onQuick: (Int) -> Unit,
    onEdit: (Alarm) -> Unit,
    onToggle: (Alarm, Boolean) -> Unit,
    onAllow: (Need) -> Unit,
    onTestWash: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStreak: () -> Unit,
    onOpenRun: () -> Unit,
    onOpenSleep: () -> Unit,
    onOpenPromise: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var fabMenuOpen by remember { mutableStateOf(false) }
    var showLab by remember { mutableStateOf(false) }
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
            title = { Text("Challenge test mode") },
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
            dismissButton = { TextButton(onClick = { showLab = false }) { Text("Close") } },
        )
    }
    var showQuick by rememberSaveable { mutableStateOf(false) }

    if (showQuick) {
        QuickAlarmDialog(
            onStart = { showQuick = false; onQuick(it) },
            onDismiss = { showQuick = false },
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
    val onSky = Sky.onSky(now)
    // "Simple list" in Settings shows the classic cards instead of bubbles.
    val simpleList = remember { Prefs.get(labContext).simpleList }
    // Bubbles drift a little with the phone's tilt (off for Simple list and "Remove animations").
    val tilt = rememberTilt(enabled = !simpleList && !rememberReduceMotion())
    val nextAlarm = alarms.orEmpty().filter { it.enabled }.minOfOrNull { AlarmTime.nextTrigger(it, now) }

    Box(Modifier.fillMaxSize()) {
    SkyBackground(now = now, nextAlarm = nextAlarm)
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
                            "SoAlarm",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.combinedClickable(onClick = {}, onLongClick = { showLab = true }),
                        )
                        if (streakNow > 0) {
                            Text(
                                "  🔥$streakNow",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = onSky,
                                modifier = Modifier.semantics { contentDescription = "$streakNow day streak" },
                            )
                        }
                        // The soap sits next to the flame; it counts every finished alarm.
                        Spacer(Modifier.width(10.dp))
                        SoapBar(total = soapTotal, tint = onSky, onClick = { showSoaps = true })
                    }
                },
                actions = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "Menu")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Sleep") },
                            leadingIcon = { Text("🌙") },
                            onClick = { menuOpen = false; onOpenSleep() },
                        )
                        DropdownMenuItem(
                            text = { Text("Run") },
                            leadingIcon = { Text("🏃") },
                            onClick = { menuOpen = false; onOpenRun() },
                        )
                        DropdownMenuItem(
                            text = { Text("Streak") },
                            leadingIcon = { Text("🔥") },
                            onClick = { menuOpen = false; onOpenStreak() },
                        )
                        DropdownMenuItem(
                            text = { Text("Tomorrow's promise") },
                            leadingIcon = { Text("✍️") },
                            onClick = { menuOpen = false; onOpenPromise() },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_settings)) },
                            onClick = {
                                menuOpen = false
                                onOpenSettings()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Test wash check") },
                            onClick = {
                                menuOpen = false
                                onTestWash()
                            },
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            Box {
                // "+" turns into "×" while the menu is open; tapping outside closes the menu.
                val turn by animateFloatAsState(if (fabMenuOpen) 45f else 0f, label = "fab")
                FloatingActionButton(onClick = { fabMenuOpen = !fabMenuOpen }) {
                    Icon(
                        painterResource(R.drawable.ic_add),
                        contentDescription = if (fabMenuOpen) "Close menu" else "Add",
                        modifier = Modifier.rotate(turn),
                    )
                }
                DropdownMenu(expanded = fabMenuOpen, onDismissRequest = { fabMenuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Alarm") },
                        leadingIcon = { Text("⏰") },
                        onClick = { fabMenuOpen = false; onAdd() },
                    )
                    DropdownMenuItem(
                        text = { Text("Quick alarm") },
                        leadingIcon = { Text("⚡") },
                        onClick = { fabMenuOpen = false; showQuick = true },
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NextAlarmHeader.textFor(alarms.orEmpty(), now)?.let { text ->
                item(key = "next") {
                    // On a frosted panel so it stays readable on any sky.
                    FrostedPanel(shape = MaterialTheme.shapes.extraLarge) {
                        Text(
                            text,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                        )
                    }
                }
            }
            item(key = "goodnight") { GoodNightRow(onOpenSleep) }
            if (missing.isNotEmpty()) {
                item(key = "permissions") { PermissionsCard(missing, onAllow) }
            }
            when {
                alarms == null -> Unit
                alarms.isEmpty() -> item(key = "empty") { FrostedPanel(Modifier.fillMaxWidth()) { EmptyState() } }
                simpleList -> items(alarms, key = { it.id }) { alarm ->
                    AlarmCard(
                        alarm,
                        now,
                        onClick = { onEdit(alarm) },
                        onToggle = { onToggle(alarm, it) },
                        onAction = { onCardAction(alarm, it) },
                    )
                }
                else -> {
                    // Soap bubbles: soonest first; the next alarm is the biggest bubble.
                    val sizes = bubbleSizes(alarms, now)
                    val ordered = alarms.sortedWith(
                        compareBy<Alarm>({ !it.enabled }, { if (it.enabled) AlarmTime.nextTrigger(it, now) else null }, { it.hour * 60 + it.minute }),
                    )
                    itemsIndexed(ordered, key = { _, a -> a.id }) { index, alarm ->
                        AlarmBubble(
                            alarm = alarm,
                            index = index,
                            sizeFactor = sizes[alarm.id] ?: 0f,
                            now = now,
                            tilt = tilt,
                            onEdit = { onEdit(alarm) },
                            onToggle = { onToggle(alarm, it) },
                            onAction = { onCardAction(alarm, it) },
                        )
                    }
                }
            }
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
                        "Skipping " + AlarmTime.skippedText(context, alarm),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(top = 4.dp),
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
                    Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "Alarm options")
                }
                DropdownMenu(expanded = cardMenu, onDismissRequest = { cardMenu = false }) {
                    fun pick(action: CardAction) {
                        cardMenu = false
                        onAction(action)
                    }
                    DropdownMenuItem(text = { Text("Preview alarm") }, onClick = { pick(CardAction.Preview) })
                    if (alarm.enabled) {
                        if (skipping) {
                            DropdownMenuItem(text = { Text("Don't skip") }, onClick = { pick(CardAction.UndoSkip) })
                        } else {
                            DropdownMenuItem(text = { Text("Skip once") }, onClick = { pick(CardAction.SkipOnce) })
                        }
                    }
                    DropdownMenuItem(text = { Text("Duplicate alarm") }, onClick = { pick(CardAction.Duplicate) })
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        onClick = { pick(CardAction.Delete) },
                    )
                }
            }
        }
    }
}

enum class CardAction { Delete, Preview, SkipOnce, UndoSkip, Duplicate }

/** "Rings in 7 h 30 min" for the soonest enabled alarm, or null when none is on. */
private object NextAlarmHeader {
    fun textFor(alarms: List<Alarm>, now: ZonedDateTime): String? =
        alarms.filter { it.enabled }
            .minOfOrNull { AlarmTime.nextTrigger(it, now) }
            ?.let { AlarmTime.ringsInText(it, now) }
}

@Composable
private fun PermissionsCard(missing: List<Need>, onAllow: (Need) -> Unit) {
    FrostedPanel(
        tint = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "A few settings so your alarms always ring",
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
                    FilledTonalButton(onClick = { onAllow(need) }) { Text("Allow") }
                }
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("⏰💧", style = MaterialTheme.typography.displayMedium)
        Spacer(Modifier.height(16.dp))
        Text("No alarms yet", style = MaterialTheme.typography.titleLarge)
        Text(
            "Tap + to add one. To stop it in the morning, you'll wash your hand with soap for " +
                "${WashConfig.WASH_SECONDS_REQUIRED.toInt()} seconds. One hand is enough.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
        )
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
        title = { Text("Quick alarm") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Rings once, then deletes itself.", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickAlarm.PRESETS_MINUTES.forEach { minutes ->
                        AssistChip(onClick = { onStart(minutes) }, label = { Text("+$minutes min") })
                    }
                }
                OutlinedTextField(
                    value = custom,
                    onValueChange = { v -> custom = v.filter { it.isDigit() }.take(4) },
                    label = { Text("Custom minutes") },
                    singleLine = true,
                    isError = custom.isNotEmpty() && customMinutes == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = customMinutes != null, onClick = { customMinutes?.let(onStart) }) {
                Text("Start")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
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
                if (active) "🌙  Sleeping… tap for \"I'm up\"" else "🌙  Good night",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text("›", style = MaterialTheme.typography.titleLarge)
        }
    }
}
