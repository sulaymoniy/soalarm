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
import com.sulaymoniy.soalarm.ui.CardDivider
import com.sulaymoniy.soalarm.ui.ChoiceSheet
import com.sulaymoniy.soalarm.ui.SectionHeader
import com.sulaymoniy.soalarm.ui.SettingsCard
import com.sulaymoniy.soalarm.ui.SwitchRow
import com.sulaymoniy.soalarm.ui.ValueRow
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.ui.theme.TextSoft

/** Settings → Wake-up buddy: who, how, and the optional prompts. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuddyPage(prefs: Prefs) {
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

    var sheet by remember { mutableStateOf(false) }
    val channels = listOf(
        Buddy.Channel.TELEGRAM.name to "Telegram",
        Buddy.Channel.WHATSAPP.name to "WhatsApp",
        Buddy.Channel.SMS.name to "SMS",
        Buddy.Channel.ANY.name to str(R.string.buddy_any_app),
    )
    SectionHeader(str(R.string.buddy_title))
    SettingsCard {
        ValueRow(str(R.string.buddy_contact), name.ifBlank { str(R.string.buddy_pick) }, onClick = {
            runCatching { pick.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) }
        })
        if (name.isNotBlank()) {
            CardDivider()
            ValueRow(str(R.string.buddy_send_with), channels.first { it.first == channel }.second, onClick = { sheet = true })
            CardDivider()
            SwitchRow(str(R.string.buddy_auto), auto, { auto = it; prefs.buddyAutoPrompt = it }, str(R.string.buddy_auto_desc))
            CardDivider()
            SwitchRow(str(R.string.buddy_honesty), honesty, { honesty = it; prefs.buddyHonesty = it; Buddy.scheduleHonesty(context) }, str(R.string.buddy_honesty_short))
            if (honesty) {
                CardDivider()
                ValueRow(str(R.string.time), AlarmTime.formatTime(context, honestyAt / 60, honestyAt % 60), onClick = {
                    TimePickerDialog(context, { _, h, m ->
                        honestyAt = h * 60 + m
                        prefs.buddyHonestyMinute = honestyAt
                        Buddy.scheduleHonesty(context)
                    }, honestyAt / 60, honestyAt % 60, DateFormat.is24HourFormat(context)).show()
                })
            }
        }
    }
    Text(str(R.string.buddy_never_sends), color = TextSoft, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
    if (sheet) ChoiceSheet(str(R.string.buddy_send_with), null, channels, channel, { channel = it; prefs.buddyChannel = it }, { sheet = false })
}
