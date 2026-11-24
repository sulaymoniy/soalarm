package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sulaymoniy.soalarm.ring.CodeScannerView

/**
 * Register the barcode or QR code the user will have to scan to stop the alarm
 * (for example the toothpaste in the bathroom). Returns the code's value.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanRegisterScreen(onDone: (String) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    var allowed by rememberSaveable { mutableStateOf(Permissions.granted(context, Manifest.permission.CAMERA)) }
    var found by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    LaunchedEffect(Unit) { if (!allowed) ask.launch(Manifest.permission.CAMERA) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(str(R.string.register_a_code)) },
                navigationIcon = { TextButton(onClick = onCancel) { Text(str(R.string.cancel)) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                str(R.string.point_the_camera_at_a_barcode) +
                    str(R.string.like_the_toothpaste_in_the_bathroom),
                style = MaterialTheme.typography.bodyMedium,
            )
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                when {
                    !allowed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(str(R.string.camera_access_is_needed_to_scan), textAlign = TextAlign.Center)
                        Button(onClick = { ask.launch(Manifest.permission.CAMERA) }) { Text(str(R.string.allow_camera)) }
                    }
                    error != null -> Text(error.orEmpty(), textAlign = TextAlign.Center)
                    found == null -> CodeScannerView(
                        onCode = { found = it },
                        onError = { error = it },
                        modifier = Modifier.fillMaxSize(),
                    )
                    else -> Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(str(R.string.code_found), style = MaterialTheme.typography.titleMedium)
                            Text(found.orEmpty(), maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            if (found != null) {
                Button(onClick = { found?.let(onDone) }, modifier = Modifier.fillMaxWidth()) { Text(str(R.string.use_this_code)) }
                OutlinedButton(onClick = { found = null }, modifier = Modifier.fillMaxWidth()) { Text(str(R.string.scan_again)) }
            }
        }
    }
}
