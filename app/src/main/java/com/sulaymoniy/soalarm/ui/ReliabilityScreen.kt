package com.sulaymoniy.soalarm.ui

import androidx.compose.runtime.mutableStateOf
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.settings.Prefs

/**
 * Alarmy-style "alarm optimization" checklist: one row per thing Android needs to let an
 * alarm ring on time. Each shows a green tick or a "Fix" button that opens the right
 * system screen. Re-checked whenever the screen comes back to the front.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReliabilityScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }

    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }

    var guide by remember { mutableStateOf(false) }
    val items = remember(refresh) { Reliability.items(context, prefs) { guide = true } }
    if (guide) PowerOffScreen { guide = false; refresh++ }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.reliability_title)) },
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
                stringResource(R.string.reliability_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
            items.forEachIndexed { i, item ->
                if (i > 0) HorizontalDivider()
                ReliabilityRow(item, onFix = { item.fix(context) }, onMarkDone = { item.markDone?.invoke(); refresh++ })
            }
        }
    }
}

@Composable
private fun ReliabilityRow(item: ReliabilityItem, onFix: () -> Unit, onMarkDone: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (item.done) "✓" else "•",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = if (item.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            if (item.steps != null) {
                Text(item.steps, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!item.done) {
            if (item.manual) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilledTonalButton(onClick = onFix) { Text(stringResource(R.string.rel_samsung_button)) }
                    OutlinedButton(onClick = onMarkDone) { Text(stringResource(R.string.reliability_mark_done)) }
                }
            } else {
                FilledTonalButton(onClick = onFix) { Text(stringResource(R.string.reliability_fix)) }
            }
        }
    }
}

private class ReliabilityItem(
    val title: String,
    val done: Boolean,
    val fix: (Context) -> Unit,
    val steps: String? = null,
    val manual: Boolean = false,
    val markDone: (() -> Unit)? = null,
)

private object Reliability {

    fun items(context: Context, prefs: Prefs, onPowerGuide: () -> Unit): List<ReliabilityItem> = buildList {
        add(
            ReliabilityItem(
                title = context.getString(R.string.rel_notifications),
                done = Permissions.granted(context, android.Manifest.permission.POST_NOTIFICATIONS) ||
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU,
                fix = { open(it, Permissions.settingsIntent(it, Need.Notifications)) },
            ),
        )
        add(
            ReliabilityItem(
                title = context.getString(R.string.rel_exact),
                done = com.sulaymoniy.soalarm.alarm.AlarmScheduler.canScheduleExact(context),
                fix = { open(it, Permissions.settingsIntent(it, Need.ExactAlarms)) },
            ),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            add(
                ReliabilityItem(
                    title = context.getString(R.string.rel_fullscreen),
                    done = context.getSystemService(android.app.NotificationManager::class.java).canUseFullScreenIntent(),
                    fix = { open(it, Permissions.settingsIntent(it, Need.FullScreen)) },
                ),
            )
        }
        add(
            ReliabilityItem(
                title = context.getString(R.string.rel_battery),
                done = context.getSystemService(android.os.PowerManager::class.java)
                    .isIgnoringBatteryOptimizations(context.packageName),
                fix = { open(it, Permissions.settingsIntent(it, Need.Battery)) },
            ),
        )
        if (Build.MANUFACTURER.equals("samsung", ignoreCase = true)) {
            add(
                ReliabilityItem(
                    title = com.sulaymoniy.soalarm.i18n.str(R.string.rel_samsung_title),
                    done = prefs.samsungNeverSleepDone,
                    steps = com.sulaymoniy.soalarm.i18n.str(R.string.rel_samsung_steps),
                    manual = true,
                    fix = { openAppBatterySettings(it) },
                    markDone = { prefs.samsungNeverSleepDone = true },
                ),
            )
        }
        // Optional: the power-off protection, with the visual guide ("full" APK only).
        if (com.sulaymoniy.soalarm.Features.PROTECTIONS) add(
            ReliabilityItem(
                title = com.sulaymoniy.soalarm.i18n.str(R.string.prevent_power_off),
                done = com.sulaymoniy.soalarm.settings.Protection.isPowerGuardServiceEnabled(context),
                steps = com.sulaymoniy.soalarm.i18n.str(R.string.pg_optional),
                fix = { onPowerGuide() },
            ),
        )
    }

    /** The app's battery settings, falling back to its app-info page. */
    private fun openAppBatterySettings(context: Context) {
        val pkg = Uri.fromParts("package", context.packageName, null)
        val battery = Intent("android.settings.APP_BATTERY_SETTINGS").setData(pkg)
        if (battery.resolveActivity(context.packageManager) != null) {
            open(context, battery)
        } else {
            open(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg))
        }
    }

    private fun open(context: Context, intent: Intent?) {
        intent ?: return
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
        }
    }
}
