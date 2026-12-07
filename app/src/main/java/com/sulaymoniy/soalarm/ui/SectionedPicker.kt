package com.sulaymoniy.soalarm.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sulaymoniy.soalarm.ui.theme.FirstLight

/**
 * The picker layout shared by challenges, sounds and wallpapers: section chips on top that follow
 * the scroll (tap one to jump), sections below with a header each, big tiles with a check on the
 * chosen one. Plain lazy lists/grids: no 3D, nothing moves on its own, so scrolling stays steady.
 */
data class PickerSection(val key: String, val title: String, val icon: String? = null, val locked: Boolean = false)

/** Which section is on screen: the last one whose header is at or above the first visible item. */
fun activeSection(firstVisibleIndex: Int, headerIndices: List<Int>): Int {
    var active = 0
    headerIndices.forEachIndexed { i, at -> if (at <= firstVisibleIndex) active = i }
    return active
}

/** The item at the top third of a list: a section counts as "on screen" once its header passes it. */
fun androidx.compose.foundation.lazy.LazyListState.probeIndex(): Int {
    val info = layoutInfo
    val line = info.viewportStartOffset + (info.viewportEndOffset - info.viewportStartOffset) / 3
    return info.visibleItemsInfo.lastOrNull { it.offset <= line }?.index ?: firstVisibleItemIndex
}

/** Same for a grid. */
fun androidx.compose.foundation.lazy.grid.LazyGridState.probeIndex(): Int {
    val info = layoutInfo
    val line = info.viewportStartOffset + (info.viewportEndOffset - info.viewportStartOffset) / 3
    return info.visibleItemsInfo.lastOrNull { it.offset.y <= line }?.index ?: firstVisibleItemIndex
}

/** The chip row; it scrolls itself so the active chip stays in view. */
@Composable
fun SectionChips(sections: List<PickerSection>, active: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val state = rememberLazyListState()
    LaunchedEffect(active) {
        if (active in sections.indices) state.animateScrollToItem((active - 1).coerceAtLeast(0))
    }
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth().padding(bottom = 6.dp),
    ) {
        itemsIndexed(sections, key = { _, s -> s.key }) { i, s ->
            FilterChip(
                selected = i == active,
                onClick = { onPick(i) },
                label = {
                    Text(
                        listOfNotNull(s.icon, s.title).joinToString("  "),
                        maxLines = 1,
                        fontWeight = if (i == active) FontWeight.Bold else FontWeight.Normal,
                    )
                },
                trailingIcon = if (s.locked) ({ com.sulaymoniy.soalarm.pro.ProBadge() }) else null,
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = FirstLight.copy(alpha = 0.25f)),
            )
        }
    }
}

/** A section's header inside the list or grid. */
@Composable
fun PickerHeader(section: PickerSection, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(start = 4.dp, top = 18.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        section.icon?.let { Text(it, style = MaterialTheme.typography.titleMedium); Spacer(Modifier.width(8.dp)) }
        Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (section.locked) com.sulaymoniy.soalarm.pro.ProBadge(Modifier.padding(start = 8.dp))
    }
}

/** A big tile: [content] fills it, a thick outline and a round check when it's the chosen one. */
@Composable
fun PickTile(
    selected: Boolean,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = CardNavy,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = color,
        border = if (selected) BorderStroke(3.dp, FirstLight) else null,
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = title; this.selected = selected },
    ) {
        Box(Modifier.fillMaxSize()) {
            content()
            if (selected) CheckBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
    }
}

/** A round check, drawn (no image). */
@Composable
fun CheckBadge(modifier: Modifier = Modifier, size: Dp = 26.dp) {
    Canvas(modifier.size(size)) {
        drawCircle(FirstLight)
        val p = Path().apply {
            moveTo(this@Canvas.size.width * 0.28f, this@Canvas.size.height * 0.52f)
            lineTo(this@Canvas.size.width * 0.44f, this@Canvas.size.height * 0.68f)
            lineTo(this@Canvas.size.width * 0.73f, this@Canvas.size.height * 0.36f)
        }
        drawPath(p, Color(0xFF14183A), style = Stroke(width = this@Canvas.size.width * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
