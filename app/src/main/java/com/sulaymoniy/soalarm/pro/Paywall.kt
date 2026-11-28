package com.sulaymoniy.soalarm.pro

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ui.Bubo
import com.sulaymoniy.soalarm.ui.BuboMood
import com.sulaymoniy.soalarm.ui.theme.NightGradient
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import kotlinx.coroutines.flow.MutableStateFlow

private val Peach = Color(0xFFF2B48C)
private val PeachText = Color(0xFF3A2416)
private val CardNavy = Color(0xFF1A2350)

/** Any Pro lock opens the paywall with [open]; [PaywallHost] at the app's root shows it. */
object Paywall {
    val visible = MutableStateFlow(false)
    fun open() { visible.value = true }
    fun close() { visible.value = false }
}

@Composable
fun PaywallHost() {
    val show by Paywall.visible.collectAsState()
    if (show) PaywallScreen(onClose = Paywall::close)
}

/** A small "PRO" tag next to a locked feature. */
@Composable
fun ProBadge(modifier: Modifier = Modifier) {
    Text(
        str(R.string.pro_badge),
        color = PeachText, fontSize = 11.sp, fontWeight = FontWeight.Bold,
        modifier = modifier.background(Peach, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/**
 * What SoAlarm Pro adds, in the app's style. Billing isn't connected yet: the buttons say
 * "Coming soon". In the beta everyone already has Pro, which the screen says.
 */
@Composable
fun PaywallScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val pro = rememberPro()
    var plan by remember { mutableStateOf(1) }
    fun soon() = Toast.makeText(context, str(R.string.pro_coming_soon), Toast.LENGTH_SHORT).show()
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(NightGradient)) {
            Column(
                Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onClose) { Text("✕", color = TextSoft, fontSize = 20.sp) }
                }
                Bubo(BuboMood.HAPPY, 110.dp)
                Spacer(Modifier.height(12.dp))
                Text(str(R.string.pro_title), color = TextMain, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text(str(R.string.pro_subtitle), color = TextSoft, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                if (pro) {
                    Text(
                        str(R.string.pro_beta_active), color = PeachText, fontSize = 14.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 14.dp).background(Peach, RoundedCornerShape(12.dp)).padding(12.dp),
                    )
                }
                Spacer(Modifier.height(18.dp))
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // "No ads" only in builds that show ads.
                    val features = listOf(R.string.pro_f_challenges, R.string.pro_f_chain, R.string.pro_f_check, R.string.pro_f_sounds, R.string.pro_f_looks, R.string.pro_f_night) +
                        (if (com.sulaymoniy.soalarm.BuildConfig.ADS) listOf(R.string.pro_f_no_ads) else emptyList())
                    for (f in features) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("✓", color = Peach, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(12.dp))
                            Text(str(f), color = TextMain, fontSize = 16.sp)
                        }
                    }
                }
                Text(str(R.string.pro_free_note), color = TextSoft, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
                Spacer(Modifier.height(18.dp))
                // Plans: prices come from Google Play once billing is connected.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(R.string.pro_monthly, R.string.pro_yearly, R.string.pro_lifetime).forEachIndexed { i, name ->
                        Surface(
                            onClick = { plan = i },
                            shape = RoundedCornerShape(16.dp),
                            color = CardNavy,
                            modifier = Modifier.weight(1f).then(if (plan == i) Modifier.border(2.dp, Peach, RoundedCornerShape(16.dp)) else Modifier),
                        ) {
                            Column(Modifier.padding(vertical = 14.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(str(name), color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text("—", color = TextSoft, fontSize = 16.sp, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = ::soon,
                    colors = ButtonDefaults.buttonColors(containerColor = Peach, contentColor = PeachText),
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(str(R.string.pro_trial), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(str(R.string.pro_coming_soon), fontSize = 12.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    TextButton(onClick = ::soon) { Text(str(R.string.pro_restore), color = TextSoft) }
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }) { Text(str(R.string.pro_privacy), color = TextSoft) }
                }
            }
        }
    }
}

private const val PRIVACY_URL = "https://sulaymoniy.github.io/soalarm/privacy.html"
