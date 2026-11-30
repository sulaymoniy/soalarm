package com.sulaymoniy.soalarm.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.data.ChallengeSteps
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.stats.Attempts
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import java.io.File
import java.util.Locale

/**
 * Settings → Challenges → Challenge accuracy (accuracy kit builds): every recorded try, a
 * summary per challenge, and the CSV export for tuning (store/ACCURACY_TEST.md).
 */
@Composable
fun AccuracyPage() {
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    val rows = remember(version) { Attempts.rows(context) }
    var confirmClear by remember { mutableStateOf(false) }

    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(str(R.string.accuracy_intro), color = TextSoft, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = {
                val out = File(SharedFiles.dir(context), "soalarm-accuracy.csv")
                Attempts.csvFile(context).copyTo(out, overwrite = true)
                SharedFiles.share(context, out, "text/csv", str(R.string.accuracy_export))
            }, enabled = rows.isNotEmpty()) { Text(str(R.string.accuracy_export)) }
            OutlinedButton(onClick = { confirmClear = true }, enabled = rows.isNotEmpty()) { Text(str(R.string.accuracy_clear)) }
        }
        if (rows.isEmpty()) {
            Text(str(R.string.accuracy_empty), color = TextSoft)
            return@Column
        }
        // Per challenge: tries, outcome shares and the median time.
        SettingsCard {
            rows.groupBy { it.getOrElse(1) { "" } }.forEach { (type, list) ->
                val n = list.size
                fun share(outcome: String) = list.count { it.getOrElse(3) { "" } == outcome } * 100 / n
                val secs = list.mapNotNull { it.getOrNull(4)?.toFloatOrNull() }.sorted()
                val median = if (secs.isEmpty()) 0f else secs[secs.size / 2]
                ValueRow(
                    ChallengeSteps.title(type), null,
                    str(R.string.accuracy_summary, n, share("passed"), share("fallback"), share("abandoned"), String.format(Locale.US, "%.0f", median)),
                    chevron = false,
                )
                CardDivider()
            }
        }
        Text(str(R.string.accuracy_recent), color = TextMain, fontWeight = FontWeight.SemiBold)
        rows.take(RECENT).forEach { r ->
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "${r.getOrElse(0) { "" }}  ·  ${ChallengeSteps.title(r.getOrElse(1) { "" })}  ·  ${r.getOrElse(3) { "" }}  ·  ${r.getOrElse(4) { "" }} s  ·  ${r.getOrElse(2) { "" }}",
                    color = TextMain, fontSize = 13.sp,
                )
                val values = r.getOrElse(5) { "" }
                if (values.isNotBlank()) Text(values.replace(";", "  "), color = TextSoft, fontSize = 12.sp)
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            text = { Text(str(R.string.accuracy_clear_confirm)) },
            confirmButton = { TextButton(onClick = { Attempts.clearCsv(context); confirmClear = false; version++ }) { Text(str(R.string.delete)) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(str(R.string.cancel)) } },
        )
    }
}

private const val RECENT = 40
