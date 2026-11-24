package com.sulaymoniy.soalarm.ui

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
fun SettingsScreen(onBack: () -> Unit, onOpenReliability: (() -> Unit)? = null) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }

    // The user can revoke either permission in system Settings, so re-read on resume.
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }

    val powerOn = remember(refresh) { prefs.preventPowerOff && Protection.isPowerGuardServiceEnabled(context) }
    val adminOn = remember(refresh) { Protection.isAdminActive(context) }
    val ringing = remember(refresh) { RingState.current(context) != null }

    var showPowerDisclosure by remember { mutableStateOf(false) }
    var showUninstallExplain by remember { mutableStateOf(false) }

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
                context.getSystemService(DevicePolicyManager::class.java)
                    .removeActiveAdmin(Protection.adminComponent(context))
                prefs.preventUninstall = false
                refresh++
            }
            // While ringing the off-switch is disabled, so !want never reaches here then.
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = { TextButton(onClick = onBack) { Text(stringResource(R.string.common_back)) } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                stringResource(R.string.settings_protection_header),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
            )
            Text(
                stringResource(R.string.settings_protection_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(Modifier.size(8.dp))

            SwitchRow(
                icon = R.drawable.ic_power,
                title = stringResource(R.string.settings_power_title),
                subtitle = stringResource(R.string.settings_power_subtitle),
                checked = powerOn,
                enabled = true,
                onCheckedChange = ::onPowerToggle,
            )
            HorizontalDivider()
            SwitchRow(
                icon = R.drawable.ic_shield,
                title = stringResource(R.string.settings_uninstall_title),
                subtitle = stringResource(R.string.settings_uninstall_subtitle),
                // While an alarm rings, uninstall protection can't be switched off.
                note = if (adminOn && ringing) stringResource(R.string.uninstall_off_while_ringing) else null,
                checked = adminOn,
                enabled = !(adminOn && ringing),
                onCheckedChange = ::onUninstallToggle,
            )
            LookAndFeel(prefs)
            SleepExplanation()
            if (onOpenReliability != null) {
                HorizontalDivider()
                NavRow(
                    icon = R.drawable.ic_tune,
                    title = stringResource(R.string.settings_reliability_title),
                    subtitle = stringResource(R.string.settings_reliability_subtitle),
                    onClick = onOpenReliability,
                )
            }
        }
    }

    if (showPowerDisclosure) {
        DisclosureDialog(
            title = stringResource(R.string.power_disclosure_title),
            body = stringResource(R.string.power_disclosure_body),
            confirm = stringResource(R.string.common_agree),
            onConfirm = {
                showPowerDisclosure = false
                prefs.preventPowerOff = true
                openSettingsScreen(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
            onDismiss = { showPowerDisclosure = false },
        )
    }

    if (showUninstallExplain) {
        DisclosureDialog(
            title = stringResource(R.string.uninstall_explain_title),
            body = stringResource(R.string.uninstall_explain_body),
            confirm = stringResource(R.string.common_turn_on),
            onConfirm = {
                showUninstallExplain = false
                prefs.preventUninstall = true
                val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, Protection.adminComponent(context))
                    .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, context.getString(R.string.uninstall_explain_body))
                openSettingsScreen(context, intent)
            },
            onDismiss = { showUninstallExplain = false },
        )
    }
}

@Composable
private fun LookAndFeel(prefs: Prefs) {
    var fogInPreview by remember { mutableStateOf(prefs.fogInPreview) }
    var simpleList by remember { mutableStateOf(prefs.simpleList) }
    var waterClock by remember { mutableStateOf(prefs.waterClock) }
    HorizontalDivider()
    Text(
        "Look & feel",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
    SwitchRow(
        icon = R.drawable.ic_tune,
        title = "Fogged time in previews",
        subtitle = "Real alarms always start with the time behind fog. Wipe it with a finger.",
        checked = fogInPreview,
        enabled = true,
        onCheckedChange = { fogInPreview = it; prefs.fogInPreview = it },
    )
    SwitchRow(
        icon = R.drawable.ic_tune,
        title = "Simple list",
        subtitle = "Show alarms as a plain list instead of floating soap bubbles.",
        checked = simpleList,
        enabled = true,
        onCheckedChange = { simpleList = it; prefs.simpleList = it },
    )
    SwitchRow(
        icon = R.drawable.ic_tune,
        title = "Water clock time picker",
        subtitle = "Fill a glass to set the hour, make ripples for minutes. Tap the time to type it.",
        checked = waterClock,
        enabled = true,
        onCheckedChange = { waterClock = it; prefs.waterClock = it },
    )
}

/** The honest sleep-tracking explanation, always readable here. */
@Composable
private fun SleepExplanation() {
    HorizontalDivider()
    Text(
        "About sleep tracking",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
    Text(
        com.sulaymoniy.soalarm.sleep.SleepSummary.EXPLANATION,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun SwitchRow(
    icon: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    note: String? = null,
) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(if (checked) R.string.status_on else R.string.status_off),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (note != null) {
                Text(note, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun NavRow(icon: Int, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
