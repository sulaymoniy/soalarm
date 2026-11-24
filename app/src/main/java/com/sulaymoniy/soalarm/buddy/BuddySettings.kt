package com.sulaymoniy.soalarm.buddy

import android.app.Activity
import android.app.TimePickerDialog
import android.content.Intent
import android.provider.ContactsContract
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.alarm.AlarmTime
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.settings.Prefs
import com.sulaymoniy.soalarm.ui.SettingItem
import com.sulaymoniy.soalarm.ui.SettingsGroup
import com.sulaymoniy.soalarm.ui.theme.TextSoft

/** Settings → Wake-up buddy: who, how, and the optional prompts. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuddyGroup(prefs: Prefs) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(prefs.buddyName) }
    var channel by remember { mutableStateOf(prefs.buddyChannel) }
    var auto by remember { mutableStateOf(prefs.buddyAutoPrompt) }
    var honesty by remember { mutableStateOf(prefs.buddyHonesty) }
    var honestyAt by remember { mutableIntStateOf(prefs.buddyHonestyMinute) }

    // The system contact picker hands back one phone number; no contacts permission needed.
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.data
        if (r.resultCode == Activity.RESULT_OK && uri != null) {
            runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                    null, null, null,
                )?.use { c ->
                    if (c.moveToFirst()) {
                        name = c.getString(0).orEmpty()
                        prefs.buddyName = name
                        prefs.buddyPhone = c.getString(1).orEmpty()
                        Buddy.scheduleHonesty(context)
                    }
                }
            }
        }
    }

    SettingsGroup(str(R.string.buddy_title))
    SettingItem(
        str(R.string.buddy_contact),
        name.ifBlank { str(R.string.buddy_pick) },
        onClick = { runCatching { pick.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) } },
    ) { Text("›") }
    if (name.isNotBlank()) {
        Text(str(R.string.buddy_send_with), color = TextSoft, modifier = Modifier.padding(start = 16.dp))
        FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Buddy.Channel.TELEGRAM to "Telegram",
                Buddy.Channel.WHATSAPP to "WhatsApp",
                Buddy.Channel.SMS to "SMS",
                Buddy.Channel.ANY to str(R.string.buddy_any_app),
            ).forEach { (c, label) ->
                FilterChip(selected = channel == c.name, onClick = { channel = c.name; prefs.buddyChannel = c.name }, label = { Text(label) })
            }
        }
        SettingItem(str(R.string.buddy_auto), str(R.string.buddy_auto_desc)) {
            Switch(checked = auto, onCheckedChange = { auto = it; prefs.buddyAutoPrompt = it })
        }
        SettingItem(
            str(R.string.buddy_honesty),
            str(R.string.buddy_honesty_desc, AlarmTime.formatTime(context, honestyAt / 60, honestyAt % 60)),
            onClick = {
                TimePickerDialog(context, { _, h, m ->
                    honestyAt = h * 60 + m
                    prefs.buddyHonestyMinute = honestyAt
                    Buddy.scheduleHonesty(context)
                }, honestyAt / 60, honestyAt % 60, DateFormat.is24HourFormat(context)).show()
            },
        ) {
            Switch(checked = honesty, onCheckedChange = { honesty = it; prefs.buddyHonesty = it; Buddy.scheduleHonesty(context) })
        }
        Text(str(R.string.buddy_never_sends), color = TextSoft, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
    }
}
