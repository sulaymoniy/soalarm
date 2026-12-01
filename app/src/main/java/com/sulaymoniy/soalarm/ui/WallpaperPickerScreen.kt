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

    val reduceMotion = com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion()
    var asList by rememberSaveable { mutableStateOf(com.sulaymoniy.soalarm.settings.Prefs.get(context).wallpapersAsList) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(str(R.string.ring_wallpaper)) },
                navigationIcon = { TextButton(onClick = onCancel) { Text(str(R.string.cancel)) } },
                actions = {
                    if (!reduceMotion) TextButton(onClick = {
                        asList = !asList
                        com.sulaymoniy.soalarm.settings.Prefs.get(context).wallpapersAsList = asList
                    }) { ViewToggleIcon(if (asList) R.drawable.ms_view_carousel else R.drawable.ms_view_list, str(if (asList) R.string.show_as_albums else R.string.show_as_list)) }
                    TextButton(onClick = { onDone(WallpaperChoice(type, id, uri)) }) {
                        Text(str(R.string.done), fontWeight = FontWeight.Bold)
                    }
                },
            )
        },
    ) { padding ->
        if (!asList && !reduceMotion) {
            val pro = com.sulaymoniy.soalarm.pro.rememberPro()
            val startAlbum = remember { Wallpapers.TABS.indexOfFirst { it.name == current.type }.let { if (it < 0 && current.type == Wallpapers.Realm.GALLERY.name) Wallpapers.TABS.size else it.coerceAtLeast(0) } }
            var album by rememberSaveable { mutableIntStateOf(startAlbum) }
            val realmAlbums = Wallpapers.TABS.map { realm ->
                ShelfItem(
                    key = realm.name,
                    name = realm.title,
                    color = Color(0xFF1E2A55),
                    spine = { RealmSpine(realm.title, realmColors(realm), realmIcon(realm)) },
                    cover = {
                        RealmCover(
                            realm = realm,
                            items = realmItems(realm),
                            chosenId = if (type == realm.name) id else null,
                            locked = com.sulaymoniy.soalarm.pro.ProFeatures.realmLocked(realm.name, pro),
                            onUse = { itemId ->
                                if (com.sulaymoniy.soalarm.pro.ProFeatures.realmLocked(realm.name, pro)) com.sulaymoniy.soalarm.pro.Paywall.open()
                                else { type = realm.name; id = itemId; uri = null }
                            },
                        )
                    },
                )
            }
            // "From gallery" is the last album, with a + on its spine.
            val galleryAlbum = ShelfItem(
                key = "gallery",
                name = str(R.string.from_gallery),
                color = Color(0xFF2B3566),
                spine = { RealmSpine(str(R.string.from_gallery), listOf(Color(0xFFF4B183), Color(0xFF8FA8E8)), "+") },
                cover = {
                    Column(
                        Modifier.fillMaxSize().background(CardNavy).padding(14.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp, androidx.compose.ui.Alignment.CenterVertically),
                    ) {
                        if (type == Wallpapers.Realm.GALLERY.name) {
                            Box(Modifier.fillMaxWidth(0.6f).aspectRatio(9f / 16f).clip(MaterialTheme.shapes.medium)) { Wallpaper(type, id, uri, thumbnail = true) }
                            Text(str(R.string.your_photo), color = TextSoft)
                        }
                        Button(onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text(str(R.string.from_gallery)) }
                    }
                },
            )
            Column(Modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.Center) {
                OutlinedButton(
                    onClick = { type = Wallpapers.NONE; id = null; uri = null },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) { Text(if (type == Wallpapers.NONE) str(R.string.none_2) else str(R.string.none)) }
                ShelfCarousel(realmAlbums + galleryAlbum, album, onSelect = { album = it }, height = 470.dp, coverWidth = 280.dp)
            }
            return@Scaffold
        }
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
            val items = realmItems(realm)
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

/** A realm's wallpapers as (id, title). */
private fun realmItems(realm: Wallpapers.Realm): List<Pair<String, String>> = when (realm) {
    Wallpapers.Realm.SPACE, Wallpapers.Realm.NATURE -> Wallpapers.IMAGES[realm].orEmpty()
    Wallpapers.Realm.COLOR -> Wallpapers.GRADIENTS.map { it.id to it.title }
    Wallpapers.Realm.SUCCESS -> Wallpapers.DESIGNS.map { it.id to it.title }
    Wallpapers.Realm.LEGENDS -> Legends.DESIGNS.map { it.id to it.title }
    Wallpapers.Realm.GALLERY -> emptyList()
}

/** The thin strip of colours on a realm's spine. */
private fun realmColors(realm: Wallpapers.Realm): List<Color> = when (realm) {
    Wallpapers.Realm.SPACE -> listOf(Color(0xFF0B0F2E), Color(0xFF3A2C6E), Color(0xFF8E6BBF), Color(0xFFE8C9F0))
    Wallpapers.Realm.NATURE -> listOf(Color(0xFF1F4D2B), Color(0xFF4E8C4A), Color(0xFF9CC36B), Color(0xFF7FB2D9))
    Wallpapers.Realm.COLOR -> listOf(Color(0xFFF4B183), Color(0xFFE5676B), Color(0xFF8FA8E8), Color(0xFF6FD1B7))
    Wallpapers.Realm.SUCCESS -> listOf(Color(0xFF14213D), Color(0xFFF2C14E), Color(0xFFF4B183), Color(0xFFFFFFFF))
    Wallpapers.Realm.LEGENDS -> listOf(Color(0xFF2B1B0E), Color(0xFF8A5A2B), Color(0xFFD9A441), Color(0xFFF3E3CC))
    Wallpapers.Realm.GALLERY -> listOf(Color(0xFFF4B183), Color(0xFF8FA8E8))
}

private fun realmIcon(realm: Wallpapers.Realm): String = when (realm) {
    Wallpapers.Realm.SPACE -> "🌌"
    Wallpapers.Realm.NATURE -> "🌿"
    Wallpapers.Realm.COLOR -> "🎨"
    Wallpapers.Realm.SUCCESS -> "🏆"
    Wallpapers.Realm.LEGENDS -> "⭐"
    Wallpapers.Realm.GALLERY -> "+"
}

/** An album spine: the realm's colours as a thin strip, its icon and its name. */
@Composable
private fun RealmSpine(title: String, colors: List<Color>, icon: String) {
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(6.dp).fillMaxHeight()) {
            colors.forEach { c -> Box(Modifier.weight(1f).fillMaxWidth().background(c)) }
        }
        Box(Modifier.weight(1f)) {
            ShelfSpine(title, icon = { Text(icon, fontSize = if (icon == "+") 28.sp else 22.sp, color = Color.White, fontWeight = FontWeight.Bold) })
        }
    }
}

/**
 * An open album: a big preview to swipe through, small thumbnails under it, and "Use this".
 * Previews use the small cached thumbnails, so nothing full-size loads while browsing.
 */
@Composable
private fun RealmCover(realm: Wallpapers.Realm, items: List<Pair<String, String>>, chosenId: String?, locked: Boolean, onUse: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val pager = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = items.indexOfFirst { it.first == chosenId }.coerceAtLeast(0),
    ) { items.size }
    Column(
        Modifier.fillMaxSize().background(CardNavy).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(realm.title, color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (locked) com.sulaymoniy.soalarm.pro.ProBadge()
        }
        androidx.compose.foundation.pager.HorizontalPager(
            pager,
            pageSpacing = 10.dp,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { p ->
            Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Box(
                    Modifier.fillMaxHeight().aspectRatio(9f / 16f).clip(MaterialTheme.shapes.medium)
                        .semantics { contentDescription = items[p].second },
                ) { Wallpaper(realm.name, items[p].first, null, thumbnail = true) }
            }
        }
        val page = items.getOrNull(pager.currentPage)
        Text(page?.second.orEmpty(), color = TextSoft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally))
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(items.size, key = { items[it].first }) { i ->
                Box(
                    Modifier
                        .width(30.dp).aspectRatio(9f / 16f)
                        .clip(MaterialTheme.shapes.small)
                        .then(if (i == pager.currentPage) Modifier.border(2.dp, com.sulaymoniy.soalarm.ui.theme.FirstLight, MaterialTheme.shapes.small) else Modifier)
                        .clickable { scope.launch { pager.animateScrollToPage(i) } }
                        .semantics { contentDescription = items[i].second },
                ) { Wallpaper(realm.name, items[i].first, null, thumbnail = true) }
            }
        }
        val inUse = page != null && page.first == chosenId
        Button(onClick = { page?.let { onUse(it.first) } }, enabled = page != null && !inUse, modifier = Modifier.fillMaxWidth()) {
            Text(if (inUse) "✓ " + str(R.string.in_use_wallpaper) else str(R.string.use_this_wallpaper))
        }
    }
}
