package com.sulaymoniy.soalarm.ui

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.AlarmSound
import com.sulaymoniy.soalarm.alarm.AlarmTime
import com.sulaymoniy.soalarm.data.Alarm
import com.sulaymoniy.soalarm.data.Challenge
import com.sulaymoniy.soalarm.data.Days
import com.sulaymoniy.soalarm.ring.MathGenerator
import com.sulaymoniy.soalarm.ring.MathLevel
import com.sulaymoniy.soalarm.ring.Wallpapers
import java.time.LocalTime
import java.time.format.TextStyle
import kotlin.math.roundToInt

/** Add or edit one alarm. [initial] is null for a new alarm. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmEditorScreen(
    initial: Alarm?,
    onCancel: () -> Unit,
    onSave: (Alarm) -> Unit,
    onDelete: (Alarm) -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val start = initial ?: LocalTime.now().plusHours(1).let { Alarm(hour = it.hour, minute = 0) }
    val timeState = rememberTimePickerState(
        initialHour = start.hour,
        initialMinute = start.minute,
        is24Hour = DateFormat.is24HourFormat(context),
    )
    var days by rememberSaveable { mutableIntStateOf(start.days) }
    var label by rememberSaveable { mutableStateOf(start.label) }
    var soundUri by rememberSaveable { mutableStateOf(start.soundUri) }
    var challengeType by rememberSaveable { mutableStateOf(start.challengeType) }
    var mathLevel by rememberSaveable { mutableIntStateOf(start.mathLevel) }
    var mathCount by rememberSaveable { mutableIntStateOf(start.mathCount) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var wallpaperType by rememberSaveable { mutableStateOf(start.wallpaperType) }
    var wallpaperId by rememberSaveable { mutableStateOf(start.wallpaperId) }
    var wallpaperUri by rememberSaveable { mutableStateOf(start.wallpaperUri) }
    var showWallpaperPicker by rememberSaveable { mutableStateOf(false) }

    if (showWallpaperPicker) {
        BackHandler { showWallpaperPicker = false }
        WallpaperPickerScreen(
            current = WallpaperChoice(wallpaperType, wallpaperId, wallpaperUri),
            onDone = {
                wallpaperType = it.type
                wallpaperId = it.id
                wallpaperUri = it.uri
                showWallpaperPicker = false
            },
            onCancel = { showWallpaperPicker = false },
        )
        return
    }

    if (showPicker) {
        BackHandler { showPicker = false }
        SoundPickerScreen(
            current = soundUri,
            onDone = { soundUri = it; showPicker = false },
            onCancel = { showPicker = false },
        )
        return
    }

    val draft = (initial ?: Alarm(hour = 0, minute = 0)).copy(
        hour = timeState.hour,
        minute = timeState.minute,
        days = days,
        label = label.trim(),
        enabled = true,
        soundUri = soundUri,
        challengeType = challengeType,
        mathLevel = mathLevel,
        mathCount = mathCount,
        wallpaperType = wallpaperType,
        wallpaperId = wallpaperId,
        wallpaperUri = wallpaperUri,
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (initial == null) "New alarm" else "Edit alarm") },
                navigationIcon = { TextButton(onClick = onCancel) { Text("Cancel") } },
                actions = {
                    TextButton(onClick = { onSave(draft) }) {
                        Text("Save", fontWeight = FontWeight.Bold)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            TimePicker(state = timeState)

            Text(
                AlarmTime.ringsInText(AlarmTime.nextTrigger(draft)),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )

            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Repeat: ${AlarmTime.daysText(days)}", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Days.ORDER.forEach { day ->
                        DayToggle(
                            letter = day.getDisplayName(TextStyle.NARROW, locale),
                            description = day.getDisplayName(TextStyle.FULL, locale),
                            selected = Days.has(days, day),
                            onClick = { days = Days.toggle(days, day) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it.take(40) },
                label = { Text("Label (optional)") },
                placeholder = { Text("e.g. Work") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Surface(
                onClick = { showPicker = true },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.sound_row_title), style = MaterialTheme.typography.labelMedium)
                        Text(
                            AlarmSound.name(context, soundUri),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Surface(
                onClick = { showWallpaperPicker = true },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Ring wallpaper", style = MaterialTheme.typography.labelMedium)
                        Text(
                            Wallpapers.name(wallpaperType, wallpaperId),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            ChallengeSection(
                challengeType = challengeType,
                mathLevel = mathLevel,
                mathCount = mathCount,
                onType = { challengeType = it },
                onLevel = { mathLevel = it },
                onCount = { mathCount = it },
            )

            if (initial != null) {
                OutlinedButton(
                    onClick = { onDelete(initial) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
                    Text("Delete alarm", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun DayToggle(letter: String, description: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        // Screen readers read the full day name instead of one letter.
        modifier = Modifier
            .size(42.dp)
            .semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(letter, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** How the alarm is stopped: wash hands (camera) or a math challenge with level and count. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChallengeSection(
    challengeType: String,
    mathLevel: Int,
    mathCount: Int,
    onType: (String) -> Unit,
    onLevel: (Int) -> Unit,
    onCount: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("To stop the alarm", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = challengeType == Challenge.WASH,
                onClick = { onType(Challenge.WASH) },
                label = { Text("Wash hands") },
            )
            FilterChip(
                selected = challengeType == Challenge.MATH,
                onClick = { onType(Challenge.MATH) },
                label = { Text("Math") },
            )
        }
        if (challengeType == Challenge.MATH) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MathLevel.entries.forEach { level ->
                    FilterChip(
                        selected = mathLevel == level.ordinal,
                        onClick = { onLevel(level.ordinal) },
                        label = { Text(level.title) },
                    )
                }
            }
            Text(
                MathLevel.of(mathLevel).hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                if (mathCount == 1) "1 problem" else "$mathCount problems",
                style = MaterialTheme.typography.labelLarge,
            )
            Slider(
                value = mathCount.toFloat(),
                onValueChange = { onCount(it.roundToInt()) },
                valueRange = MathGenerator.MIN_COUNT.toFloat()..MathGenerator.MAX_COUNT.toFloat(),
                steps = MathGenerator.MAX_COUNT - MathGenerator.MIN_COUNT - 1,
            )
        }
    }
}
