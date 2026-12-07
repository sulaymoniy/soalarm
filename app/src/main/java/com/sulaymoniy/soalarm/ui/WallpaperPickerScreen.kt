package com.sulaymoniy.soalarm.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.Button
import androidx.compose.runtime.remember
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.sulaymoniy.soalarm.ring.Wallpaper
import com.sulaymoniy.soalarm.ring.Legends
import com.sulaymoniy.soalarm.ring.Wallpapers
import kotlinx.coroutines.launch

/** The saved wallpaper choice: realm name (or NONE), item id, gallery file name. */
data class WallpaperChoice(val type: String, val id: String?, val uri: String?)

/**
 * Pick the wallpaper behind the ring screen: realm tabs, a thumbnail grid, "None" and
 * "From gallery". "Done" returns the choice; Cancel keeps the old one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperPickerScreen(current: WallpaperChoice, onDone: (WallpaperChoice) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var type by rememberSaveable { mutableStateOf(current.type) }
    var id by rememberSaveable { mutableStateOf(current.id) }
    var uri by rememberSaveable { mutableStateOf(current.uri) }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picked ->
        if (picked == null) return@rememberLauncherForActivityResult
        scope.launch {
            val name = Wallpapers.importFromGallery(context, picked)
            if (name == null) {
                Toast.makeText(context, str(R.string.couldn_t_open_that_photo), Toast.LENGTH_SHORT).show()
            } else {
                type = Wallpapers.Realm.GALLERY.name
                id = null
                uri = name
            }
        }
    }

    val pro = com.sulaymoniy.soalarm.pro.rememberPro()
    val realms = Wallpapers.TABS
    val sections = realms.map { PickerSection(it.name, it.title, locked = com.sulaymoniy.soalarm.pro.ProFeatures.realmLocked(it.name, pro)) } +
        PickerSection(Wallpapers.Realm.GALLERY.name, str(R.string.my_photos))
    val itemsBy = remember { realms.associateWith { realmItems(it) } }
    // Grid index of each section header (header + its tiles; My photos has None and + Add).
    val headers = remember {
        var at = 0
        realms.map { r -> at.also { at += 1 + itemsBy.getValue(r).size } } + at
    }
    val grid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val active by remember { androidx.compose.runtime.derivedStateOf { activeSection(grid.probeIndex(), headers) } }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        // Open at the section of the wallpaper in use.
        val i = sections.indexOfFirst { it.key == current.type }
        if (i > 0) grid.scrollToItem(headers[i])
    }
    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(str(R.string.ring_wallpaper)) },
                    navigationIcon = { TextButton(onClick = onCancel) { Text(str(R.string.cancel)) } },
                    actions = {
                        TextButton(onClick = { onDone(WallpaperChoice(type, id, uri)) }) {
                            Text(str(R.string.done), fontWeight = FontWeight.Bold)
                        }
                    },
                )
                SectionChips(sections, active, onPick = { i -> scope.launch { grid.animateScrollToItem(headers[i]) } })
            }
        },
    ) { padding ->
        LazyVerticalGrid(
            state = grid,
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            val full: (androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> androidx.compose.foundation.lazy.grid.GridItemSpan) =
                { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
            realms.forEachIndexed { ri, realm ->
                item(key = "h_" + realm.name, span = full) { PickerHeader(sections[ri]) }
                items(itemsBy.getValue(realm), key = { realm.name + it.first }) { (itemId, title) ->
                    Thumb(
                        selected = type == realm.name && id == itemId,
                        title = title,
                        onClick = {
                            // Free plan: some realms only; the others open the paywall.
                            if (com.sulaymoniy.soalarm.pro.ProFeatures.realmLocked(realm.name, pro)) com.sulaymoniy.soalarm.pro.Paywall.open() else { type = realm.name; id = itemId; uri = null }
                        },
                    ) { Wallpaper(realm.name, itemId, null, thumbnail = true) }
                }
            }
            // My photos: your own photo, "+ Add photo" and "None".
            item(key = "h_gallery", span = full) { PickerHeader(sections.last()) }
            if (type == Wallpapers.Realm.GALLERY.name) item(key = "g_photo") {
                Thumb(selected = true, title = str(R.string.your_photo), onClick = {}) { Wallpaper(type, id, uri, thumbnail = true) }
            }
            item(key = "g_add") {
                Thumb(selected = false, title = str(R.string.from_gallery), onClick = {
                    gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    Box(Modifier.fillMaxSize().background(CardNavy), contentAlignment = androidx.compose.ui.Alignment.Center) {
                        Text("+", fontSize = 40.sp, color = TextMain)
                    }
                }
            }
            item(key = "g_none") {
                Thumb(selected = type == Wallpapers.NONE, title = str(R.string.none), onClick = { type = Wallpapers.NONE; id = null; uri = null }) {
                    Wallpaper(Wallpapers.NONE, null, null, thumbnail = true)
                }
            }
        }
    }
}

@Composable
private fun Thumb(
    selected: Boolean,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier) {
        PickTile(selected = selected, title = title, onClick = onClick, modifier = Modifier.fillMaxWidth().aspectRatio(9f / 16f)) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp))) { content() }
        }
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** A realm's wallpapers as (id, title). */
private fun realmItems(realm: Wallpapers.Realm): List<Pair<String, String>> = when (realm) {
    Wallpapers.Realm.SPACE, Wallpapers.Realm.NATURE -> Wallpapers.IMAGES[realm].orEmpty()
    Wallpapers.Realm.COLOR -> Wallpapers.GRADIENTS.map { it.id to it.title }
    Wallpapers.Realm.SUCCESS -> Wallpapers.DESIGNS.map { it.id to it.title }
    Wallpapers.Realm.LEGENDS -> Legends.DESIGNS.map { it.id to it.title }
    Wallpapers.Realm.GALLERY -> emptyList()
}
