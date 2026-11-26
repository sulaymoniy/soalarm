package com.sulaymoniy.soalarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.SurfaceNavy
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft

/*
 * The settings look, used by Settings and the alarm editor:
 * grey section headers outside the cards, navy cards with thin dividers, rows with the title
 * on the left and the current value in grey on the right, then ›. Peach only marks the main
 * button, switches that are on, the selected choice in a picker, and the active tab.
 */

val CardNavy = Color(0xFF141C38)
val DividerNavy = Color(0xFF222B4A)
val Danger = Color(0xFFE5676B)

/** A small grey section header, above a card; big Settings sections also get their [sticker]. */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, sticker: SettingsSticker? = null) {
    if (sticker == null) {
        Text(
            title,
            color = TextSoft,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 8.dp),
        )
        return
    }
    androidx.compose.foundation.layout.Row(
        modifier.padding(start = 16.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sticker(sticker, 30.dp)
        Text(
            title,
            color = TextSoft,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

/** A rounded card holding rows; put [CardDivider] between them. */
@Composable
fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .background(CardNavy, RoundedCornerShape(16.dp)),
        content = content,
    )
}

@Composable
fun CardDivider() = HorizontalDivider(Modifier.padding(start = 16.dp), thickness = 1.dp, color = DividerNavy)

/** Title (and an optional line under it) on the left, the current value in grey, then ›. */
@Composable
fun ValueRow(title: String, value: String?, description: String? = null, titleColor: Color = TextMain, chevron: Boolean = true, leading: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.let { it(); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, color = titleColor, fontSize = 16.sp)
            if (!description.isNullOrBlank()) Text(description, color = TextSoft, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (!value.isNullOrBlank()) {
            Spacer(Modifier.width(12.dp))
            Text(value, color = TextSoft, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 160.dp))
        }
        if (chevron && onClick != null) Text("  ›", color = TextSoft, fontSize = 20.sp)
    }
}

/** A row with a switch instead of a value. */
@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, description: String? = null, enabled: Boolean = true, note: String? = null, leading: (@Composable () -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, role = Role.Switch) { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.let { it(); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, color = TextMain, fontSize = 16.sp)
            if (!description.isNullOrBlank()) Text(description, color = TextSoft, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (note != null) Text(note, color = Danger, fontSize = 13.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled, colors = peachSwitch())
    }
}

/** A small icon on a soft tile of its colour, at the start of a settings row (decorative). */
@Composable
fun RowIcon(@androidx.annotation.DrawableRes icon: Int, color: Color) {
    androidx.compose.foundation.layout.Box(
        Modifier.size(32.dp).background(color.copy(alpha = 0.18f), androidx.compose.foundation.shape.RoundedCornerShape(9.dp)),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
    }
}

/** Switches: peach when on, quiet grey when off. */
@Composable
fun peachSwitch() = SwitchDefaults.colors(
    checkedThumbColor = Color(0xFF2A1708),
    checkedTrackColor = FirstLight,
    uncheckedThumbColor = TextSoft,
    uncheckedTrackColor = SurfaceNavy,
    uncheckedBorderColor = DividerNavy,
)

/** Sliders stay neutral (peach is for actions and selections). */
@Composable
fun quietSlider() = SliderDefaults.colors(
    thumbColor = TextMain,
    activeTrackColor = TextSoft,
    inactiveTrackColor = DividerNavy,
)

/** A bottom sheet with a title, a one-line explanation and its content. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingSheet(title: String, explanation: String?, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = SurfaceNavy) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            if (!explanation.isNullOrBlank()) Text(explanation, color = TextSoft, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
            content()
        }
    }
}

/** A radio list of [options]; picking one applies it and closes the sheet. */
@Composable
fun <T> ChoiceSheet(title: String, explanation: String?, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, onDismiss: () -> Unit) {
    SettingSheet(title, explanation, onDismiss) {
        options.forEach { (value, label) ->
            ChoiceLine(label, value == selected) { onSelect(value); onDismiss() }
        }
    }
}

/** One radio line (the selected one in peach). */
@Composable
fun ChoiceLine(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = FirstLight, unselectedColor = TextSoft))
        Text(label, color = if (selected) FirstLight else TextMain, fontSize = 17.sp, modifier = Modifier.padding(start = 14.dp))
    }
}

/** One slider with its current value shown above it. */
@Composable
fun SliderSheet(title: String, explanation: String?, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int = 0, label: (Float) -> String, onChange: (Float) -> Unit, onDismiss: () -> Unit) {
    SettingSheet(title, explanation, onDismiss) {
        Text(label(value), color = TextMain, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 8.dp))
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps, colors = quietSlider())
    }
}
