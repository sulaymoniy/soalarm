package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sulaymoniy.soalarm.alarm.Soap
import com.sulaymoniy.soalarm.alarm.SoapShape
import com.sulaymoniy.soalarm.alarm.SoapStore

/** The soap in use, shrinking as it wears down. Tap opens the collection. */
@Composable
fun SoapBar(total: Int, tint: Color, onClick: () -> Unit) {
    val soap = SoapStore.current(total)
    val used = total % SoapStore.USES_PER_SOAP
    Canvas(
        Modifier
            .size(width = 40.dp, height = 28.dp)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = str(R.string.soap_x_x_of_x_washes, soap.name, used, SoapStore.USES_PER_SOAP)
            },
    ) {
        drawSoap(soap, scale = 1f - 0.65f * SoapStore.wear(total), outline = tint)
    }
}

/** Every soap: unlocked ones in colour with their names, the rest as grey silhouettes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoapCollectionDialog(total: Int, onDismiss: () -> Unit) {
    val unlocked = SoapStore.unlockedCount(total)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str(R.string.soap_collection)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    str(R.string.x_alarms_finished_in_total_every, total, SoapStore.USES_PER_SOAP),
                    style = MaterialTheme.typography.bodyMedium,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SoapStore.CATALOG.forEachIndexed { i, soap ->
                        val open = i < unlocked
                        Column(
                            Modifier
                                .width(76.dp)
                                .semantics(mergeDescendants = true) {
                                    contentDescription = if (open) str(R.string.x_unlocked, soap.name) else str(R.string.locked_soap)
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Canvas(Modifier.size(width = 56.dp, height = 40.dp).clearAndSetSemantics { }) {
                                drawSoap(
                                    if (open) soap else soap.copy(color = 0xFF9AA3AD),
                                    scale = 1f,
                                    outline = Color(0x55000000),
                                )
                            }
                            Text(
                                if (open) soap.name else "???",
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(str(R.string.close)) } },
    )
}

/** A soap of [soap]'s colour and shape, scaled by [scale] around the centre, with a few bubbles. */
fun DrawScope.drawSoap(soap: Soap, scale: Float, outline: Color) {
    val w = size.width * scale
    val h = size.height * 0.7f * scale
    val tl = Offset((size.width - w) / 2, size.height - h - size.height * 0.08f)
    val color = Color(soap.color)
    when (soap.shape) {
        SoapShape.BAR -> drawRoundRect(color, tl, Size(w, h), CornerRadius(h * 0.3f))
        SoapShape.OVAL -> drawOval(color, tl, Size(w, h))
        SoapShape.PEBBLE -> drawRoundRect(color, tl, Size(w, h), CornerRadius(w * 0.45f, h * 0.6f))
        SoapShape.ROUND -> drawCircle(color, radius = h / 2, center = Offset(size.width / 2, tl.y + h / 2))
    }
    // Shine and a little foam on top.
    drawRoundRect(Color.White.copy(alpha = 0.45f), tl + Offset(w * 0.18f, h * 0.18f), Size(w * 0.35f, h * 0.14f), CornerRadius(h * 0.1f))
    val foam = Color.White.copy(alpha = 0.9f)
    drawCircle(foam, radius = size.height * 0.09f, center = Offset(size.width * 0.3f, tl.y))
    drawCircle(foam, radius = size.height * 0.12f, center = Offset(size.width * 0.45f, tl.y - size.height * 0.04f))
    drawCircle(outline.copy(alpha = 0.6f), radius = size.height * 0.07f, center = Offset(size.width * 0.62f, tl.y - size.height * 0.02f))
}
