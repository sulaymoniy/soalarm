package com.sulaymoniy.soalarm.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import android.media.MediaPlayer
import com.sulaymoniy.soalarm.data.SoundEvent
import com.sulaymoniy.soalarm.sleep.NightSounds
import kotlinx.coroutines.launch
import java.io.File
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.data.SleepSession
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.sleep.SleepInsight
import com.sulaymoniy.soalarm.sleep.SleepService
import com.sulaymoniy.soalarm.sleep.SleepStore
import com.sulaymoniy.soalarm.sleep.SleepSummary
import com.sulaymoniy.soalarm.sleep.SoundSlots
import com.sulaymoniy.soalarm.ui.theme.FrostedPanel
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/**
 * "Good night": shows the explanation the first time, asks for the activity permission
 * (needed for the Sleep API), then starts the session. Refusing leaves sleep tracking off.
 */
@Composable
fun rememberGoodNight(onStarted: () -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var explain by remember { mutableStateOf(false) }
    var refused by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) {
            SleepService.start(context)
            onStarted()
        } else {
            refused = true
        }
    }
    fun go() {
        if (SleepService.hasActivityPermission(context)) {
            SleepService.start(context)
            onStarted()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ask.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        }
    }
    if (explain) {
        AlertDialog(
            onDismissRequest = { explain = false },
            title = { Text("How sleep tracking works") },
            text = { Text(SleepSummary.EXPLANATION + "\n\nTo sense when you sleep, SoAlarm needs the physical activity permission.") },
            confirmButton = { TextButton(onClick = { explain = false; prefs.sleepExplained = true; go() }) { Text("Good night") } },
            dismissButton = { TextButton(onClick = { explain = false }) { Text("Not now") } },
        )
    }
    if (refused) {
        AlertDialog(
            onDismissRequest = { refused = false },
            title = { Text("Sleep tracking is off") },
            text = { Text("Without the physical activity permission SoAlarm can't sense your sleep. Everything else works as usual.") },
            confirmButton = { TextButton(onClick = { refused = false }) { Text("OK") } },
        )
    }
    return { if (!prefs.sleepExplained) explain = true else go() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepScreen(onBack: (() -> Unit)?, onBreathe: () -> Unit) {
    val context = LocalContext.current
    val active by SleepService.active.collectAsStateWithLifecycle()
    val goodNight = rememberGoodNight()
    var details by rememberSaveable { mutableStateOf(false) }
    val latest by produceState<SleepSession?>(null, active) {
        value = withContext(Dispatchers.IO) {
            SleepStore.flush(context)
            AlarmDatabase.get(context).sleepDao().latest()
        }
    }
    val night = latest

    if (details && night != null) {
        BackHandler { details = false }
        SleepDetails(night, onBack = { details = false })
        return
    }

    var showPromise by rememberSaveable { mutableStateOf(false) }
    if (showPromise) PromiseDialog(onDismiss = { showPromise = false })
    Scaffold(topBar = { TopAppBar(title = { Text("Sleep") }, navigationIcon = { onBack?.let { TextButton(onClick = it) { Text("Back") } } }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (active) {
                val since = SleepStore.activeId(context)?.let { timeOf(it) } ?: ""
                Text("Sleeping since $since 🌙", style = MaterialTheme.typography.titleLarge)
                Button(onClick = { SleepService.stop(context) }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("I'm up", fontSize = 18.sp) }
            } else {
                Button(onClick = goodNight, modifier = Modifier.fillMaxWidth().height(60.dp)) { Text("🌙  Good night", fontSize = 20.sp) }
                OutlinedButton(onClick = onBreathe, modifier = Modifier.fillMaxWidth()) { Text("🫧  Breathe first") }
                OutlinedButton(onClick = { showPromise = true }, modifier = Modifier.fillMaxWidth()) { Text("✍️  Tomorrow's promise") }
            }
            if (night != null && !active) {
                MorningCard(night, onDetails = { details = true })
                NightSoundsList(night.id)
            }
            NightSoundsToggle()
            Text(SleepSummary.EXPLANATION, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One sentence and one picture for last night. */
@Composable
fun MorningCard(night: SleepSession, onDetails: () -> Unit, extra: @Composable () -> Unit = {}) {
    val context = LocalContext.current
    val slots = night.slotValues()
    val sounds = remember(night.id) { SoundSlots.forSession(context, night.id) }
    // One insight about sleep and challenge speed, only when the data says something.
    val insight by produceState<String?>(null, night.id) { value = withContext(Dispatchers.IO) { SleepInsight.load(context) } }
    FrostedPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(SleepSummary.sentence(night.sleepMinutes, slots), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            NightBubbles(SleepSummary.chunks(slots, sounds))
            insight?.let { Text("💡 $it", style = MaterialTheme.typography.bodyMedium) }
            extra()
            TextButton(onClick = onDetails) { Text("Details") }
        }
    }
}

/** The night as soap bubbles: calm = big and smooth, restless = small and shaky, sound = ripple. */
@Composable
fun NightBubbles(chunks: List<SleepSummary.Chunk>) {
    val reduce = rememberReduceMotion()
    val shake = if (reduce) 0f else {
        val t = rememberInfiniteTransition(label = "night")
        val v by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(900, easing = LinearEasing)), label = "s")
        v
    }
    val bubble = MaterialTheme.colorScheme.primary
    val ripple = MaterialTheme.colorScheme.secondary
    val calmShare = chunks.filter { it.hasData }.let { k -> if (k.isEmpty()) 0 else k.count { it.calm >= 0.5f } * 100 / k.size }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(90.dp)
            .semantics { contentDescription = "The night as bubbles: ${chunks.size} half hours, $calmShare percent calm, ${chunks.count { it.sound }} with sounds" },
    ) {
        if (chunks.isEmpty()) return@Canvas
        val slot = size.width / chunks.size
        val maxR = minOf(slot / 2f, size.height / 2f) * 0.92f
        chunks.forEachIndexed { i, c ->
            val center = Offset(slot * i + slot / 2, size.height / 2)
            val r = maxR * (0.35f + 0.65f * c.calm)
            val alpha = if (c.hasData) 0.85f else 0.25f
            if (c.calm >= 0.5f || !c.hasData) {
                drawCircle(bubble.copy(alpha = alpha * 0.25f), r, center)
                drawCircle(bubble.copy(alpha = alpha), r, center, style = Stroke(2.dp.toPx()))
            } else {
                // Restless: a wobbly outline that jitters a little.
                val path = Path()
                val n = 18
                for (k in 0..n) {
                    val a = 2 * PI * k / n
                    val wob = r * (1f + 0.18f * sin(a * 5 + shake + i).toFloat())
                    val p = Offset(center.x + (wob * kotlin.math.cos(a)).toFloat(), center.y + (wob * sin(a)).toFloat())
                    if (k == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                drawPath(path, bubble.copy(alpha = alpha * 0.2f))
                drawPath(path, bubble.copy(alpha = alpha), style = Stroke(1.5.dp.toPx()))
            }
            if (c.sound) {
                drawCircle(ripple.copy(alpha = 0.8f), r * 1.35f, center, style = Stroke(1.5.dp.toPx()))
                drawCircle(ripple.copy(alpha = 0.4f), r * 1.7f, center, style = Stroke(1.dp.toPx()))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepDetails(night: SleepSession, onBack: () -> Unit) {
    val slots = night.slotValues()
    val periods = SleepSummary.restlessPeriods(slots)
    Scaffold(topBar = { TopAppBar(title = { Text("Night details") }, navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }) }) { p ->
        Column(Modifier.fillMaxSize().padding(p).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row { Text("Bedtime", Modifier.weight(1f)); Text(timeOf(night.startedAt), fontWeight = FontWeight.Bold) }
            Row { Text("Wake time", Modifier.weight(1f)); Text(timeOf(night.endedAt), fontWeight = FontWeight.Bold) }
            Row { Text("Asleep", Modifier.weight(1f)); Text(SleepSummary.duration(night.sleepMinutes), fontWeight = FontWeight.Bold) }
            Text("Restless periods", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            if (periods.isEmpty()) Text("None noticed.")
            periods.forEach { r ->
                val from = night.startedAt + r.first * SleepSummary.SLOT_MINUTES * 60_000L
                val to = night.startedAt + (r.last + 1) * SleepSummary.SLOT_MINUTES * 60_000L
                Text("${timeOf(from)} – ${timeOf(to)}")
            }
            Text(SleepSummary.EXPLANATION, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

fun timeOf(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))

/** "3 sounds last night": time, label and ▶ play, plus "Delete all". */
@Composable
private fun NightSoundsList(sessionId: Long) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    val sounds by produceState(emptyList<SoundEvent>(), sessionId, refresh) {
        value = withContext(Dispatchers.IO) { AlarmDatabase.get(context).sleepDao().soundsFor(sessionId) }
    }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember { mutableStateOf<Long?>(null) }
    DisposableEffect(Unit) { onDispose { player?.release() } }
    if (sounds.isEmpty()) return
    FrostedPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${sounds.size} ${if (sounds.size == 1) "sound" else "sounds"} last night", style = MaterialTheme.typography.titleMedium)
            sounds.forEach { e ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${timeOf(e.at)}  ·  ${e.label}", Modifier.weight(1f))
                    TextButton(onClick = {
                        player?.release()
                        player = null
                        if (playing == e.id) {
                            playing = null
                        } else {
                            val f = File(NightSounds.dir(context), e.file)
                            player = runCatching {
                                MediaPlayer().apply {
                                    setDataSource(f.path)
                                    setOnCompletionListener { playing = null }
                                    prepare()
                                    start()
                                }
                            }.getOrNull()
                            playing = if (player != null) e.id else null
                        }
                    }) { Text(if (playing == e.id) "■ Stop" else "▶ Play") }
                }
            }
            OutlinedButton(onClick = {
                player?.release()
                player = null
                scope.launch {
                    withContext(Dispatchers.IO) { NightSounds.deleteAll(context) }
                    refresh++
                }
            }) { Text("Delete all") }
        }
    }
}

/** Off by default. Turning it on asks for the microphone; refusing leaves it off. */
@Composable
private fun NightSoundsToggle() {
    val context = LocalContext.current
    val prefs = remember { Prefs.get(context) }
    var on by remember { mutableStateOf(NightSounds.enabled(context)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        prefs.nightSounds = ok
        on = ok
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Night sounds diary", style = MaterialTheme.typography.titleMedium)
            Text(NightSounds.EXPLANATION, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Starts with your next Good night.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = on,
            onCheckedChange = { want ->
                if (!want) {
                    prefs.nightSounds = false
                    on = false
                } else if (Permissions.granted(context, Manifest.permission.RECORD_AUDIO)) {
                    prefs.nightSounds = true
                    on = true
                } else {
                    ask.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
        )
    }
}
