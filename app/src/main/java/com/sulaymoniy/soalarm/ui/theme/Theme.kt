package com.sulaymoniy.soalarm.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// "Before dawn": a calm pre-dawn navy with the first warm light on the horizon.
val NightTop = Color(0xFF070B1A)
val NightMid = Color(0xFF0B1330)
val HorizonGlow = Color(0xFF1C2A55)
val SurfaceNavy = Color(0xFF111936)
val RaisedNavy = Color(0xFF18223F)
val BorderNavy = Color(0xFF26314F)
val TextMain = Color(0xFFE8ECF7) // 14:1 on the surface
val TextSoft = Color(0xFF9AA6C4) // 6.8:1 on the surface
val FirstLight = Color(0xFFF4B183) // peach: only the main button, switches on, the picked choice, the active tab
val RogerNavy = Color(0xFF1D3A8A) // "Roger that!": brighter than the background

/** The app background: night at the top fading to a faint horizon glow. */
val NightGradient = Brush.verticalGradient(listOf(NightTop, NightMid, HorizonGlow))

// One dark theme. Text colours keep at least 4.5:1 contrast on every surface.
private val Colors = darkColorScheme(
    primary = FirstLight,
    onPrimary = Color(0xFF2A1708), // dark brown on peach, 9:1
    primaryContainer = Color(0xFF3A2A2A),
    onPrimaryContainer = Color(0xFFFFDCC4),
    secondary = Color(0xFFB9C6E8),
    onSecondary = NightTop,
    secondaryContainer = RaisedNavy,
    onSecondaryContainer = TextMain,
    tertiary = FirstLight,
    onTertiary = Color(0xFF2A1708),
    // The background is drawn as [NightGradient] behind the screens, so it's transparent here.
    background = Color.Transparent,
    onBackground = TextMain,
    surface = SurfaceNavy,
    onSurface = TextMain,
    surfaceVariant = RaisedNavy,
    onSurfaceVariant = TextSoft,
    surfaceContainerLowest = NightTop,
    surfaceContainerLow = NightMid,
    surfaceContainer = SurfaceNavy,
    surfaceContainerHigh = RaisedNavy,
    surfaceContainerHighest = Color(0xFF1F2A4A),
    outline = BorderNavy,
    outlineVariant = BorderNavy,
    // Destructive actions (Delete): a soft red.
    error = Color(0xFFE5676B),
    onError = Color(0xFF2A0A0B),
)

/** Rounded and soft. */
private val SoftShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Suppress("UNUSED_PARAMETER")
@Composable
fun SoAlarmTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, shapes = SoftShapes) {
        CompositionLocalProvider(LocalContentColor provides TextMain, content = content)
    }
}

/** Fills the screen with the pre-dawn gradient; put screens on top. */
@Composable
fun NightBackground(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(NightGradient), content = content)
}
