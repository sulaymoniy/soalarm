package com.sulaymoniy.soalarm.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.mutableIntStateOf
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import androidx.compose.ui.graphics.graphicsLayer
import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.AlarmSound
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.sound.SoAlarmSounds
import com.sulaymoniy.soalarm.sound.SoundChoice
import com.sulaymoniy.soalarm.sound.SoundGroup
import com.sulaymoniy.soalarm.sound.UserSounds
import com.sulaymoniy.soalarm.sound.songs.Catalog
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One row of the picker. [uri] null = Dawn, the default. */
private data class SoundRowData(
    val key: String,
    val title: String,
    val uri: String?,
    val group: SoundGroup,
    val user: UserSounds.Item? = null,
    val random: Boolean = false,
)

private val GROUP_ICON = mapOf(
    SoundGroup.DEFAULT to R.drawable.ms_wb_twilight,
    SoundGroup.CALM to R.drawable.ms_spa,
    SoundGroup.FUN to R.drawable.ms_celebration,
    SoundGroup.LOUD to R.drawable.ms_campaign,
    SoundGroup.MINE to R.drawable.ms_library_music,
    SoundGroup.DEVICE to R.drawable.ms_smartphone,
)

private fun keyOf(uri: String?) = uri ?: "__default__"

/**
 * Pick the sound an alarm plays: section chips at the top, the list grouped under section
 * headers (each with "Random" first), a ▶ preview on every row, "Add sound" and "Select"
 * at the bottom. Returns the chosen value (null = Dawn); Cancel keeps the old one.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SoundPickerScreen(current: String?, onDone: (String?) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preview = remember { SoundPreview(context) }
    var selected by rememberSaveable { mutableStateOf(current) }
    var playingKey by remember { mutableStateOf<String?>(null) }
    var userItems by remember { mutableStateOf(UserSounds.all(context)) }

    // Device sounds load only when that section is opened (music needs a permission).
    val currentIsDevice = current != null && !current.startsWith("soalarm:")
    var deviceOpen by rememberSaveable { mutableStateOf(currentIsDevice) }
    var ringtones by remember { mutableStateOf<List<SoundRowData>?>(null) }
    var music by remember { mutableStateOf<List<SoundRowData>?>(null) }
    val audioPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    var musicAllowed by remember { mutableStateOf(Permissions.granted(context, audioPermission)) }
    val askMusic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { musicAllowed = it }
    LaunchedEffect(deviceOpen) {
        if (deviceOpen && ringtones == null) ringtones = withContext(Dispatchers.IO) { loadRingtones(context) }
    }
    LaunchedEffect(deviceOpen, musicAllowed) {
        if (deviceOpen && musicAllowed && music == null) music = withContext(Dispatchers.IO) { loadMusic(context) }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { preview.stop(); playingKey = null }
    DisposableEffect(Unit) { onDispose { preview.release() } }

    fun togglePreview(row: SoundRowData) {
        if (playingKey == row.key) {
            preview.stop(); playingKey = null
        } else {
            playingKey = row.key
            scope.launch { preview.play(row.uri) { if (playingKey == row.key) playingKey = null } }
        }
    }

    // Add sound / edit / delete.
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<EditState?>(null) }
    var deleting by remember { mutableStateOf<UserSounds.Item?>(null) }
    val addLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        preview.stop(); playingKey = null
        scope.launch {
            adding = true
            val result = withContext(Dispatchers.IO) { UserSounds.add(context, uri) }
            adding = false
            when (result) {
                is UserSounds.AddResult.Added -> {
                    userItems = UserSounds.all(context)
                    editing = EditState(result.item, result.durationMs, isNew = true)
                }
                UserSounds.AddResult.TooBig -> Toast.makeText(context, str(R.string.sound_too_big), Toast.LENGTH_LONG).show()
                UserSounds.AddResult.Unsupported -> Toast.makeText(context, str(R.string.sound_unsupported), Toast.LENGTH_LONG).show()
            }
        }
    }

    // Free plan: built-in Fun and Loud sounds (and their Random) open the paywall; preview stays free.
    val pro = com.sulaymoniy.soalarm.pro.rememberPro()
    fun choose(row: SoundRowData) {
        val locked = row.user == null && row.group != SoundGroup.DEVICE && row.group != SoundGroup.MINE &&
            com.sulaymoniy.soalarm.pro.ProFeatures.soundGroupLocked(row.group, pro)
        if (locked) com.sulaymoniy.soalarm.pro.Paywall.open() else selected = row.uri
    }

    // The list: header, Random, then the sounds of each section.
    val groups = SoundGroup.entries
    val rowsBy: Map<SoundGroup, List<SoundRowData>> = remember(userItems, ringtones, music) {
        groups.associateWith { g ->
            val own = Catalog.ALARMS.filter { SoundChoice.groupOf(it.section) == g }.map {
                val uri = SoAlarmSounds.uri(it)
                val title = SoAlarmSounds.title(it) + if (uri == null) " (${str(R.string.sound_default_tag)})" else ""
                SoundRowData(keyOf(uri), title, uri, g)
            }
            val mine = userItems.filter { it.group == g }.map { SoundRowData(UserSounds.uri(it), it.name, UserSounds.uri(it), g, user = it) }
            val device = if (g == SoundGroup.DEVICE) ringtones.orEmpty() + music.orEmpty() else emptyList()
            own + mine + device
        }
    }
    val listState = rememberLazyListState()
    // Index of each section's header in the list, for the chips.
    val headerIndex = remember(rowsBy, deviceOpen, musicAllowed) {
        var i = 0
        groups.associateWith { g ->
            val at = i
            val rows = rowsBy[g].orEmpty()
            i += 1 // header
            i += when {
                g == SoundGroup.DEVICE && !deviceOpen -> 1
                g == SoundGroup.DEVICE -> 1 + rows.size + (if (!musicAllowed) 1 else 0) + (if (ringtones == null) 1 else 0)
                rows.isEmpty() -> 1 // the empty note
                else -> 1 + rows.size
            }
            at
        }
    }
    val visibleGroup by remember { derivedStateOf { headerIndex.entries.lastOrNull { it.value <= listState.firstVisibleItemIndex }?.key ?: SoundGroup.DEFAULT } }
    val reduceMotion = rememberReduceMotion()
    var asList by rememberSaveable { mutableStateOf(com.sulaymoniy.soalarm.settings.Prefs.get(context).soundsAsList) }
    val albums = !asList && !reduceMotion

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(str(R.string.sound_picker_title)) },
                    navigationIcon = { TextButton(onClick = { preview.stop(); onCancel() }) { Text(str(R.string.sound_cancel)) } },
                    actions = {
                        if (!reduceMotion) TextButton(onClick = {
                            asList = !asList
                            com.sulaymoniy.soalarm.settings.Prefs.get(context).soundsAsList = asList
                        }) { ViewToggleIcon(if (asList) R.drawable.ms_view_carousel else R.drawable.ms_view_list, str(if (asList) R.string.show_as_albums else R.string.show_as_list)) }
                    },
                )
                if (!albums) LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                ) {
                    items(groups) { g ->
                        FilterChip(
                            selected = g == visibleGroup,
                            onClick = {
                                if (g == SoundGroup.DEVICE) deviceOpen = true
                                scope.launch { listState.animateScrollToItem(headerIndex[g] ?: 0) }
                            },
                            label = { Text(AlarmSound.groupTitle(g)) },
                            leadingIcon = { Icon(painterResource(GROUP_ICON.getValue(g)), null, Modifier.size(18.dp)) },
                        )
                    }
                }
            }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        Text(str(R.string.sound_add), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 10.dp))
                        FloatingActionButton(
                            onClick = { preview.stop(); playingKey = null; addLauncher.launch(arrayOf("audio/*")) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.size(52.dp).semantics { contentDescription = str(R.string.sound_add) },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.ms_music_note), null, Modifier.size(24.dp))
                                Icon(painterResource(R.drawable.ic_add), null, Modifier.size(14.dp).align(Alignment.TopEnd))
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { preview.stop(); onDone(selected) }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                        Text(str(R.string.sound_select), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                }
            }
        },
    ) { padding ->
        if (albums) {
            // Each pack is a record sleeve on the shelf; the open one lists its sounds.
            @Composable
            fun AlbumCover(g: SoundGroup) {
                val rows = rowsBy[g].orEmpty()
                val random = SoundRowData("random_$g", str(R.string.sound_random), SoundChoice.randomUri(g), g, random = true)
                val spinning = playingKey != null && (playingKey == random.key || rows.any { it.key == playingKey })
                Column(Modifier.fillMaxSize().background(CardNavy)) {
                    Row(Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        SpinningDisc(spinning, groupColor(g))
                        Text(AlarmSound.groupTitle(g), color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp).weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (com.sulaymoniy.soalarm.pro.ProFeatures.soundGroupLocked(g, pro)) com.sulaymoniy.soalarm.pro.ProBadge()
                    }
                    when {
                        g == SoundGroup.DEVICE && !deviceOpen -> FilledTonalButton(onClick = { deviceOpen = true }, modifier = Modifier.padding(14.dp)) { Text(str(R.string.sound_open_device)) }
                        g == SoundGroup.DEVICE && ringtones == null -> Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(24.dp)) }
                        rows.isEmpty() -> Text(str(R.string.sound_mine_empty), color = TextSoft, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                        else -> LazyColumn(Modifier.weight(1f)) {
                            item(key = random.key) {
                                SoundRow(random, selected == random.uri, playingKey == random.key, subtitle = str(R.string.sound_random_desc), onSelect = { choose(random) }, onPreview = { togglePreview(random) })
                            }
                            items(rows, key = { it.key }) { row ->
                                SoundRow(row, keyOf(selected) == row.key, playingKey == row.key, onSelect = { choose(row) }, onPreview = { togglePreview(row) })
                            }
                            if (g == SoundGroup.DEVICE && !musicAllowed) item(key = "music_permission") {
                                FilledTonalButton(onClick = { askMusic.launch(audioPermission) }, modifier = Modifier.padding(14.dp)) { Text(str(R.string.allow)) }
                            }
                        }
                    }
                    // "Add sound" stays on the My sounds album (and in the bar below).
                    if (g == SoundGroup.MINE) {
                        TextButton(
                            onClick = { preview.stop(); playingKey = null; addLauncher.launch(arrayOf("audio/*")) },
                            modifier = Modifier.padding(8.dp),
                        ) { Text("+ " + str(R.string.sound_add)) }
                    }
                }
            }
            val startAlbum = remember {
                groups.indexOfFirst { g -> SoundChoice.randomUri(g) == current || rowsBy[g].orEmpty().any { it.key == keyOf(current) } }.coerceAtLeast(0)
            }
            var album by rememberSaveable { mutableIntStateOf(startAlbum) }
            Column(Modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.Center) {
                ShelfCarousel(
                    items = groups.map { g ->
                        ShelfItem(
                            key = g,
                            name = AlarmSound.groupTitle(g),
                            color = groupColor(g),
                            spine = { ShelfSpine(AlarmSound.groupTitle(g), icon = { Icon(painterResource(GROUP_ICON.getValue(g)), null, Modifier.size(24.dp), tint = Color.White) }) },
                            cover = { AlbumCover(g) },
                        )
                    },
                    selected = album,
                    onSelect = { album = it; if (groups[it] == SoundGroup.DEVICE) deviceOpen = true },
                    height = 440.dp,
                    coverWidth = 290.dp,
                )
            }
            return@Scaffold
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 16.dp)) {
            for (g in groups) {
                item(key = "h_$g") { SectionTitle(g) }
                val rows = rowsBy[g].orEmpty()
                if (g == SoundGroup.DEVICE && !deviceOpen) {
                    item(key = "open_device") {
                        FilledTonalButton(onClick = { deviceOpen = true }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            Text(str(R.string.sound_open_device))
                        }
                    }
                    continue
                }
                if (g == SoundGroup.DEVICE && ringtones == null) item(key = "device_loading") {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(24.dp)) }
                }
                if (rows.isEmpty() && g != SoundGroup.DEVICE) {
                    item(key = "empty_$g") { Text(str(R.string.sound_mine_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) }
                } else if (rows.isNotEmpty()) {
                    // Random: a different sound from this section at every ring.
                    val r = SoundRowData("random_$g", str(R.string.sound_random), SoundChoice.randomUri(g), g, random = true)
                    item(key = r.key) {
                        SoundRow(r, selected == r.uri, playingKey == r.key, subtitle = str(R.string.sound_random_desc), onSelect = { choose(r) }, onPreview = { togglePreview(r) })
                    }
                    items(rows, key = { it.key }) { row ->
                        var menu by remember { mutableStateOf(false) }
                        Box {
                            SoundRow(
                                row, keyOf(selected) == row.key, playingKey == row.key,
                                onSelect = { choose(row) },
                                onPreview = { togglePreview(row) },
                                onLongClick = row.user?.let { { menu = true } },
                            )
                            row.user?.let { item ->
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(text = { Text(str(R.string.sound_rename)) }, onClick = {
                                        menu = false; editing = EditState(item, UserSounds.durationMs(UserSounds.file(context, item)), isNew = false)
                                    })
                                    DropdownMenuItem(text = { Text(str(R.string.sound_move)) }, onClick = {
                                        menu = false; editing = EditState(item, UserSounds.durationMs(UserSounds.file(context, item)), isNew = false)
                                    })
                                    DropdownMenuItem(text = { Text(str(R.string.sound_delete), color = Danger) }, onClick = { menu = false; deleting = item })
                                }
                            }
                        }
                    }
                }
                if (g == SoundGroup.DEVICE && !musicAllowed) item(key = "music_permission") {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                        Text(str(R.string.sound_music_permission), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FilledTonalButton(onClick = { askMusic.launch(audioPermission) }, modifier = Modifier.padding(top = 6.dp)) { Text(str(R.string.allow)) }
                    }
                }
                if (g == SoundGroup.DEVICE && !music.isNullOrEmpty()) item(key = "music_note") {
                    Text(str(R.string.sound_music_locked_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                }
            }
        }
    }

    if (adding) {
        AlertDialog(onDismissRequest = {}, confirmButton = {}, text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp)); Spacer(Modifier.width(16.dp)); Text(str(R.string.sound_adding))
            }
        })
    }
    editing?.let { state ->
        EditSoundDialog(
            state = state,
            onSave = { item ->
                UserSounds.update(context, item)
                userItems = UserSounds.all(context)
                if (state.isNew) selected = UserSounds.uri(item)
                editing = null
            },
            onCancel = {
                // Cancelling a new sound takes it back out.
                if (state.isNew) { UserSounds.delete(context, state.item); userItems = UserSounds.all(context) }
                editing = null
            },
        )
    }
    deleting?.let { item ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            text = { Text(str(R.string.sound_delete_confirm, item.name)) },
            confirmButton = {
                TextButton(onClick = {
                    preview.stop(); playingKey = null
                    UserSounds.delete(context, item)
                    if (selected == UserSounds.uri(item)) selected = null
                    userItems = UserSounds.all(context)
                    deleting = null
                }) { Text(str(R.string.sound_delete), color = Danger) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(str(R.string.sound_cancel)) } },
        )
    }
}

private class EditState(val item: UserSounds.Item, val durationMs: Long, val isNew: Boolean)

/** Name, section and start point of a sound the user added. */
@Composable
private fun EditSoundDialog(state: EditState, onSave: (UserSounds.Item) -> Unit, onCancel: () -> Unit) {
    var name by remember { mutableStateOf(state.item.name) }
    var group by remember { mutableStateOf(state.item.group) }
    val maxStart = ((state.durationMs - 1000).coerceAtLeast(0) / 1000).toInt().coerceAtMost(UserSounds.MAX_START_MS / 1000)
    var start by remember { mutableStateOf((state.item.startMs / 1000).coerceAtMost(maxStart)) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(str(if (state.isNew) R.string.sound_add_title else R.string.sound_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, label = { Text(str(R.string.sound_name)) }, singleLine = true)
                Text(str(R.string.sound_group), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (g in listOf(SoundGroup.FUN, SoundGroup.CALM, SoundGroup.LOUD, SoundGroup.MINE)) {
                        FilterChip(selected = group == g, onClick = { group = g }, label = { Text(AlarmSound.groupTitle(g), maxLines = 1, fontSize = 12.sp) })
                    }
                }
                if (maxStart > 0) {
                    Text(str(R.string.sound_start_at, start), style = MaterialTheme.typography.labelLarge)
                    Slider(value = start.toFloat(), onValueChange = { start = it.toInt() }, valueRange = 0f..maxStart.toFloat())
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onSave(state.item.copy(name = name.trim(), group = group, startMs = start * 1000)) }) { Text(str(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(str(R.string.sound_cancel)) } },
    )
}

@Composable
private fun SectionTitle(g: SoundGroup) {
    Row(Modifier.padding(start = 20.dp, top = 18.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(GROUP_ICON.getValue(g)), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text(AlarmSound.groupTitle(g), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        if (com.sulaymoniy.soalarm.pro.ProFeatures.soundGroupLocked(g, com.sulaymoniy.soalarm.pro.rememberPro())) com.sulaymoniy.soalarm.pro.ProBadge(Modifier.padding(start = 8.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SoundRow(
    row: SoundRowData,
    selected: Boolean,
    playing: Boolean,
    subtitle: String? = null,
    onSelect: () -> Unit,
    onPreview: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val highlight = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(highlight)
            .combinedClickable(role = Role.RadioButton, onClick = onSelect, onLongClick = onLongClick)
            .semantics { this.selected = selected }
            .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        if (row.random) Icon(painterResource(R.drawable.ms_shuffle), null, Modifier.padding(end = 6.dp).size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(row.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        IconButton(onClick = onPreview, modifier = Modifier.semantics { contentDescription = str(if (playing) R.string.sound_stop_preview else R.string.sound_preview) }) {
            if (playing) PlayingBars() else Icon(painterResource(R.drawable.ms_play_arrow), null)
        }
    }
}

/** Each pack's sleeve colour. */
private fun groupColor(g: SoundGroup): Color = when (g) {
    SoundGroup.DEFAULT -> Color(0xFF3B4F8F)
    SoundGroup.CALM -> Color(0xFF2F7D6E)
    SoundGroup.FUN -> Color(0xFFA9507A)
    SoundGroup.LOUD -> Color(0xFFA8472E)
    SoundGroup.MINE -> Color(0xFF6A4E9C)
    SoundGroup.DEVICE -> Color(0xFF4A5578)
}

/** A small record that turns while one of its pack's sounds plays. */
@Composable
private fun SpinningDisc(spinning: Boolean, label: Color) {
    val angle = if (spinning && !rememberReduceMotion()) {
        rememberInfiniteTransition(label = "disc").animateFloat(0f, 360f, infiniteRepeatable(tween(1800, easing = androidx.compose.animation.core.LinearEasing)), label = "spin").value
    } else 0f
    androidx.compose.foundation.Canvas(Modifier.size(34.dp).graphicsLayer { rotationZ = angle }) {
        drawCircle(Color(0xFF0E1016))
        for (r in listOf(0.85f, 0.7f, 0.55f)) drawCircle(Color.White.copy(alpha = 0.08f), radius = size.minDimension / 2 * r, style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
        drawCircle(label, radius = size.minDimension * 0.18f)
        // A notch, so the turning is visible.
        drawCircle(Color.White.copy(alpha = 0.7f), radius = 1.6.dp.toPx(), center = center.copy(x = center.x + size.minDimension * 0.1f))
    }
}

/** Three bouncing bars while a preview plays (still bars with "Remove animations"). */
@Composable
private fun PlayingBars() {
    val color = MaterialTheme.colorScheme.primary
    val reduce = rememberReduceMotion()
    val t = rememberInfiniteTransition(label = "bars")
    Row(Modifier.size(22.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
        for (k in 0..2) {
            val h = if (reduce) 0.6f else t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(380 + k * 90), RepeatMode.Reverse), label = "bar$k").value
            Box(Modifier.width(5.dp).fillMaxHeight(h).clip(RoundedCornerShape(2.dp)).background(color))
        }
    }
}

private fun loadRingtones(context: Context): List<SoundRowData> = runCatching {
    val m = RingtoneManager(context).apply { setType(RingtoneManager.TYPE_ALARM) }
    val c = m.cursor
    buildList {
        while (c.moveToNext()) {
            val title = c.getString(RingtoneManager.TITLE_COLUMN_INDEX) ?: continue
            val uri = m.getRingtoneUri(c.position).toString()
            add(SoundRowData(uri, title, uri, SoundGroup.DEVICE))
        }
    }
}.getOrDefault(emptyList())

/** Music files on the phone (needs the audio permission). */
private fun loadMusic(context: Context): List<SoundRowData> = runCatching {
    val coll = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    context.contentResolver.query(
        coll, arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE),
        "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE",
    )?.use { c ->
        buildList {
            while (c.moveToNext() && size < 500) {
                val uri = ContentUris.withAppendedId(coll, c.getLong(0)).toString()
                add(SoundRowData(uri, c.getString(1) ?: continue, uri, SoundGroup.DEVICE))
            }
        }
    }.orEmpty()
}.getOrDefault(emptyList())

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

    suspend fun play(choice: String?, onDone: () -> Unit) {
        stop()
        val created = withContext(Dispatchers.IO) {
            try {
                // "Random" previews one sound of its section.
                val uri = SoundChoice.resolve(context, choice)
                val own = SoAlarmSounds.songFor(uri)
                val user = UserSounds.byUri(context, uri)
                val mp = when {
                    user != null -> MediaPlayer().apply {
                        setAudioAttributes(attributes)
                        setDataSource(UserSounds.file(context, user).path)
                        prepare()
                        if (user.startMs > 0) seekTo(user.startMs)
                    }
                    own != null -> {
                        // Made on the phone the first time it's needed (a second or so).
                        val f = SoAlarmSounds.ensure(context, own) ?: return@withContext null
                        MediaPlayer().apply { setAudioAttributes(attributes); setDataSource(f.path); prepare() }
                    }
                    else -> MediaPlayer().apply {
                        setAudioAttributes(attributes)
                        setDataSource(context, uri!!.toUri())
                        prepare()
                    }
                }
                mp.apply { isLooping = false; setOnCompletionListener { onDone() } }
            } catch (e: Exception) {
                Log.w(TAG, "Preview failed", e)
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
