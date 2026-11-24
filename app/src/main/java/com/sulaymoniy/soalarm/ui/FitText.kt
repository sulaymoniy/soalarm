package com.sulaymoniy.soalarm.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * A label that never wraps or splits a word: one line, shrinking step by step from [maxSize]
 * to [minSize] until it fits (then an ellipsis as the last resort, e.g. at huge font sizes).
 */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    maxSize: TextUnit = 14.sp,
    minSize: TextUnit = 10.sp,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
) {
    var size by remember(text, maxSize) { mutableStateOf(maxSize) }
    var ready by remember(text, maxSize) { mutableStateOf(false) }
    Text(
        text,
        color = if (color == Color.Unspecified) LocalContentColor.current else color,
        fontSize = size,
        fontWeight = fontWeight,
        maxLines = 1,
        softWrap = false,
        overflow = if (size <= minSize) TextOverflow.Ellipsis else TextOverflow.Clip,
        modifier = modifier.drawWithContent { if (ready) drawContent() },
        onTextLayout = { r ->
            if (r.didOverflowWidth && size > minSize) size = (size.value - 0.5f).coerceAtLeast(minSize.value).sp else ready = true
        },
    )
}
