package com.sulaymoniy.soalarm.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One item of an alarm's "⋮" menu: a 24 dp Material Symbols icon, then the text. */
@Composable
private fun MenuItem(icon: Int, text: String, color: Color = Color.Unspecified, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, color = color) },
        leadingIcon = { Icon(painterResource(icon), contentDescription = null, tint = TextSoft, modifier = Modifier.size(24.dp)) },
        onClick = onClick,
    )
}

/**
 * The items of an alarm's menu (card "⋮", bubble long-press, Simple list), the same everywhere.
 * Skip once / Don't skip only shows while the alarm is on.
 */
@Composable
fun AlarmMenuItems(enabled: Boolean, skipping: Boolean, onPick: (CardAction) -> Unit) {
    MenuItem(R.drawable.ms_graphic_eq, str(R.string.preview_alarm)) { onPick(CardAction.Preview) }
    MenuItem(R.drawable.ms_alarm, str(R.string.test_it_now)) { onPick(CardAction.Test) }
    if (enabled) {
        if (skipping) {
            MenuItem(R.drawable.ms_undo, str(R.string.don_t_skip)) { onPick(CardAction.UndoSkip) }
        } else {
            MenuItem(R.drawable.ms_skip_next, str(R.string.skip_once)) { onPick(CardAction.SkipOnce) }
        }
    }
    MenuItem(R.drawable.ms_content_copy, str(R.string.duplicate_alarm)) { onPick(CardAction.Duplicate) }
    MenuItem(R.drawable.ms_delete, str(R.string.delete), color = Danger) { onPick(CardAction.Delete) }
}

/** One option of the "+" menu: a coloured icon and its label. */
class FabOption(val icon: Int, val tint: Color, val label: String, val onClick: () -> Unit)

private val MenuBeige = Color(0xFFF3E3CC)
private val MenuNavy = Color(0xFF0B1F4B)
val FabRed = Color(0xFFE5676B)
val FabAmber = Color(0xFFE8A33A)

/**
 * The open "+" menu, over the whole screen: a dark scrim, the options as separate beige cards
 * stacked above the FAB (which shows "×"), popping in from it one after another.
 * [fabBottom] is how far the FAB's bottom edge sits above the screen's bottom.
 */
@Composable
fun FabMenuOverlay(options: List<FabOption>, fabBottom: Dp, onClose: () -> Unit) {
    BackHandler { onClose() }
    val reduceMotion = rememberReduceMotion()
    // 0 → 1: the scrim fades in; each card scales and fades in shortly after the one below it.
    val scrim = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val cards = remember { options.map { Animatable(if (reduceMotion) 1f else 0f) } }
    val turn = remember { Animatable(if (reduceMotion) 45f else 0f) }
    LaunchedEffect(Unit) {
        if (reduceMotion) return@LaunchedEffect
        kotlinx.coroutines.coroutineScope {
            launch { scrim.animateTo(1f, tween(200)) }
            launch { turn.animateTo(45f, tween(200)) }
            // The card nearest the FAB comes first.
            cards.indices.reversed().forEachIndexed { order, i ->
                launch {
                    delay(order * 50L)
                    cards[i].animateTo(1f, tween(200))
                }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrim.value }
                .background(Color.Black.copy(alpha = 0.6f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = str(R.string.close_menu)) { onClose() },
        )
        Column(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = fabBottom),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            options.forEachIndexed { i, option ->
                Surface(
                    onClick = { onClose(); option.onClick() },
                    shape = RoundedCornerShape(24.dp),
                    color = MenuBeige,
                    shadowElevation = 6.dp,
                    modifier = Modifier.graphicsLayer {
                        val k = cards[i].value
                        alpha = k
                        scaleX = 0.6f + 0.4f * k
                        scaleY = 0.6f + 0.4f * k
                        transformOrigin = TransformOrigin(1f, 1f)
                    },
                ) {
                    Row(
                        Modifier.heightIn(min = 64.dp).widthIn(min = 240.dp).padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(painterResource(option.icon), contentDescription = null, tint = option.tint, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(14.dp))
                        Text(option.label, color = MenuNavy, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    }
                }
            }
            // The FAB itself, as "×" (same colour as the "+").
            FloatingActionButton(onClick = onClose) {
                Icon(
                    painterResource(R.drawable.ic_add),
                    contentDescription = str(R.string.close_menu),
                    modifier = Modifier.rotate(turn.value),
                )
            }
        }
    }
}
