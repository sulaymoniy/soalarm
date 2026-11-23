package com.sulaymoniy.soalarm.ui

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
                title = { Text("Register a code") },
                navigationIcon = { TextButton(onClick = onCancel) { Text("Cancel") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Point the camera at a barcode or QR code somewhere away from your bed, " +
                    "like the toothpaste in the bathroom. You'll scan it to stop the alarm.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                when {
                    !allowed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Camera access is needed to scan a code.", textAlign = TextAlign.Center)
                        Button(onClick = { ask.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
                    }
                    error != null -> Text(error.orEmpty(), textAlign = TextAlign.Center)
                    found == null -> CodeScannerView(
                        onCode = { found = it },
                        onError = { error = it },
                        modifier = Modifier.fillMaxSize(),
                    )
                    else -> Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Code found", style = MaterialTheme.typography.titleMedium)
                            Text(found.orEmpty(), maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            if (found != null) {
                Button(onClick = { found?.let(onDone) }, modifier = Modifier.fillMaxWidth()) { Text("Use this code") }
                OutlinedButton(onClick = { found = null }, modifier = Modifier.fillMaxWidth()) { Text("Scan again") }
            }
        }
    }
}
