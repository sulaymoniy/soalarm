package com.sulaymoniy.soalarm.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.backup.LocalBackup
import com.sulaymoniy.soalarm.i18n.str
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Files shared from the app (backups, share cards) go through this FileProvider. */
object SharedFiles {
    fun dir(context: Context): File = File(context.cacheDir, "shared").apply { mkdirs() }

    fun share(context: Context, file: File, mime: String, chooserTitle: String? = null) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Settings → Backup: export to a file, share it, or import one (merge or replace). */
@Composable
fun BackupSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var found by remember { mutableStateOf<JSONObject?>(null) }
    var confirmReplace by remember { mutableStateOf(false) }

    fun toast(id: Int) = Toast.makeText(context, str(id), Toast.LENGTH_SHORT).show()

    val exportTo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching { LocalBackup.export(context, uri) }.onSuccess { toast(R.string.backup_saved) }.onFailure { toast(R.string.backup_failed) }
        }
    }
    val importFrom = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { LocalBackup.read(context, uri) }.onSuccess { found = it }.onFailure { toast(R.string.backup_not_valid) }
        }
    }

    SectionHeader(str(R.string.sec_account_backup))
    AccountCard(onExport = { exportTo.launch(LocalBackup.fileName()) })
    Spacer(Modifier.size(10.dp))
    SettingsCard {
    ValueRow(str(R.string.backup_export), null, str(R.string.backup_export_desc), onClick = { exportTo.launch(LocalBackup.fileName()) })
    CardDivider()
    ValueRow(str(R.string.backup_share), null, str(R.string.backup_share_desc), onClick = {
        scope.launch {
            runCatching {
                val file = withContext(Dispatchers.IO) {
                    File(SharedFiles.dir(context), LocalBackup.fileName()).apply { writeText(LocalBackup.build(context).toString()) }
                }
                SharedFiles.share(context, file, "application/json", str(R.string.backup_share))
            }.onFailure { toast(R.string.backup_failed) }
        }
    })
    CardDivider()
    ValueRow(str(R.string.backup_import), null, str(R.string.backup_import_desc), onClick = {
        importFrom.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
    })
    }

    fun restore(json: JSONObject, replace: Boolean) {
        found = null
        confirmReplace = false
        scope.launch {
            runCatching { LocalBackup.apply(context, json, replace) }
                .onSuccess { toast(R.string.backup_restored) }
                .onFailure { toast(R.string.backup_restore_failed) }
        }
    }

    found?.let { json ->
        val p = remember(json) { LocalBackup.preview(json) }
        val made = Instant.ofEpochMilli(p.exportedAt).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM))
        if (!confirmReplace) {
            AlertDialog(
                onDismissRequest = { found = null },
                title = { Text(str(R.string.backup_found)) },
                text = {
                    Column {
                        Text(str(R.string.backup_summary, p.alarms, p.runs, p.wakeUps, p.streakDays, made))
                        if (p.newer) Text("\n" + str(R.string.backup_newer))
                        Text("\n" + str(R.string.backup_how))
                    }
                },
                confirmButton = { TextButton(onClick = { restore(json, replace = false) }) { Text(str(R.string.backup_merge)) } },
                dismissButton = {
                    Column {
                        TextButton(onClick = { confirmReplace = true }) { Text(str(R.string.backup_replace), color = Danger) }
                        TextButton(onClick = { found = null }) { Text(str(R.string.cancel)) }
                    }
                },
            )
        } else {
            AlertDialog(
                onDismissRequest = { confirmReplace = false },
                title = { Text(str(R.string.backup_replace_confirm_title)) },
                text = { Text(str(R.string.backup_replace_confirm)) },
                confirmButton = { TextButton(onClick = { restore(json, replace = true) }) { Text(str(R.string.backup_replace), color = Danger) } },
                dismissButton = { TextButton(onClick = { confirmReplace = false }) { Text(str(R.string.cancel)) } },
            )
        }
    }
}
