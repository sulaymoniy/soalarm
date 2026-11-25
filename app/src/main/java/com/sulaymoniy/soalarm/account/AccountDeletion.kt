package com.sulaymoniy.soalarm.account

import android.content.Context
import com.sulaymoniy.soalarm.alarm.AlarmScheduler
import com.sulaymoniy.soalarm.alarm.DirectBoot
import com.sulaymoniy.soalarm.backup.LocalBackup
import com.sulaymoniy.soalarm.data.AlarmDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Delete account (required by Google Play): signs in again to prove it's the user, deletes
 * everything under /users/{uid} in Firestore, then the sign-in account itself. Data on the
 * phone stays unless [wipeLocal] — then alarms are cancelled and every table and setting
 * the backup covers is cleared too.
 */
object AccountDeletion {
    suspend fun delete(context: Context, password: String?, wipeLocal: Boolean) {
        val user = Account.current() ?: error("signed out")
        val uid = user.uid
        Account.reauthenticate(context, password)
        CloudSync.cancel(context)
        CloudBackup.deleteAll(uid)
        user.delete().await()
        Account.signOut(context)
        if (wipeLocal) wipe(context)
    }

    private suspend fun wipe(context: Context) = withContext(Dispatchers.IO) {
        val db = AlarmDatabase.get(context)
        db.alarmDao().getAll().forEach { AlarmScheduler.cancel(context, it.id) }
        db.clearAllTables()
        context.getSharedPreferences(LocalBackup.SETTINGS, Context.MODE_PRIVATE).edit().clear().commit()
        LocalBackup.DP_PREFS.forEach { DirectBoot.prefs(context, it).edit().clear().commit() }
    }
}
