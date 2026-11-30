package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.sulaymoniy.soalarm.alarm.RingExtras
import com.sulaymoniy.soalarm.ui.theme.SoAlarmTheme

/**
 * Hidden developer test mode for the sensor/camera challenges (long-press the app title
 * on the alarm list). Runs one challenge with raw readings on screen; no alarm, no sound,
 * no wake log.
 */
class ChallengeLabActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.sulaymoniy.soalarm.i18n.L.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Test mode (debug overlays): debug builds and the accuracy kit (full flavor) only.
        if (!com.sulaymoniy.soalarm.stats.Attempts.kit) {
            finish()
            return
        }
        val kind = Challenges.byType(intent.getStringExtra(EXTRA_TYPE).orEmpty())
        if (kind == null) {
            finish()
            return
        }
        setContent {
            SoAlarmTheme {
                var ready by remember { mutableStateOf(kind.missingPermissions(this).isEmpty()) }
                val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                    ready = kind.missingPermissions(this).isEmpty()
                }
                LaunchedEffect(Unit) { if (!ready) ask.launch(kind.missingPermissions(this@ChallengeLabActivity).toTypedArray()) }
                val reason = kind.unavailableReason(this)
                when {
                    reason != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(reason) }
                    !ready -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(str(R.string.permission_needed)) }
                    else -> kind.Screen(
                        extras = RingExtras(challengeType = kind.type, preview = true),
                        testMode = true,
                        onPassed = { com.sulaymoniy.soalarm.stats.Attempts.finish(this, com.sulaymoniy.soalarm.stats.Attempts.Outcome.PASSED); done(str(R.string.passed)) },
                        onCantDo = { com.sulaymoniy.soalarm.stats.Attempts.finish(this, com.sulaymoniy.soalarm.stats.Attempts.Outcome.FALLBACK); done(str(R.string.fallback_math_would_start_now)) },
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        Challenges.byType(intent.getStringExtra(EXTRA_TYPE).orEmpty())?.let {
            com.sulaymoniy.soalarm.stats.Attempts.begin(this, it.type, com.sulaymoniy.soalarm.stats.Attempts.Source.TEST, "lab-${it.type}-$taskId")
        }
    }

    override fun onDestroy() {
        if (isFinishing) com.sulaymoniy.soalarm.stats.Attempts.abandonOpen(this)
        super.onDestroy()
    }

    private fun done(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        finish()
    }

    companion object {
        private const val EXTRA_TYPE = "type"

        fun intent(context: Context, type: String): Intent =
            Intent(context, ChallengeLabActivity::class.java).putExtra(EXTRA_TYPE, type)
    }
}
