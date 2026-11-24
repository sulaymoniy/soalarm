package com.sulaymoniy.soalarm.ui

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
                title = { Text("Streak") },
                navigationIcon = { onBack?.let { TextButton(onClick = it) { Text("Back") } } },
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
                StatCard("Current", "🔥 ${summary.current}", Modifier.weight(1f))
                StatCard("Best", "🏆 ${summary.best}", Modifier.weight(1f))
            }
            Text(
                "Each day, your first alarm counts: finish its challenge without snoozing to keep the streak. Days with no alarm don't break it.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Heatmap(summary.days, today)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Legend(Clean, "No snooze")
                Legend(Snoozed, "Snoozed")
                Legend(Missed, "Not finished")
                Legend(MaterialTheme.colorScheme.surfaceContainerHighest, "No alarm")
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

/** Write tomorrow's promise (up to 120 characters) and set the evening reminder. */
@Composable
fun PromiseDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf(PromiseReminder.current(context).orEmpty()) }
    var remind by rememberSaveable { mutableStateOf(PromiseReminder.enabled(context)) }
    var time by remember { mutableStateOf(PromiseReminder.time(context)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tomorrow's promise") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("One goal for tomorrow. You'll see it when your alarm rings.", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.replace("\n", " ").take(PromiseStore.MAX_LENGTH) },
                    placeholder = { Text("e.g. Run 5 km before work") },
                    supportingText = { Text("${text.length}/${PromiseStore.MAX_LENGTH}") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Evening reminder", style = MaterialTheme.typography.labelLarge)
                        TextButton(
                            enabled = remind,
                            onClick = {
                                TimePickerDialog(
                                    context,
                                    { _, h, m -> time = LocalTime.of(h, m) },
                                    time.hour,
                                    time.minute,
                                    DateFormat.is24HourFormat(context),
                                ).show()
                            },
                        ) { Text(AlarmTime.formatTime(context, time.hour, time.minute)) }
                    }
                    Switch(checked = remind, onCheckedChange = { remind = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                PromiseReminder.update(context, remind, time)
                val promise = text
                scope.launch {
                    withContext(Dispatchers.IO) { PromiseReminder.savePromise(context, promise) }
                    onDismiss()
                }
            }) { Text("Save", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
