package com.sulaymoniy.soalarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ui.theme.rememberHaptics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * "Deleted · Undo" for 5 seconds, anywhere in the app. Deleting happens at once; [offer]
 * gives the chance to put it back. [onExpire] runs when the moment passes (e.g. to remove a
 * file that was kept for undo).
 */
class UndoController(private val host: SnackbarHostState, private val scope: CoroutineScope) {
    fun offer(message: String, onUndo: () -> Unit, onExpire: () -> Unit = {}) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            val timer = launch {
                delay(5_000)
                host.currentSnackbarData?.dismiss()
            }
            val result = host.showSnackbar(message, actionLabel = str(R.string.undo_action), duration = SnackbarDuration.Indefinite)
            timer.cancel()
            if (result == SnackbarResult.ActionPerformed) onUndo() else onExpire()
        }
    }
}

val LocalUndo = staticCompositionLocalOf<UndoController?> { null }

/** Provides [LocalUndo] and shows its snackbar above the bottom tabs. */
@Composable
fun UndoHost(content: @Composable BoxScope.() -> Unit) {
    val host = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val controller = remember { UndoController(host, scope) }
    CompositionLocalProvider(LocalUndo provides controller) {
        Box(Modifier.fillMaxSize()) {
            content()
            SnackbarHost(host, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp))
        }
    }
}

/**
 * A row you can swipe: right = [startLabel] (on/off), left = [endLabel] (skip once / undo skip).
 * Coloured backgrounds with an icon and label appear while swiping; a haptic tick at the
 * threshold; a full swipe runs the action and the row springs back. Both are also custom
 * accessibility actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeActionsRow(
    startIcon: String,
    startLabel: String,
    startColor: Color,
    onStart: () -> Unit,
    endIcon: String,
    endLabel: String,
    endColor: Color,
    onEnd: () -> Unit,
    content: @Composable () -> Unit,
) {
    val haptics = rememberHaptics()
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { v ->
            when (v) {
                SwipeToDismissBoxValue.StartToEnd -> onStart()
                SwipeToDismissBoxValue.EndToStart -> onEnd()
                else -> Unit
            }
            false // spring back
        },
        positionalThreshold = { it * 0.35f },
    )
    // A tick when the swipe passes the threshold.
    LaunchedEffect(state.targetValue) { if (state.targetValue != SwipeToDismissBoxValue.Settled) haptics.bloop() }
    SwipeToDismissBox(
        state = state,
        modifier = Modifier.semantics {
            customActions = listOf(
                CustomAccessibilityAction(startLabel) { onStart(); true },
                CustomAccessibilityAction(endLabel) { onEnd(); true },
            )
        },
        backgroundContent = {
            val start = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            val end = state.dismissDirection == SwipeToDismissBoxValue.EndToStart
            Row(
                Modifier
                    .fillMaxSize()
                    .background(if (start) startColor else if (end) endColor else Color.Transparent, RoundedCornerShape(28.dp))
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (start) Arrangement.Start else Arrangement.End,
            ) {
                if (start || end) {
                    Text((if (start) startIcon else endIcon) + "  " + (if (start) startLabel else endLabel), color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        },
    ) { content() }
}
