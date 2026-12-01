package com.sulaymoniy.soalarm.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp

/**
 * One item on a [ShelfCarousel]: a narrow spine while it stands on the shelf, its [cover]
 * when it's the selected one. [name] is what TalkBack reads for its button.
 */
class ShelfItem(
    val key: Any,
    val name: String,
    val color: Color,
    val spine: @Composable () -> Unit,
    val cover: @Composable () -> Unit,
)

/**
 * True while the shelf slides or a book swings: covers pause their own animations then, so
 * the movement stays smooth (a cover's demo redrawing every frame made sliding stutter).
 */
val LocalShelfMoving = androidx.compose.runtime.compositionLocalOf { false }

/**
 * Bookshelf browsing: items stand as narrow spines on a shelf; the selected one swings out in
 * 3D to show its cover while its neighbours slide aside, and the previous one swings back.
 * Drag or fling to browse (snaps to items), tap a spine to open it. Only the items on screen
 * are composed; the swing (rotation, lift, shadow) is a draw-phase animation, and only the
 * opening/closing items change width.
 * Callers show their plain grid/list instead when "Remove animations" is on.
 */
@Composable
fun ShelfCarousel(
    items: List<ShelfItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 380.dp,
    spineWidth: Dp = 64.dp,
    coverWidth: Dp = 260.dp,
    ledge: Color = Color(0xFF2A3A6E),
) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selected.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val viewport = maxWidth
        // Bring the opened item to the middle: the side padding is half the leftover width, so
        // the item at the start of the content sits centred, and stays there while others resize.
        LaunchedEffect(selected) {
            if (selected in items.indices) state.animateScrollToItem(selected)
        }
        Column {
            LazyRow(
                state = state,
                flingBehavior = rememberSnapFlingBehavior(state),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                // Room at both ends so the first and last book can open in the middle too.
                contentPadding = PaddingValues(horizontal = ((viewport - coverWidth) / 2).coerceAtLeast(16.dp)),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxWidth().height(height + 16.dp),
            ) {
                itemsIndexed(items, key = { _, it -> it.key }) { i, item ->
                    ShelfBook(item, open = i == selected, scrolling = state.isScrollInProgress, spineWidth, coverWidth, height) { onSelect(i) }
                }
            }
            // The ledge the books stand on: a soft lit edge with a shadow under it.
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
                    .background(Brush.verticalGradient(listOf(ledge.copy(alpha = 0.95f), ledge.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.35f)))),
            )
        }
    }
}

@Composable
private fun ShelfBook(item: ShelfItem, open: Boolean, scrolling: Boolean, spineWidth: Dp, coverWidth: Dp, height: Dp, onClick: () -> Unit) {
    // 0 = spine on the shelf, 1 = cover facing the user. Springs are interruptible.
    val t by animateFloatAsState(
        if (open) 1f else 0f,
        spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "book",
    )
    val shape = RoundedCornerShape(lerp(4.dp, 18.dp, t))
    Box(
        Modifier
            .width(lerp(spineWidth, coverWidth, t))
            .height(height)
            .graphicsLayer {
                // Standing on the shelf it faces you flat (spine out). Taken out, it swings
                // around its left edge (up to ~60°) and turns back to show its cover flat.
                transformOrigin = TransformOrigin(0f, 0.5f)
                rotationY = 80f * (1f - t) * minOf(1f, t * 4f)
                cameraDistance = 48f * density
                translationY = -10.dp.toPx() * t
                // A shadow only while it swings: kept at rest, it was re-rendered every frame
                // that the cover's content animated, which cost ~5 ms a frame.
                shadowElevation = 14.dp.toPx() * (4f * t * (1f - t)).coerceIn(0f, 1f)
                this.shape = shape
                clip = true
            }
            .background(item.color)
            .semantics {
                selected = open
                if (!open) {
                    role = Role.Button
                    contentDescription = item.name
                }
            }
            .then(if (open) Modifier else Modifier.clickable(onClick = onClick)),
    ) {
        if (t < 0.5f) {
            // The spine: hidden from TalkBack (the button above has its name).
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - t * 2f }.clearAndSetSemantics { }) { item.spine() }
        } else {
            val moving = scrolling || t < 0.98f
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = (t - 0.5f) * 2f }) {
                androidx.compose.runtime.CompositionLocalProvider(LocalShelfMoving provides moving) { item.cover() }
            }
        }
    }
}

/** A spine: an icon at the top and the name running up the spine. */
@Composable
fun ShelfSpine(title: String, icon: @Composable () -> Unit, textColor: Color = Color.White) {
    Column(
        Modifier.fillMaxSize().padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon()
        Box(Modifier.weight(1f).padding(top = 10.dp), contentAlignment = Alignment.Center) {
            Text(
                title,
                color = textColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.verticalLayout().rotate(-90f),
            )
        }
    }
}

/** Lays a child out sideways (its width becomes the available height), for rotated text. */
private fun Modifier.verticalLayout() = layout { measurable, constraints ->
    val p = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxHeight, minHeight = 0, maxHeight = constraints.maxWidth))
    layout(p.height, p.width) { p.place(-(p.width - p.height) / 2, (p.width - p.height) / 2) }
}

/** The icon in a title bar that switches between the shelf and the plain view (named for TalkBack). */
@Composable
fun ViewToggleIcon(icon: Int, label: String) {
    androidx.compose.material3.Icon(
        androidx.compose.ui.res.painterResource(icon), contentDescription = label,
        modifier = Modifier.padding(horizontal = 8.dp).width(24.dp).height(24.dp),
    )
}
