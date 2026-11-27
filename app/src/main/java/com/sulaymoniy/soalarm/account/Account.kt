package com.sulaymoniy.soalarm.account

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.sulaymoniy.soalarm.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await

/** Who is signed in, for the UI (null = signed out or Firebase unavailable). */
data class AccountInfo(val uid: String, val name: String?, val email: String?, val photoUrl: String?, val google: Boolean)

/** Thrown when the user closes the Google account picker (not an error to show). */
class SignInCancelled : Exception()

/**
 * The optional account: Google (through Android's Credential Manager) or email + password.
 * Signing in is never required; everything works signed out and offline.
 */
object Account {
    private val _user = MutableStateFlow<AccountInfo?>(null)
    val user: StateFlow<AccountInfo?> = _user

    private var listening = false

    private fun auth(): FirebaseAuth? = if (FirebaseBoot.ready) runCatching { FirebaseAuth.getInstance() }.getOrNull() else null

    /** False until Firebase has started (or when it couldn't). */
    val available: Boolean get() = auth() != null

    fun current(): FirebaseUser? = auth()?.currentUser

    /** Keeps [user] up to date. Safe to call often. */
    fun listen() {
        val a = auth() ?: return
        if (listening) return
        listening = true
        a.addAuthStateListener { _user.value = it.currentUser?.toInfo() }
        _user.value = a.currentUser?.toInfo()
    }

    private fun FirebaseUser.toInfo() = AccountInfo(
        uid, displayName?.takeIf { it.isNotBlank() }, email, photoUrl?.toString(),
        google = providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID },
    )

    /**
     * Asks Android for a Google account and turns it into a Firebase credential (Activity context).
     * [authorizedOnly] shows only accounts already used with this app (for confirming it's you);
     * [expectedEmail] rejects any other account with [WrongGoogleAccount].
     */
    suspend fun googleCredential(context: Context, authorizedOnly: Boolean = false, expectedEmail: String? = null): AuthCredential {
        val clientId = context.getString(R.string.default_web_client_id)
        // The "Continue with Google" button uses the Sign in with Google option: it always shows
        // the account chooser. The One Tap option hides itself for a while after the chooser is
        // closed (cooldown) and then fails with "no credentials", so it's only used to confirm
        // the already signed-in account.
        val option = if (authorizedOnly) {
            GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
        } else {
            GetSignInWithGoogleOption.Builder(clientId).build()
        }
        val response = try {
            CredentialManager.create(context).getCredential(context, GetCredentialRequest.Builder().addCredentialOption(option).build())
        } catch (e: GetCredentialCancellationException) {
            throw SignInCancelled()
        }
        val c = response.credential
        require(c is CustomCredential && c.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) { "Unexpected credential" }
        val google = GoogleIdTokenCredential.createFrom(c.data)
        if (expectedEmail != null && !google.id.equals(expectedEmail, ignoreCase = true)) throw WrongGoogleAccount(expectedEmail)
        return GoogleAuthProvider.getCredential(google.idToken, null)
    }

    suspend fun signInWithGoogle(context: Context) {
        val a = auth() ?: error("unavailable")
        a.signInWithCredential(googleCredential(context)).await()
        listen()
    }

    suspend fun signInWithEmail(email: String, password: String) {
        val a = auth() ?: error("unavailable")
        a.signInWithEmailAndPassword(email.trim(), password).await()
        listen()
    }

    suspend fun createWithEmail(email: String, password: String) {
        val a = auth() ?: error("unavailable")
        a.createUserWithEmailAndPassword(email.trim(), password).await()
        listen()
    }

    suspend fun sendPasswordReset(email: String) {
        (auth() ?: error("unavailable")).sendPasswordResetEmail(email.trim()).await()
    }

    /** Proves it's really the user again (needed before deleting the account). */
    suspend fun reauthenticate(context: Context, password: String?) {
        val u = current() ?: error("signed out")
        val cred = if (u.providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID }) {
            // Only the signed-in account; if Android doesn't list it as used here yet, fall back
            // to the full picker, still accepting only that account.
            try {
                googleCredential(context, authorizedOnly = true, expectedEmail = u.email)
            } catch (e: androidx.credentials.exceptions.NoCredentialException) {
                googleCredential(context, authorizedOnly = false, expectedEmail = u.email)
            }
        } else {
            EmailAuthProvider.getCredential(u.email.orEmpty(), password.orEmpty())
        }
        u.reauthenticate(cred).await()
    }

    suspend fun signOut(context: Context) {
        auth()?.signOut()
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
        CloudSync.cancel(context)
    }
}
