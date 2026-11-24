package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.i18n.str
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.AlarmSound
import com.sulaymoniy.soalarm.alarm.AlarmSoundOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pick the sound an alarm plays. Tapping a row selects it and previews it at alarm
 * volume; tapping the playing row again stops it. "Done" returns the chosen URI
 * (null = Orkney); back/cancel keeps the old one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundPickerScreen(current: String?, onDone: (String?) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var options by remember { mutableStateOf<List<AlarmSoundOption>?>(null) }
    var selectedKey by remember { mutableStateOf(current ?: AlarmSoundOption.ORKNEY_KEY) }
    var selectedUri by remember { mutableStateOf(current) }
    var playingKey by remember { mutableStateOf<String?>(null) }

    val preview = remember { SoundPreview(context) }
    // A song picked from the phone's files: shown at the top of the list.
    var song by remember { mutableStateOf<AlarmSoundOption?>(null) }

    // Load the phone's alarm sounds off the main thread.
    LaunchedEffect(Unit) {
        options = withContext(Dispatchers.IO) {
            val list = AlarmSound.options(context)
            if (current != null && list.none { it.uri == current }) {
                song = AlarmSoundOption(AlarmSound.name(context, current), current)
            }
            list
        }
    }

    // Stop the preview when the app goes to the background, and when leaving the screen.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        preview.stop()
        playingKey = null
    }
    DisposableEffect(Unit) { onDispose { preview.release() } }

    fun onRowTap(option: AlarmSoundOption) {
        selectedKey = option.key
        selectedUri = option.uri
        if (playingKey == option.key) {
            preview.stop()
            playingKey = null
        } else {
            playingKey = option.key
            scope.launch { preview.play(option.uri) { if (playingKey == option.key) playingKey = null } }
        }
    }

    val songPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (!AlarmSound.keepAccess(context, uri)) {
            Toast.makeText(context, str(R.string.this_app_may_lose_access_to), Toast.LENGTH_LONG).show()
        }
        scope.launch {
            val title = withContext(Dispatchers.IO) { AlarmSound.songName(context, uri.toString()) }
                ?: context.getString(R.string.sound_unknown_name)
            val option = AlarmSoundOption(title, uri.toString())
            song = option
            playingKey = null
            onRowTap(option)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sound_picker_title)) },
                navigationIcon = {
                    TextButton(onClick = { preview.stop(); onCancel() }) {
                        Text(stringResource(R.string.sound_cancel))
                    }
                },
                actions = {
                    TextButton(onClick = { preview.stop(); onDone(selectedUri) }) {
                        Text(stringResource(R.string.sound_done), fontWeight = FontWeight.Bold)
                    }
                },
            )
        },
    ) { padding ->
        val list = options
        if (list == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item(key = "__pick_song__") {
                TextButton(
                    onClick = { preview.stop(); playingKey = null; songPicker.launch(arrayOf("audio/*")) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(str(R.string.pick_a_song), style = MaterialTheme.typography.titleSmall, modifier = Modifier.fillMaxWidth())
                }
                HorizontalDivider()
            }
            val all = listOfNotNull(song) + list.filter { it.key != song?.key }
            items(all, key = { it.key }) { option ->
                SoundRow(
                    title = option.title,
                    selected = option.key == selectedKey,
                    playing = option.key == playingKey,
                    onClick = { onRowTap(option) },
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun SoundRow(title: String, selected: Boolean, playing: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick)
            .semantics { contentDescription = title }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f).padding(start = 8.dp),
        )
        if (playing) {
            Text(
                stringResource(R.string.sound_playing),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            CircularProgressIndicator(
                modifier = Modifier.padding(start = 8.dp).size(18.dp),
                strokeWidth = 2.dp,
            )
        }
    }
}

/**
 * Plays one sound preview at a time, at alarm volume. Preparing happens off the main
 * thread, so a slow sound doesn't freeze the list.
 */
internal class SoundPreview(private val context: Context) {
    /** Preview volume 0..1 (the alarm's volume setting). */
    var volume: Float = 1f
        set(value) {
            field = value
            runCatching { player?.setVolume(value, value) }
        }

    private var player: MediaPlayer? = null
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    suspend fun play(uri: String?, onDone: () -> Unit) {
        stop()
        val created = withContext(Dispatchers.IO) {
            try {
                val mp = if (uri.isNullOrEmpty()) {
                    MediaPlayer.create(context, R.raw.orkney, attributes, 0) ?: return@withContext null
                } else {
                    MediaPlayer().apply {
                        setAudioAttributes(attributes)
                        setDataSource(context, uri.toUri())
                        prepare()
                    }
                }
                mp.apply { isLooping = false; setOnCompletionListener { onDone() } }
            } catch (e: Exception) {
                Log.w(TAG, "Preview failed for $uri", e)
                null
            }
        }
        if (created == null) {
            onDone()
            return
        }
        // The user may have left or tapped again while it prepared.
        if (player != null) {
            created.release()
            return
        }
        player = created
        try {
            created.setVolume(volume, volume)
            created.start()
        } catch (e: Exception) {
            Log.w(TAG, "Preview start failed", e)
            onDone()
        }
    }

    fun stop() {
        player?.run { runCatching { stop() }; release() }
        player = null
    }

    fun release() = stop()

    private companion object {
        const val TAG = "SoundPreview"
    }
}
