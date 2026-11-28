package com.sulaymoniy.soalarm.ui

import android.content.pm.ApplicationInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.account.FirebaseBoot
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.settings.Prefs

/** Settings → Privacy: crash reports (crashes only, no analytics). */
@Composable
fun PrivacySection(prefs: Prefs) {
    var crashes by remember { mutableStateOf(prefs.sendCrashReports) }
    SectionHeader(str(R.string.sec_privacy), sticker = SettingsSticker.PRIVACY)
    SettingsCard {
        SwitchRow(str(R.string.send_crash_reports), crashes, {
            crashes = it
            prefs.sendCrashReports = it
            FirebaseBoot.setCrashReports(it)
        }, str(R.string.send_crash_reports_desc, str(R.string.app_name)))
        // Builds with ads, where the consent law applies (EEA, UK...): change ad consent at any time.
        val adChoices by com.sulaymoniy.soalarm.ads.AdsImpl.privacyOptionsRequired.collectAsState()
        val activity = androidx.activity.compose.LocalActivity.current
        if (adChoices && activity != null) {
            CardDivider()
            ValueRow(str(R.string.ads_privacy_choices), null, str(R.string.ads_privacy_choices_desc), onClick = {
                com.sulaymoniy.soalarm.ads.AdsImpl.showPrivacyOptions(activity)
            })
        }
    }
}

/** Settings → Developer: debug builds only. */
@Composable
fun DeveloperSection() {
    val context = LocalContext.current
    val debuggable = remember { context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 }
    if (!debuggable) return
    SectionHeader(str(R.string.sec_developer), sticker = SettingsSticker.DEVELOPER)
    SettingsCard {
        ValueRow(str(R.string.test_crash), null, str(R.string.test_crash_desc), onClick = {
            throw RuntimeException("Test crash from Settings → Developer (debug build)")
        })
        CardDivider()
        // Try every Pro lock as a free user would see it.
        var free by remember { mutableStateOf(com.sulaymoniy.soalarm.pro.ProStatus.simulateFree(context)) }
        SwitchRow(str(R.string.dev_simulate_free), free, { on ->
            free = on
            com.sulaymoniy.soalarm.pro.ProStatus.setSimulateFree(context, on)
        })
    }
}
