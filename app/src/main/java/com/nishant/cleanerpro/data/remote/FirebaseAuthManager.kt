package com.nishant.cleanerpro.data.remote

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

data class FirebaseAccountState(
  val isFirebaseReady: Boolean = false,
  val isSignedIn: Boolean = false,
  val uid: String? = null,
  val displayName: String? = null,
  val email: String? = null,
  val phoneNumber: String? = null,
  val isGmailLinked: Boolean = false,
  val isPhoneVerified: Boolean = false
)

class FirebaseAuthManager(private val context: Context) {

  private val firebaseReady: Boolean = runCatching {
    if (FirebaseApp.getApps(context).isEmpty()) {
      FirebaseApp.initializeApp(context) != null
    } else {
      true
    }
  }.getOrDefault(false)

  private val auth: FirebaseAuth? = if (firebaseReady) {
    runCatching { FirebaseAuth.getInstance() }.getOrNull()
  } else {
    null
  }

  private val firestore: FirebaseFirestore? = if (firebaseReady) {
    runCatching { FirebaseFirestore.getInstance() }.getOrNull()
  } else {
    null
  }

  private val _accountState = MutableStateFlow(snapshotFromUser(auth?.currentUser))
  val accountState: StateFlow<FirebaseAccountState> = _accountState.asStateFlow()

  private var resendToken: PhoneAuthProvider.ForceResendingToken? = null

  init {
    auth?.addAuthStateListener { firebaseAuth ->
      _accountState.value = snapshotFromUser(firebaseAuth.currentUser)
    }
  }

  private fun snapshotFromUser(user: FirebaseUser?): FirebaseAccountState {
    if (user == null) {
      return FirebaseAccountState(isFirebaseReady = firebaseReady)
    }
    val providers = user.providerData.map { it.providerId }
    val hasGmail = !user.email.isNullOrBlank() || providers.contains(GoogleAuthProvider.PROVIDER_ID)
    val hasPhone = !user.phoneNumber.isNullOrBlank() || providers.contains(PhoneAuthProvider.PROVIDER_ID)
    return FirebaseAccountState(
      isFirebaseReady = firebaseReady,
      isSignedIn = true,
      uid = user.uid,
      displayName = user.displayName,
      email = user.email,
      phoneNumber = user.phoneNumber,
      isGmailLinked = hasGmail,
      isPhoneVerified = hasPhone
    )
  }

  suspend fun signInWithGoogle(activity: Activity): Result<FirebaseAccountState> {
    val firebaseAuth = auth ?: return Result.failure(IllegalStateException("Firebase is not initialized"))
    return runCatching {
      val serverClientId = context.getString(R.string.default_web_client_id)
      val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(false)
        .setServerClientId(serverClientId)
        .setAutoSelectEnabled(false)
        .build()

      val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

      val credentialManager = CredentialManager.create(activity)
      val response = credentialManager.getCredential(activity, request)
      val custom = response.credential as? CustomCredential
        ?: error("Unsupported credential returned by Google Sign-In")
      if (custom.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        error("Unexpected Google credential type")
      }
      val googleCred = GoogleIdTokenCredential.createFrom(custom.data)
      val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)

      val current = firebaseAuth.currentUser
      val resultUser = if (current != null && current.email.isNullOrBlank()) {
        try {
          current.linkWithCredential(firebaseCred).await().user
        } catch (_: FirebaseAuthUserCollisionException) {
          firebaseAuth.signInWithCredential(firebaseCred).await().user
        }
      } else {
        firebaseAuth.signInWithCredential(firebaseCred).await().user
      }
      val updated = snapshotFromUser(resultUser)
      _accountState.value = updated
      syncUserProfileToFirestore(updated)
      updated
    }.recoverCatching { err ->
      when (err) {
        is GetCredentialCancellationException -> throw IllegalStateException("Google sign-in cancelled")
        is NoCredentialException -> throw IllegalStateException("No Google account found on this device. Add a Gmail account in Android Settings.")
        else -> throw err
      }
    }
  }

  fun sendPhoneOtp(
    activity: Activity,
    rawPhoneNumber: String,
    isResend: Boolean = false,
    onCodeSent: (verificationId: String) -> Unit,
    onAutoVerified: (FirebaseAccountState) -> Unit,
    onError: (String) -> Unit
  ) {
    val firebaseAuth = auth ?: run {
      onError("Firebase Auth is unavailable")
      return
    }
    val formatted = normalizePhoneNumber(rawPhoneNumber)
    if (formatted.length < 10 || !formatted.startsWith("+")) {
      onError("Enter phone number with country code (e.g. +919876543210)")
      return
    }

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
      override fun onVerificationCompleted(credential: PhoneAuthCredential) {
        linkOrSignInPhoneCredential(
          firebaseAuth = firebaseAuth,
          credential = credential,
          onSuccess = onAutoVerified,
          onError = onError
        )
      }

      override fun onVerificationFailed(e: FirebaseException) {
        onError(e.localizedMessage ?: "Phone verification failed")
      }

      override fun onCodeSent(
        verificationId: String,
        token: PhoneAuthProvider.ForceResendingToken
      ) {
        resendToken = token
        onCodeSent(verificationId)
      }
    }

    val builder = PhoneAuthOptions.newBuilder(firebaseAuth)
      .setPhoneNumber(formatted)
      .setTimeout(60L, TimeUnit.SECONDS)
      .setActivity(activity)
      .setCallbacks(callbacks)
    if (isResend && resendToken != null) {
      builder.setForceResendingToken(resendToken!!)
    }
    PhoneAuthProvider.verifyPhoneNumber(builder.build())
  }

  fun verifyPhoneOtp(
    verificationId: String,
    otpCode: String,
    onSuccess: (FirebaseAccountState) -> Unit,
    onError: (String) -> Unit
  ) {
    val firebaseAuth = auth ?: run {
      onError("Firebase Auth is unavailable")
      return
    }
    val cleanCode = otpCode.trim()
    if (cleanCode.length < 6) {
      onError("Enter the 6-digit OTP code")
      return
    }
    val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
    linkOrSignInPhoneCredential(firebaseAuth, credential, onSuccess, onError)
  }

  private fun linkOrSignInPhoneCredential(
    firebaseAuth: FirebaseAuth,
    credential: PhoneAuthCredential,
    onSuccess: (FirebaseAccountState) -> Unit,
    onError: (String) -> Unit
  ) {
    val current = firebaseAuth.currentUser
    val task = if (current != null && current.phoneNumber.isNullOrBlank()) {
      current.linkWithCredential(credential)
    } else {
      firebaseAuth.signInWithCredential(credential)
    }
    task.addOnSuccessListener { result ->
      val updated = snapshotFromUser(result.user)
      _accountState.value = updated
      syncUserProfileToFirestore(updated)
      onSuccess(updated)
    }.addOnFailureListener { err ->
      if (err is FirebaseAuthUserCollisionException && current != null) {
        firebaseAuth.signInWithCredential(credential)
          .addOnSuccessListener { res ->
            val updated = snapshotFromUser(res.user)
            _accountState.value = updated
            syncUserProfileToFirestore(updated)
            onSuccess(updated)
          }
          .addOnFailureListener { e2 ->
            onError(e2.localizedMessage ?: "OTP verification failed")
          }
      } else {
        onError(err.localizedMessage ?: "Invalid or expired OTP code")
      }
    }
  }

  fun syncCleanupSummary(totalCleanedBytes: Long, filesCleanedCount: Int) {
    val uid = _accountState.value.uid ?: return
    val db = firestore ?: return
    val payload = mapOf(
      "totalCleanedBytes" to totalCleanedBytes,
      "filesCleanedCount" to filesCleanedCount,
      "lastCleanupAtMillis" to System.currentTimeMillis()
    )
    db.collection("users").document(uid).set(payload, SetOptions.merge())
  }

  private fun syncUserProfileToFirestore(state: FirebaseAccountState) {
    val uid = state.uid ?: return
    val db = firestore ?: return
    val payload = mapOf(
      "uid" to uid,
      "displayName" to (state.displayName ?: ""),
      "email" to (state.email ?: ""),
      "phoneNumber" to (state.phoneNumber ?: ""),
      "isGmailLinked" to state.isGmailLinked,
      "isPhoneVerified" to state.isPhoneVerified,
      "lastSeenAtMillis" to System.currentTimeMillis()
    )
    db.collection("users").document(uid).set(payload, SetOptions.merge())
  }

  fun signOut() {
    auth?.signOut()
    _accountState.value = FirebaseAccountState(isFirebaseReady = firebaseReady)
  }

  private fun normalizePhoneNumber(raw: String): String {
    val trimmed = raw.trim().replace(" ", "").replace("-", "")
    return when {
      trimmed.startsWith("+") -> trimmed
      trimmed.length == 10 && trimmed.all { it.isDigit() } -> "+91$trimmed"
      else -> "+$trimmed"
    }
  }
}
