package com.sulaymoniy.soalarm.account

import android.content.Context
import com.sulaymoniy.soalarm.backup.LocalWipe
import kotlinx.coroutines.tasks.await

/** Where deleting the account stopped, so the user knows exactly what is already gone. */
enum class DeleteStage {
    /** Confirming it's you: nothing was deleted. */
    CONFIRM,
    /** Deleting the backup: the account still exists; some backed-up data may already be gone. */
    BACKUP,
    /** Deleting the sign-in account: the backup is already deleted. */
    ACCOUNT,
}

class AccountDeletionFailed(val stage: DeleteStage, cause: Throwable) : Exception("Delete account stopped at $stage", cause)

/**
 * Delete account (required by Google Play), in this order:
 * confirm it's you → delete everything under /users/{uid} → delete the sign-in account →
 * sign out → (only if asked) erase this phone's data. Any failure stops right there and
 * throws [AccountDeletionFailed] with the step, so nothing is half-deleted silently.
 */
object AccountDeletion {
    suspend fun delete(context: Context, password: String?, wipeLocal: Boolean) {
        val user = Account.current() ?: error("signed out")
        val uid = user.uid
        step(DeleteStage.CONFIRM) { Account.reauthenticate(context, password) }
        // No backup may run (and re-upload) while the data is being deleted.
        CloudSync.cancel(context)
        step(DeleteStage.BACKUP) { CloudBackup.deleteAll(uid) }
        step(DeleteStage.ACCOUNT) { user.delete().await() }
        Account.signOut(context)
        // Erases everything on this phone and restarts the app at onboarding.
        if (wipeLocal) LocalWipe.everything(context)
    }

    private suspend fun step(stage: DeleteStage, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            throw AccountDeletionFailed(stage, e)
        }
    }
}
