package com.nishant.cleanerpro.data.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private const val AUTH_TAG = "Auth"

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
    trySend(firebaseAuth.currentUser)
  }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

internal fun isFirebaseConfigured(context: Context): Boolean =
  runCatching { FirebaseApp.getApps(context.applicationContext).isNotEmpty() }.getOrDefault(false)

internal fun resolveDefaultWebClientId(context: Context): String? {
  val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
  if (resId == 0) return null
  return runCatching { context.getString(resId).trim() }.getOrNull()?.takeIf { it.isNotEmpty() }
}

fun attemptAutoSignIn(
  context: Context,
  credentialManager: CredentialManager,
  onAuthSuccess: () -> Unit,
  onUnauthenticated: () -> Unit,
  scope: CoroutineScope
) {
  if (!isFirebaseConfigured(context)) {
    onUnauthenticated()
    return
  }
  if (Firebase.auth.currentUser != null) {
    onAuthSuccess()
    return
  }
  val activity = context.findActivity() ?: run {
    onUnauthenticated()
    return
  }
  val clientId = resolveDefaultWebClientId(context) ?: run {
    onUnauthenticated()
    return
  }
  val googleIdOption = GetGoogleIdOption.Builder()
    .setFilterByAuthorizedAccounts(true)
    .setServerClientId(clientId)
    .setAutoSelectEnabled(true)
    .build()
  val request = GetCredentialRequest.Builder()
    .addCredentialOption(googleIdOption)
    .build()

  scope.launch {
    try {
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        onAuthSuccess()
      } else {
        onUnauthenticated()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      onUnauthenticated()
    }
  }
}

fun onGoogleSignInClicked(
  context: Context,
  credentialManager: CredentialManager,
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit,
  scope: CoroutineScope,
  onAuthCancelled: () -> Unit = {}
) {
  if (!isFirebaseConfigured(context)) {
    onAuthError("Firebase config (google-services.json) is missing in this build.")
    return
  }
  val activity = context.findActivity() ?: run {
    onAuthError("Unable to launch Google Sign-In without an Activity context")
    return
  }
  val clientId = resolveDefaultWebClientId(context) ?: run {
    onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
    return
  }
  val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
  val request = GetCredentialRequest.Builder()
    .addCredentialOption(signInOption)
    .build()

  scope.launch {
    try {
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        onAuthSuccess()
      } else {
        onAuthError("Unexpected credential type returned by Google Sign-In")
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w(AUTH_TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
      onAuthCancelled()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(AUTH_TAG, "Google Sign-In failed", e)
      onAuthError(e.localizedMessage ?: "Google Sign-In failed")
    }
  }
}

fun normalizePhoneE164(countryCodeInput: String, localNumberInput: String): String? {
  val trimmedLocal = localNumberInput.trim()
  if (trimmedLocal.startsWith("+")) {
    val digits = trimmedLocal.drop(1).filter { it.isDigit() }
    return if (digits.length in 8..15) "+$digits" else null
  }
  val ccDigits = countryCodeInput.filter { it.isDigit() }
  val localDigits = trimmedLocal.filter { it.isDigit() }.trimStart('0')
  if (ccDigits.isEmpty() || localDigits.length !in 6..14) return null
  val combined = "+$ccDigits$localDigits"
  return if (combined.length in 9..16) combined else null
}

fun startPhoneOtpVerification(
  context: Context,
  phoneE164: String,
  resendToken: PhoneAuthProvider.ForceResendingToken?,
  scope: CoroutineScope,
  onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
  onVerified: () -> Unit,
  onError: (String) -> Unit
) {
  if (!isFirebaseConfigured(context)) {
    onError("Firebase config (google-services.json) is missing in this build.")
    return
  }
  val activity = context.findActivity() ?: run {
    onError("Phone verification requires an active screen")
    return
  }
  val auth = Firebase.auth
  val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
    override fun onVerificationCompleted(credential: PhoneAuthCredential) {
      scope.launch {
        try {
          auth.signInWithCredential(credential).await()
          onVerified()
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.e(AUTH_TAG, "Auto phone verification sign-in failed", e)
          onError(mapPhoneAuthError(e))
        }
      }
    }

    override fun onVerificationFailed(e: FirebaseException) {
      Log.w(AUTH_TAG, "Phone OTP verification failed: ${e.message}", e)
      onError(mapPhoneAuthError(e))
    }

    override fun onCodeSent(
      verificationId: String,
      token: PhoneAuthProvider.ForceResendingToken
    ) {
      onCodeSent(verificationId, token)
    }
  }

  val builder = PhoneAuthOptions.newBuilder(auth)
    .setPhoneNumber(phoneE164)
    .setTimeout(60L, TimeUnit.SECONDS)
    .setActivity(activity)
    .setCallbacks(callbacks)
  if (resendToken != null) {
    builder.setForceResendingToken(resendToken)
  }
  PhoneAuthProvider.verifyPhoneNumber(builder.build())
}

fun verifyPhoneOtpCode(
  verificationId: String,
  smsCode: String,
  scope: CoroutineScope,
  onVerified: () -> Unit,
  onError: (String) -> Unit
) {
  val cleanedCode = smsCode.filter { it.isDigit() }
  if (cleanedCode.length != 6) {
    onError("Enter the 6-digit verification code sent via SMS")
    return
  }
  scope.launch {
    try {
      val credential = PhoneAuthProvider.getCredential(verificationId, cleanedCode)
      Firebase.auth.signInWithCredential(credential).await()
      onVerified()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(AUTH_TAG, "Phone OTP code verification failed", e)
      onError(mapPhoneAuthError(e))
    }
  }
}

private fun mapPhoneAuthError(e: Exception): String {
  if (e is FirebaseTooManyRequestsException) {
    return "Too many SMS requests from this device right now. Please wait a bit or use Sign in with Google."
  }
  if (e is FirebaseAuthException) {
    return when (e.errorCode) {
      "ERROR_OPERATION_NOT_ALLOWED" ->
        "Phone OTP sign-in is not enabled in Firebase Console yet (Authentication → Sign-in method → Phone). You can use Sign in with Google right now."
      "ERROR_INVALID_PHONE_NUMBER" ->
        "Please enter a valid phone number including country code (e.g., +91 9876543210)."
      "ERROR_INVALID_VERIFICATION_CODE" ->
        "That 6-digit OTP code didn't match. Please double-check and try again."
      "ERROR_SESSION_EXPIRED" ->
        "This verification code expired. Tap Resend OTP to get a fresh code."
      "ERROR_QUOTA_EXCEEDED" ->
        "Daily SMS verification quota reached. Please sign in with Google or try again later."
      else -> e.localizedMessage ?: "Phone verification failed (${e.errorCode})"
    }
  }
  val msg = e.localizedMessage.orEmpty()
  return if (msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
    msg.contains("auth provider is disabled", ignoreCase = true)
  ) {
    "Phone OTP sign-in is not enabled in Firebase Console yet (Authentication → Sign-in method → Phone). You can use Sign in with Google right now."
  } else {
    msg.ifBlank { "Phone verification failed. Please check your connection or use Google Sign-In." }
  }
}

fun signOutFirebase(
  credentialManager: CredentialManager,
  scope: CoroutineScope,
  onSignOutComplete: () -> Unit = {}
) {
  scope.launch {
    withContext(NonCancellable) {
      try {
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
      } catch (e: Exception) {
        Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
      } finally {
        Firebase.auth.signOut()
        onSignOutComplete()
      }
    }
  }
}
