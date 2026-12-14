package com.nishant.cleanerpro.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderDelete
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.data.local.AppThemeMode
import com.nishant.cleanerpro.data.remote.UiState
import com.nishant.cleanerpro.domain.model.GreetingStyle
import com.nishant.cleanerpro.domain.model.HapticStrength
import com.nishant.cleanerpro.domain.model.SoundTheme
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.engine.ReminderScheduleCalculator
import com.nishant.cleanerpro.ui.CleanerUiState
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.components.LocalSensoryFeedback
import com.nishant.cleanerpro.ui.components.TallyFilterChip
import com.nishant.cleanerpro.ui.components.TallySpringIconButton
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens

@Composable
fun SettingsScreen(
  state: CleanerUiState,
  isExpandedWidth: Boolean,
  onSaveLocalAccount: (name: String, deviceLabel: String, avatarId: Int, goalFreeGb: Int) -> Unit,
  onClearLocalAccount: () -> Unit,
  onSetThemeMode: (AppThemeMode) -> Unit,
  onSetHapticsEnabled: (Boolean) -> Unit,
  onSetHapticStrength: (HapticStrength) -> Unit,
  onSetSoundEffectsEnabled: (Boolean) -> Unit,
  onSetSoundTheme: (SoundTheme) -> Unit,
  onSetOpeningAnimationEnabled: (Boolean) -> Unit,
  onSetGreetingStyle: (GreetingStyle) -> Unit,
  onSetReduceMotion: (Boolean) -> Unit,
  onToggleReminders: (Boolean) -> Unit,
  onSetReminderIntervalDays: (Int) -> Unit,
  onSetReminderTime: (hour: Int, minute: Int) -> Unit,
  onSendTestNotification: () -> Unit,
  onSetLargeFileThresholdMb: (Long) -> Unit,
  onSetOldDownloadDays: (Int) -> Unit,
  onSetScreenshotAgeDays: (Int) -> Unit,
  onToggleIncludeEmptyDirs: (Boolean) -> Unit,
  onAddSafFolder: () -> Unit,
  onAddSdCard: () -> Unit,
  onRemoveSafFolder: (String) -> Unit,
  onRequestStorageAccess: () -> Unit,
  onRequestUsageAccess: () -> Unit,
  onRequestNotificationPermission: () -> Unit,
  onExportBackup: () -> Unit,
  onImportBackup: () -> Unit,
  onClearLocalHistory: () -> Unit,
  onReopenOnboarding: () -> Unit,
  onReplayOpeningAnimation: () -> Unit,
  onSyncCloudNow: () -> Unit = {},
  onSignOut: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val sensory = LocalSensoryFeedback.current
  val haptics = state.settings.hapticsEnabled
  val reduceMotion = state.settings.reduceMotion

  var showAccountDialog by remember { mutableStateOf(false) }
  var confirmClearHistory by remember { mutableStateOf(false) }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .widthIn(max = if (isExpandedWidth) 1040.dp else 620.dp)
        .fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      item {
        Text(
          text = "Settings",
          style = MaterialTheme.typography.headlineMedium,
          color = glass.textPrimary
        )
        Text(
          text = "Account, cloud sync, theme, sensory audio & haptics, and diagnostics",
          style = MaterialTheme.typography.bodyMedium,
          color = glass.textSecondary
        )
      }

      // Firebase Account & Cloud Sync Card
      item {
        val displayTitle = state.settings.profileName.ifBlank {
          state.cloudEmail?.substringBefore('@')
            ?: state.cloudPhone
            ?: "Cleaner Pro Account"
        }
        val identitySubtitle = state.cloudEmail
          ?: state.cloudPhone
          ?: state.settings.deviceLabel
        val syncBadgeText = when (val cloud = state.cloudProfileState) {
          UiState.Loading -> "Syncing with Cloud..."
          is UiState.Error -> "Cloud Offline • ${cloud.message.take(28)}"
          is UiState.Success -> "${state.authProviderLabel} • Synced"
        }
        val syncBadgeColor = when (state.cloudProfileState) {
          is UiState.Error -> glass.warningAmber
          UiState.Loading -> glass.accentBlue
          is UiState.Success -> glass.accentMint
        }
        val cloudLogsCount = (state.cloudCleanupLogsState as? UiState.Success)?.data?.size ?: 0
        val cloudReclaimedTotal = (state.cloudCleanupLogsState as? UiState.Success)
          ?.data
          ?.sumOf { it.reclaimedBytes }
          ?: 0L

        GlassCard(
          elevated = true,
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          onClick = { showAccountDialog = true },
          modifier = Modifier.fillMaxWidth().testTag("local_account_card")
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
              modifier = Modifier.weight(1f)
            ) {
              LocalAccountAvatar(
                name = displayTitle,
                avatarId = state.settings.avatarId,
                size = 52.dp
              )
              Column {
                Text(
                  text = displayTitle,
                  style = MaterialTheme.typography.titleMedium,
                  color = glass.textPrimary
                )
                Text(
                  text = "$identitySubtitle • Goal: ${state.settings.storageGoalFreeGb} GB free",
                  style = MaterialTheme.typography.bodySmall,
                  color = glass.textSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(10.dp))
                      .background(syncBadgeColor.copy(alpha = 0.14f))
                      .padding(horizontal = 8.dp, vertical = 3.dp)
                  ) {
                    Text(
                      text = syncBadgeText,
                      style = MaterialTheme.typography.labelSmall,
                      color = syncBadgeColor,
                      fontWeight = FontWeight.SemiBold
                    )
                  }
                  if (cloudLogsCount > 0) {
                    Text(
                      text = "$cloudLogsCount synced • ${FormatUtils.formatBytes(cloudReclaimedTotal)}",
                      style = MaterialTheme.typography.labelSmall,
                      color = glass.textTertiary
                    )
                  }
                }
              }
            }
            Icon(Icons.Outlined.Edit, contentDescription = "Edit account profile", tint = glass.accentBlue)
          }

          Spacer(modifier = Modifier.height(12.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            GlassActionButton(
              text = "Sync Now",
              icon = if (state.cloudProfileState is UiState.Success) Icons.Outlined.CloudDone else Icons.Outlined.CloudSync,
              isPrimary = false,
              compact = true,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              onClick = onSyncCloudNow,
              modifier = Modifier.weight(1f).testTag("sync_cloud_button")
            )
            GlassActionButton(
              text = "Sign Out",
              icon = Icons.AutoMirrored.Outlined.Logout,
              isDestructive = true,
              compact = true,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              onClick = onSignOut,
              modifier = Modifier.weight(1f).testTag("sign_out_button")
            )
          }
        }
      }

      // Appearance & Opening Animation
      item {
        GlassCard(
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Palette, contentDescription = null, tint = glass.accentLavender)
            Text(text = "Appearance & Intro", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
          }
          Spacer(modifier = Modifier.height(10.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AppThemeMode.entries) { mode ->
              TallyFilterChip(
                selected = state.settings.themeMode == mode,
                label = mode.label,
                reduceMotion = reduceMotion,
                onClick = { onSetThemeMode(mode) },
                modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
              )
            }
          }

          Spacer(modifier = Modifier.height(12.dp))
          SettingSwitchRow(
            label = "Play full mascot story before Hero card (always shown on launch)",
            checked = state.settings.openingAnimationEnabled,
            onCheckedChange = { checked ->
              sensory?.toggle(checked)
              onSetOpeningAnimationEnabled(checked)
            }
          )

          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Greeting & Message Style",
            style = MaterialTheme.typography.labelMedium,
            color = glass.textSecondary
          )
          Spacer(modifier = Modifier.height(6.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(GreetingStyle.entries) { style ->
              TallyFilterChip(
                selected = state.settings.greetingStyle == style,
                label = style.label,
                reduceMotion = reduceMotion,
                onClick = { onSetGreetingStyle(style) }
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            GlassActionButton(
              text = "Replay Opening Intro",
              icon = Icons.Outlined.AutoAwesome,
              isPrimary = false,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              onClick = onReplayOpeningAnimation,
              modifier = Modifier.weight(1f).testTag("replay_opening_intro_button")
            )
          }

          Spacer(modifier = Modifier.height(8.dp))
          SettingSwitchRow(
            label = "Reduce animations (Battery & Motion saver)",
            checked = state.settings.reduceMotion,
            onCheckedChange = { checked ->
              sensory?.toggle(checked)
              onSetReduceMotion(checked)
            }
          )
        }
      }

      // Sensory Audio & Gentle Touch Haptics
      item {
        GlassCard(
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.GraphicEq, contentDescription = null, tint = glass.accentSky)
            Text(text = "Sound & Touch Haptics", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
          }
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "Tactile click vibrations across every button, tab & tile, paired with synthesized UI sound effects.",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
          Spacer(modifier = Modifier.height(8.dp))

          SettingSwitchRow(
            label = "Gentle touch vibrations on every click",
            checked = state.settings.hapticsEnabled,
            onCheckedChange = { checked ->
              sensory?.toggle(checked)
              onSetHapticsEnabled(checked)
            }
          )
          if (state.settings.hapticsEnabled) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Vibration Strength",
              style = MaterialTheme.typography.labelMedium,
              color = glass.textSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(HapticStrength.entries) { strength ->
                TallyFilterChip(
                  selected = state.settings.hapticStrength == strength,
                  label = strength.label,
                  reduceMotion = reduceMotion,
                  onClick = { onSetHapticStrength(strength) }
                )
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
          }

          SettingSwitchRow(
            label = "Dynamic UI sounds & cleanup chime",
            checked = state.settings.soundEffectsEnabled,
            onCheckedChange = { checked ->
              sensory?.toggle(checked)
              onSetSoundEffectsEnabled(checked)
            }
          )
          if (state.settings.soundEffectsEnabled) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Sound Palette (${state.settings.soundTheme.description})",
              style = MaterialTheme.typography.labelMedium,
              color = glass.textSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(SoundTheme.entries) { theme ->
                TallyFilterChip(
                  selected = state.settings.soundTheme == theme,
                  label = theme.label,
                  reduceMotion = reduceMotion,
                  onClick = { onSetSoundTheme(theme) }
                )
              }
            }
            Spacer(modifier = Modifier.height(10.dp))
            GlassActionButton(
              text = "Preview Chime & Vibration",
              isPrimary = false,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              onClick = { sensory?.cleanupSuccess() },
              modifier = Modifier.fillMaxWidth()
            )
          }
        }
      }

      // Notifications & Cleaning Schedule
      item {
        GlassCard(
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = glass.accentMint)
            Text(text = "Checkup Reminders", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Personalized storage checkup notifications synced across device restarts. Current: ${state.appHealth.notificationStatusSummary}",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
          Spacer(modifier = Modifier.height(8.dp))
          SettingSwitchRow(
            label = "Enable scheduled reminders",
            checked = state.settings.remindersEnabled,
            onCheckedChange = { wantEnable ->
              sensory?.toggle(wantEnable)
              if (wantEnable && state.permissions.isNotificationPermissionRequired && !state.permissions.isNotificationPermissionGranted) {
                onRequestNotificationPermission()
              }
              onToggleReminders(wantEnable)
            }
          )
          if (state.settings.remindersEnabled) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "Frequency", style = MaterialTheme.typography.labelMedium, color = glass.textSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(listOf(1 to "Daily", 3 to "Every 3 days", 7 to "Weekly", 14 to "Every 2 weeks")) { (days, label) ->
                TallyFilterChip(
                  selected = state.settings.reminderIntervalDays == days,
                  label = label,
                  reduceMotion = reduceMotion,
                  onClick = { onSetReminderIntervalDays(days) }
                )
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "Preferred Reminder Time", style = MaterialTheme.typography.labelMedium, color = glass.textSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            val timeSlots = remember {
              listOf(
                9 to 0,
                14 to 0,
                19 to 0,
                21 to 0
              )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(timeSlots) { (hr, min) ->
                TallyFilterChip(
                  selected = state.settings.reminderHour == hr && state.settings.reminderMinute == min,
                  label = ReminderScheduleCalculator.formatPreferredTime(hr, min),
                  reduceMotion = reduceMotion,
                  onClick = { onSetReminderTime(hr, min) }
                )
              }
            }
            Spacer(modifier = Modifier.height(10.dp))
            GlassActionButton(
              text = "Send Checkup Alert Now",
              isPrimary = false,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              onClick = {
                if (state.permissions.isNotificationPermissionRequired && !state.permissions.isNotificationPermissionGranted) {
                  onRequestNotificationPermission()
                } else {
                  onSendTestNotification()
                }
              },
              modifier = Modifier.fillMaxWidth()
            )
          }
        }
      }

      // Smart Scan Rules
      item {
        val currentLargeMb = state.settings.largeFileThresholdBytes / (1024L * 1024L)
        GlassCard(
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(text = "Scan Rules", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "Large file threshold ($currentLargeMb MB)",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
          Spacer(modifier = Modifier.height(6.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(10L, 25L, 50L, 100L, 250L)) { mb ->
              TallyFilterChip(
                selected = currentLargeMb == mb,
                label = "$mb MB",
                reduceMotion = reduceMotion,
                onClick = { onSetLargeFileThresholdMb(mb) }
              )
            }
          }
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "Flag old Downloads after (${state.settings.oldDownloadThresholdDays} days)",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
          Spacer(modifier = Modifier.height(6.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(14, 30, 60, 90)) { days ->
              TallyFilterChip(
                selected = state.settings.oldDownloadThresholdDays == days,
                label = "$days days",
                reduceMotion = reduceMotion,
                onClick = { onSetOldDownloadDays(days) }
              )
            }
          }
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "Flag screenshots older than (${state.settings.screenshotAgeDays} days)",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
          Spacer(modifier = Modifier.height(6.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(7, 14, 30, 60)) { days ->
              TallyFilterChip(
                selected = state.settings.screenshotAgeDays == days,
                label = "$days days",
                reduceMotion = reduceMotion,
                onClick = { onSetScreenshotAgeDays(days) }
              )
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
          SettingSwitchRow(
            label = "Find empty shared folders",
            checked = state.settings.includeEmptyDirs,
            onCheckedChange = { checked ->
              sensory?.toggle(checked)
              onToggleIncludeEmptyDirs(checked)
            }
          )
        }
      }

      // Permissions & Folder Access
      item {
        val storageGranted = if (state.permissions.isAllFilesAccessSupported) {
          state.permissions.isAllFilesAccessGranted
        } else {
          state.permissions.isLegacyStorageGranted
        }
        GlassCard(
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Shield, contentDescription = null, tint = glass.accentBlue)
            Text(text = "Permissions & Folders", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
          }
          Spacer(modifier = Modifier.height(10.dp))

          PermissionActionLine(
            title = "Deep Storage Access",
            status = if (storageGranted) "Allowed" else "Tap to allow",
            granted = storageGranted,
            onClick = {
              sensory?.tap()
              onRequestStorageAccess()
            }
          )
          PermissionActionLine(
            title = "App Size Access",
            status = if (state.permissions.isUsageAccessGranted) "Allowed" else "Tap to allow",
            granted = state.permissions.isUsageAccessGranted,
            onClick = {
              sensory?.tap()
              onRequestUsageAccess()
            }
          )
          if (state.permissions.isNotificationPermissionRequired) {
            PermissionActionLine(
              title = "Notifications",
              status = if (state.permissions.isNotificationPermissionGranted) "Allowed" else "Tap to allow",
              granted = state.permissions.isNotificationPermissionGranted,
              onClick = {
                sensory?.tap()
                onRequestNotificationPermission()
              }
            )
          }

          Spacer(modifier = Modifier.height(10.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassActionButton(
              text = "Add Subfolder",
              icon = Icons.Outlined.CreateNewFolder,
              isPrimary = false,
              compact = true,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              onClick = onAddSafFolder,
              modifier = Modifier.weight(1f).testTag("add_saf_folder_button")
            )
            GlassActionButton(
              text = "Pick SD Card",
              isPrimary = false,
              compact = true,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              onClick = onAddSdCard,
              modifier = Modifier.weight(1f)
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Android 11–16 blocks picking the Internal Root, Downloads, or Android/data folders. Enable Deep Storage Access above for full internal scanning.",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textTertiary
          )

          if (state.permissions.accessibleLocations.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "Accessible: ${state.permissions.accessibleLocations.joinToString(" • ")}",
              style = MaterialTheme.typography.bodySmall,
              color = glass.accentMint
            )
          }

          if (state.permissions.grantedSafTrees.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            state.permissions.grantedSafTrees.forEach { grant ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "${grant.displayName} (Added ${FormatUtils.formatShortDate(grant.grantedAtMillis)})",
                  style = MaterialTheme.typography.bodySmall,
                  color = glass.textSecondary,
                  modifier = Modifier.weight(1f)
                )
                TallySpringIconButton(
                  onClick = { onRemoveSafFolder(grant.treeUri) },
                  icon = Icons.Outlined.FolderDelete,
                  contentDescription = "Remove folder",
                  tint = glass.textSecondary,
                  reduceMotion = reduceMotion
                )
              }
            }
          }
        }
      }

      // App Health & Update Resilience Brain
      item {
        val health = state.appHealth
        GlassCard(
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = glass.accentMint)
            Text(text = "App Brain & Update Resilience", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
          }
          Spacer(modifier = Modifier.height(8.dp))
          DiagnosticLine("Settings Schema", "v${health.schemaVersion} • ${health.lastMigrationSummary}")
          DiagnosticLine("Storage Access", health.storageAccessSummary)
          DiagnosticLine("Reminders", health.notificationStatusSummary)
          DiagnosticLine(
            "Error Recovery",
            if (health.recoveredErrorCount == 0) {
              "0 issues — All engines healthy"
            } else {
              "${health.recoveredErrorCount} handled cleanly (${health.lastRecoveredError ?: "recovered"})"
            }
          )
        }
      }

      // Privacy & History & Backup
      item {
        GlassCard(
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = glass.accentMint)
            Text(text = "Privacy, Backup & History", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "File scanning & cleaning happen directly on your phone. Space freed so far: ${FormatUtils.formatBytes(state.cleanupHistory.sumOf { it.reclaimedExpectedBytes })}.",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
          Spacer(modifier = Modifier.height(12.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassActionButton(
              text = "Export Backup",
              isPrimary = false,
              compact = true,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              onClick = onExportBackup,
              modifier = Modifier.weight(1f)
            )
            GlassActionButton(
              text = "Import Backup",
              isPrimary = false,
              compact = true,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              onClick = onImportBackup,
              modifier = Modifier.weight(1f)
            )
          }
          Spacer(modifier = Modifier.height(10.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassActionButton(
              text = "Welcome Guide",
              isPrimary = false,
              compact = true,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              onClick = onReopenOnboarding,
              modifier = Modifier.weight(1f)
            )
            GlassActionButton(
              text = "Clear History",
              icon = Icons.Outlined.DeleteSweep,
              isPrimary = false,
              compact = true,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              onClick = { confirmClearHistory = true },
              modifier = Modifier.weight(1f).testTag("clear_history_button")
            )
          }
        }
      }

      item { Spacer(modifier = Modifier.height(92.dp)) }
    }
  }

  if (showAccountDialog) {
    var draftName by remember(state.settings.profileName) { mutableStateOf(state.settings.profileName) }
    var draftDevice by remember(state.settings.deviceLabel) { mutableStateOf(state.settings.deviceLabel) }
    var draftAvatar by remember(state.settings.avatarId) { mutableIntStateOf(state.settings.avatarId) }
    var draftGoal by remember(state.settings.storageGoalFreeGb) { mutableIntStateOf(state.settings.storageGoalFreeGb) }

    AlertDialog(
      onDismissRequest = { showAccountDialog = false },
      containerColor = glass.surfaceWhite,
      shape = RoundedCornerShape(24.dp),
      title = { Text("Account Profile & Cloud Sync") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Saved on this device and synced privately to your Firebase account.",
            style = MaterialTheme.typography.bodySmall,
            color = glass.accentMint
          )
          OutlinedTextField(
            value = draftName,
            onValueChange = { if (it.length <= 28) draftName = it },
            label = { Text("Your Name") },
            placeholder = { Text("e.g., Nishant") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = draftDevice,
            onValueChange = { if (it.length <= 28) draftDevice = it },
            label = { Text("Device Label") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
          )
          Text(text = "Badge Color", style = MaterialTheme.typography.labelMedium, color = glass.textSecondary)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AvatarPalette.forEachIndexed { idx, pair ->
              Box(
                modifier = Modifier
                  .size(32.dp)
                  .clip(CircleShape)
                  .background(Brush.linearGradient(listOf(pair.first, pair.second)))
                  .then(
                    if (draftAvatar == idx) Modifier.border(2.5.dp, glass.textPrimary, CircleShape)
                    else Modifier
                  )
                  .clickable {
                    sensory?.chip()
                    draftAvatar = idx
                  }
              )
            }
          }
          Text(text = "Free Space Goal (${draftGoal} GB)", style = MaterialTheme.typography.labelMedium, color = glass.textSecondary)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf(5, 10, 15, 20)) { gb ->
              TallyFilterChip(
                selected = draftGoal == gb,
                label = "${gb} GB",
                reduceMotion = reduceMotion,
                onClick = { draftGoal = gb }
              )
            }
          }
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            sensory?.tap(accent = true)
            onSaveLocalAccount(draftName, draftDevice, draftAvatar, draftGoal)
            showAccountDialog = false
          }
        ) { Text("Save") }
      },
      dismissButton = {
        Row {
          if (state.settings.isLocalAccountConfigured) {
            TextButton(
              onClick = {
                sensory?.warning()
                onClearLocalAccount()
                showAccountDialog = false
              }
            ) { Text("Reset", color = glass.dangerRed) }
          }
          TextButton(onClick = {
            sensory?.tap()
            showAccountDialog = false
          }) { Text("Cancel") }
        }
      }
    )
  }

  if (confirmClearHistory) {
    AlertDialog(
      onDismissRequest = { confirmClearHistory = false },
      containerColor = glass.surfaceWhite,
      shape = RoundedCornerShape(24.dp),
      title = { Text("Clear Scan History?") },
      text = {
        Text("This only clears Cleaner Pro's saved scan list and cleanup stats. Your actual files remain untouched.")
      },
      confirmButton = {
        TextButton(
          onClick = {
            sensory?.warning()
            confirmClearHistory = false
            onClearLocalHistory()
          }
        ) { Text("Clear") }
      },
      dismissButton = {
        TextButton(onClick = {
          sensory?.tap()
          confirmClearHistory = false
        }) { Text("Cancel") }
      }
    )
  }
}

@Composable
private fun DiagnosticLine(label: String, value: String) {
  val glass = LocalGlassTokens.current
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = glass.textSecondary
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium,
      color = glass.textPrimary,
      fontWeight = FontWeight.Medium
    )
  }
}

@Composable
private fun SettingSwitchRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit
) {
  val glass = LocalGlassTokens.current
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = glass.textPrimary,
      modifier = Modifier.weight(1f).padding(end = 12.dp)
    )
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@Composable
private fun PermissionActionLine(
  title: String,
  status: String,
  granted: Boolean,
  onClick: () -> Unit
) {
  val glass = LocalGlassTokens.current
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(text = title, style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
    TextButton(onClick = onClick) {
      Text(
        text = status,
        color = if (granted) glass.accentMint else glass.accentBlue,
        fontWeight = FontWeight.SemiBold
      )
    }
  }
}
