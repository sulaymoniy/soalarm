package com.sulaymoniy.soalarm.ring

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.alarm.WakeCheck
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.NightGradient
import com.sulaymoniy.soalarm.ui.theme.SoAlarmTheme
import kotlinx.coroutines.delay

/** "Still awake? Tap within 60 s." Shows over the lock screen and turns the screen on. */
class WakeCheckActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.sulaymoniy.soalarm.i18n.L.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val deadline = WakeCheck.answerDeadline(this).takeIf { it > System.currentTimeMillis() }
            ?: run { finish(); return }
        setContent {
            SoAlarmTheme {
                val end = remember { mutableLongStateOf(deadline) }
                val left by produceState(((end.longValue - System.currentTimeMillis()) / 1000).coerceAtLeast(0)) {
                    while (value > 0) {
                        delay(1000)
                        value = ((end.longValue - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
                    }
                    finish() // time's up: the alarm rings again on its own
                }
                Column(
                    Modifier.fillMaxSize().background(NightGradient).safeDrawingPadding().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
                ) {
                    Text(str(R.string.still_awake), color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                    Text(str(R.string.tap_within_60_s), color = Color.White, fontSize = 22.sp, textAlign = TextAlign.Center)
                    Text("$left", color = FirstLight, fontSize = 72.sp, fontWeight = FontWeight.Black)
                    Button(
                        onClick = {
                            WakeCheck.confirm(this@WakeCheckActivity)
                            finish()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = FirstLight, contentColor = Color(0xFF2A1708)),
                        modifier = Modifier.fillMaxWidth().height(96.dp),
                    ) { Text(str(R.string.i_m_awake), fontSize = 28.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, WakeCheckActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }
}
