package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.plural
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
        // Only the soap in use gets foam, and it shrinks as it wears down.
        drawSoap(soap, scale = 1f - 0.65f * SoapStore.wear(total), foam = true)
    }
}

/** Every soap: unlocked ones in full, the rest frosted (real shape and colour, faded) as "???". */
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
                    plural(R.plurals.pl_alarms_finished_soap, total, total, SoapStore.USES_PER_SOAP),
                    style = MaterialTheme.typography.bodyMedium,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val pro = com.sulaymoniy.soalarm.pro.rememberPro()
                    SoapStore.CATALOG.forEachIndexed { i, soap ->
                        // Free plan: the starter set; the rest show "PRO".
                        val proLocked = com.sulaymoniy.soalarm.pro.ProFeatures.soapLocked(i, pro)
                        val open = i < unlocked && !proLocked
                        Column(
                            Modifier
                                .width(76.dp)
                                .semantics(mergeDescendants = true) {
                                    contentDescription = when {
                                        !open -> str(R.string.locked_soap)
                                        i == SoapStore.currentIndex(total) -> str(R.string.x_unlocked, soap.name) + ", " + str(R.string.soap_in_use)
                                        else -> str(R.string.x_unlocked, soap.name)
                                    }
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val inUse = open && i == SoapStore.currentIndex(total)
                            SoapIcon(
                                soap,
                                locked = !open,
                                size = 60.dp,
                                scale = if (inUse) 1f - 0.5f * SoapStore.wear(total) else 1f,
                                foam = inUse,
                                modifier = Modifier.clearAndSetSemantics { },
                            )
                            if (proLocked) com.sulaymoniy.soalarm.pro.ProBadge()
                            Text(
                                if (open) soap.name else "???",
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                            )
                            if (inUse) Text(str(R.string.soap_in_use), style = MaterialTheme.typography.labelSmall, color = com.sulaymoniy.soalarm.ui.theme.FirstLight)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(str(R.string.close)) } },
    )
}
