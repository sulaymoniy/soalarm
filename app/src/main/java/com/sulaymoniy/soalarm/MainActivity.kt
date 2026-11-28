package com.sulaymoniy.soalarm

import androidx.compose.foundation.background
import android.content.Intent
import android.os.Bundle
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
        openPromise = intent?.getBooleanExtra(PromiseReminder.EXTRA_OPEN_PROMISE, false) == true
        openRun = intent?.getBooleanExtra(RunService.EXTRA_OPEN_RUN, false) == true
        openSleep = intent?.getBooleanExtra(SleepService.EXTRA_OPEN_SLEEP, false) == true
        setContent {
            SoAlarmTheme {
              NightBackground { com.sulaymoniy.soalarm.ui.UndoHost {
                val dim by androidx.compose.runtime.produceState(com.sulaymoniy.soalarm.sleep.WindDown.isActive(this@MainActivity)) {
                    while (true) {
                        value = com.sulaymoniy.soalarm.sleep.WindDown.isActive(this@MainActivity)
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
                    androidx.compose.ui.Modifier.matchParentSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f)),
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
        }
    }
}
