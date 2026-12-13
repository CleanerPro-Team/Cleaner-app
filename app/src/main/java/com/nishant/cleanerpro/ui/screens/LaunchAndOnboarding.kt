package com.nishant.cleanerpro.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.data.local.CleanerSettings
import com.nishant.cleanerpro.domain.model.PermissionSnapshot
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens
import kotlinx.coroutines.delay
import java.util.Calendar

data class TimeGreetingInfo(
  val greeting: String,
  val subtitle: String,
  val icon: ImageVector,
  val gradientColors: List<Color>
)

fun currentTimeGreeting(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): TimeGreetingInfo {
  return when (hour) {
    in 5..11 -> TimeGreetingInfo(
      greeting = "Good morning",
      subtitle = "Fresh start for your storage",
      icon = Icons.Outlined.WbSunny,
      gradientColors = listOf(Color(0xFF2ED47A), Color(0xFF5AC8FA), Color(0xFF0A84FF))
    )
    in 12..16 -> TimeGreetingInfo(
      greeting = "Good afternoon",
      subtitle = "Quick checkup keeps your phone fast",
      icon = Icons.Outlined.WbSunny,
      gradientColors = listOf(Color(0xFF0A84FF), Color(0xFF5AC8FA), Color(0xFF2ED47A))
    )
    in 17..20 -> TimeGreetingInfo(
      greeting = "Good evening",
      subtitle = "Wind down with a clutter-free device",
      icon = Icons.Outlined.WbTwilight,
      gradientColors = listOf(Color(0xFFA78BFA), Color(0xFFFFB27A), Color(0xFF5AC8FA))
    )
    else -> TimeGreetingInfo(
      greeting = "Good night",
      subtitle = "Quiet, calm checkup before rest",
      icon = Icons.Outlined.Bedtime,
      gradientColors = listOf(Color(0xFF5E5CE6), Color(0xFFA78BFA), Color(0xFF3898FF))
    )
  }
}

val AvatarPalette: List<Pair<Color, Color>> = listOf(
  Color(0xFF0A84FF) to Color(0xFF5AC8FA),
  Color(0xFF2ED47A) to Color(0xFF5AC8FA),
  Color(0xFFA78BFA) to Color(0xFF0A84FF),
  Color(0xFFFFB27A) to Color(0xFFFF6B8A),
  Color(0xFF5E5CE6) to Color(0xFFA78BFA),
  Color(0xFF34C759) to Color(0xFF2ED47A)
)

@Composable
fun LocalAccountAvatar(
  name: String,
  avatarId: Int,
  size: Dp = 44.dp,
  modifier: Modifier = Modifier
) {
  val pair = AvatarPalette[avatarId.coerceIn(0, AvatarPalette.lastIndex)]
  val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString()
  Box(
    modifier = modifier
      .size(size)
      .clip(CircleShape)
      .background(Brush.linearGradient(listOf(pair.first, pair.second))),
    contentAlignment = Alignment.Center
  ) {
    if (initial != null) {
      Text(
        text = initial,
        style = if (size >= 52.dp) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
        color = Color.White,
        fontWeight = FontWeight.Bold
      )
    } else {
      Icon(
        imageVector = Icons.Outlined.PersonOutline,
        contentDescription = "Account",
        tint = Color.White,
        modifier = Modifier.size(size * 0.5f)
      )
    }
  }
}

/**
 * Spotify-inspired engaging opening splash with staggered kinetic wave rings,
 * dynamic time-of-day greeting, and personalized name animation.
 */
@Composable
fun QuickLaunchSplash(
  profileName: String,
  freeStorageBytes: Long,
  totalStorageBytes: Long,
  reduceMotion: Boolean,
  onFinished: () -> Unit
) {
  val glass = LocalGlassTokens.current
  val greetingInfo = remember { currentTimeGreeting() }

  var stage by remember { mutableIntStateOf(0) }

  LaunchedEffect(Unit) {
    stage = 1
    if (reduceMotion) {
      delay(220L)
      onFinished()
      return@LaunchedEffect
    }
    delay(240L)
    stage = 2
    delay(320L)
    stage = 3
    delay(920L)
    onFinished()
  }

  val logoScale by animateFloatAsState(
    targetValue = if (stage >= 1 || reduceMotion) 1f else 0.62f,
    animationSpec = spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessMediumLow),
    label = "spotify_logo_scale"
  )

  val pulseTransition = rememberInfiniteTransition(label = "spotify_pulse")
  val ring1 by pulseTransition.animateFloat(
    initialValue = 0.85f,
    targetValue = 1.48f,
    animationSpec = infiniteRepeatable(
      animation = tween(1400, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Restart
    ),
    label = "ring1"
  )
  val ring1Alpha by pulseTransition.animateFloat(
    initialValue = 0.36f,
    targetValue = 0f,
    animationSpec = infiniteRepeatable(
      animation = tween(1400, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Restart
    ),
    label = "ring1_alpha"
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .clickable { onFinished() },
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(horizontal = 28.dp)
    ) {
      // Emblem + Spotify-style rhythmic pulse rings
      Box(
        modifier = Modifier.size(160.dp),
        contentAlignment = Alignment.Center
      ) {
        if (!reduceMotion && stage >= 1) {
          Box(
            modifier = Modifier
              .size(116.dp)
              .graphicsLayer {
                scaleX = ring1
                scaleY = ring1
                alpha = ring1Alpha
              }
              .clip(CircleShape)
              .background(
                Brush.radialGradient(
                  listOf(greetingInfo.gradientColors.first().copy(alpha = 0.45f), Color.Transparent)
                )
              )
          )
        }

        Box(
          modifier = Modifier
            .size(96.dp)
            .graphicsLayer {
              scaleX = logoScale
              scaleY = logoScale
            }
            .clip(CircleShape)
            .background(Brush.linearGradient(greetingInfo.gradientColors)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = "Cleaner Pro",
            tint = Color.White,
            modifier = Modifier.size(44.dp)
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Staggered time-of-day greeting pill
      AnimatedVisibility(
        visible = stage >= 2 || reduceMotion,
        enter = fadeIn(tween(340)) + slideInVertically(tween(380)) { it / 2 }
      ) {
        Row(
          modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(greetingInfo.gradientColors.first().copy(alpha = 0.14f))
            .padding(horizontal = 14.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(
            imageVector = greetingInfo.icon,
            contentDescription = null,
            tint = greetingInfo.gradientColors.first(),
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = greetingInfo.greeting,
            style = MaterialTheme.typography.labelLarge,
            color = greetingInfo.gradientColors.first(),
            fontWeight = FontWeight.SemiBold
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Staggered personalized name + live storage teaser
      AnimatedVisibility(
        visible = stage >= 3 || reduceMotion,
        enter = fadeIn(tween(380)) + slideInVertically(tween(420)) { it / 2 }
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          val headlineName = profileName.trim().ifBlank { "Cleaner Pro" }
          Text(
            text = headlineName,
            style = MaterialTheme.typography.displaySmall,
            color = glass.textPrimary,
            textAlign = TextAlign.Center
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = if (totalStorageBytes > 0L) {
              "${FormatUtils.formatStorageBytes(freeStorageBytes)} free of ${FormatUtils.formatStorageBytes(totalStorageBytes)}"
            } else {
              greetingInfo.subtitle
            },
            style = MaterialTheme.typography.bodyMedium,
            color = glass.textSecondary,
            textAlign = TextAlign.Center
          )
        }
      }
    }
  }
}

@Composable
fun OnboardingFlow(
  settings: CleanerSettings,
  permissions: PermissionSnapshot,
  reduceMotion: Boolean,
  onSaveLocalAccount: (name: String, deviceLabel: String, avatarId: Int, goalFreeGb: Int) -> Unit,
  onRequestStorageAccess: () -> Unit,
  onRequestMediaAccess: () -> Unit,
  onAddFolder: () -> Unit,
  onAddSdCard: () -> Unit,
  onRequestNotifications: () -> Unit,
  onRequestUsageAccess: () -> Unit,
  onFinish: () -> Unit
) {
  val glass = LocalGlassTokens.current
  var page by rememberSaveable { mutableIntStateOf(0) }

  var draftName by rememberSaveable { mutableStateOf(settings.profileName) }
  var draftDevice by rememberSaveable { mutableStateOf(settings.deviceLabel) }
  var draftAvatarId by rememberSaveable { mutableIntStateOf(settings.avatarId) }
  var draftGoalGb by rememberSaveable { mutableIntStateOf(settings.storageGoalFreeGb) }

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
          repeat(4) { idx ->
            Box(
              modifier = Modifier
                .height(6.dp)
                .size(width = if (page == idx) 24.dp else 8.dp, height = 6.dp)
                .clip(CircleShape)
                .background(if (page == idx) glass.accentBlue else glass.hairlineStrong)
            )
          }
        }
        TextButton(
          onClick = {
            if (draftName.isNotBlank()) {
              onSaveLocalAccount(draftName, draftDevice, draftAvatarId, draftGoalGb)
            }
            onFinish()
          },
          modifier = Modifier.testTag("skip_onboarding_button")
        ) {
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
          2 -> OnboardingLocalAccountPanel(
            name = draftName,
            onNameChange = { if (it.length <= 28) draftName = it },
            deviceLabel = draftDevice,
            onDeviceChange = { if (it.length <= 28) draftDevice = it },
            avatarId = draftAvatarId,
            onAvatarChange = { draftAvatarId = it },
            goalGb = draftGoalGb,
            onGoalChange = { draftGoalGb = it }
          )
          else -> OnboardingPermissionsPanel(
            permissions = permissions,
            onRequestStorageAccess = onRequestStorageAccess,
            onRequestMediaAccess = onRequestMediaAccess,
            onAddFolder = onAddFolder,
            onAddSdCard = onAddSdCard,
            onRequestNotifications = onRequestNotifications,
            onRequestUsageAccess = onRequestUsageAccess
          )
        }
      }

      Column(modifier = Modifier.fillMaxWidth()) {
        if (page < 3) {
          GlassActionButton(
            text = if (page == 2) "Save & Continue" else "Continue",
            onClick = {
              if (page == 2) {
                onSaveLocalAccount(draftName, draftDevice, draftAvatarId, draftGoalGb)
              }
              page++
            },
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
          text = "File scanning & cleaning run directly on your device. Real storage numbers only, zero tracking, and no Gmail login needed.",
          style = MaterialTheme.typography.bodyMedium,
          color = glass.textSecondary,
          textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ProofPill("On-device")
          ProofPill("No Gmail needed")
          ProofPill("Real numbers")
        }
      }
    }
  }
}

@Composable
private fun OnboardingLocalAccountPanel(
  name: String,
  onNameChange: (String) -> Unit,
  deviceLabel: String,
  onDeviceChange: (String) -> Unit,
  avatarId: Int,
  onAvatarChange: (Int) -> Unit,
  goalGb: Int,
  onGoalChange: (Int) -> Unit
) {
  val glass = LocalGlassTokens.current
  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.Center
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      LocalAccountAvatar(name = name, avatarId = avatarId, size = 58.dp)
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Set Up Your Account",
          style = MaterialTheme.typography.headlineSmall,
          color = glass.textPrimary
        )
        Text(
          text = "Saved locally on this phone — no Gmail or password required.",
          style = MaterialTheme.typography.bodySmall,
          color = glass.accentMint,
          fontWeight = FontWeight.SemiBold
        )
      }
    }

    Spacer(modifier = Modifier.height(18.dp))

    OutlinedTextField(
      value = name,
      onValueChange = onNameChange,
      label = { Text("Your Name") },
      placeholder = { Text("e.g., Nishant") },
      singleLine = true,
      shape = RoundedCornerShape(18.dp),
      modifier = Modifier.fillMaxWidth().testTag("onboarding_name_input")
    )

    Spacer(modifier = Modifier.height(10.dp))

    OutlinedTextField(
      value = deviceLabel,
      onValueChange = onDeviceChange,
      label = { Text("Device Label") },
      placeholder = { Text("e.g., My Phone") },
      singleLine = true,
      shape = RoundedCornerShape(18.dp),
      modifier = Modifier.fillMaxWidth()
    )

    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = "Choose Badge Color",
      style = MaterialTheme.typography.labelLarge,
      color = glass.textPrimary
    )
    Spacer(modifier = Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      AvatarPalette.forEachIndexed { idx, pair ->
        val selected = idx == avatarId
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(pair.first, pair.second)))
            .then(
              if (selected) Modifier.border(3.dp, glass.textPrimary, CircleShape)
              else Modifier
            )
            .clickable { onAvatarChange(idx) }
        )
      }
    }

    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = "Free Space Goal (${goalGb} GB)",
      style = MaterialTheme.typography.labelLarge,
      color = glass.textPrimary
    )
    Spacer(modifier = Modifier.height(6.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(listOf(5, 10, 15, 20)) { gb ->
        FilterChip(
          selected = goalGb == gb,
          onClick = { onGoalChange(gb) },
          label = { Text("$gb GB free") }
        )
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
  onRequestMediaAccess: () -> Unit,
  onAddFolder: () -> Unit,
  onAddSdCard: () -> Unit,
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
      text = "Storage & Safety Setup",
      style = MaterialTheme.typography.headlineMedium,
      color = glass.textPrimary
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = "Enable Deep Storage Access in Android Settings so Cleaner Pro scans internal folders automatically—without the Android folder picker restriction.",
      style = MaterialTheme.typography.bodyMedium,
      color = glass.textSecondary
    )
    Spacer(modifier = Modifier.height(14.dp))

    PermissionQuickRow(
      title = "Deep Storage Access (Recommended)",
      subtitle = if (storageGranted) {
        "Granted — full internal & Downloads scanning enabled"
      } else {
        "Allows scanning Downloads, WhatsApp, APKs & hidden cache directly"
      },
      granted = storageGranted,
      icon = Icons.Outlined.FolderOpen,
      onClick = onRequestStorageAccess
    )
    Spacer(modifier = Modifier.height(10.dp))

    if (!storageGranted) {
      PermissionQuickRow(
        title = "Photos, Videos & Audio Access",
        subtitle = if (permissions.isMediaReadGranted) {
          "Media Library granted"
        } else {
          "Alternative access to Photos, Videos, Screen Recordings & Audio"
        },
        granted = permissions.isMediaReadGranted,
        icon = Icons.Outlined.FolderOpen,
        onClick = onRequestMediaAccess
      )
      Spacer(modifier = Modifier.height(10.dp))
    }

    PermissionQuickRow(
      title = "Add Subfolder or SD Card",
      subtitle = if (permissions.grantedSafTrees.isEmpty()) {
        "Optional: pick Documents or SD Card (Android blocks Internal Root / Android/data)"
      } else {
        "${permissions.grantedSafTrees.size} folder(s) ready"
      },
      granted = permissions.grantedSafTrees.isNotEmpty(),
      icon = Icons.Outlined.CreateNewFolder,
      onClick = onAddFolder
    )
    Spacer(modifier = Modifier.height(8.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.End
    ) {
      TextButton(onClick = onAddSdCard) {
        Text("Pick Removable SD Card", color = glass.accentBlue)
      }
    }

    if (permissions.isNotificationPermissionRequired) {
      PermissionQuickRow(
        title = "Cleanup & Battery Alerts",
        subtitle = "Get timely storage checkup alerts when space runs low",
        granted = permissions.isNotificationPermissionGranted,
        icon = Icons.Outlined.NotificationsActive,
        onClick = onRequestNotifications
      )
      Spacer(modifier = Modifier.height(10.dp))
    }

    PermissionQuickRow(
      title = "App Size & Screen-On Access",
      subtitle = "See exact APK/Data/Cache sizes and real daily screen-on time",
      granted = permissions.isUsageAccessGranted,
      icon = Icons.Outlined.QueryStats,
      onClick = onRequestUsageAccess
    )

    if (permissions.accessibleLocations.isNotEmpty()) {
      Spacer(modifier = Modifier.height(12.dp))
      GlassCard(
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Text(
          text = "Currently Accessible Storage",
          style = MaterialTheme.typography.labelLarge,
          color = glass.accentMint
        )
        Spacer(modifier = Modifier.height(4.dp))
        permissions.accessibleLocations.forEach { loc ->
          Text(
            text = "• $loc",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
        }
      }
    }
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
