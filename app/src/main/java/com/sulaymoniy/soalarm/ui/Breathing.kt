package com.sulaymoniy.soalarm.ui

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/** Placeholder until the breathing bubble (phase 8). */
@Composable
fun BreathingScreen(onDone: () -> Unit) {
    TextButton(onClick = onDone) { Text("Back") }
}
