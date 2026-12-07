package com.sulaymoniy.soalarm.ring

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.sulaymoniy.soalarm.ui.DemoKind
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.sulaymoniy.soalarm.MainActivity
import com.sulaymoniy.soalarm.alarm.AlarmService
import com.sulaymoniy.soalarm.run.RunService
import com.sulaymoniy.soalarm.alarm.ChallengeAudio
import com.sulaymoniy.soalarm.alarm.PromiseStore
import com.sulaymoniy.soalarm.alarm.RingExtras
import com.sulaymoniy.soalarm.alarm.RingSession
import com.sulaymoniy.soalarm.alarm.RingState
import com.sulaymoniy.soalarm.alarm.StreakResult
import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.ui.theme.FrostedPanel
import com.sulaymoniy.soalarm.ui.theme.rememberHaptics
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.ui.theme.SoAlarmTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Full-screen alarm screen. Shows over the lock screen and turns the screen on.
 * First the alarm card (time, label, promise, "Roger that!", snooze); "Roger that!" starts
 * the alarm's challenge, and only passing it stops the alarm. A preview looks the same
 * plus an "Exit preview" bar that works at any moment.
 */
class AlarmRingActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.sulaymoniy.soalarm.i18n.L.wrap(newBase))
    }


    private var passed = false
    private var ringId = -1L
    private var extras = RingExtras()

    override fun onCreate(savedInstanceState: Bundle?) {
        showOverLockScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        if (!RingState.resumeIfInterrupted(this)) {
            // Opened from an old notification after the alarm was already stopped.
            finish()
            return
        }
        ringId = RingState.current(this) ?: -1L
        extras = RingExtras.load(this, ringId).let {
            // Free plan: a Pro wallpaper realm shows the plain background.
            it.copy(wallpaperType = com.sulaymoniy.soalarm.pro.ProFeatures.wallpaperFor(it.wallpaperType, com.sulaymoniy.soalarm.pro.ProStatus.isPro(this)))
        }

        // If the ring is stopped some other way (snooze, exit preview), close this screen too.
        // If another alarm starts ringing (it went off during this one), show its screen instead.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                RingState.ringingId.drop(1).collect {
                    when {
                        it == null && !passed -> finish()
                        it != null && it != ringId -> showNewAlarm()
                    }
                }
            }
        }

        setContent {
            SoAlarmTheme {
                RingScreen(
                    alarmExtras = extras,
                    snoozesLeft = RingSession.snoozesLeft(this, ringId, extras),
                    promise = PromiseStore.today(this),
                    onChallengeStart = {
                        if (!extras.preview) RingSession.markChallengeStarted(this)
                    },
                    onPassed = ::onPassed,
                    onSnooze = ::onSnooze,
                    onExitPreview = ::exitPreview,
                )
            }
        }
    }

    /** Stops the alarm. For a real alarm, logs the wake-up and returns the streak (else null). */
    private fun onPassed(): StreakResult? {
        passed = true
        val streak = if (extras.preview) null else RingSession.finish(this, ringId)
        AlarmService.stop(this)
        return streak
    }

    private fun onSnooze() {
        if (extras.preview) {
            Toast.makeText(this, str(R.string.preview_snooze_isn_t_used), Toast.LENGTH_SHORT).show()
            return
        }
        if (RingSession.snooze(this)) {
            Toast.makeText(this, str(R.string.snoozed_for_x_min, extras.snoozeMinutes), Toast.LENGTH_SHORT).show()
            passed = true
            finish()
        }
    }

    private fun exitPreview() {
        passed = true
        AlarmService.stop(this)
        finish()
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onResume() {
        super.onResume()
        AlarmService.onRingScreenShown(this, true)
        resumedNow = true
        reportHere()
    }

    override fun onPause() {
        resumedNow = false
        reportHere()
        super.onPause()
    }

    /** Losing focus while resumed = something system-level is over the screen (the shade). */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        focusedNow = hasFocus
        reportHere()
    }

    private var resumedNow = false
    private var focusedNow = false

    /** Tells the leash whether the user is on this screen (see RingLeash). */
    private fun reportHere() {
        if (!passed) com.sulaymoniy.soalarm.alarm.RingLeash.setHere(resumedNow && focusedNow)
    }

    // onStop, not onPause: a permission dialog over the screen still counts as open.
    override fun onStop() {
        AlarmService.onRingScreenShown(this, false)
        super.onStop()
    }

    /** Opened again for a different alarm (one that waited for this ring): show that one. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val now = RingState.current(this)
        if (now != null && now != ringId) showNewAlarm()
    }

    /**
     * A fresh screen for the alarm that rings now. recreate() would restore this alarm's saved
     * state (Done, its step), so the next alarm's screen would say "Good morning" and close.
     * finish() first: this is singleTask, so a still-running instance would get the intent back.
     */
    private fun showNewAlarm() {
        if (isFinishing) return
        finish()
        startActivity(intent(this))
    }

    /** Volume keys do nothing while a real alarm rings (previews can be turned down). */
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if (!extras.preview && keyCode in VOLUME_KEYS) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if (!extras.preview && keyCode in VOLUME_KEYS) return true
        return super.onKeyUp(keyCode, event)
    }

    /** After the alarm is stopped, unlock (if needed) so the user lands on their phone. */
    fun finishAfterSuccess() {
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard.isKeyguardLocked && !extras.preview) {
            keyguard.requestDismissKeyguard(this, null)
        }
        finish()
    }

    companion object {
        private val VOLUME_KEYS = setOf(
            android.view.KeyEvent.KEYCODE_VOLUME_UP,
            android.view.KeyEvent.KEYCODE_VOLUME_DOWN,
            android.view.KeyEvent.KEYCODE_VOLUME_MUTE,
        )

        fun intent(context: Context): Intent =
            Intent(context, AlarmRingActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }
}

private enum class RingMode { Intro, Demo, Camera, Math, HardMath, AlarmMath, Scan, ScanFallback, Kind, CantDoMath, Done }

/** The navy of the "Roger that!" button. */
private val Navy = com.sulaymoniy.soalarm.ui.theme.RogerNavy
private val RogerPeach = com.sulaymoniy.soalarm.ui.theme.FirstLight
private val RogerText = Color(0xFF14213D)

/**
 * Text on the ringing screen grows with the user's font size only up to 1.3×: bigger would
 * clip the clock and the buttons, and these are already large.
 */
@Composable
private fun cappedSp(base: Float, maxScale: Float = 1.3f): androidx.compose.ui.unit.TextUnit {
    // Through dp, so Android 14's non-linear font scaling (big text grows less) is undone exactly.
    val density = androidx.compose.ui.platform.LocalDensity.current
    return with(density) { (base * minOf(density.fontScale, maxScale)).dp.toSp() }
}

@Composable
private fun RingScreen(
    alarmExtras: RingExtras,
    snoozesLeft: Int,
    promise: String?,
    onChallengeStart: () -> Unit,
    onPassed: () -> StreakResult?,
    onSnooze: () -> Unit,
    onExitPreview: () -> Unit,
) {
    val activity = androidx.activity.compose.LocalActivity.current as AlarmRingActivity
    val cameraAllowed = ContextCompat.checkSelfPermission(
        activity, Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED

    val wallpaper: (@Composable () -> Unit)? = if (alarmExtras.wallpaperType == Wallpapers.NONE) null else {
        { Wallpaper(alarmExtras.wallpaperType, alarmExtras.wallpaperId, alarmExtras.wallpaperUri) }
    }

    // The alarm's challenges run in order; the alarm stops after the last one.
    // After a crash during this ring, only math (whatever crashed isn't tried again).
    val steps = remember { com.sulaymoniy.soalarm.alarm.RingGuard.steps(activity, alarmExtras) }
    // A reopened ring screen continues at the step the notification shows ("2 of 3").
    var stepIndex by rememberSaveable {
        mutableIntStateOf(RingState.step(activity).takeIf { it in steps.indices } ?: 0)
    }
    val extras = alarmExtras.forStep(steps[stepIndex.coerceIn(0, steps.size - 1)])
    var mode by rememberSaveable { mutableStateOf(RingMode.Intro) }
    var mathReason by rememberSaveable { mutableStateOf<String?>(null) }
    var streak by remember { mutableStateOf<StreakResult?>(null) }
    var keepGoingAsk by rememberSaveable { mutableStateOf(true) }
    // The challenge waiting behind its demo, whether the demo was shown this time, and the "?" overlay.
    var pendingMode by rememberSaveable { mutableStateOf(RingMode.Intro) }
    var demoShown by rememberSaveable { mutableStateOf(false) }
    var helpOpen by remember { mutableStateOf(false) }

    // No way back out of the alarm screen.
    BackHandler(enabled = true) {}

    // "Roger that" grace timer: when a silent break runs out, the alarm rings again and the
    // ringing screen comes back (the step reached so far is kept).
    val grace by com.sulaymoniy.soalarm.alarm.RingFlow.state.collectAsState()
    LaunchedEffect(grace.phase, grace.timeouts) {
        if (grace.phase == com.sulaymoniy.soalarm.alarm.RingPhase.RINGING && mode != RingMode.Intro && mode != RingMode.Done) {
            helpOpen = false
            mode = RingMode.Intro
        }
    }

    val haptics = rememberHaptics()

    /** The challenge's own screen; first its demo (the first 3 times for each type). */
    fun begin(target: RingMode, type: String) {
        val primary = target == RingMode.Kind || target == RingMode.Camera || target == RingMode.Scan || target == RingMode.AlarmMath
        if (primary && DemoSeen.autoShow(activity, type)) {
            // Previews from the editor don't use up the first 3 times.
            if (!extras.preview) DemoSeen.bump(activity, type)
            demoShown = true
            pendingMode = target
            mode = RingMode.Demo
        } else {
            demoShown = false
            mode = target
        }
    }

    fun startChallenge(extras: RingExtras) {
        // One attempt per step; "Roger that" breaks and a recreated screen continue it.
        com.sulaymoniy.soalarm.stats.Attempts.begin(
            activity, extras.challenge,
            if (extras.preview) com.sulaymoniy.soalarm.stats.Attempts.Source.PREVIEW else com.sulaymoniy.soalarm.stats.Attempts.Source.RING,
            "${RingState.current(activity)}-$stepIndex",
        )
        val kind = Challenges.byType(extras.challenge)
        if (kind != null) {
            // Permissions were asked for in the editor; if they're missing now, go straight to math.
            val problem = kind.unavailableReason(activity)
                ?: if (kind.missingPermissions(activity).isNotEmpty()) str(R.string.permission_for_x_is_off, kind.title) else null
            if (problem == null) {
                begin(RingMode.Kind, extras.challenge)
            } else {
                mathReason = str(R.string.x_solve_math_instead, problem)
                begin(RingMode.CantDoMath, extras.challenge)
            }
            return
        }
        begin(
            when {
                extras.challenge == Challenge.MATH -> RingMode.AlarmMath
                extras.challenge == Challenge.SCAN -> RingMode.Scan
                cameraAllowed -> RingMode.Camera
                else -> {
                    mathReason = str(R.string.camera_access_is_off_so_solve)
                    RingMode.Math
                }
            },
            extras.challenge,
        )
    }

    // One challenge done: the next one, or the alarm stops after the last.
    // Counts once per step: some challenges (stairs, run) call onPassed again while their screen
    // is still shown during the crossfade, which would stop the alarm and log the wake twice.
    var passedStep by rememberSaveable { mutableIntStateOf(-1) }
    var usedFallback by rememberSaveable { mutableStateOf(false) }
    fun passStep(at: Int) {
        if (mode == RingMode.Done || at != stepIndex || at <= passedStep) return
        passedStep = at
        // Finished on one of the fallback screens (math instead of the challenge) or the challenge itself.
        val fallback = mode == RingMode.Math || mode == RingMode.HardMath || mode == RingMode.ScanFallback || mode == RingMode.CantDoMath
        if (fallback) usedFallback = true
        com.sulaymoniy.soalarm.stats.Attempts.finish(activity, if (fallback) com.sulaymoniy.soalarm.stats.Attempts.Outcome.FALLBACK else com.sulaymoniy.soalarm.stats.Attempts.Outcome.PASSED)
        if (stepIndex < steps.size - 1) {
            haptics.bloop()
            stepIndex++
            // The notification shows the next challenge ("Do 10 push-ups · 2 of 2").
            RingState.setStep(activity, stepIndex)
            RingState.current(activity)?.let { AlarmService.start(activity, it, RingState.soundUri(activity), RingState.label(activity)) }
            startChallenge(alarmExtras.forStep(steps[stepIndex]))
        } else {
            haptics.success()
            val safe = com.sulaymoniy.soalarm.alarm.RingGuard.safeMode(activity)
            streak = onPassed()
            // A good moment for Google Play's rating card later (a clean 3- or 7-morning streak).
            streak?.takeIf { it.counted }?.let {
                com.sulaymoniy.soalarm.stats.ReviewPrompt.noteMorning(activity, it.current, clean = !usedFallback && !safe)
            }
            mode = RingMode.Done
        }
    }

    @Composable
    fun RingContent(m: RingMode) {
        // The step this screen belongs to, so a late call from an old screen is ignored.
        val at = stepIndex
        val pass: () -> Unit = { passStep(at) }
        when (m) {

                RingMode.Intro -> RingIntro(
                    extras = extras,
                    promise = promise,
                    snoozesLeft = snoozesLeft,
                    notice = if (com.sulaymoniy.soalarm.alarm.RingFlow.noMoreBreaks()) str(R.string.grace_no_more_breaks) else null,
                    onRoger = {
                        com.sulaymoniy.soalarm.alarm.RingFlow.roger(activity)
                        onChallengeStart()
                        startChallenge(extras)
                    },
                    onSnooze = onSnooze,
                )
                RingMode.Demo -> ChallengeDemoIntro(extras.challenge, steps[stepIndex.coerceIn(0, steps.size - 1)].amount) {
                    com.sulaymoniy.soalarm.alarm.RingFlow.activity()
                    mode = pendingMode
                }
                RingMode.Camera -> HandWashScreen(
                    onPassed = pass,
                    onCameraFailed = { reason ->
                        mathReason = reason
                        mode = RingMode.Math
                    },
                    onCantWash = { mode = RingMode.HardMath },
                )
                RingMode.Math -> MathChallengeScreen(reason = mathReason, onSolved = pass)
                RingMode.HardMath -> MathChallengeScreen(
                    reason = str(R.string.no_sink_nearby_solve_x_harder, WashConfig.MANUAL_FALLBACK_PROBLEMS),
                    onSolved = pass,
                    problems = WashConfig.MANUAL_FALLBACK_PROBLEMS,
                    hard = true,
                    onBack = { mode = RingMode.Camera },
                )
                RingMode.AlarmMath -> MathChallengeScreen(
                    reason = null,
                    onSolved = pass,
                    problems = extras.mathCount.coerceIn(MathGenerator.MIN_COUNT, MathGenerator.MAX_COUNT),
                    level = MathLevel.of(extras.mathLevel),
                )
                RingMode.Scan -> ScanChallengeScreen(
                    expected = extras.scanCodeValue.orEmpty(),
                    onPassed = pass,
                    onFallback = { mode = RingMode.ScanFallback },
                )
                RingMode.ScanFallback -> MathChallengeScreen(
                    reason = str(R.string.couldn_t_find_the_code_solve),
                    onSolved = pass,
                    problems = extras.mathCount.coerceIn(MathGenerator.MIN_COUNT, MathGenerator.MAX_COUNT),
                    level = MathLevel.HARD,
                )
                RingMode.Kind -> Challenges.byType(extras.challenge)?.Screen(
                    extras = extras,
                    testMode = false,
                    onPassed = pass,
                    onCantDo = {
                        mathReason = str(R.string.can_t_do_it_right_now)
                        mode = RingMode.CantDoMath
                    },
                )
                RingMode.CantDoMath -> MathChallengeScreen(
                    reason = mathReason,
                    onSolved = pass,
                    problems = extras.mathCount.coerceIn(MathGenerator.MIN_COUNT, MathGenerator.MAX_COUNT),
                    level = MathLevel.HARD,
                )
                RingMode.Done -> if (keepGoingAsk && steps.any { it.type == Challenge.RUN_START } && !extras.preview) {
                    KeepGoing(
                        onStartRun = {
                            // GPS is already warm from the 50 m check: start the run service now.
                            RunService.warmUp(activity)
                            activity.startActivity(
                                Intent(activity, MainActivity::class.java)
                                    .putExtra(RunService.EXTRA_OPEN_RUN, true)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                            activity.finishAfterSuccess()
                        },
                        onDone = { keepGoingAsk = false },
                    )
                } else streak?.takeIf { it.counted }?.let { result ->
                    // Only the first real alarm of the day celebrates; later ones and previews get good morning.
                    StreakCelebration(result = result, promise = promise, onClose = { activity.finishAfterSuccess() })
                } ?: GoodMorning(
                    streak = 0,
                    promise = promise,
                    onFinished = { activity.finishAfterSuccess() },
                    background = wallpaper,
                )
        }
    }

    // During a challenge the system bars stay hidden (immersive); they come back afterwards.
    val inChallenge = mode != RingMode.Intro && mode != RingMode.Done
    LaunchedEffect(inChallenge) {
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        if (inChallenge) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(ChallengeBackground)
    ) {
        // The grace countdown gets its own strip above the challenge (never over its title).
        if (inChallenge) {
            // Which challenge the idle tip is about: the fallback screens are math.
            val tipType = when (mode) {
                RingMode.Camera -> Challenge.WASH
                RingMode.Scan -> Challenge.SCAN
                RingMode.Kind -> extras.challenge
                RingMode.Math, RingMode.HardMath, RingMode.AlarmMath, RingMode.ScanFallback, RingMode.CantDoMath -> Challenge.MATH
                else -> null
            }
            GraceBar(tipType, stepIndex, steps.size)
        }
        // "Roger that!" fades the wallpaper, clock and snooze out (~200 ms); the challenge then
        // owns the whole screen on a plain dark background.
        Crossfade(targetState = mode, animationSpec = tween(200), modifier = Modifier.weight(1f).fillMaxWidth(), label = "ring") { shown ->
          if (shown == RingMode.Intro || shown == RingMode.Done) {
            RingContent(shown)
          } else {
            // A fresh screen for every challenge in the list.
            ChallengeTheme {
                Box(Modifier.fillMaxSize()) {
                    // After the first 3 times the demo isn't shown before the challenge; "?" opens it.
                    // It gets its own slim row above the challenge, so it never covers a title
                    // (long titles and the largest font size included).
                    val primary = shown == RingMode.Kind || shown == RingMode.Camera || shown == RingMode.Scan || shown == RingMode.AlarmMath
                    Column(Modifier.fillMaxSize()) {
                        if (primary && !demoShown && DemoKind.of(extras.challenge) != null) {
                            DemoHelpButton({ helpOpen = true })
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) { key(stepIndex) { RingContent(shown) } }
                    }
                    if (helpOpen && shown != RingMode.Demo) {
                        DemoHelpOverlay(extras.challenge, steps[stepIndex.coerceIn(0, steps.size - 1)].amount) { helpOpen = false }
                    }
                }
            }
          }
        }
        if (extras.preview) PreviewBar(onExit = onExitPreview)
    }
}


/**
 * The thin countdown at the top of a challenge: how long until the alarm rings again (break), or
 * until it's back to full volume (no more breaks). Activity in the challenge refills it.
 */
@Composable
private fun GraceBar(tipType: String?, step: Int, of: Int, modifier: Modifier = Modifier) {
    val grace by com.sulaymoniy.soalarm.alarm.RingFlow.state.collectAsState()
    if (grace.phase == com.sulaymoniy.soalarm.alarm.RingPhase.RINGING) return
    val left by androidx.compose.runtime.produceState(com.sulaymoniy.soalarm.alarm.RingFlow.remaining(), grace) {
        while (true) {
            value = com.sulaymoniy.soalarm.alarm.RingFlow.remaining()
            kotlinx.coroutines.delay(100)
        }
    }
    // One strip of FIXED height (fits landscape screens like push-ups): "2 of 3", the bar, then the
    // message. After ~10 s without any progress the message becomes a help line for this
    // challenge, in the same space: the challenge below must never move (a keypad that jumps
    // under a finger makes taps land on the wrong key).
    val idle = left <= 1f - IDLE_TIP_MS.toFloat() / com.sulaymoniy.soalarm.alarm.Grace.WINDOW_MS
    val tip = tipType?.let(::idleTip)?.takeIf { idle }
    Column(modifier.fillMaxWidth().background(ChallengeBackground).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 4.dp)) {
    // Three lines of the strip's text at the user's font size (capped), plus a little air.
    val lineSp = cappedSp(16f)
    val stripHeight = with(androidx.compose.ui.platform.LocalDensity.current) { lineSp.toDp() * 3 + 6.dp }
    Row(Modifier.height(stripHeight), verticalAlignment = Alignment.CenterVertically) {
        if (of > 1) {
            Text(
                str(R.string.challenge_x_of_y, step + 1, of), color = Color(0xFFF2B48C), fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(end = 10.dp),
            )
        }
        Box(Modifier.weight(if (tip != null) 0.5f else 1f).height(4.dp).background(Color.White.copy(alpha = 0.15f), RoundedCornerShape(2.dp))) {
            Box(Modifier.fillMaxWidth(left).height(4.dp).background(Color(0xFFF2B48C), RoundedCornerShape(2.dp)))
        }
        Text(
            if (tip != null) "💡 " + str(tip)
            else str(if (grace.phase == com.sulaymoniy.soalarm.alarm.RingPhase.QUIET) R.string.grace_no_more_breaks else R.string.grace_keep_going),
            color = if (tip != null) Color.White else Color.White.copy(alpha = 0.8f),
            fontSize = cappedSp(if (tip != null) 13f else 12f), lineHeight = lineSp,
            maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 10.dp).weight(if (tip != null) 2.5f else 1.4f),
        )
    }
    }
}


/** How long without progress before the help line shows. */
private const val IDLE_TIP_MS = 10_000L

/** The help line for a challenge when nothing has happened for a while. */
private fun idleTip(type: String): Int? = when (type) {
    Challenge.WASH -> R.string.tip_idle_wash
    Challenge.PUSHUPS -> R.string.tip_idle_pushups
    Challenge.SQUATS -> R.string.tip_idle_squats
    Challenge.STAIRS -> R.string.tip_idle_stairs
    Challenge.SCAN -> R.string.tip_idle_scan
    Challenge.PROMISE -> R.string.tip_idle_promise
    Challenge.RUN_START -> R.string.tip_idle_run
    Challenge.MATH -> R.string.tip_idle_math
    Challenge.WATER -> R.string.tip_idle_water
    else -> null
}

/** Date, big clock, label, promise, "Roger that!" and snooze, over the wallpaper. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun RingIntro(
    extras: RingExtras,
    promise: String?,
    snoozesLeft: Int,
    onRoger: () -> Unit,
    onSnooze: () -> Unit,
    /** Shown above "Roger that!" (no more breaks left). */
    notice: String? = null,
) {
    Box(Modifier.fillMaxSize()) {
        // Wallpaper (or the default gradient), with a dark scrim so the text stays readable.
        // The design's caption isn't drawn at the top (it collided with the date); it goes under the time.
        Wallpaper(extras.wallpaperType, extras.wallpaperId, extras.wallpaperUri, caption = false)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
        Column(
            Modifier
                .fillMaxSize()
                // Insets that don't change when the system bars show or hide (the lock screen and
                // the challenge's immersive mode toggle them), so nothing here jumps.
                .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout))
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(40.dp))
            // Only the clock ticks; the label, promise and wallpaper don't recompose with it.
            RingClock()
            AlarmTitle(listOf(extras.emoji, extras.label).filter { it.isNotBlank() }.joinToString("  "))
            wallpaperCaption(extras.wallpaperType, extras.wallpaperId)?.let { caption ->
                Text(
                    caption.uppercase(),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 3.sp,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (promise != null) {
                FrostedPanel(
                    tint = Color(0xFF0E1116),
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(str(R.string.today_s_promise), color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
                        Text(promise, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            notice?.let {
                Text(
                    it, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                )
            }
            // Half-asleep eyes: "Roger that!" is the brightest thing on the screen (peach, dark
            // text, 80 dp tall), and Snooze sits well apart so it can't be hit by mistake.
            Button(
                onClick = onRoger,
                colors = ButtonDefaults.buttonColors(containerColor = RogerPeach, contentColor = RogerText),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
            ) {
                Text(str(R.string.roger_that), fontSize = cappedSp(26f), fontWeight = FontWeight.Bold, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            if (snoozesLeft > 0) {
                OutlinedButton(
                    onClick = onSnooze,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp).heightIn(min = 56.dp),
                ) {
                    Text(str(R.string.x_snooze, circled(snoozesLeft)), fontSize = cappedSp(18f), fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
            EmergencyCallButton()
        }
    }
}

/**
 * Prevent power-off closes the power menu (which on some phones holds "Emergency call"), and
 * Keep on screen brings this screen back over everything else. So while either is on, the ring
 * screen offers the emergency dialer itself: an alarm never stands between anyone and an
 * emergency call.
 */
@Composable
private fun EmergencyCallButton() {
    val context = LocalContext.current
    // Shown whenever something keeps the user on this screen: Prevent power-off or Keep on screen.
    val guardOn = remember {
        (com.sulaymoniy.soalarm.Features.POWER_GUARD && com.sulaymoniy.soalarm.settings.Protection.isPowerGuardServiceEnabled(context)) ||
            com.sulaymoniy.soalarm.alarm.RingLeash.enabled(context)
    }
    if (!guardOn) return
    androidx.compose.material3.TextButton(
        onClick = {
            val emergency = android.content.Intent("com.android.phone.EmergencyDialer.DIAL")
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            val dial = android.content.Intent(android.content.Intent.ACTION_DIAL)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            // The leash lets go while the dialer is up (and for the whole call after that).
            com.sulaymoniy.soalarm.alarm.RingLeash.allowAway(com.sulaymoniy.soalarm.alarm.RingLeash.EMERGENCY_MS)
            runCatching { context.startActivity(emergency) }.onFailure { runCatching { context.startActivity(dial) } }
        },
        modifier = Modifier.padding(top = 12.dp),
    ) {
        Text("📞  " + str(R.string.emergency_call), color = Color.White.copy(alpha = 0.85f), fontSize = cappedSp(15f))
    }
}

/**
 * Date and time in fixed-height slots with tabular digits, updated only when the minute
 * changes, so their size never shifts what's below.
 */
@Composable
private fun RingClock() {
    val context = LocalContext.current
    val timePattern = remember { DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm", Locale.getDefault()) }
    val datePattern = remember { DateTimeFormatter.ofPattern("MMMM d EEE", Locale.getDefault()) }
    val texts by produceState(LocalDateTime.now().let { it.format(datePattern) to it.format(timePattern) }) {
        while (true) {
            // Same strings within a minute: no state change, no recomposition.
            value = LocalDateTime.now().let { it.format(datePattern) to it.format(timePattern) }
            delay(1000)
        }
    }
    val steady = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false), fontFeatureSettings = "tnum")
    Box(Modifier.height(28.dp), contentAlignment = Alignment.Center) {
        Text(texts.first, color = Color.White.copy(alpha = 0.9f), fontSize = cappedSp(20f, 1f), fontWeight = FontWeight.Medium, maxLines = 1, style = steady)
    }
    // The time is always sharp, big and white: no blur, no overlay.
    Box(Modifier.height(112.dp), contentAlignment = Alignment.Center) {
        Text(texts.second, color = Color.White, fontSize = cappedSp(96f, 1f), fontWeight = FontWeight.Bold, lineHeight = cappedSp(100f, 1f), maxLines = 1, style = steady)
    }
}

/**
 * The alarm label (with its emoji) in a stable slot: room for two lines whatever the text,
 * a fixed line height (emoji fonts can't change it) and a fade-in only on first show.
 */
@Composable
private fun AlarmTitle(title: String) {
    if (title.isEmpty()) return
    val shown = remember { MutableTransitionState(false).apply { targetState = true } }
    Box(Modifier.padding(top = 8.dp).height(72.dp).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(visibleState = shown, enter = fadeIn(tween(300)), exit = ExitTransition.None) {
            Text(
                title,
                color = Color.White,
                fontSize = cappedSp(26f, 1f),
                lineHeight = cappedSp(34f, 1f),
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                ),
            )
        }
    }
}

/** After "Step outside": offer to keep going as a run. */
@Composable
private fun KeepGoing(onStartRun: () -> Unit, onDone: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Color(0xFF0E1116)).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(str(R.string.alarm_off_keep_going), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Button(onClick = onStartRun, modifier = Modifier.fillMaxWidth().height(60.dp)) { Text(str(R.string.start_run), fontSize = 20.sp) }
        OutlinedButton(
            onClick = onDone,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text(str(R.string.done), fontSize = 18.sp) }
    }
}

/** ① .. ⑨ for the snoozes-left badge. */
private fun circled(n: Int): String = if (n in 1..9) (0x2460 + n - 1).toChar().toString() else n.toString()

/** Always-visible bar during a preview; leaves at any moment, even mid-challenge. */
@Composable
private fun PreviewBar(onExit: () -> Unit) {
    Surface(color = Color(0xFF1C1C1E), contentColor = Color.White) {
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp), contentAlignment = Alignment.Center) {
            TextButton(onClick = onExit, colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) {
                Text(str(R.string.exit_preview), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun GoodMorning(
    streak: Int,
    promise: String?,
    onFinished: () -> Unit,
    background: (@Composable () -> Unit)? = null,
) {
    LaunchedEffect(Unit) {
        delay(if (promise != null || streak > 0) 3200 else 1800)
        onFinished()
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        background?.invoke()
        // On a wallpaper, white text on a soft dark panel stays readable.
        val fg = if (background != null) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
        val panel = if (background != null) {
            Modifier.padding(24.dp).background(Color.Black.copy(alpha = 0.45f), MaterialTheme.shapes.extraLarge)
        } else {
            Modifier
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = panel.padding(24.dp),
        ) {
            if (streak > 0) {
                com.sulaymoniy.soalarm.ui.SteamStreak(count = streak, size = 140.dp, animate = false)
            } else {
                Text("☀️", fontSize = 72.sp)
            }
            Text(
                str(R.string.good_morning),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = fg,
                textAlign = TextAlign.Center,
            )
            if (promise != null) {
                Text(
                    str(R.string.today_you_promised_x, promise),
                    style = MaterialTheme.typography.titleMedium,
                    color = fg,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
