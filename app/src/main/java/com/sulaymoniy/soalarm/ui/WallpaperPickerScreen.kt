package com.sulaymoniy.soalarm.ui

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
    var tab by rememberSaveable {
        mutableIntStateOf(Wallpapers.TABS.indexOfFirst { it.name == current.type }.coerceAtLeast(0))
    }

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(str(R.string.ring_wallpaper)) },
                navigationIcon = { TextButton(onClick = onCancel) { Text(str(R.string.cancel)) } },
                actions = {
                    TextButton(onClick = { onDone(WallpaperChoice(type, id, uri)) }) {
                        Text(str(R.string.done), fontWeight = FontWeight.Bold)
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f),
                ) { Text(str(R.string.from_gallery)) }
                OutlinedButton(
                    onClick = { type = Wallpapers.NONE; id = null; uri = null },
                    modifier = Modifier.weight(1f),
                ) { Text(if (type == Wallpapers.NONE) str(R.string.none_2) else str(R.string.none)) }
            }
            if (type == Wallpapers.Realm.GALLERY.name) {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Thumb(selected = true, title = str(R.string.your_photo), onClick = {}, modifier = Modifier.fillMaxWidth(0.3f)) {
                        Wallpaper(type, id, uri, thumbnail = true)
                    }
                }
            }
            val pro = com.sulaymoniy.soalarm.pro.rememberPro()
            PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 16.dp) {
                Wallpapers.TABS.forEachIndexed { i, realm ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            FitText(realm.title, maxSize = 14.sp, minSize = 10.sp)
                            if (com.sulaymoniy.soalarm.pro.ProFeatures.realmLocked(realm.name, pro)) com.sulaymoniy.soalarm.pro.ProBadge(Modifier.padding(start = 4.dp))
                        }
                    })
                }
            }
            val realm = Wallpapers.TABS[tab]
            val items: List<Pair<String, String>> = when (realm) {
                Wallpapers.Realm.SPACE, Wallpapers.Realm.NATURE -> Wallpapers.IMAGES[realm].orEmpty()
                Wallpapers.Realm.COLOR -> Wallpapers.GRADIENTS.map { it.id to it.title }
                Wallpapers.Realm.SUCCESS -> Wallpapers.DESIGNS.map { it.id to it.title }
                Wallpapers.Realm.LEGENDS -> Legends.DESIGNS.map { it.id to it.title }
                Wallpapers.Realm.GALLERY -> emptyList()
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(items, key = { realm.name + it.first }) { (itemId, title) ->
                    Thumb(
                        selected = type == realm.name && id == itemId,
                        title = title,
                        onClick = {
                            // Free plan: Space (and your own photo) only; other realms open the paywall.
                            if (com.sulaymoniy.soalarm.pro.ProFeatures.realmLocked(realm.name, pro)) com.sulaymoniy.soalarm.pro.Paywall.open() else { type = realm.name; id = itemId; uri = null }
                        },
                    ) {
                        Wallpaper(realm.name, itemId, null, thumbnail = true)
                    }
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
    Column(modifier.semantics(mergeDescendants = true) { contentDescription = title; this.selected = selected }) {
        Surface(
            onClick = onClick,
            shape = MaterialTheme.shapes.medium,
            border = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
            modifier = Modifier.fillMaxWidth().aspectRatio(9f / 16f),
        ) {
            Box(Modifier.fillMaxSize().clip(MaterialTheme.shapes.medium)) { content() }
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
