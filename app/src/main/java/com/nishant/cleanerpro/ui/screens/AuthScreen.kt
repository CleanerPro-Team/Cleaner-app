package com.nishant.cleanerpro.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.google.firebase.auth.PhoneAuthProvider
import com.nishant.cleanerpro.data.remote.attemptAutoSignIn
import com.nishant.cleanerpro.data.remote.normalizePhoneE164
import com.nishant.cleanerpro.data.remote.onGoogleSignInClicked
import com.nishant.cleanerpro.data.remote.startPhoneOtpVerification
import com.nishant.cleanerpro.data.remote.verifyPhoneOtpCode
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.components.LocalSensoryFeedback
import com.nishant.cleanerpro.ui.components.TallyFilterChip
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens
import kotlinx.coroutines.delay

private enum class AuthMethodTab(val label: String) {
  GOOGLE("Gmail / Google"),
  PHONE_OTP("Phone OTP")
}

@Composable
fun AuthScreen(
  reduceMotion: Boolean,
  onAuthSuccess: () -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val glass = LocalGlassTokens.current
  val sensory = LocalSensoryFeedback.current
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var selectedTab by rememberSaveable { mutableStateOf(AuthMethodTab.GOOGLE) }
  var isGoogleLoading by remember { mutableStateOf(false) }
  var isAutoChecking by remember { mutableStateOf(true) }

  // Phone OTP states
  var countryCode by rememberSaveable { mutableStateOf("+91") }
  var phoneInput by rememberSaveable { mutableStateOf("") }
  var verificationId by rememberSaveable { mutableStateOf<String?>(null) }
  var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
  var otpCode by rememberSaveable { mutableStateOf("") }
  var isSendingOtp by remember { mutableStateOf(false) }
  var isVerifyingOtp by remember { mutableStateOf(false) }
  var resendSecondsRemaining by rememberSaveable { mutableIntStateOf(0) }
  var normalizedPhoneLabel by rememberSaveable { mutableStateOf("") }

  var statusMessage by remember { mutableStateOf<String?>(null) }
  var isErrorStatus by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    attemptAutoSignIn(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = {
        isAutoChecking = false
        onAuthSuccess()
      },
      onUnauthenticated = {
        isAutoChecking = false
      },
      scope = scope
    )
  }

  LaunchedEffect(resendSecondsRemaining) {
    if (resendSecondsRemaining > 0) {
      delay(1_000L)
      resendSecondsRemaining -= 1
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(horizontal = 20.dp, vertical = 18.dp),
    contentAlignment = Alignment.Center
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 520.dp)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // Hero Identity Header
      Box(
        modifier = Modifier
          .size(72.dp)
          .clip(RoundedCornerShape(22.dp))
          .background(glass.accentBlue.copy(alpha = 0.14f))
          .border(1.5.dp, glass.accentBlue.copy(alpha = 0.45f), RoundedCornerShape(22.dp)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Outlined.Shield,
          contentDescription = "Cleaner Pro Account Security",
          tint = glass.accentBlue,
          modifier = Modifier.size(34.dp)
        )
      }

      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = "CleanerPro",
          style = MaterialTheme.typography.displayMedium,
          fontWeight = FontWeight.Black,
          color = glass.textPrimary,
          textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Sign in to sync your profile, preferences, and cleanup milestones safely.",
          style = MaterialTheme.typography.bodyMedium,
          color = glass.textSecondary,
          textAlign = TextAlign.Center
        )
      }

      // Main Auth Card (24dp Squircle + Neo-Brutalist Lip)
      GlassCard(
        elevated = true,
        cornerRadius = 24.dp,
        reduceMotion = reduceMotion,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          AuthMethodTab.entries.forEach { tab ->
            TallyFilterChip(
              selected = selectedTab == tab,
              label = tab.label,
              reduceMotion = reduceMotion,
              onClick = {
                selectedTab = tab
                statusMessage = null
                isErrorStatus = false
              },
              modifier = Modifier
                .weight(1f)
                .testTag("auth_tab_${tab.name.lowercase()}")
            )
          }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (selectedTab == AuthMethodTab.GOOGLE) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(glass.accentBlue.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.Rounded.AccountCircle,
                  contentDescription = null,
                  tint = glass.accentBlue
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "One-Tap Google Sign-In",
                  style = MaterialTheme.typography.titleMedium,
                  color = glass.textPrimary
                )
                Text(
                  text = "Uses your Gmail account via Android Credential Manager.",
                  style = MaterialTheme.typography.bodySmall,
                  color = glass.textSecondary
                )
              }
            }

            if (isAutoChecking) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(
                  text = "Checking saved Google session...",
                  style = MaterialTheme.typography.bodySmall,
                  color = glass.textSecondary
                )
              }
            }

            GlassActionButton(
              text = if (isGoogleLoading) "Signing in with Google..." else "Sign in with Google",
              icon = Icons.Rounded.AccountCircle,
              enabled = !isGoogleLoading,
              reduceMotion = reduceMotion,
              onClick = {
                isGoogleLoading = true
                statusMessage = null
                isErrorStatus = false
                onGoogleSignInClicked(
                  context = context,
                  credentialManager = credentialManager,
                  onAuthSuccess = {
                    isGoogleLoading = false
                    sensory?.cleanupSuccess()
                    onAuthSuccess()
                  },
                  onAuthError = { msg ->
                    isGoogleLoading = false
                    statusMessage = msg
                    isErrorStatus = true
                    sensory?.warning()
                  },
                  scope = scope,
                  onAuthCancelled = {
                    isGoogleLoading = false
                    statusMessage = "Google sign-in dismissed. Tap the button whenever you're ready."
                    isErrorStatus = false
                  }
                )
              },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("google_sign_in_button")
            )
          }
        } else {
          // Phone Number OTP Login Flow
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(glass.accentMint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.Outlined.Sms,
                  contentDescription = null,
                  tint = glass.accentMint
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (verificationId == null) "Phone Number Sign-In" else "Enter 6-Digit OTP",
                  style = MaterialTheme.typography.titleMedium,
                  color = glass.textPrimary
                )
                Text(
                  text = if (verificationId == null) {
                    "Receive an instant SMS verification code from Firebase Auth."
                  } else {
                    "Code sent to $normalizedPhoneLabel"
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = glass.textSecondary
                )
              }
            }

            if (verificationId == null) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                OutlinedTextField(
                  value = countryCode,
                  onValueChange = { next ->
                    val filtered = next.filter { it.isDigit() || it == '+' }
                    if (filtered.length <= 5) countryCode = filtered
                  },
                  label = { Text("Code") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.width(96.dp)
                )
                OutlinedTextField(
                  value = phoneInput,
                  onValueChange = { next ->
                    if (next.length <= 18) phoneInput = next
                  },
                  label = { Text("Phone Number") },
                  placeholder = { Text("9876543210") },
                  leadingIcon = {
                    Icon(Icons.Outlined.PhoneAndroid, contentDescription = null)
                  },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("phone_number_input")
                )
              }

              GlassActionButton(
                text = if (isSendingOtp) "Sending OTP..." else "Send OTP",
                icon = Icons.Outlined.Sms,
                enabled = !isSendingOtp && phoneInput.isNotBlank(),
                reduceMotion = reduceMotion,
                onClick = {
                  val e164 = normalizePhoneE164(countryCode, phoneInput)
                  if (e164 == null) {
                    statusMessage = "Enter a valid phone number with country code (e.g., +91 9876543210)."
                    isErrorStatus = true
                    sensory?.warning()
                    return@GlassActionButton
                  }
                  isSendingOtp = true
                  statusMessage = null
                  isErrorStatus = false
                  normalizedPhoneLabel = e164
                  startPhoneOtpVerification(
                    context = context,
                    phoneE164 = e164,
                    resendToken = null,
                    scope = scope,
                    onCodeSent = { verId, token ->
                      isSendingOtp = false
                      verificationId = verId
                      resendToken = token
                      resendSecondsRemaining = 60
                      statusMessage = "6-digit SMS code sent to $e164"
                      isErrorStatus = false
                      sensory?.tap(accent = true)
                    },
                    onVerified = {
                      isSendingOtp = false
                      sensory?.cleanupSuccess()
                      onAuthSuccess()
                    },
                    onError = { errMsg ->
                      isSendingOtp = false
                      statusMessage = errMsg
                      isErrorStatus = true
                      sensory?.warning()
                    }
                  )
                },
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("send_otp_button")
              )
            } else {
              OutlinedTextField(
                value = otpCode,
                onValueChange = { next ->
                  val digits = next.filter { it.isDigit() }
                  if (digits.length <= 6) otpCode = digits
                },
                label = { Text("6-Digit OTP Code") },
                placeholder = { Text("123456") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("otp_code_input")
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                TextButton(
                  onClick = {
                    sensory?.tap()
                    verificationId = null
                    otpCode = ""
                    statusMessage = null
                  }
                ) {
                  Text("Change Number")
                }

                TextButton(
                  enabled = resendSecondsRemaining == 0 && !isSendingOtp,
                  onClick = {
                    val e164 = normalizedPhoneLabel.ifBlank { normalizePhoneE164(countryCode, phoneInput).orEmpty() }
                    if (e164.isBlank()) return@TextButton
                    isSendingOtp = true
                    startPhoneOtpVerification(
                      context = context,
                      phoneE164 = e164,
                      resendToken = resendToken,
                      scope = scope,
                      onCodeSent = { verId, token ->
                        isSendingOtp = false
                        verificationId = verId
                        resendToken = token
                        resendSecondsRemaining = 60
                        statusMessage = "New OTP sent to $e164"
                        isErrorStatus = false
                      },
                      onVerified = {
                        isSendingOtp = false
                        sensory?.cleanupSuccess()
                        onAuthSuccess()
                      },
                      onError = { errMsg ->
                        isSendingOtp = false
                        statusMessage = errMsg
                        isErrorStatus = true
                      }
                    )
                  }
                ) {
                  Text(
                    if (resendSecondsRemaining > 0) "Resend in ${resendSecondsRemaining}s"
                    else "Resend OTP"
                  )
                }
              }

              GlassActionButton(
                text = if (isVerifyingOtp) "Verifying OTP..." else "Verify & Sign In",
                icon = Icons.Rounded.VerifiedUser,
                enabled = !isVerifyingOtp && otpCode.length == 6,
                reduceMotion = reduceMotion,
                onClick = {
                  val verId = verificationId ?: return@GlassActionButton
                  isVerifyingOtp = true
                  statusMessage = null
                  isErrorStatus = false
                  verifyPhoneOtpCode(
                    verificationId = verId,
                    smsCode = otpCode,
                    scope = scope,
                    onVerified = {
                      isVerifyingOtp = false
                      sensory?.cleanupSuccess()
                      onAuthSuccess()
                    },
                    onError = { errMsg ->
                      isVerifyingOtp = false
                      statusMessage = errMsg
                      isErrorStatus = true
                      sensory?.warning()
                    }
                  )
                },
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("verify_otp_button")
              )
            }
          }
        }

        AnimatedVisibility(visible = !statusMessage.isNullOrBlank()) {
          Column {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(
                  if (isErrorStatus) glass.dangerRed.copy(alpha = 0.12f)
                  else glass.accentMint.copy(alpha = 0.12f)
                )
                .border(
                  1.25.dp,
                  if (isErrorStatus) glass.dangerRed.copy(alpha = 0.45f)
                  else glass.accentMint.copy(alpha = 0.45f),
                  RoundedCornerShape(14.dp)
                )
                .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
              Text(
                text = statusMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = if (isErrorStatus) glass.dangerRed else glass.textPrimary
              )
            }
          }
        }
      }

      // Privacy Assurance Footer
      GlassCard(
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(14.dp),
        reduceMotion = reduceMotion,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Box(
            modifier = Modifier
              .size(34.dp)
              .clip(CircleShape)
              .background(glass.accentMint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Outlined.Lock,
              contentDescription = null,
              tint = glass.accentMint,
              modifier = Modifier.size(18.dp)
            )
          }
          Text(
            text = "Only your profile settings and cleanup milestone totals sync to your private Firebase account. Your personal files remain 100% on your phone.",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
        }
      }
    }
  }
}
