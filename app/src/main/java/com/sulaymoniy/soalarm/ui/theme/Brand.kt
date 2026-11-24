package com.sulaymoniy.soalarm.ui.theme

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.R

/**
 * The "ROGER THAT" brand: Barlow Condensed ExtraBold Italic (SIL Open Font License, bundled in
 * res/font, licence text in assets/fonts). Used for the wordmark and for every big number in
 * Run and Report.
 */
val RogerFont = FontFamily(Font(R.font.barlow_condensed_extrabold_italic, FontWeight.ExtraBold, FontStyle.Italic))

const val WORDMARK = "ROGER THAT"

/** The wordmark as text (peach on navy by default; pass [color] = Navy on peach). */
@Composable
fun RogerWordmark(fontSize: TextUnit = 28.sp, color: Color = FirstLight, modifier: Modifier = Modifier) {
    Text(
        WORDMARK,
        style = TextStyle(fontFamily = RogerFont, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = fontSize, letterSpacing = 0.02.em),
        color = color,
        modifier = modifier.semantics { contentDescription = "Roger that" },
    )
}

/** A big italic number in the brand font. */
@Composable
fun BigNumber(text: String, fontSize: TextUnit, color: Color = TextMain, modifier: Modifier = Modifier) {
    Text(
        text,
        style = TextStyle(fontFamily = RogerFont, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = fontSize),
        color = color,
        modifier = modifier,
    )
}

/** The brand font for numbers inside other text styles. */
val NumberStyle = TextStyle(fontFamily = RogerFont, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic)
