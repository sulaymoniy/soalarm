package com.sulaymoniy.soalarm

import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sulaymoniy.soalarm.alarm.PromiseReminder
import com.sulaymoniy.soalarm.run.RunService
import com.sulaymoniy.soalarm.sleep.SleepService
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.sulaymoniy.soalarm.alarm.RingState
import com.sulaymoniy.soalarm.ring.AlarmRingActivity
import com.sulaymoniy.soalarm.ui.SoAlarmRoot
import com.sulaymoniy.soalarm.ui.theme.NightBackground
import com.sulaymoniy.soalarm.ui.theme.SoAlarmTheme

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.sulaymoniy.soalarm.i18n.L.wrap(newBase))
    }

    /** Set when opened from the evening promise notification. */
    private var openPromise by mutableStateOf(false)
    private var openRun by mutableStateOf(false)
    private var openSleep by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Language changed in Android's settings: restart so the tab names etc. follow it.
        // Never while an alarm rings or a run/sleep session is tracking.
        if (com.sulaymoniy.soalarm.i18n.L.changedSinceStart(this) &&
            RunService.state.value.status != com.sulaymoniy.soalarm.run.RunUi.Status.RUNNING &&
            !SleepService.active.value &&
            com.sulaymoniy.soalarm.alarm.RingState.ringingId.value == null
        ) {
            com.sulaymoniy.soalarm.i18n.L.restartApp(this)
            return
        }
        openPromise = intent?.getBooleanExtra(PromiseReminder.EXTRA_OPEN_PROMISE, false) == true
        openRun = intent?.getBooleanExtra(RunService.EXTRA_OPEN_RUN, false) == true
        openSleep = intent?.getBooleanExtra(SleepService.EXTRA_OPEN_SLEEP, false) == true
        setContent {
            SoAlarmTheme {
              NightBackground { com.sulaymoniy.soalarm.ui.UndoHost {
                // Wind-down, or night (bedtime → next alarm): the app is dimmed for eyes in bed.
                val dimChanges by com.sulaymoniy.soalarm.sleep.NightDim.changes.collectAsState()
                val dim by androidx.compose.runtime.produceState(dimNow(), dimChanges) {
                    while (true) {
                        value = dimNow()
                        kotlinx.coroutines.delay(60_000)
                    }
                }
                SoAlarmRoot(
                    openPromise = openPromise,
                    onPromiseOpened = { openPromise = false },
                    openRun = openRun,
                    onRunOpened = { openRun = false },
                    openSleep = openSleep,
                    onSleepOpened = { openSleep = false },
                )
                // Any Pro lock opens the paywall here.
                com.sulaymoniy.soalarm.pro.PaywallHost()
                // Wind-down: everything a little darker (touches pass through).
                if (dim) androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.matchParentSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f)),
                )
              }
              }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(PromiseReminder.EXTRA_OPEN_PROMISE, false)) openPromise = true
        if (intent.getBooleanExtra(RunService.EXTRA_OPEN_RUN, false)) openRun = true
        if (intent.getBooleanExtra(SleepService.EXTRA_OPEN_SLEEP, false)) openSleep = true
    }

    override fun onResume() {
        super.onResume()
        // If an alarm is ringing, the only place to go is the washing check.
        if (RingState.resumeIfInterrupted(this)) {
            startActivity(AlarmRingActivity.intent(this))
        } else {
            // After a good morning: Google Play's rating card, here and never on the ring screen.
            com.sulaymoniy.soalarm.stats.ReviewPrompt.maybeShow(this)
        }
        // Wake-ups that ended on the locked phone wait in device-protected storage: move them
        // into the database now, so Report shows this morning without an app restart.
        val app = applicationContext
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching { com.sulaymoniy.soalarm.alarm.WakeLogQueue.flush(app) }
        }
    }

    private fun dimNow(): Boolean {
        if (com.sulaymoniy.soalarm.sleep.WindDown.isActive(this)) return true
        val prefs = com.sulaymoniy.soalarm.settings.Prefs.get(this)
        if (!prefs.nightDim) return false
        val next = com.sulaymoniy.soalarm.alarm.AlarmScheduler.nextStoredTrigger(this)?.let {
            java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())
        }
        return com.sulaymoniy.soalarm.sleep.NightDim.isNight(java.time.ZonedDateTime.now(), next, prefs.windDownGoalMin)
    }
}
