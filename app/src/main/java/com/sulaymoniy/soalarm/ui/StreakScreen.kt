package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sulaymoniy.soalarm.alarm.AlarmTime
import com.sulaymoniy.soalarm.alarm.PromiseReminder
import com.sulaymoniy.soalarm.alarm.PromiseStore
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.data.DayStatus
import com.sulaymoniy.soalarm.data.Streaks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

private val Clean = Color(0xFF2EA043)
private val Snoozed = Color(0xFFE3A21A)
private val Missed = Color(0xFFD9534F)

/** Current and best streak, plus a 12-week calendar of wake-ups. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreakScreen(onBack: (() -> Unit)?) {
    val context = LocalContext.current
    val logs by remember { AlarmDatabase.get(context).wakeLogDao().observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val today = LocalDate.now()
    val summary = remember(logs, today) { Streaks.summarize(logs, today) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(str(R.string.streak)) },
                navigationIcon = { onBack?.let { TextButton(onClick = it) { Text(str(R.string.back)) } } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(str(R.string.current), "${summary.current}", Modifier.weight(1f))
                StatCard(str(R.string.best), "🏆 ${summary.best}", Modifier.weight(1f))
            }
            Text(
                str(R.string.each_day_your_first_alarm_counts),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Heatmap(summary.days, today)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Legend(Clean, str(R.string.no_snooze))
                Legend(Snoozed, str(R.string.snoozed))
                Legend(Missed, str(R.string.not_finished))
                Legend(MaterialTheme.colorScheme.surfaceContainerHighest, str(R.string.no_alarm))
            }
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(value, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Text("days", style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Weeks as columns (oldest on the left), Monday to Sunday top to bottom. */
@Composable
private fun Heatmap(days: Map<LocalDate, DayStatus>, today: LocalDate) {
    val first = days.keys.minOrNull() ?: return
    val start = first.minusDays((first.dayOfWeek.value - 1).toLong())
    val weeks = generateSequence(start) { it.plusWeeks(1) }.takeWhile { it <= today }.toList()
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            DayOfWeek.entries.forEach { d ->
                Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                    Text(d.getDisplayName(TextStyle.NARROW, Locale.getDefault()), fontSize = 10.sp)
                }
            }
        }
        weeks.forEach { monday ->
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                (0L..6L).forEach { i ->
                    val day = monday.plusDays(i)
                    val status = days[day]
                    val color = when {
                        day > today || status == null -> Color.Transparent
                        status == DayStatus.CLEAN -> Clean
                        status == DayStatus.SNOOZED -> Snoozed
                        status == DayStatus.MISSED -> Missed.copy(alpha = 0.55f)
                        else -> empty
                    }
                    Box(
                        Modifier
                            .size(16.dp)
                            .background(color, MaterialTheme.shapes.extraSmall)
                            .semantics { contentDescription = "$day: ${status?.name?.lowercase() ?: "none"}" },
                    )
                }
            }
        }
    }
}

@Composable
private fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).background(color, MaterialTheme.shapes.extraSmall))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

/** Write tomorrow's promise (up to 120 characters). The reminder is in Settings → Sleep. */
@Composable
fun PromiseDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf(PromiseReminder.current(context).orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str(R.string.tomorrow_s_promise)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(str(R.string.one_goal_for_tomorrow_you_ll), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.replace("\n", " ").take(PromiseStore.MAX_LENGTH) },
                    placeholder = { Text(str(R.string.e_g_run_5_km_before)) },
                    supportingText = { Text("${text.length}/${PromiseStore.MAX_LENGTH}") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val promise = text
                scope.launch {
                    withContext(Dispatchers.IO) { PromiseReminder.savePromise(context, promise) }
                    onDismiss()
                }
            }) { Text(str(R.string.save), fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(str(R.string.cancel)) } },
    )
}
