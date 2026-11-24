package com.sulaymoniy.soalarm.share

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ui.SharedFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** "Share" → story or square → the Android share sheet with the rendered card. */
@Composable
fun ShareCardButton(card: () -> ShareCards.Card, modifier: Modifier = Modifier, color: Color = Color.Unspecified, onOpen: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choose by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { onOpen(); choose = true }, modifier = modifier) { Text(str(R.string.share), color = color) }
    if (choose) {
        fun go(format: ShareCards.Format) {
            choose = false
            scope.launch {
                runCatching {
                    val file = withContext(Dispatchers.Default) { ShareCards.render(context, card(), format) }
                    SharedFiles.share(context, file, "image/png", str(R.string.share))
                }.onFailure { Toast.makeText(context, str(R.string.share_failed), Toast.LENGTH_SHORT).show() }
            }
        }
        AlertDialog(
            onDismissRequest = { choose = false },
            title = { Text(str(R.string.share)) },
            text = {
                Column {
                    TextButton(onClick = { go(ShareCards.Format.STORY) }) { Text(str(R.string.share_story)) }
                    TextButton(onClick = { go(ShareCards.Format.SQUARE) }) { Text(str(R.string.share_square)) }
                }
            },
            confirmButton = { TextButton(onClick = { choose = false }) { Text(str(R.string.cancel)) } },
        )
    }
}
