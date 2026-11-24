package com.sulaymoniy.soalarm.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * True when the user turned on "Remove animations" (animator duration scale 0). Animated
 * decorations then fall back to a static look.
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * A panel like a steamy bathroom mirror. On Android 12+ a blurred mist layer (RenderEffect)
 * sits under the content; below 12 it's a plain semi-transparent panel. The content itself is
 * never blurred, and the tint is opaque enough to keep text contrast above 4.5:1.
 */
@Composable
fun FrostedPanel(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    tint: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val base = tint ?: MaterialTheme.colorScheme.surfaceContainerHigh
    val light = base.luminance() > 0.5f
    val blur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    Box(
        modifier
            .clip(shape)
            .border(1.dp, if (light) Color.White.copy(alpha = 0.7f) else BorderNavy, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .then(
                    if (blur) Modifier.graphicsLayer { renderEffect = BlurEffect(28f, 28f, TileMode.Decal) } else Modifier,
                )
                .drawBehind {
                    drawRect(base.copy(alpha = if (blur) 0.80f else 0.88f))
                    if (blur) {
                        // Soft condensation blobs, blurred into mist.
                        val mist = Color.White.copy(alpha = if (light) 0.55f else 0.06f)
                        drawCircle(mist, radius = size.minDimension * 0.45f, center = Offset(size.width * 0.15f, size.height * 0.2f))
                        drawCircle(mist, radius = size.minDimension * 0.35f, center = Offset(size.width * 0.85f, size.height * 0.85f))
                        drawCircle(mist, radius = size.minDimension * 0.25f, center = Offset(size.width * 0.6f, size.height * 0.1f))
                    }
                },
        )
        content()
    }
}
