package com.nishant.cleanerpro.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.domain.model.PermissionSnapshot
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens
import kotlinx.coroutines.delay

@Composable
fun QuickLaunchSplash(
  reduceMotion: Boolean,
  onFinished: () -> Unit
) {
  val glass = LocalGlassTokens.current
  var visible by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    visible = true
    delay(if (reduceMotion) 180L else 850L)
    onFinished()
  }

  val scale by animateFloatAsState(
    targetValue = if (visible || reduceMotion) 1f else 0.86f,
    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessLow),
    label = "launch_logo_scale"
  )
  val alpha by animateFloatAsState(
    targetValue = if (visible || reduceMotion) 1f else 0f,
    animationSpec = tween(if (reduceMotion) 0 else 420),
    label = "launch_logo_alpha"
  )

  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
      }
    ) {
      Box(
        modifier = Modifier
          .size(88.dp)
          .clip(CircleShape)
          .background(
            Brush.linearGradient(listOf(glass.accentMint, glass.accentSky, glass.accentLavender))
          ),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Rounded.AutoAwesome,
          contentDescription = "Cleaner Pro",
          tint = Color.White,
          modifier = Modifier.size(40.dp)
        )
      }
      Spacer(modifier = Modifier.height(18.dp))
      Text(
        text = "Cleaner Pro",
        style = MaterialTheme.typography.headlineMedium,
        color = glass.textPrimary
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Clean space. Clear mind.",
        style = MaterialTheme.typography.bodyMedium,
        color = glass.textSecondary
      )
    }
  }
}

@Composable
fun OnboardingFlow(
  permissions: PermissionSnapshot,
  reduceMotion: Boolean,
  onRequestStorageAccess: () -> Unit,
  onAddFolder: () -> Unit,
  onRequestNotifications: () -> Unit,
  onRequestUsageAccess: () -> Unit,
  onFinish: () -> Unit
) {
  val glass = LocalGlassTokens.current
  var page by remember { mutableIntStateOf(0) }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 20.dp, vertical = 20.dp),
    contentAlignment = Alignment.Center
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 560.dp)
        .fillMaxSize(),
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          repeat(3) { idx ->
            Box(
              modifier = Modifier
                .height(6.dp)
                .size(width = if (page == idx) 24.dp else 8.dp, height = 6.dp)
                .clip(CircleShape)
                .background(if (page == idx) glass.accentBlue else glass.hairlineStrong)
            )
          }
        }
        TextButton(onClick = onFinish, modifier = Modifier.testTag("skip_onboarding_button")) {
          Text("Skip")
        }
      }

      AnimatedContent(
        targetState = page,
        transitionSpec = {
          fadeIn(tween(if (reduceMotion) 0 else 280)) togetherWith
            fadeOut(tween(if (reduceMotion) 0 else 180))
        },
        label = "onboarding_pages",
        modifier = Modifier.weight(1f)
      ) { step ->
        when (step) {
          0 -> OnboardingWelcomePanel()
          1 -> OnboardingPrivacyPanel()
          else -> OnboardingPermissionsPanel(
            permissions = permissions,
            onRequestStorageAccess = onRequestStorageAccess,
            onAddFolder = onAddFolder,
            onRequestNotifications = onRequestNotifications,
            onRequestUsageAccess = onRequestUsageAccess
          )
        }
      }

      Column(modifier = Modifier.fillMaxWidth()) {
        if (page < 2) {
          GlassActionButton(
            text = "Continue",
            onClick = { page++ },
            modifier = Modifier.fillMaxWidth().testTag("onboarding_continue_button")
          )
        } else {
          GlassActionButton(
            text = "Start Cleaning",
            onClick = onFinish,
            modifier = Modifier.fillMaxWidth().testTag("onboarding_finish_button")
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
      }
    }
  }
}

@Composable
private fun OnboardingWelcomePanel() {
  val glass = LocalGlassTokens.current
  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Box(
      modifier = Modifier
        .size(120.dp)
        .clip(CircleShape)
        .background(
          Brush.linearGradient(
            listOf(glass.accentMint.copy(alpha = 0.28f), glass.accentSky.copy(alpha = 0.28f), glass.accentLavender.copy(alpha = 0.28f))
          )
        ),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Rounded.AutoAwesome,
        contentDescription = null,
        tint = glass.accentBlue,
        modifier = Modifier.size(54.dp)
      )
    }
    Spacer(modifier = Modifier.height(28.dp))
    Text(
      text = "Make room for\nwhat matters.",
      style = MaterialTheme.typography.headlineMedium,
      color = glass.textPrimary,
      textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(12.dp))
    Text(
      text = "Find hidden temp cache, blank files, old screenshots, duplicates, and large files in a few calm taps.",
      style = MaterialTheme.typography.bodyLarge,
      color = glass.textSecondary,
      textAlign = TextAlign.Center
    )
  }
}

@Composable
private fun OnboardingPrivacyPanel() {
  val glass = LocalGlassTokens.current
  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    GlassCard(elevated = true, cornerRadius = 32.dp) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Box(
          modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(glass.accentMint.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = glass.accentMint,
            modifier = Modifier.size(34.dp)
          )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
          text = "Your files stay yours.",
          style = MaterialTheme.typography.headlineSmall,
          color = glass.textPrimary,
          textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "Everything runs offline on your device. Real storage numbers only, zero tracking, and you review every file before deleting.",
          style = MaterialTheme.typography.bodyMedium,
          color = glass.textSecondary,
          textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ProofPill("On-device")
          ProofPill("No ads")
          ProofPill("Real numbers")
        }
      }
    }
  }
}

@Composable
private fun ProofPill(text: String) {
  val glass = LocalGlassTokens.current
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(50))
      .background(glass.surfaceSoft)
      .padding(horizontal = 12.dp, vertical = 6.dp)
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      color = glass.textPrimary,
      fontWeight = FontWeight.SemiBold
    )
  }
}

@Composable
private fun OnboardingPermissionsPanel(
  permissions: PermissionSnapshot,
  onRequestStorageAccess: () -> Unit,
  onAddFolder: () -> Unit,
  onRequestNotifications: () -> Unit,
  onRequestUsageAccess: () -> Unit
) {
  val glass = LocalGlassTokens.current
  val storageGranted = if (permissions.isAllFilesAccessSupported) {
    permissions.isAllFilesAccessGranted
  } else {
    permissions.isLegacyStorageGranted
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.Center
  ) {
    Text(
      text = "Quick Permissions Setup",
      style = MaterialTheme.typography.headlineMedium,
      color = glass.textPrimary
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = "Allow the access you want so Cleaner Pro can scan deeper and show real numbers right away.",
      style = MaterialTheme.typography.bodyMedium,
      color = glass.textSecondary
    )
    Spacer(modifier = Modifier.height(16.dp))

    PermissionQuickRow(
      title = "Deep Storage Access",
      subtitle = "Find hidden cache, old APKs, blank files & Downloads",
      granted = storageGranted,
      icon = Icons.Outlined.FolderOpen,
      onClick = onRequestStorageAccess
    )
    Spacer(modifier = Modifier.height(10.dp))

    PermissionQuickRow(
      title = "Pick Specific Folder",
      subtitle = if (permissions.grantedSafTrees.isEmpty()) "Optional folder access without full storage access" else "${permissions.grantedSafTrees.size} folder(s) ready",
      granted = permissions.grantedSafTrees.isNotEmpty(),
      icon = Icons.Outlined.CreateNewFolder,
      onClick = onAddFolder
    )
    Spacer(modifier = Modifier.height(10.dp))

    if (permissions.isNotificationPermissionRequired) {
      PermissionQuickRow(
        title = "Cleanup Reminders",
        subtitle = "Get gentle storage checkup alerts when space runs low",
        granted = permissions.isNotificationPermissionGranted,
        icon = Icons.Outlined.NotificationsActive,
        onClick = onRequestNotifications
      )
      Spacer(modifier = Modifier.height(10.dp))
    }

    PermissionQuickRow(
      title = "App Size Breakdown",
      subtitle = "See exact APK, Data & Cache size for each installed app",
      granted = permissions.isUsageAccessGranted,
      icon = Icons.Outlined.QueryStats,
      onClick = onRequestUsageAccess
    )
  }
}

@Composable
private fun PermissionQuickRow(
  title: String,
  subtitle: String,
  granted: Boolean,
  icon: ImageVector,
  onClick: () -> Unit
) {
  val glass = LocalGlassTokens.current
  GlassCard(
    onClick = onClick,
    contentPadding = PaddingValues(14.dp),
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier
          .size(42.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(if (granted) glass.accentMint.copy(alpha = 0.16f) else glass.accentBlue.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (granted) glass.accentMint else glass.accentBlue
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
      }
      if (granted) {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = "Allowed",
          tint = glass.accentMint
        )
      } else {
        Text(
          text = "Allow",
          style = MaterialTheme.typography.labelLarge,
          color = glass.accentBlue
        )
      }
    }
  }
}
