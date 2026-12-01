package com.sulaymoniy.soalarm.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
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
    // The bathroom shelf; the plain grid below when "Remove animations" is on.
    if (!com.sulaymoniy.soalarm.ui.theme.rememberReduceMotion()) {
        SoapShelf(total, onDismiss)
        return
    }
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

/** The soaps standing on a bathroom shelf: tap one to take it out and see when it was earned. */
@Composable
private fun SoapShelf(total: Int, onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val unlocked = SoapStore.unlockedCount(total)
    val pro = com.sulaymoniy.soalarm.pro.rememberPro()
    // When each soap was earned: the date of the finished alarm that completed the bar before it.
    val logs by androidx.compose.runtime.remember { com.sulaymoniy.soalarm.data.AlarmDatabase.get(context).wakeLogDao().observeAll() }
        .collectAsState(initial = emptyList())
    val finished = androidx.compose.runtime.remember(logs) { logs.filter { it.completed }.map { it.dismissedAt }.sorted() }
    var selected by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(SoapStore.currentIndex(total)) }
    val items = SoapStore.CATALOG.mapIndexed { i, soap ->
        val proLocked = com.sulaymoniy.soalarm.pro.ProFeatures.soapLocked(i, pro)
        val open = i < unlocked && !proLocked
        val inUse = open && i == SoapStore.currentIndex(total)
        val color = Color(soap.color)
        ShelfItem(
            key = i,
            name = if (open) soap.name else str(R.string.locked_soap),
            // Locked soaps keep the frosted look: their colour, faded.
            color = if (open) color else color.copy(alpha = 0.35f),
            spine = {
                ShelfSpine(
                    if (open) soap.name else "???",
                    icon = { SoapIcon(soap, locked = !open, size = 40.dp, modifier = Modifier.clearAndSetSemantics { }) },
                    textColor = if (open) Color(0xFF1B2340) else Color.White,
                )
            },
            cover = {
                Column(
                    Modifier.fillMaxSize().background(CardNavy).padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                ) {
                    SoapIcon(
                        soap, locked = !open, size = 170.dp,
                        scale = if (inUse) 1f - 0.5f * SoapStore.wear(total) else 1f,
                        foam = inUse,
                        modifier = Modifier.clearAndSetSemantics { },
                    )
                    Text(if (open) soap.name else "???", color = com.sulaymoniy.soalarm.ui.theme.TextMain, fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    if (proLocked) com.sulaymoniy.soalarm.pro.ProBadge()
                    val alarmsNeeded = i * SoapStore.USES_PER_SOAP
                    val line = when {
                        proLocked -> str(R.string.soap_with_pro)
                        !open -> str(R.string.soap_unlocks_after, alarmsNeeded, (alarmsNeeded - total).coerceAtLeast(1))
                        i == 0 -> str(R.string.soap_first)
                        else -> finished.getOrNull(alarmsNeeded - 1)?.let {
                            str(R.string.soap_earned_on, alarmsNeeded, java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())
                                .format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.getDefault())))
                        } ?: str(R.string.soap_earned_after, alarmsNeeded)
                    }
                    Text(line, color = com.sulaymoniy.soalarm.ui.theme.TextSoft, fontSize = 14.sp, textAlign = TextAlign.Center)
                    if (inUse) {
                        Text(
                            str(R.string.soap_in_use) + " · " + str(R.string.soap_washes_left, SoapStore.USES_PER_SOAP - total % SoapStore.USES_PER_SOAP),
                            color = com.sulaymoniy.soalarm.ui.theme.FirstLight, fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        )
                    }
                }
            },
        )
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(com.sulaymoniy.soalarm.ui.theme.NightGradient).padding(vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(str(R.string.soap_collection), color = com.sulaymoniy.soalarm.ui.theme.TextMain, fontSize = 24.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp))
            Text(
                plural(R.plurals.pl_alarms_finished_soap, total, total, SoapStore.USES_PER_SOAP),
                color = com.sulaymoniy.soalarm.ui.theme.TextSoft, fontSize = 14.sp,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 20.dp),
            )
            // A glass bathroom shelf.
            ShelfCarousel(items, selected, onSelect = { selected = it }, height = 360.dp, spineWidth = 60.dp, ledge = Color(0xFFBFE3E8))
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f, fill = false).height(24.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp)) { Text(str(R.string.close)) }
        }
    }
}
