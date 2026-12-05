package com.sulaymoniy.soalarm.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.account.Account
import com.sulaymoniy.soalarm.account.AccountDeletion
import com.sulaymoniy.soalarm.account.AccountInfo
import com.sulaymoniy.soalarm.account.CloudBackup
import com.sulaymoniy.soalarm.account.CloudSummary
import com.sulaymoniy.soalarm.account.CloudSync
import com.sulaymoniy.soalarm.account.SignInCancelled
import com.sulaymoniy.soalarm.i18n.str
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.SurfaceNavy
import com.sulaymoniy.soalarm.ui.theme.TextMain
import com.sulaymoniy.soalarm.ui.theme.TextSoft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

/** What went wrong, in plain words (null = the user just closed the picker). See AccountErrors. */
fun authError(e: Throwable, emailFlow: Boolean = false, expectedEmail: String? = null): String? =
    com.sulaymoniy.soalarm.account.AccountErrors.message(e, emailFlow, expectedEmail)

/**
 * "Sign in to back up your progress": Google, or email + password (with "Forgot password?"),
 * and always "Continue without account". [onDone] gets true when the user is signed in.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignInSheet(onDone: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun run(block: suspend () -> Unit, email: Boolean = true, after: () -> Unit = { onDone(true) }) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            runCatching { block() }
                .onSuccess { after() }
                .onFailure { message = authError(it, emailFlow = email) }
            busy = false
        }
    }

    NoSharedTransitions {
        ModalBottomSheet(onDismissRequest = { onDone(Account.current() != null) }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = SurfaceNavy) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(str(R.string.acc_pitch_title), color = TextMain, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(str(R.string.acc_pitch_body), color = TextSoft)
                if (!Account.available) {
                    Text(str(R.string.acc_unavailable), color = TextSoft)
                } else {
                    Button(onClick = { run({ Account.signInWithGoogle(context) }, email = false) }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Text(str(R.string.acc_google), fontWeight = FontWeight.SemiBold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HorizontalDivider(Modifier.weight(1f), color = DividerNavy)
                        Text(str(R.string.acc_or), color = TextSoft, modifier = Modifier.padding(horizontal = 12.dp))
                        HorizontalDivider(Modifier.weight(1f), color = DividerNavy)
                    }
                    OutlinedTextField(
                        email, { email = it }, label = { Text(str(R.string.acc_email)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        password, { password = it }, label = { Text(str(R.string.acc_password)) }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
                    )
                    val ready = email.contains('@') && password.isNotEmpty() && !busy
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { run({ Account.signInWithEmail(email, password) }) }, enabled = ready, modifier = Modifier.weight(1f)) {
                            Text(str(R.string.acc_sign_in), maxLines = 1)
                        }
                        OutlinedButton(onClick = { run({ Account.createWithEmail(email, password) }) }, enabled = ready, modifier = Modifier.weight(1f)) {
                            Text(str(R.string.acc_create), maxLines = 1)
                        }
                    }
                    TextButton(onClick = {
                        if (!email.contains('@')) message = str(R.string.acc_enter_email_first)
                        else run({ Account.sendPasswordReset(email) }, after = { message = str(R.string.acc_reset_sent, email.trim()) })
                    }, enabled = !busy) { Text(str(R.string.acc_forgot), color = FirstLight) }
                    message?.let { Text(it, color = TextMain, modifier = Modifier.semantics { contentDescription = it }) }
                }
                TextButton(onClick = { onDone(false) }, modifier = Modifier.fillMaxWidth()) {
                    Text(str(R.string.acc_continue_without), color = TextSoft, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** The Google profile photo, or the first letter of the name on a navy circle. */
@Composable
fun Avatar(info: AccountInfo, size: Dp) {
    val photo by produceState<ImageBitmap?>(null, info.photoUrl) {
        value = info.photoUrl?.let { url ->
            withContext(Dispatchers.IO) { runCatching { URL(url).openStream().use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull() }
        }
    }
    val p = photo
    if (p != null) {
        Image(p, null, Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    } else {
        Box(Modifier.size(size).background(DividerNavy, CircleShape), contentAlignment = Alignment.Center) {
            Text((info.name ?: info.email ?: "?").take(1).uppercase(), color = TextMain, fontWeight = FontWeight.Bold)
        }
    }
}

/** "Restore your data": what the backup holds, merged into this phone (newest version wins). */
@Composable
fun RestoreDialog(summary: CloudSummary, busy: Boolean, onRestore: () -> Unit, onLater: () -> Unit) {
    val context = LocalContext.current
    val date = remember(summary.lastBackupAt) {
        android.text.format.DateUtils.formatDateTime(context, summary.lastBackupAt, android.text.format.DateUtils.FORMAT_SHOW_DATE or android.text.format.DateUtils.FORMAT_SHOW_TIME)
    }
    NoSharedTransitions {
        AlertDialog(
            onDismissRequest = { if (!busy) onLater() },
            title = { Text(str(R.string.acc_restore)) },
            text = { Text(str(R.string.acc_restore_found, date, summary.alarms, summary.runs, summary.wakeUps)) },
            confirmButton = { TextButton(onClick = onRestore, enabled = !busy) { Text(str(if (busy) R.string.acc_restoring else R.string.acc_restore_action)) } },
            dismissButton = { TextButton(onClick = onLater, enabled = !busy) { Text(str(R.string.acc_not_now)) } },
        )
    }
}

/**
 * After signing in: offers the account's backup once ("Restore your data"). Backups from this
 * phone start only after that answer, so a fresh phone never overwrites the cloud copy.
 * [ask] = the user tapped "Restore your data" in Settings.
 */
@Composable
fun RestoreOffer(user: AccountInfo?, ask: Boolean = false, onAsked: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var summary by remember(user?.uid) { mutableStateOf<CloudSummary?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun toast(id: Int) = android.widget.Toast.makeText(context, str(id), android.widget.Toast.LENGTH_SHORT).show()
    fun startBackups(uid: String, prefsSafe: Boolean) {
        CloudBackup.markDecided(context, uid, prefsSafe)
        CloudSync.start(context)
        CloudSync.now(context)
    }
    LaunchedEffect(user?.uid, ask) {
        val uid = user?.uid ?: return@LaunchedEffect
        if (!ask) {
            if (CloudBackup.isDecided(context, uid)) return@LaunchedEffect CloudSync.start(context)
            // Offered once after sign-in; later only from "Restore your data" / "Back up now".
            if (CloudBackup.wasOffered(context, uid)) return@LaunchedEffect
        }
        // Offline: ask again next time (and don't back up until then).
        val s = runCatching { CloudBackup.summary(uid) }.getOrElse { e ->
            val m = authError(e)
            if (ask && m != null) android.widget.Toast.makeText(context, m, android.widget.Toast.LENGTH_LONG).show()
            onAsked()
            return@LaunchedEffect
        }
        onAsked()
        if (s == null) {
            if (ask) toast(R.string.acc_no_backup)
            startBackups(uid, prefsSafe = true)
        } else {
            // A backup exists: always offer it (a new phone may already have an alarm or two).
            if (!ask) CloudBackup.markOffered(context, uid)
            summary = s
        }
    }
    summary?.let { s ->
        val uid = user?.uid ?: return
        RestoreDialog(
            s, busy,
            onRestore = {
                busy = true
                scope.launch {
                    runCatching { CloudBackup.restore(context) }
                        .onSuccess { toast(R.string.acc_restored); summary = null; startBackups(uid, prefsSafe = true) }
                        .onFailure { e -> android.widget.Toast.makeText(context, authError(e) ?: str(R.string.acc_restore_failed), android.widget.Toast.LENGTH_LONG).show() }
                    busy = false
                }
            },
            // Records are still backed up, but the backup's settings, streak and soap stay as they
            // are until "Restore your data" is used.
            onLater = { summary = null; startBackups(uid, prefsSafe = false) },
        )
    }
}

/** "Backed up 5 min ago", "Backing up…", "Backup failed: …" or "Not backed up yet". */
@Composable
private fun backupStatus(prefixed: Boolean): String {
    val running by CloudBackup.running.collectAsState()
    val last by CloudBackup.lastBackup.collectAsState()
    val failed by CloudBackup.lastError.collectAsState()
    val ago = if (last > 0 && System.currentTimeMillis() - last < 60_000) str(R.string.acc_just_now) else if (last > 0) android.text.format.DateUtils.getRelativeTimeSpanString(last, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString() else ""
    return when {
        running -> str(R.string.acc_backing_up)
        failed != null -> str(R.string.acc_backup_failed, failed)
        last > 0 -> if (prefixed) str(R.string.acc_backed_up_ago, ago) else str(R.string.acc_last_backup, ago)
        else -> str(R.string.acc_never_backed_up)
    }
}

/** A plain person outline for the signed-out profile card. */
@Composable
private fun NoAvatar(size: Dp) {
    androidx.compose.foundation.Canvas(Modifier.size(size).background(DividerNavy, CircleShape)) {
        val c = androidx.compose.ui.geometry.Offset(this.size.width / 2, this.size.height / 2)
        val r = this.size.minDimension / 2
        drawCircle(TextSoft, r * 0.22f, c.copy(y = c.y - r * 0.18f))
        drawArc(
            TextSoft, 180f, 180f, useCenter = true,
            topLeft = androidx.compose.ui.geometry.Offset(c.x - r * 0.42f, c.y + r * 0.18f),
            size = androidx.compose.ui.geometry.Size(r * 0.84f, r * 0.8f),
        )
    }
}

/**
 * The first thing in Settings: a profile card. Signed out: "Sign in to your account ›".
 * Signed in: photo, name, email and when it last backed up; tap → the Account page.
 */
@Composable
fun ProfileCard(onOpenAccount: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Account.listen(); CloudBackup.refresh(context) }
    val user by Account.user.collectAsState()
    var signIn by remember { mutableStateOf(false) }
    val u = user
    val status = backupStatus(prefixed = true)
    Row(
        Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .background(CardNavy, androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
            .clickable(onClickLabel = str(R.string.open)) { if (u == null) signIn = true else onOpenAccount() }
            .padding(16.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (u == null) NoAvatar(56.dp) else Avatar(u, 56.dp)
        Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (u == null) {
                Text(str(R.string.acc_sign_in_profile), color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(str(R.string.acc_pitch_short), color = TextSoft, fontSize = 13.sp)
            } else {
                Text(u.name ?: u.email.orEmpty(), color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                if (u.name != null && u.email != null) Text(u.email, color = TextSoft, fontSize = 13.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(status, color = TextSoft, fontSize = 13.sp, maxLines = 2)
            }
        }
        Text("›", color = TextSoft, fontSize = 26.sp, modifier = Modifier.padding(start = 8.dp))
    }
    RestoreOffer(u)
    if (signIn) SignInSheet { signIn = false }
}

/** Settings → Account: backup, restore, sign out and (at the bottom) delete. [onClose] when signed out. */
@Composable
fun AccountPage(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { com.sulaymoniy.soalarm.settings.Prefs.get(context) }
    LaunchedEffect(Unit) { Account.listen(); CloudBackup.refresh(context) }
    val user by Account.user.collectAsState()
    var askRestore by remember { mutableStateOf(false) }
    var routes by remember { mutableStateOf(prefs.backupRoutes) }
    var deleting by remember { mutableStateOf(false) }
    val u = user
    LaunchedEffect(u, deleting) { if (u == null && !deleting) onClose() }
    if (u == null) return
    val status = backupStatus(prefixed = false)
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Avatar(u, 80.dp)
            Text(u.name ?: u.email.orEmpty(), color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            if (u.name != null && u.email != null) Text(u.email, color = TextSoft, textAlign = TextAlign.Center)
        }
        SectionHeader(str(R.string.sec_backup))
        SettingsCard {
            ValueRow(str(R.string.acc_backup_now), null, status, chevron = false, onClick = {
                if (CloudBackup.isDecided(context, u.uid)) {
                    CloudSync.now(context)
                    android.widget.Toast.makeText(context, str(R.string.acc_backup_queued), android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    askRestore = true
                }
            })
            CardDivider()
            SwitchRow(str(R.string.acc_backup_routes), routes, { routes = it; prefs.backupRoutes = it }, str(R.string.acc_backup_routes_desc))
            CardDivider()
            ValueRow(str(R.string.acc_restore), null, str(R.string.acc_restore_desc), onClick = { askRestore = true })
        }
        Spacer(Modifier.height(16.dp))
        SettingsCard {
            ValueRow(str(R.string.acc_sign_out), null, chevron = false, onClick = { scope.launch { Account.signOut(context) } })
        }
        Spacer(Modifier.height(16.dp))
        SettingsCard {
            ValueRow(str(R.string.acc_delete), null, str(R.string.acc_delete_desc), titleColor = Danger, chevron = false, onClick = { deleting = true })
        }
    }
    RestoreOffer(u, ask = askRestore, onAsked = { askRestore = false })
    if (deleting) DeleteAccountDialog(u) { deleting = false }
}

/**
 * "Delete account": what goes (the account and everything backed up), what stays (this
 * phone's data, unless ticked), a password for email accounts (Google asks to pick the
 * account again), then Delete.
 */
@Composable
fun DeleteAccountDialog(info: AccountInfo, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var wipe by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    NoSharedTransitions {
        AlertDialog(
            onDismissRequest = { if (!busy) onDone() },
            title = { Text(str(R.string.acc_delete_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(str(R.string.acc_delete_body))
                    Row(
                        Modifier.fillMaxWidth().toggleable(wipe, role = androidx.compose.ui.semantics.Role.Checkbox) { wipe = it },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(wipe, onCheckedChange = null)
                        Text(str(R.string.acc_delete_wipe), modifier = Modifier.padding(start = 8.dp))
                    }
                    if (!info.google) {
                        OutlinedTextField(
                            password, { password = it }, label = { Text(str(R.string.acc_delete_password)) }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    error?.let { Text(it, color = Danger) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && (info.google || password.isNotEmpty()),
                    onClick = {
                        busy = true
                        error = null
                        scope.launch {
                            runCatching { AccountDeletion.delete(context, password.takeIf { !info.google }, wipe) }
                                .onSuccess {
                                    android.widget.Toast.makeText(context, str(R.string.acc_deleted), android.widget.Toast.LENGTH_LONG).show()
                                    onDone()
                                }
                                .onFailure { e -> error = deleteError(e, info) }
                            busy = false
                        }
                    },
                ) { Text(str(if (busy) R.string.acc_deleting else R.string.acc_delete_confirm), color = Danger) }
            },
            dismissButton = { TextButton(onClick = onDone, enabled = !busy) { Text(str(R.string.cancel)) } },
        )
    }
}

/** What stopped "Delete account", and what is already gone at that point. */
private fun deleteError(e: Throwable, info: AccountInfo): String? {
    val f = e as? com.sulaymoniy.soalarm.account.AccountDeletionFailed ?: return authError(e)
    val cause = f.cause ?: f
    val why = { authError(cause) ?: str(R.string.acc_err_generic) }
    return when (f.stage) {
        com.sulaymoniy.soalarm.account.DeleteStage.CONFIRM -> authError(cause, emailFlow = !info.google, expectedEmail = info.email)
        com.sulaymoniy.soalarm.account.DeleteStage.BACKUP -> str(R.string.acc_delete_failed_backup, why())
        com.sulaymoniy.soalarm.account.DeleteStage.ACCOUNT -> str(R.string.acc_delete_failed_account, why())
    }
}
