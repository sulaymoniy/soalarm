package com.sulaymoniy.soalarm.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.PowerGuardStats
import com.sulaymoniy.soalarm.i18n.plural
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.settings.Protection
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.NightGradient
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import com.sulaymoniy.soalarm.ui.theme.rememberHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Done = Color(0xFF6CC4A0)

object PowerOff {
    fun isSamsung(): Boolean = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

    /**
     * Android 13+ blocks accessibility for apps that didn't come from an app store ("Restricted
     * setting") until the user allows it in App info.
     */
    fun needsRestrictedStep(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val installer = runCatching { context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName }.getOrNull()
        return installer != "com.android.vending"
    }
}

/**
 * "Prevent power-off" on one page: how often it blocked the power menu, the switch, and a
 * numbered checklist: 1. Accessibility. Only when Android blocked it (Android 13+, not a Play
 * Store install; Android adds "Allow restricted settings" to App info only after that first
 * attempt): 2. allow restricted settings in App info, 3. Accessibility again.
 * The switch only turns on when every step is done; tapping it earlier points at the first
 * missing step. Accessibility asks for consent first (Google Play) and says where to find the
 * app. Coming back re-checks: done steps turn green and, once all are done, the switch turns
 * on by itself. [onDone] gets whether the protection is on.
 */
@Composable
fun PowerOffScreen(onDone: (Boolean) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var waitingForSettings by rememberSaveable { mutableStateOf(false) }
    var consent by remember { mutableStateOf(false) }
    var findHint by remember { mutableStateOf(false) }
    var highlight by remember { mutableStateOf<Int?>(null) }
    var wanted by remember { mutableStateOf(prefs.preventPowerOff) }

    val serviceOn = remember(refresh) { Protection.isPowerGuardServiceEnabled(context) }
    val restricted = remember { PowerOff.needsRestrictedStep(context) }
    val blocked = remember(refresh) { PowerGuardStats.blocked(context) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refresh++
        if (waitingForSettings) {
            waitingForSettings = false
            if (Protection.isPowerGuardServiceEnabled(context) && !prefs.preventPowerOff) {
                prefs.preventPowerOff = true
                wanted = true
                haptics.success()
            }
        }
    }
    fun open(intent: Intent) {
        waitingForSettings = true
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    class Step(val title: String, val line: String, val done: Boolean, val onOpen: () -> Unit)
    val findLine = str(if (PowerOff.isSamsung()) R.string.po_find_samsung else R.string.po_find_other)
    val openAccessibility = { if (prefs.powerConsent) findHint = true else consent = true }
    val tried = remember(refresh) { prefs.powerTriedAccessibility }
    val openedAppInfo = remember(refresh) { prefs.powerOpenedAppInfo }
    val steps = buildList {
        add(Step(str(R.string.po_access_title), findLine, serviceOn, openAccessibility))
        // Only after a first try that didn't turn it on: Android may have blocked it.
        if (restricted && tried && (!serviceOn || openedAppInfo)) {
            add(Step(str(R.string.po_blocked_title), str(R.string.po_blocked_lines), serviceOn) {
                prefs.powerOpenedAppInfo = true
                open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
            })
            if (openedAppInfo) add(Step(str(R.string.po_again_title), findLine, serviceOn, openAccessibility))
        }
    }
    val allDone = steps.all { it.done }
    val requesters = remember(steps.size) { List(steps.size) { BringIntoViewRequester() } }
    // A new step appeared after coming back: point at it.
    LaunchedEffect(steps.size) { if (!allDone && steps.size > 1) highlight = steps.indexOfFirst { !it.done && it !== steps[0] }.takeIf { it > 0 } }
    // A highlighted step glows for a moment.
    LaunchedEffect(highlight) {
        if (highlight != null) {
            delay(1_800)
            highlight = null
        }
    }

    Dialog(onDismissRequest = { onDone(prefs.preventPowerOff && serviceOn) }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        NoSharedTransitions {
            Box(Modifier.fillMaxSize().background(NightGradient)) {
                Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        TextButton(onClick = { onDone(prefs.preventPowerOff && serviceOn) }) { Text(stringResource(R.string.common_back), color = FirstLight) }
                    }
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(str(R.string.prevent_power_off), color = TextMain, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text(plural(R.plurals.pl_power_blocked, blocked, blocked), color = TextSoft, fontSize = 15.sp)
                        // The big switch: on only when every step below is done.
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(CardNavy, RoundedCornerShape(20.dp))
                                .clickable(role = Role.Switch) {
                                    val want = !(wanted && allDone)
                                    if (!want) {
                                        wanted = false
                                        prefs.preventPowerOff = false
                                    } else if (allDone) {
                                        wanted = true
                                        prefs.preventPowerOff = true
                                        haptics.success()
                                    } else {
                                        val first = steps.indexOfFirst { !it.done }
                                        highlight = first
                                        scope.launch { requesters[first].bringIntoView() }
                                    }
                                }
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(str(R.string.prevent_power_off), color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Switch(checked = wanted && allDone, onCheckedChange = null, colors = peachSwitch(), modifier = Modifier.scale(1.25f))
                        }
                        Text(str(R.string.po_turn_on_these), color = TextSoft, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 10.dp))
                        steps.forEachIndexed { i, step ->
                            val lit = highlight == i
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(requesters[i])
                                    .background(CardNavy, RoundedCornerShape(18.dp))
                                    .border(BorderStroke(if (lit) 2.dp else 0.dp, if (lit) FirstLight else Color.Transparent), RoundedCornerShape(18.dp))
                                    .clickable(role = Role.Button, onClick = step.onOpen)
                                    .padding(16.dp)
                                    .semantics(mergeDescendants = true) {},
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier.size(34.dp).background(if (step.done) Done else DividerNavy, CircleShape)
                                        .semantics { contentDescription = if (step.done) "✓" else "${i + 1}" },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(if (step.done) "✓" else "${i + 1}", color = if (step.done) Color(0xFF0E2A1E) else TextMain, fontWeight = FontWeight.Bold)
                                }
                                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                    Text(step.title, color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                    Text(step.line, color = TextSoft, fontSize = 13.sp)
                                }
                                Text("›", color = TextSoft, fontSize = 24.sp)
                            }
                        }
                        Box(Modifier.size(24.dp))
                    }
                }
            }
            if (consent) {
                // Required before using the accessibility service (Google Play): what it does and doesn't.
                AlertDialog(
                    onDismissRequest = { consent = false },
                    title = { Text(str(R.string.po_consent_title)) },
                    text = { Text(str(R.string.po_consent_body)) },
                    confirmButton = {
                        TextButton(onClick = {
                            consent = false
                            prefs.powerConsent = true
                            findHint = true
                        }) { Text(stringResource(R.string.common_agree)) }
                    },
                    dismissButton = { TextButton(onClick = { consent = false }) { Text(str(R.string.acc_not_now)) } },
                )
            }
            if (findHint) {
                AlertDialog(
                    onDismissRequest = { findHint = false },
                    text = { Text(str(if (PowerOff.isSamsung()) R.string.po_find_samsung else R.string.po_find_other)) },
                    confirmButton = {
                        TextButton(onClick = {
                            findHint = false
                            wanted = true
                            prefs.powerTriedAccessibility = true
                            open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }) { Text(stringResource(android.R.string.ok)) }
                    },
                )
            }
        }
    }
}
