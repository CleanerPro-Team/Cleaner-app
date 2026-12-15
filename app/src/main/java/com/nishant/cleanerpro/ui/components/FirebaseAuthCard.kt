package com.nishant.cleanerpro.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.data.remote.FirebaseAccountState
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens

@Composable
fun FirebaseAuthCard(
  account: FirebaseAccountState,
  hapticsEnabled: Boolean,
  reduceMotion: Boolean,
  onContinueWithGoogle: () -> Unit,
  onSendPhoneOtp: (phone: String, isResend: Boolean, onCodeSent: (String) -> Unit, onError: (String) -> Unit) -> Unit,
  onVerifyPhoneOtp: (verificationId: String, code: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  var phoneInput by rememberSaveable { mutableStateOf("") }
  var otpInput by rememberSaveable { mutableStateOf("") }
  var verificationId by rememberSaveable { mutableStateOf<String?>(null) }
  var authBusy by rememberSaveable { mutableStateOf(false) }
  var authFeedback by rememberSaveable { mutableStateOf<String?>(null) }

  GlassCard(
    elevated = true,
    hapticsEnabled = hapticsEnabled,
    reduceMotion = reduceMotion,
    modifier = modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = if (account.isSignedIn) Icons.Outlined.VerifiedUser else Icons.Outlined.Email,
          contentDescription = null,
          tint = if (account.isSignedIn) glass.accentMint else glass.accentBlue
        )
        Text(
          text = if (account.isSignedIn) "Verified Account" else "Gmail & Phone Verification",
          style = MaterialTheme.typography.titleMedium,
          color = glass.textPrimary
        )
      }
      if (account.isSignedIn) {
        TextButton(onClick = {
          verificationId = null
          otpInput = ""
          authFeedback = null
          onSignOut()
        }) {
          Text("Sign Out", color = glass.dangerRed)
        }
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    if (account.isSignedIn) {
      if (!account.email.isNullOrBlank()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = glass.accentMint, modifier = Modifier.size(16.dp))
          Text(
            text = "Gmail: ${account.email}",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textPrimary,
            fontWeight = FontWeight.SemiBold
          )
        }
        Spacer(modifier = Modifier.height(4.dp))
      }
      if (!account.phoneNumber.isNullOrBlank()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = glass.accentMint, modifier = Modifier.size(16.dp))
          Text(
            text = "Phone Verified: ${account.phoneNumber}",
            style = MaterialTheme.typography.bodySmall,
            color = glass.accentMint,
            fontWeight = FontWeight.SemiBold
          )
        }
        Spacer(modifier = Modifier.height(4.dp))
      }
    } else {
      Text(
        text = "Continue with Gmail or verify your phone number via OTP to sync your cleanup profile.",
        style = MaterialTheme.typography.bodySmall,
        color = glass.textSecondary
      )
      Spacer(modifier = Modifier.height(10.dp))
    }

    if (!account.isGmailLinked) {
      GlassActionButton(
        text = "Continue with Google (Gmail)",
        icon = Icons.Outlined.Email,
        isPrimary = true,
        compact = true,
        enabled = !authBusy,
        hapticsEnabled = hapticsEnabled,
        reduceMotion = reduceMotion,
        onClick = {
          authFeedback = null
          onContinueWithGoogle()
        },
        modifier = Modifier.fillMaxWidth()
      )
      Spacer(modifier = Modifier.height(10.dp))
    }

    if (!account.isPhoneVerified) {
      Text(
        text = if (account.isGmailLinked) "Link Phone Number (OTP)" else "Or Verify Phone with OTP",
        style = MaterialTheme.typography.labelLarge,
        color = glass.textPrimary
      )
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        OutlinedTextField(
          value = phoneInput,
          onValueChange = { phoneInput = it },
          placeholder = { Text("+91 9876543210") },
          leadingIcon = { Icon(Icons.Outlined.PhoneAndroid, contentDescription = null) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f)
        )
        GlassActionButton(
          text = if (verificationId == null) "Send OTP" else "Resend",
          isPrimary = false,
          compact = true,
          enabled = !authBusy && phoneInput.trim().length >= 10,
          hapticsEnabled = hapticsEnabled,
          reduceMotion = reduceMotion,
          onClick = {
            authBusy = true
            authFeedback = null
            onSendPhoneOtp(
              phoneInput,
              verificationId != null,
              { verId ->
                authBusy = false
                verificationId = verId
                authFeedback = "OTP sent! Enter the 6-digit code below."
              },
              { err ->
                authBusy = false
                authFeedback = err
              }
            )
          }
        )
      }

      if (verificationId != null) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedTextField(
            value = otpInput,
            onValueChange = { if (it.length <= 6 && it.all { ch -> ch.isDigit() }) otpInput = it },
            placeholder = { Text("6-digit OTP") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f)
          )
          GlassActionButton(
            text = "Verify",
            compact = true,
            enabled = !authBusy && otpInput.length == 6,
            hapticsEnabled = hapticsEnabled,
            reduceMotion = reduceMotion,
            onClick = {
              val verId = verificationId ?: return@GlassActionButton
              authBusy = true
              authFeedback = null
              onVerifyPhoneOtp(
                verId,
                otpInput,
                {
                  authBusy = false
                  verificationId = null
                  otpInput = ""
                  authFeedback = "Phone verified!"
                },
                { err ->
                  authBusy = false
                  authFeedback = err
                }
              )
            }
          )
        }
      }
    }

    if (!authFeedback.isNullOrBlank()) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = authFeedback!!,
        style = MaterialTheme.typography.bodySmall,
        color = if (authFeedback!!.contains("sent", true) || authFeedback!!.contains("verified", true)) {
          glass.accentMint
        } else {
          glass.warningAmber
        }
      )
    }
  }
}
