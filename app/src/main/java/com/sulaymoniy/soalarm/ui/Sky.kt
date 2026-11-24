package com.sulaymoniy.soalarm.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.clearAndSetSemantics
import java.time.Duration
import java.time.ZonedDateTime

/**
 * The alarm list's sky follows the real local time: night → deep blue before dawn → pink
 * sunrise → bright day → sunset → night. A small sun waits below the horizon; the closer the
 * next alarm, the higher it sits. Redrawn only when [now] changes (once a minute).
 */
object Sky {
    private class Key(val hour: Float, val top: Color, val bottom: Color)

    private val KEYS = listOf(
        Key(0f, Color(0xFF070B1F), Color(0xFF1B2440)),
        Key(4.5f, Color(0xFF0B1033), Color(0xFF1B2A5C)),
        Key(5.5f, Color(0xFF14215A), Color(0xFF3B4F8F)), // deep blue before dawn
        Key(6.5f, Color(0xFF6A7BD1), Color(0xFFF7B2C1)), // pink sunrise
        Key(8f, Color(0xFF7FD3E6), Color(0xFFFFE3C7)),
        Key(12f, Color(0xFF5EC4EA), Color(0xFFF5F7FA)), // bright day
        Key(17f, Color(0xFF6FB6E0), Color(0xFFFDE6C8)),
        Key(18.5f, Color(0xFF5B3A7A), Color(0xFFF28C6B)), // sunset
        Key(20f, Color(0xFF1C1D4A), Color(0xFF5B3A7A)),
        Key(21.5f, Color(0xFF070B1F), Color(0xFF1B2440)),
        Key(24f, Color(0xFF070B1F), Color(0xFF1B2440)),
    )

    /** Top and bottom colours for a moment of the day (0..24 h). */
    fun colors(hour: Float): Pair<Color, Color> {
        val h = hour.coerceIn(0f, 24f)
        val i = KEYS.indexOfLast { it.hour <= h }.coerceIn(0, KEYS.size - 2)
        val a = KEYS[i]
        val b = KEYS[i + 1]
        val t = ((h - a.hour) / (b.hour - a.hour)).coerceIn(0f, 1f)
        return lerp(a.top, b.top, t) to lerp(a.bottom, b.bottom, t)
    }

    fun hourOf(now: ZonedDateTime): Float = now.hour + now.minute / 60f

    /** Text/icon colour that reads well on the top of the sky. */
    fun onSky(now: ZonedDateTime): Color =
        if (colors(hourOf(now)).first.luminance() < 0.35f) Color.White else Color(0xFF0B1F4B)
}

@Composable
fun SkyBackground(now: ZonedDateTime, nextAlarm: ZonedDateTime?, modifier: Modifier = Modifier) {
    val (top, bottom) = Sky.colors(Sky.hourOf(now))
    // 0 = alarm now (sun at the horizon), 1 = 12 h or more away (sun deep under the water).
    val farness = nextAlarm?.let { (Duration.between(now, it).toMinutes() / (12f * 60f)).coerceIn(0f, 1f) } ?: 1f
    Canvas(modifier.fillMaxSize().clearAndSetSemantics { }) {
        drawRect(Brush.verticalGradient(listOf(top, bottom)))
        val horizon = size.height * 0.86f
        val r = size.width * 0.07f
        val sun = Offset(size.width * 0.78f, horizon + r * (0.3f + 2.2f * farness))
        // Glow above the horizon grows as the alarm gets closer.
        drawCircle(
            Brush.radialGradient(listOf(Color(0x66FFD38A), Color.Transparent), center = Offset(sun.x, horizon), radius = r * 4f),
            radius = r * 4f * (1f - farness * 0.7f),
            center = Offset(sun.x, horizon),
        )
        drawCircle(Color(0xFFFFC56B), radius = r, center = sun)
        // Calm water below the horizon; the sun shows faintly through it.
        drawRect(
            Brush.verticalGradient(listOf(lerp(bottom, Color(0xFF0B1F4B), 0.55f).copy(alpha = 0.88f), Color(0xFF0B1F4B).copy(alpha = 0.95f)), startY = horizon, endY = size.height),
            topLeft = Offset(0f, horizon),
            size = Size(size.width, size.height - horizon),
        )
        drawLine(Color.White.copy(alpha = 0.35f), Offset(0f, horizon), Offset(size.width, horizon), strokeWidth = 1.5f)
    }
}
