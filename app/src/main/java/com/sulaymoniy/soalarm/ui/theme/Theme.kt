package com.sulaymoniy.soalarm.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// "Soap, water, a clean start". Brand colours:
val Aqua = Color(0xFF3FC1C9)
val SoapPink = Color(0xFFF7B2C1)
val CleanWhite = Color(0xFFF5F7FA)
val Navy = Color(0xFF0B1F4B)
val Dark = Color(0xFF0E1116)

// Text colours are chosen for at least 4.5:1 contrast on their backgrounds. Aqua and soap pink
// are too light for text on white, so in the light theme they are containers/accents, and
// deeper shades carry text.
private val LightColors = lightColorScheme(
    primary = Color(0xFF0B6E75), // deep aqua, 5.8:1 on white
    onPrimary = Color.White,
    primaryContainer = Aqua,
    onPrimaryContainer = Navy, // 7:1 on aqua
    secondary = Color(0xFF9C3D58), // deep soap pink
    onSecondary = Color.White,
    secondaryContainer = SoapPink,
    onSecondaryContainer = Navy,
    tertiary = Navy,
    onTertiary = Color.White,
    background = CleanWhite,
    onBackground = Navy,
    surface = CleanWhite,
    onSurface = Navy,
    surfaceVariant = Color(0xFFDCE6EC),
    onSurfaceVariant = Color(0xFF3A4A5C),
    surfaceContainer = Color(0xFFEAF0F4),
    surfaceContainerHigh = Color(0xFFE1E9EF),
    surfaceContainerHighest = Color(0xFFD7E1E8),
    outline = Color(0xFF6B7B8C),
)

private val DarkColors = darkColorScheme(
    primary = Aqua, // 9:1 on the dark background
    onPrimary = Color(0xFF00363A),
    primaryContainer = Color(0xFF11555B),
    onPrimaryContainer = Color(0xFFBFF3F6),
    secondary = SoapPink,
    onSecondary = Color(0xFF4A1022),
    secondaryContainer = Color(0xFF6B2A3D),
    onSecondaryContainer = Color(0xFFFFD9E1),
    tertiary = Color(0xFFB7C6FF),
    onTertiary = Navy,
    background = Dark,
    onBackground = CleanWhite,
    surface = Dark,
    onSurface = CleanWhite,
    surfaceVariant = Color(0xFF2A333D),
    onSurfaceVariant = Color(0xFFC5D0DA),
    surfaceContainer = Color(0xFF161B22),
    surfaceContainerHigh = Color(0xFF1D232B),
    surfaceContainerHighest = Color(0xFF252C35),
    outline = Color(0xFF8A97A5),
)

/** Rounded and soft, like a bar of soap. */
private val SoftShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun SoAlarmTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = SoftShapes,
        content = content,
    )
}
