package com.sulaymoniy.soalarm.account

import android.util.Log
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.firestore.FirebaseFirestoreException
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.i18n.str

/** The Google account picked doesn't match the signed-in one. */
class WrongGoogleAccount(val expected: String) : Exception("Picked a different Google account than $expected")

/**
 * Turns account and backup failures into what actually happened, in the user's language.
 * Anything unexpected is logged and recorded with Crashlytics, so it can be seen and fixed.
 */
object AccountErrors {
    private const val TAG = "Account"

    /** Logs [e] and records it with Crashlytics (when crash reports are on). */
    fun report(e: Throwable, what: String = "Account error") {
        Log.e(TAG, what, e)
        if (FirebaseBoot.ready) runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
    }

    /**
     * The message to show, or null when there's nothing to say (the user closed the picker).
     * [emailFlow] = email + password sign-in, where bad credentials mean a wrong password.
     * [expectedEmail] = the signed-in account, for "That's a different Google account".
     */
    fun message(e: Throwable, emailFlow: Boolean = false, expectedEmail: String? = null): String? {
        val code = (e as? com.google.firebase.auth.FirebaseAuthException)?.errorCode
        return when {
            e is SignInCancelled || e is GetCredentialCancellationException -> null
            // Android found no Google account it could use: none on the phone, or (for the
            // developer) this build's signing SHA-1 isn't registered in Firebase. Say so.
            e is NoCredentialException -> {
                report(e, "Google sign-in found no usable account (no Google account, or this build's SHA-1 isn't in Firebase)")
                str(R.string.acc_err_google_unavailable)
            }
            e is WrongGoogleAccount -> str(R.string.acc_err_other_account, e.expected)
            e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                report(e, "Firestore rejected the request (are the security rules deployed?)")
                str(R.string.acc_err_server_setup)
            }
            e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE -> str(R.string.acc_err_no_network)
            e is FirebaseNetworkException || e.cause is FirebaseNetworkException -> str(R.string.acc_err_no_network)
            e is FirebaseAuthInvalidUserException && code == "ERROR_USER_MISMATCH" ->
                if (expectedEmail != null) str(R.string.acc_err_other_account, expectedEmail) else str(R.string.acc_err_confirm_again)
            e is FirebaseAuthRecentLoginRequiredException -> str(R.string.acc_err_confirm_again)
            e is FirebaseAuthWeakPasswordException -> str(R.string.acc_err_weak_password)
            e is FirebaseAuthUserCollisionException -> str(R.string.acc_err_email_in_use)
            emailFlow && (e is FirebaseAuthInvalidCredentialsException ||
                (e is FirebaseAuthInvalidUserException && code == "ERROR_USER_NOT_FOUND")) -> str(R.string.acc_err_wrong_password)
            else -> {
                report(e)
                str(R.string.acc_err_generic)
            }
        }
    }
}
