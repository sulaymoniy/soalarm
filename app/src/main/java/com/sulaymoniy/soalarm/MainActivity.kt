package com.sulaymoniy.soalarm

import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sulaymoniy.soalarm.alarm.PromiseReminder
import com.sulaymoniy.soalarm.run.RunService
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.sulaymoniy.soalarm.alarm.RingState
import com.sulaymoniy.soalarm.ring.AlarmRingActivity
import com.sulaymoniy.soalarm.ui.SoAlarmRoot
import com.sulaymoniy.soalarm.ui.theme.SoAlarmTheme

class MainActivity : ComponentActivity() {
    /** Set when opened from the evening promise notification. */
    private var openPromise by mutableStateOf(false)
    private var openRun by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        openPromise = intent?.getBooleanExtra(PromiseReminder.EXTRA_OPEN_PROMISE, false) == true
        openRun = intent?.getBooleanExtra(RunService.EXTRA_OPEN_RUN, false) == true
        setContent {
            SoAlarmTheme {
                SoAlarmRoot(
                    openPromise = openPromise,
                    onPromiseOpened = { openPromise = false },
                    openRun = openRun,
                    onRunOpened = { openRun = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(PromiseReminder.EXTRA_OPEN_PROMISE, false)) openPromise = true
        if (intent.getBooleanExtra(RunService.EXTRA_OPEN_RUN, false)) openRun = true
    }

    override fun onResume() {
        super.onResume()
        // If an alarm is ringing, the only place to go is the washing check.
        if (RingState.resumeIfInterrupted(this)) {
            startActivity(AlarmRingActivity.intent(this))
        }
    }
}
