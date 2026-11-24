package com.sulaymoniy.soalarm.ui.theme

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Small water-themed haptics. Everything goes through View.performHapticFeedback without
 * the "ignore global setting" flag, so the system haptics switch turns all of it off.
 */
class Haptics(private val view: View, private val scope: CoroutineScope) {
    /** A light "bloop" when touching an alarm. */
    fun bloop() {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    /** A ripple: three soft taps fading out, for saving. */
    fun ripple() {
        scope.launch {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            repeat(2) {
                delay(80)
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        }
    }

    /** A strong double buzz when a challenge is done. */
    fun success() {
        scope.launch {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            delay(150)
            view.performHapticFeedback(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS,
            )
        }
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    return remember(view, scope) { Haptics(view, scope) }
}
