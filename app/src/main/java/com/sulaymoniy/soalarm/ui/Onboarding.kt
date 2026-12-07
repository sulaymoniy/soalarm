package com.sulaymoniy.soalarm.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.AlarmTime
import com.sulaymoniy.soalarm.data.Alarm
import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.data.ChallengeStep
import com.sulaymoniy.soalarm.data.ChallengeSteps
import com.sulaymoniy.soalarm.data.Days
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ring.Challenges
import com.sulaymoniy.soalarm.ring.hasRearCamera
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.NightGradient
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.format.TextStyle

private val CAMERA_TYPES = setOf(Challenge.WASH, Challenge.SCAN, Challenge.PUSHUPS, Challenge.SQUATS, Challenge.WATER)

/**
 * First launch: welcome → optional account → pick a challenge → permissions → the first alarm. "Skip" anywhere.
 * [onFinish] gets the new alarm (null when skipped).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(onFinish: (Alarm?) -> Unit) {
    val context = LocalContext.current
    var page by rememberSaveable { mutableIntStateOf(0) }
    var type by rememberSaveable { mutableStateOf(Challenge.MATH) }
    val time = rememberTimePickerState(7, 0, android.text.format.DateFormat.is24HourFormat(context))
    var days by rememberSaveable { mutableIntStateOf(Days.EVERY_DAY) }
    BackHandler(enabled = page > 0) { page-- }
    // First the "Why SoAlarm" story, then the steps.
    var storyDone by rememberSaveable { mutableStateOf(false) }
    if (!storyDone) {
        WhyStory(onboarding = true) {
            Prefs.get(context).storySeen = true
            storyDone = true
        }
        return
    }
    LaunchedEffect(Unit) { com.sulaymoniy.soalarm.account.Account.listen() }
    val signedIn by com.sulaymoniy.soalarm.account.Account.user.collectAsState()

    fun finish() {
        val prefs = Prefs.get(context)
        val step = ChallengeStep(type, ChallengeSteps.defaultAmount(type))
        onFinish(
            Alarm(
                hour = time.hour,
                minute = time.minute,
                days = days,
                // Free plan: a new alarm starts without the Pro defaults (they would not ring anyway).
                soundUri = com.sulaymoniy.soalarm.pro.ProFeatures.soundFor(prefs.defaultSoundUri, com.sulaymoniy.soalarm.pro.ProStatus.isPro(context)),
                volume = prefs.defaultVolume,
                snoozeMaxCount = prefs.defaultSnoozeMax,
                gentleWakeSeconds = prefs.defaultGentle,
                smartWakeMinutes = com.sulaymoniy.soalarm.pro.ProFeatures.minutesFor(prefs.defaultSmartWake, com.sulaymoniy.soalarm.pro.ProStatus.isPro(context)),
                challenges = ChallengeSteps.encode(listOf(step)),
                challengeType = type,
            ),
        )
    }

    Box(Modifier.fillMaxSize().background(NightGradient)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { (page + 1) / 5f },
                    color = FirstLight,
                    trackColor = DividerNavy,
                    modifier = Modifier.weight(1f).height(6.dp),
                )
                TextButton(onClick = { onFinish(null) }) { Text(str(R.string.onb_skip), color = TextSoft) }
            }
            AnimatedContent(
                targetState = page,
                transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(200)) },
                label = "onboarding",
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { p ->
                when (p) {
                    0 -> Welcome()
                    1 -> AccountPage()
                    2 -> PickChallenge(type) { type = it }
                    3 -> PermissionsPage(type)
                    else -> FirstAlarm(time, days) { days = it }
                }
            }
            Button(
                onClick = { if (page < 4) page++ else finish() },
                modifier = Modifier.fillMaxWidth().height(58.dp),
            ) {
                val label = when {
                    page == 1 && signedIn == null -> R.string.acc_continue_without
                    page < 4 -> R.string.wind_down_next
                    else -> R.string.done
                }
                Text(str(label), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun Welcome() {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
        Bubo(BuboMood.HAPPY, 180.dp)
        Text(str(R.string.app_name), color = TextMain, fontSize = 40.sp, fontWeight = FontWeight.Bold)
        Text(str(R.string.onb_tagline), color = TextSoft, fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 12.dp))
    }
}

/** Optional: "Sign in to back up your progress" or carry on without an account. */
@Composable
private fun AccountPage() {
    val user by com.sulaymoniy.soalarm.account.Account.user.collectAsState()
    var sheet by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
        Bubo(BuboMood.HAPPY, 140.dp)
        Text(str(R.string.acc_pitch_title), color = TextMain, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(str(R.string.acc_pitch_body), color = TextSoft, textAlign = TextAlign.Center)
        val u = user
        if (u != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(u, 36.dp)
                Text("  " + str(R.string.acc_signed_in_as, u.name ?: u.email.orEmpty()) + " ✓", color = FirstLight, fontWeight = FontWeight.SemiBold)
            }
        } else {
            OutlinedButton(onClick = { sheet = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(str(R.string.acc_sign_in), fontSize = 17.sp) }
        }
    }
    if (sheet) SignInSheet { sheet = false }
    RestoreOffer(user)
}

@Composable
private fun PickChallenge(selected: String, onPick: (String) -> Unit) {
    val context = LocalContext.current
    val rear = remember { hasRearCamera(context) }
    val types = remember {
        (listOf(Challenge.MATH, Challenge.WASH, Challenge.SCAN) + Challenges.NEW.filterNot { it.hiddenOn(context) }.map { it.type })
            .filter { rear || it !in CAMERA_TYPES }
            // Free plan: the first alarm offers only free challenges (no paywall on day one).
            .filterNot { com.sulaymoniy.soalarm.pro.ProFeatures.challengeLocked(it, com.sulaymoniy.soalarm.pro.ProStatus.isPro(context)) }
    }
    Column(Modifier.fillMaxSize().padding(top = 16.dp)) {
        Text(str(R.string.onb_pick_title), color = TextMain, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(str(R.string.onb_pick_hint), color = TextSoft, modifier = Modifier.padding(top = 4.dp))
        // Said once, here: there is always a way out.
        Text(str(R.string.onb_never_stuck), color = TextSoft, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(types) { t ->
                val on = t == selected
                Surface(
                    onClick = { onPick(t) },
                    shape = RoundedCornerShape(16.dp),
                    color = CardNavy,
                    border = BorderStroke(if (on) 2.dp else 1.dp, if (on) FirstLight else DividerNavy),
                    modifier = Modifier.fillMaxWidth().aspectRatio(0.7f).semantics { contentDescription = ChallengeSteps.title(t) + ", " + demoCaption(t) + if (on) ", ✓" else "" },
                ) {
                    Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ChallengeDemo(t, 96.dp, caption = false)
                        Text(ChallengeSteps.title(t), color = if (on) FirstLight else TextMain, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(demoCaption(t), color = TextSoft, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** One card per permission, with a plain reason and its own Allow button (✓ when given). */
@Composable
private fun PermissionsPage(type: String) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val missing = remember(refresh) { Permissions.missing(context) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val needs = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Need.Notifications to str(R.string.onb_perm_notif))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(Need.ExactAlarms to str(R.string.onb_perm_exact))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) add(Need.FullScreen to str(R.string.onb_perm_full))
        if (type in CAMERA_TYPES) add(Need.Camera to str(R.string.onb_perm_camera))
        add(Need.Battery to str(R.string.onb_perm_battery))
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(str(R.string.onb_perm_title), color = TextMain, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        needs.forEach { (need, why) ->
            val ok = need !in missing
            Row(
                Modifier.fillMaxWidth().background(CardNavy, RoundedCornerShape(16.dp)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(need.title, color = TextMain, fontWeight = FontWeight.SemiBold)
                    Text(why, color = TextSoft, fontSize = 14.sp)
                }
                if (ok) {
                    Text("✓", color = FirstLight, fontSize = 24.sp, modifier = Modifier.padding(horizontal = 12.dp))
                } else {
                    OutlinedButton(onClick = {
                        when (need) {
                            Need.Notifications -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                            Need.Camera -> ask.launch(Manifest.permission.CAMERA)
                            else -> Permissions.settingsIntent(context, need)?.let { runCatching { context.startActivity(it) } }
                        }
                    }) { Text(str(R.string.allow), maxLines = 1) }
                }
            }
        }
        // The chosen challenge's own permissions (steps, microphone, location), asked now so the
        // first alarm rings with it instead of the math fallback.
        val kind = remember(type) { Challenges.byType(type) }
        val kindMissing = remember(refresh, type) { kind?.missingPermissions(context).orEmpty() }
        val askKind = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
        if (kind != null && kind.permissions.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().background(CardNavy, RoundedCornerShape(16.dp)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(kind.title, color = TextMain, fontWeight = FontWeight.SemiBold)
                    Text(str(R.string.onb_perm_challenge), color = TextSoft, fontSize = 14.sp)
                }
                if (kindMissing.isEmpty()) {
                    Text("✓", color = FirstLight, fontSize = 24.sp, modifier = Modifier.padding(horizontal = 12.dp))
                } else {
                    OutlinedButton(onClick = { askKind.launch(kindMissing.toTypedArray()) }) { Text(str(R.string.allow), maxLines = 1) }
                }
            }
        }
        if (needs.any { it.first in missing }) Text(str(R.string.onb_perm_warning), color = TextSoft, fontSize = 13.sp)
        // Optional: the power-off protection, with the same visual guide as in Settings.
        if (com.sulaymoniy.soalarm.Features.PROTECTIONS) {
        var guide by remember { mutableStateOf(false) }
        val powerOn = remember(refresh) { com.sulaymoniy.soalarm.settings.Protection.isPowerGuardServiceEnabled(context) }
        Row(
            Modifier.fillMaxWidth().background(CardNavy, RoundedCornerShape(16.dp)).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(str(R.string.prevent_power_off), color = TextMain, fontWeight = FontWeight.SemiBold)
                Text(str(R.string.pg_optional), color = TextSoft, fontSize = 14.sp)
            }
            if (powerOn) {
                Text("✓", color = FirstLight, fontSize = 24.sp, modifier = Modifier.padding(horizontal = 12.dp))
            } else {
                OutlinedButton(onClick = { guide = true }) { Text(str(R.string.pg_set_up), maxLines = 1) }
            }
        }
        if (guide) PowerOffScreen { guide = false; refresh++ }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FirstAlarm(time: androidx.compose.material3.TimePickerState, days: Int, onDays: (Int) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(str(R.string.onb_alarm_title), color = TextMain, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
        TimeHeader(
            hour = time.hour,
            minute = time.minute,
            ringsIn = AlarmTime.ringsInText(AlarmTime.nextTrigger(Alarm(hour = time.hour, minute = time.minute, days = days))),
            onChange = { h, m -> time.hour = h; time.minute = m },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Days.ORDER.forEach { day: DayOfWeek ->
                val on = Days.has(days, day)
                Surface(
                    onClick = { onDays(Days.toggle(days, day)) },
                    shape = CircleShape,
                    color = if (on) FirstLight else CardNavy,
                    contentColor = if (on) Color(0xFF2A1708) else TextMain,
                    modifier = Modifier.size(40.dp).semantics { contentDescription = day.getDisplayName(TextStyle.FULL, locale) },
                ) { Box(contentAlignment = Alignment.Center) { Text(day.getDisplayName(TextStyle.NARROW, locale), fontWeight = FontWeight.SemiBold) } }
            }
        }
    }
}

/** A short "You're all set!" with a cheering Bubo, after onboarding. */
@Composable
fun AllSetCelebration(onDone: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(1_800)
        onDone()
    }
    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(NightGradient),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Bubo(BuboMood.CHEERING, 180.dp)
            Spacer(Modifier.height(12.dp))
            Text(str(R.string.onb_all_set), color = TextMain, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }
    }
}
