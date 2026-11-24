package com.sulaymoniy.soalarm.sleep

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.sulaymoniy.soalarm.MainActivity
import com.sulaymoniy.soalarm.settings.Prefs

/**
 * Opened from the Good night widget. Starts the sleep session straight away when everything
 * is already set up; otherwise opens the Sleep tab, where Good night explains and asks first.
 */
class GoodNightActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.sulaymoniy.soalarm.i18n.L.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getBooleanExtra(WindDown.EXTRA_WIND_DOWN, false) || Prefs.get(this).windDownOn) {
            setContent {
                com.sulaymoniy.soalarm.ui.theme.SoAlarmTheme {
                    WindDownScreen(onClose = { finish() }, onSleeping = { openSleepTab() })
                }
            }
            return
        }
        if (Prefs.get(this).sleepExplained && SleepService.hasActivityPermission(this) && !SleepService.active.value) {
            SleepService.start(this)
        }
        openSleepTab()
    }

    private fun openSleepTab() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .putExtra(SleepService.EXTRA_OPEN_SLEEP, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        finish()
    }
}
