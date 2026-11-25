package com.sulaymoniy.soalarm.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.PromiseReminder
import com.sulaymoniy.soalarm.alarm.PromiseStore
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.NightGradient
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Tomorrow's promise", full screen: a big text field with the keyboard open, a counter,
 * what happens in the morning, and Done at the top and bottom. Leaving with changes asks first.
 * Used by the alarm editor, the wind-down routine and the evening reminder.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromiseEditorScreen(initial: String, onDone: (String) -> Unit, onCancel: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    var confirmDiscard by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
    fun back() = if (text != initial) confirmDiscard = true else onCancel()
    fun done() = onDone(text.trim())
    BackHandler(onBack = ::back)
    Scaffold(
        containerColor = Color.Transparent,
        modifier = Modifier.background(NightGradient),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text(str(R.string.tomorrow_s_promise)) },
                navigationIcon = { TextButton(onClick = ::back) { Text(str(R.string.back)) } },
                actions = { TextButton(onClick = ::done) { Text(str(R.string.done), color = FirstLight, fontWeight = FontWeight.Bold) } },
            )
        },
        bottomBar = {
            Button(onClick = ::done, modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp).height(56.dp)) {
                Text(str(R.string.done), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.replace("\n", " ").take(PromiseStore.MAX_LENGTH) },
                placeholder = { Text(str(R.string.e_g_run_5_km_before)) },
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 22.sp),
                minLines = 4,
                modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp).focusRequester(focus),
            )
            Text("${text.length}/${PromiseStore.MAX_LENGTH}", color = TextSoft, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            Text(str(R.string.promise_hint), fontSize = 16.sp, modifier = Modifier.padding(top = 16.dp))
            Text(str(R.string.promise_light), color = TextSoft, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(str(R.string.discard_changes)) },
            confirmButton = { TextButton(onClick = { confirmDiscard = false; onCancel() }) { Text(str(R.string.discard), color = Danger) } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text(str(R.string.keep_editing)) } },
        )
    }
}

/** The promise editor on its own (evening reminder, Sleep tab): saves tomorrow's promise. */
@Composable
fun PromiseDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val initial = remember { PromiseReminder.current(context).orEmpty() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        PromiseEditorScreen(
            initial = initial,
            onDone = { text ->
                scope.launch {
                    if (text.isNotBlank()) withContext(Dispatchers.IO) { PromiseReminder.savePromise(context, text) }
                    onDismiss()
                }
            },
            onCancel = onDismiss,
        )
    }
}
