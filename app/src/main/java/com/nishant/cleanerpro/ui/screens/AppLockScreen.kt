package com.nishant.cleanerpro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens

@Composable
fun AppLockScreen(
  profileName: String,
  onVerifyPin: (pin: String, onResult: (Boolean) -> Unit) -> Unit
) {
  val glass = LocalGlassTokens.current
  var pin by remember { mutableStateOf("") }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .padding(24.dp),
    contentAlignment = Alignment.Center
  ) {
    GlassCard(
      elevated = true,
      cornerRadius = 24.dp,
      modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth()
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Box(
          modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(glass.accentBlue.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = "App Lock",
            tint = glass.accentBlue,
            modifier = Modifier.size(30.dp)
          )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
          text = "Cleaner Pro Locked",
          style = MaterialTheme.typography.headlineSmall,
          color = glass.textPrimary
        )
        Text(
          text = if (profileName.isNotBlank()) "Welcome back, $profileName. Enter your PIN." else "Enter your local App Lock PIN.",
          style = MaterialTheme.typography.bodySmall,
          color = glass.textSecondary,
          textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
          value = pin,
          onValueChange = { next ->
            if (next.length <= 8 && next.all { it.isDigit() }) {
              pin = next
              errorMsg = null
            }
          },
          label = { Text("PIN") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth()
        )
        if (!errorMsg.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(6.dp))
          Text(text = errorMsg!!, style = MaterialTheme.typography.bodySmall, color = glass.dangerRed)
        }
        Spacer(modifier = Modifier.height(14.dp))
        GlassActionButton(
          text = "Unlock",
          enabled = pin.length >= 4,
          onClick = {
            onVerifyPin(pin) { ok ->
              if (!ok) {
                errorMsg = "Incorrect PIN. Please try again."
                pin = ""
              }
            }
          },
          modifier = Modifier.fillMaxWidth()
        )
      }
    }
  }
}
