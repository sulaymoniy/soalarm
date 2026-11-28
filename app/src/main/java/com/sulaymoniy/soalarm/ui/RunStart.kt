package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.sulaymoniy.soalarm.run.AreaMap
import com.sulaymoniy.soalarm.run.RunMode
import com.sulaymoniy.soalarm.run.RunPlan
import com.sulaymoniy.soalarm.run.RunTracker
import com.sulaymoniy.soalarm.run.RunUnits
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.ui.theme.BigNumber
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.NightTop
import com.sulaymoniy.soalarm.ui.theme.RaisedNavy
import com.sulaymoniy.soalarm.ui.theme.RogerWordmark
import com.sulaymoniy.soalarm.ui.theme.SurfaceNavy
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft

/** The goal as the big number and its unit line. */
private fun goalText(plan: RunPlan, miles: Boolean): Pair<String, String> = when (plan.mode) {
    RunMode.DISTANCE -> "%.2f".format(if (miles) plan.distanceKm * 1000 / RunUnits.M_PER_MILE else plan.distanceKm) to if (miles) str(R.string.miles) else str(R.string.kilometres)
    RunMode.TIME -> "%d:%02d".format(plan.minutes / 60, plan.minutes % 60) to str(R.string.hours_minutes)
    RunMode.PACE -> RunTracker.formatPace(plan.paceSecPerKm.toDouble()) to if (miles) str(R.string.min_km_goal) else str(R.string.min_km)
    else -> "FREE" to str(R.string.run_as_you_like)
}

/**
 * The Run start screen: the darkened area map, the goal as a big italic number (tap to type),
 * a goal-type button, and the round "ROGER THAT" start button with small buttons around it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RunStartPage(
    plan: RunPlan,
    onPlan: (RunPlan) -> Unit,
    onStart: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var miles by remember { mutableStateOf(prefs.runMiles) }
    var accuracy by remember { mutableStateOf<Float?>(null) }
    var typeSheet by remember { mutableStateOf(false) }
    var settingsSheet by remember { mutableStateOf(false) }
    var keypad by remember { mutableStateOf(false) }
    val location = com.sulaymoniy.soalarm.run.rememberLocationStatus()
    val locationActions = com.sulaymoniy.soalarm.run.rememberLocationActions(location)
    var recenter by remember { mutableStateOf(0) }
    var hasFix by remember { mutableStateOf(false) }
    val (number, unit) = goalText(plan, miles)

    // The map (osmdroid) is heavy to create: add it once the tab has slid in, so the slide stays
    // smooth. Until then the map's own dark loading colour shows.
    var showMap by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(MAP_DELAY_MS)
        showMap = true
    }
    Box(Modifier.fillMaxSize().clipToBounds().background(Color(0xFF0B1330))) {
        if (showMap) {
            AreaMap(Modifier.fillMaxSize(), ready = location.ready, recenter = recenter, onAccuracy = { accuracy = it }, onFix = { hasFix = it })
        }
        // Soft navy wash so the goal reads well over the map.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(NightTop.copy(alpha = 0.55f), Color.Transparent, NightTop.copy(alpha = 0.85f)))))
        Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!location.ready) {
                // Small banner: what's missing and the one button that fixes it.
                Row(
                    Modifier.fillMaxWidth().background(com.sulaymoniy.soalarm.ui.theme.SurfaceNavy.copy(alpha = 0.92f), androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (!location.allowed) str(R.string.location_isn_t_allowed) else str(R.string.location_is_off), color = TextMain, modifier = Modifier.weight(1f))
                    androidx.compose.material3.TextButton(onClick = { if (!location.allowed) locationActions.askPermission() else locationActions.turnOn() }) {
                        Text(if (!location.allowed) str(R.string.allow_location) else str(R.string.turn_on), color = FirstLight, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    // Only until the first position arrives.
                    if (!hasFix) {
                        Text(
                            str(R.string.finding_your_location),
                            color = TextMain,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                        )
                    }
                    SmallRound("◎", str(R.string.centre_the_map_on_you), size = 48.dp) { recenter++ }
                }
            }
            Spacer(Modifier.weight(1f))
            // The goal: big italic number, thin underline, unit underneath. Tap to type.
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clickable(enabled = plan.mode != RunMode.FREE, onClickLabel = str(R.string.change_the_goal)) { keypad = true }
                    .semantics { contentDescription = str(R.string.goal_x_x, number, unit) },
            ) {
                BigNumber(number, fontSize = 88.sp)
                Box(Modifier.width(160.dp).height(1.5.dp).background(TextMain.copy(alpha = 0.7f)))
                Text(unit, color = TextSoft, fontSize = 18.sp, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.weight(1f))
            // The main action with the small round buttons around it.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SmallRound("⚙", str(R.string.run_settings)) { settingsSheet = true }
                    SmallRound("♫", str(R.string.open_your_music_app)) {
                        try {
                            context.startActivity(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, str(R.string.no_music_app_found), Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                Surface(
                    onClick = onStart,
                    shape = CircleShape,
                    color = FirstLight,
                    shadowElevation = 8.dp,
                    modifier = Modifier.size(172.dp).semantics { contentDescription = str(R.string.roger_that_start_the_run); role = Role.Button },
                ) {
                    Box(contentAlignment = Alignment.Center) { RogerWordmark(fontSize = 34.sp, color = NightTop) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    val bars = when {
                        accuracy == null -> "○"
                        accuracy!! <= 10f -> "●●●"
                        accuracy!! <= 25f -> "●●○"
                        else -> "●○○"
                    }
                    SmallRound(bars, str(R.string.gps_signal) + (accuracy?.let { "±${it.toInt()} m" } ?: "searching")) {
                        Toast.makeText(context, accuracy?.let { str(R.string.gps_x_m, it.toInt()) } ?: str(R.string.looking_for_gps), Toast.LENGTH_SHORT).show()
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            FilledTonalButton(onClick = { typeSheet = true }) {
                Text(
                    when (plan.mode) {
                        RunMode.DISTANCE -> str(R.string.distance)
                        RunMode.TIME -> str(R.string.time)
                        RunMode.PACE -> str(R.string.pace)
                        else -> str(R.string.free_run)
                    } + "  ⌄",
                    fontSize = 16.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (typeSheet) {
        ModalBottomSheet(onDismissRequest = { typeSheet = false }, containerColor = SurfaceNavy) {
            Column(Modifier.padding(bottom = 24.dp)) {
                listOf(RunMode.DISTANCE to str(R.string.distance), RunMode.TIME to str(R.string.time), RunMode.PACE to str(R.string.pace), RunMode.FREE to str(R.string.free_run)).forEach { (m, label) ->
                    SheetRow(label, selected = plan.mode == m) { onPlan(plan.copy(mode = m)); typeSheet = false }
                }
                HorizontalDivider()
                SheetRow(str(R.string.clear), selected = false) { onPlan(RunPlan()); typeSheet = false }
            }
        }
    }
    if (settingsSheet) {
        ModalBottomSheet(onDismissRequest = { settingsSheet = false }, containerColor = SurfaceNavy) {
            RunQuickSettings(prefs, miles) { miles = it }
        }
    }
    if (keypad) {
        GoalKeypad(plan, miles, onDone = { onPlan(it); keypad = false }, onDismiss = { keypad = false })
    }
}

@Composable
private fun SheetRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 16.dp)) {
        Text(label, fontSize = 20.sp, color = if (selected) FirstLight else TextMain, modifier = Modifier.weight(1f))
        if (selected) Text("✓", color = FirstLight, fontSize = 20.sp)
    }
}

@Composable
private fun SmallRound(symbol: String, description: String, size: Dp = 56.dp, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = SurfaceNavy.copy(alpha = 0.92f),
        modifier = Modifier.size(size).border(1.dp, RaisedNavy, CircleShape).semantics { contentDescription = description; role = Role.Button },
    ) {
        Box(contentAlignment = Alignment.Center) { Text(symbol, color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
}

/** Voice updates, auto-pause, units and the 3-2-1 countdown. */
@Composable
private fun RunQuickSettings(prefs: Prefs, miles: Boolean, onMiles: (Boolean) -> Unit) {
    var every by remember { mutableIntStateOf(prefs.runVoiceEveryM) }
    var autoPause by remember { mutableStateOf(prefs.runAutoPause) }
    var countdown by remember { mutableStateOf(prefs.runCountdown) }
    var track by remember { mutableStateOf(prefs.runTrackMode) }
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(str(R.string.tracking), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("AUTO" to str(R.string.auto), "GPS" to "GPS", "STEPS" to str(R.string.steps)).forEach { (m, l) ->
                FilterChip(selected = track == m, onClick = { track = m; prefs.runTrackMode = m }, label = { Text(l, maxLines = 1) })
            }
        }
        Text(
            when (track) {
                "GPS" -> str(R.string.always_gps_outdoors)
                "STEPS" -> str(R.string.always_count_steps_treadmill)
                else -> str(R.string.gps_outdoors_steps_indoors_switches_by)
            },
            color = TextSoft,
            fontSize = 14.sp,
        )
        Text(str(R.string.voice_updates), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1000 to str(R.string.every_km), 500 to str(R.string.every_0_5_km), 0 to str(R.string.off_2)).forEach { (m, l) ->
                FilterChip(selected = every == m, onClick = { every = m; prefs.runVoiceEveryM = m }, label = { Text(l, maxLines = 1) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(str(R.string.auto_pause), Modifier.weight(1f), fontSize = 18.sp)
            Switch(checked = autoPause, onCheckedChange = { autoPause = it; prefs.runAutoPause = it })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(str(R.string.t_3_2_1_countdown), Modifier.weight(1f), fontSize = 18.sp)
            Switch(checked = countdown, onCheckedChange = { countdown = it; prefs.runCountdown = it })
        }
        Text(str(R.string.units), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !miles, onClick = { prefs.runMiles = false; onMiles(false) }, label = { Text(str(R.string.kilometres), maxLines = 1) })
            FilterChip(selected = miles, onClick = { prefs.runMiles = true; onMiles(true) }, label = { Text(str(R.string.miles), maxLines = 1) })
        }
    }
}

/** A big keypad for the goal: distance (decimal), time (h:mm) or pace (m:ss). */
@Composable
private fun GoalKeypad(plan: RunPlan, miles: Boolean, onDone: (RunPlan) -> Unit, onDismiss: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    val preview = when (plan.mode) {
        RunMode.DISTANCE -> typed.ifEmpty { "0" }
        RunMode.TIME, RunMode.PACE -> typed.padStart(3, '0').let { "${it.dropLast(2).trimStart('0').ifEmpty { "0" }}:${it.takeLast(2)}" }
        else -> typed
    }
    fun result(): RunPlan? = when (plan.mode) {
        RunMode.DISTANCE -> typed.toDoubleOrNull()?.takeIf { it > 0 }?.let { v -> plan.copy(distanceKm = if (miles) v * RunUnits.M_PER_MILE / 1000 else v) }
        RunMode.TIME -> typed.toIntOrNull()?.let { v -> plan.copy(minutes = (v / 100 * 60 + v % 100).coerceIn(1, 24 * 60)) }
        RunMode.PACE -> typed.toIntOrNull()?.let { v -> plan.copy(paceSecPerKm = (v / 100 * 60 + v % 100).coerceIn(120, 1200)) }
        else -> null
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = SurfaceNavy) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BigNumber(preview, fontSize = 64.sp)
                Text(goalText(plan, miles).second, color = TextSoft)
                val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", if (plan.mode == RunMode.DISTANCE) "." else "", "0", "⌫")
                keys.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { k ->
                            Surface(
                                onClick = {
                                    typed = when {
                                        k == "⌫" -> typed.dropLast(1)
                                        k == "." && "." in typed -> typed
                                        k.isEmpty() -> typed
                                        else -> (typed + k).take(6)
                                    }
                                },
                                enabled = k.isNotEmpty(),
                                shape = CircleShape,
                                color = if (k.isEmpty()) Color.Transparent else RaisedNavy,
                                modifier = Modifier.size(72.dp).semantics { contentDescription = if (k == "⌫") str(R.string.delete) else k },
                            ) { Box(contentAlignment = Alignment.Center) { Text(k, fontSize = 28.sp, color = TextMain) } }
                        }
                    }
                }
                Row {
                    TextButton(onClick = onDismiss) { Text(str(R.string.cancel)) }
                    TextButton(onClick = { result()?.let(onDone) ?: onDismiss() }) { Text(str(R.string.done), fontWeight = FontWeight.Bold) }
                }
                Text(
                    when (plan.mode) {
                        RunMode.TIME -> str(R.string.type_hours_and_minutes_e_g)
                        RunMode.PACE -> str(R.string.type_minutes_and_seconds_e_g)
                        else -> ""
                    },
                    color = TextSoft,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

/** A little longer than the tab slide. */
private const val MAP_DELAY_MS = 380L
