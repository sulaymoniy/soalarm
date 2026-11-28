package com.sulaymoniy.soalarm.ads

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.BuildConfig
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.pro.Paywall
import com.sulaymoniy.soalarm.pro.rememberPro
import com.sulaymoniy.soalarm.ui.theme.TextSoft

/**
 * The only screens that may show an ad: calm ones the user browses. Never the ringing screen,
 * challenges, lock screen, onboarding or the paywall (nothing there calls [AdSlot]).
 */
enum class AdPlace { ALARMS, REPORT, RUNS }

/**
 * One small banner at the end of a calm screen. Shows nothing when the build has no ads
 * (the default), for Pro users, or before the user's ad consent allows it.
 */
@Composable
fun AdSlot(place: AdPlace, modifier: Modifier = Modifier) {
    if (!BuildConfig.ADS) return
    if (rememberPro()) return
    val activity = LocalActivity.current ?: return
    // Consent (and the ads SDK) start the first time a free user reaches an ad slot.
    LaunchedEffect(Unit) { AdsImpl.start(activity) }
    val ready by AdsImpl.ready.collectAsState()
    if (!ready) return
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AdsImpl.Banner(place)
        Text(
            str(R.string.ads_remove_with_pro), color = TextSoft, fontSize = 12.sp,
            modifier = Modifier.clickable { Paywall.open() }.padding(4.dp),
        )
    }
}
