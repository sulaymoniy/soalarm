package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.i18n.str
import androidx.activity.compose.BackHandler
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.graphics.Color
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.RingState
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.settings.Protection

/**
 * Opt-in "alarm cheat prevention" options, Alarmy-style. Each is off until the user
 * turns it on, shows its real system state (re-checked when the screen comes back to the
 * front), and can be turned off again here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: (() -> Unit)?, onOpenReliability: (() -> Unit)? = null, onShowIntro: () -> Unit = {}) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }

    // The user can revoke either permission in system Settings, so re-read on resume.
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }

    val powerOn = remember(refresh) { prefs.preventPowerOff && Protection.isPowerGuardServiceEnabled(context) }
    val adminOn = remember(refresh) { Protection.isAdminActive(context) }
    val keepOn = remember(refresh) { prefs.keepOnScreen && android.provider.Settings.canDrawOverlays(context) }
    val ringing = remember(refresh) { RingState.current(context) != null }

    var showPowerDisclosure by remember { mutableStateOf(false) }
    var pickDefaultSound by remember { mutableStateOf(false) }
    if (pickDefaultSound) {
        BackHandler { pickDefaultSound = false }
        SoundPickerScreen(
            current = prefs.defaultSoundUri,
            onDone = { prefs.defaultSoundUri = it; pickDefaultSound = false },
            onCancel = { pickDefaultSound = false },
        )
        return
    }
    var showUninstallExplain by remember { mutableStateOf(false) }
    var showKeepExplain by remember { mutableStateOf(false) }
    var sub by rememberSaveable { mutableStateOf<String?>(null) }
    if (sub != null) {
        BackHandler { sub = null }
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = { Text(when (sub) { "buddy" -> str(R.string.buddy_title); "account" -> str(R.string.acc_title); "accuracy" -> str(R.string.accuracy_title); else -> str(R.string.wind_down_title) }) },
                    navigationIcon = { TextButton(onClick = { sub = null }) { Text(stringResource(R.string.common_back)) } },
                )
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
                when (sub) {
                    "buddy" -> com.sulaymoniy.soalarm.buddy.BuddyPage(prefs)
                    "account" -> AccountPage(onClose = { sub = null })
                    "accuracy" -> AccuracyPage()
                    else -> WindDownPage(prefs)
                }
            }
        }
        return
    }

    fun onPowerToggle(want: Boolean) {
        if (want && !Protection.isPowerGuardServiceEnabled(context)) {
            showPowerDisclosure = true
        } else {
            prefs.preventPowerOff = want
            refresh++
        }
    }

    fun onUninstallToggle(want: Boolean) {
        when {
            want && !adminOn -> showUninstallExplain = true
            !want && !ringing -> {
                Protection.removeAdmin(context)
                prefs.preventUninstall = false
                refresh++
            }
            // While ringing the off-switch is disabled, so !want never reaches here then.
        }
    }

    fun onKeepToggle(want: Boolean) {
        when {
            // The permission is asked for here, with the explanation first, never at ring time.
            want -> showKeepExplain = true
            !ringing -> { prefs.keepOnScreen = false; refresh++ }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = { onBack?.let { TextButton(onClick = it) { Text(stringResource(R.string.common_back)) } } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
        ) {
            ProfileCard(onOpenAccount = { sub = "account" })
            ProRow()
            WhyStoryRow()
            // Each protection only in the builds that have it (see Features).
            // "Keep the alarm on screen" is in every build; the other two only where they're built in.
            SettingsCard {
                SwitchRow(
                    stringResource(R.string.keep_screen_title),
                    keepOn,
                    ::onKeepToggle,
                    // Turned on before, but the permission was taken away: say so.
                    if (prefs.keepOnScreen && !keepOn) str(R.string.keep_screen_off_again) else stringResource(R.string.keep_screen_subtitle),
                    enabled = !(keepOn && ringing),
                    note = if (keepOn && ringing) stringResource(R.string.keep_screen_off_while_ringing) else null,
                    leading = { RowIcon(R.drawable.ms_smartphone, Color(0xFFB9A7F2)) },
                )
                if (com.sulaymoniy.soalarm.Features.PROTECTIONS) CardDivider()
                if (com.sulaymoniy.soalarm.Features.POWER_GUARD) ValueRow(
                    stringResource(R.string.settings_power_title),
                    str(if (powerOn) R.string.on_short else R.string.off_2),
                    // Turned on before, but Android switched the service off: say so.
                    if (prefs.preventPowerOff && !powerOn) str(R.string.pg_off_again) else stringResource(R.string.settings_power_subtitle),
                    leading = { RowIcon(R.drawable.ic_power, Color(0xFFF2A07A)) },
                    onClick = { showPowerDisclosure = true },
                )
                if (com.sulaymoniy.soalarm.Features.POWER_GUARD && com.sulaymoniy.soalarm.Features.UNINSTALL_GUARD) CardDivider()
                if (com.sulaymoniy.soalarm.Features.UNINSTALL_GUARD) SwitchRow(
                    stringResource(R.string.settings_uninstall_title),
                    adminOn,
                    ::onUninstallToggle,
                    stringResource(R.string.settings_uninstall_subtitle),
                    // While an alarm rings, uninstall protection can't be switched off.
                    enabled = !(adminOn && ringing),
                    note = if (adminOn && ringing) stringResource(R.string.uninstall_off_while_ringing) else null,
                    leading = { RowIcon(R.drawable.ic_shield, Color(0xFF7FD6C8)) },
                )
            }
            Text(
                stringResource(R.string.settings_protection_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            AlarmsSection(prefs, onPickSound = { pickDefaultSound = true })
            ChallengesSection(prefs, onBuddy = { sub = "buddy" }, onAccuracy = { sub = "accuracy" })
            SleepSection(prefs, onWindDown = { sub = "winddown" })
            RunSection(prefs)
            BackupSection()
            LanguageSection()
            PrivacySection(prefs)
            if (onOpenReliability != null) {
                SectionHeader(str(R.string.reliability), sticker = SettingsSticker.RELIABILITY)
                SettingsCard {
                    ValueRow(stringResource(R.string.settings_reliability_title), null, stringResource(R.string.settings_reliability_subtitle), onClick = onOpenReliability)
                }
            }
            AboutSection(onShowIntro)
            DeveloperSection()
            Spacer(Modifier.size(24.dp))
        }
    }

    if (showPowerDisclosure) {
        // One page: the switch and a checklist of what to turn on (with the accessibility consent).
        PowerOffScreen { showPowerDisclosure = false; refresh++ }
    }

    if (showKeepExplain) {
        DisclosureDialog(
            title = stringResource(R.string.keep_screen_explain_title),
            body = str(R.string.keep_screen_explain_body),
            confirm = stringResource(R.string.keep_screen_explain_ok),
            onConfirm = {
                showKeepExplain = false
                prefs.keepOnScreen = true
                if (!android.provider.Settings.canDrawOverlays(context)) {
                    openSettingsScreen(
                        context,
                        Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + context.packageName)),
                    )
                }
                refresh++
            },
            onDismiss = { showKeepExplain = false },
        )
    }

    if (showUninstallExplain) {
        DisclosureDialog(
            title = stringResource(R.string.uninstall_explain_title),
            body = str(R.string.uninstall_explain_body),
            confirm = stringResource(android.R.string.ok),
            onConfirm = {
                showUninstallExplain = false
                prefs.preventUninstall = true
                val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, Protection.adminComponent(context))
                    .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, str(R.string.uninstall_explain_body))
                openSettingsScreen(context, intent)
            },
            onDismiss = { showUninstallExplain = false },
        )
    }
}



@Composable
private fun DisclosureDialog(
    title: String,
    body: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/** Opens a system Settings screen, ignoring the rare phone where it doesn't exist. */
private fun openSettingsScreen(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
    }
}
