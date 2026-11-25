package com.sulaymoniy.soalarm.account

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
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

    /** Asks Android for a Google account and turns it into a Firebase credential. Needs an Activity context. */
    suspend fun googleCredential(context: Context): AuthCredential {
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(context.getString(R.string.default_web_client_id))
            .setAutoSelectEnabled(false)
            .build()
        val response = try {
            CredentialManager.create(context).getCredential(context, GetCredentialRequest.Builder().addCredentialOption(option).build())
        } catch (e: GetCredentialCancellationException) {
            throw SignInCancelled()
        }
        val c = response.credential
        require(c is CustomCredential && c.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) { "Unexpected credential" }
        return GoogleAuthProvider.getCredential(GoogleIdTokenCredential.createFrom(c.data).idToken, null)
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
            googleCredential(context)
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
