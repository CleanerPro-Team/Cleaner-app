package com.nishant.cleanerpro.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderDelete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.data.local.AppThemeMode
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.CleanerUiState
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens

@Composable
fun SettingsScreen(
  state: CleanerUiState,
  isExpandedWidth: Boolean,
  onSetProfileName: (String) -> Unit,
  onSetThemeMode: (AppThemeMode) -> Unit,
  onSetHapticsEnabled: (Boolean) -> Unit,
  onSetReduceMotion: (Boolean) -> Unit,
  onToggleReminders: (Boolean) -> Unit,
  onSetReminderIntervalDays: (Int) -> Unit,
  onSendTestNotification: () -> Unit,
  onSetScreenshotAgeDays: (Int) -> Unit,
  onToggleIncludeEmptyDirs: (Boolean) -> Unit,
  onAddSafFolder: () -> Unit,
  onRemoveSafFolder: (String) -> Unit,
  onRequestStorageAccess: () -> Unit,
  onRequestUsageAccess: () -> Unit,
  onRequestNotificationPermission: () -> Unit,
  onClearLocalHistory: () -> Unit,
  onReopenOnboarding: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val haptics = state.settings.hapticsEnabled
  val reduceMotion = state.settings.reduceMotion

  var showEditNameDialog by remember { mutableStateOf(false) }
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
          text = "Customize theme, profile, cleaning alerts & privacy",
          style = MaterialTheme.typography.bodyMedium,
          color = glass.textSecondary
        )
      }

      // Profile Customization
      item {
        GlassCard(
          elevated = true,
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          onClick = { showEditNameDialog = true },
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Icon(Icons.Outlined.Person, contentDescription = null, tint = glass.accentBlue)
              Column {
                Text(
                  text = "Profile Name",
                  style = MaterialTheme.typography.bodySmall,
                  color = glass.textSecondary
                )
                Text(
                  text = state.settings.profileName,
                  style = MaterialTheme.typography.titleMedium,
                  color = glass.textPrimary
                )
              }
            }
            Icon(Icons.Outlined.Edit, contentDescription = "Edit profile name", tint = glass.accentBlue)
          }
        }
      }

      // Appearance & Motion
      item {
        GlassCard(
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Palette, contentDescription = null, tint = glass.accentLavender)
            Text(text = "Appearance & Feel", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
          }
          Spacer(modifier = Modifier.height(10.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AppThemeMode.entries) { mode ->
              FilterChip(
                selected = state.settings.themeMode == mode,
                onClick = { onSetThemeMode(mode) },
                label = { Text(mode.label) },
                modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
              )
            }
          }
          Spacer(modifier = Modifier.height(10.dp))
          SettingSwitchRow(
            label = "Gentle touch vibrations (Haptics)",
            checked = state.settings.hapticsEnabled,
            onCheckedChange = onSetHapticsEnabled
          )
          SettingSwitchRow(
            label = "Reduce animations (Battery & Motion saver)",
            checked = state.settings.reduceMotion,
            onCheckedChange = onSetReduceMotion
          )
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
            text = "Receive timely local notifications showing your real free space so clutter never piles up.",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
          Spacer(modifier = Modifier.height(8.dp))
          SettingSwitchRow(
            label = "Enable scheduled reminders",
            checked = state.settings.remindersEnabled,
            onCheckedChange = { wantEnable ->
              if (wantEnable && state.permissions.isNotificationPermissionRequired && !state.permissions.isNotificationPermissionGranted) {
                onRequestNotificationPermission()
              }
              onToggleReminders(wantEnable)
            }
          )
          if (state.settings.remindersEnabled) {
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(listOf(1 to "Daily", 3 to "Every 3 days", 7 to "Weekly")) { (days, label) ->
                FilterChip(
                  selected = state.settings.reminderIntervalDays == days,
                  onClick = { onSetReminderIntervalDays(days) },
                  label = { Text(label) }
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
        GlassCard(
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(text = "Scan Rules", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "Flag screenshots older than (${state.settings.screenshotAgeDays} days)",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
          Spacer(modifier = Modifier.height(6.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(7, 14, 30, 60)) { days ->
              FilterChip(
                selected = state.settings.screenshotAgeDays == days,
                onClick = { onSetScreenshotAgeDays(days) },
                label = { Text("$days days") }
              )
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
          SettingSwitchRow(
            label = "Find empty shared folders",
            checked = state.settings.includeEmptyDirs,
            onCheckedChange = onToggleIncludeEmptyDirs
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
            onClick = onRequestStorageAccess
          )
          PermissionActionLine(
            title = "App Size Access",
            status = if (state.permissions.isUsageAccessGranted) "Allowed" else "Tap to allow",
            granted = state.permissions.isUsageAccessGranted,
            onClick = onRequestUsageAccess
          )
          if (state.permissions.isNotificationPermissionRequired) {
            PermissionActionLine(
              title = "Notifications",
              status = if (state.permissions.isNotificationPermissionGranted) "Allowed" else "Tap to allow",
              granted = state.permissions.isNotificationPermissionGranted,
              onClick = onRequestNotificationPermission
            )
          }

          Spacer(modifier = Modifier.height(10.dp))
          GlassActionButton(
            text = "Add Extra Folder",
            icon = Icons.Outlined.CreateNewFolder,
            isPrimary = false,
            hapticsEnabled = haptics,
            reduceMotion = reduceMotion,
            onClick = onAddSafFolder,
            modifier = Modifier.fillMaxWidth().testTag("add_saf_folder_button")
          )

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
                IconButton(onClick = { onRemoveSafFolder(grant.treeUri) }) {
                  Icon(Icons.Outlined.FolderDelete, contentDescription = "Remove folder", tint = glass.textSecondary)
                }
              }
            }
          }
        }
      }

      // Privacy & History
      item {
        GlassCard(
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = glass.accentMint)
            Text(text = "Privacy & History", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Cleaner Pro works 100% offline on your phone. Nothing leaves your device. Space freed so far: ${FormatUtils.formatBytes(state.cleanupHistory.sumOf { it.reclaimedExpectedBytes })}.",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
          Spacer(modifier = Modifier.height(12.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassActionButton(
              text = "Welcome Guide",
              isPrimary = false,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              onClick = onReopenOnboarding,
              modifier = Modifier.weight(1f)
            )
            GlassActionButton(
              text = "Clear History",
              icon = Icons.Outlined.DeleteSweep,
              isPrimary = false,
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

  if (showEditNameDialog) {
    var draftName by remember(state.settings.profileName) { mutableStateOf(state.settings.profileName) }
    AlertDialog(
      onDismissRequest = { showEditNameDialog = false },
      containerColor = glass.surfaceWhite,
      title = { Text("Profile Name") },
      text = {
        OutlinedTextField(
          value = draftName,
          onValueChange = { if (it.length <= 28) draftName = it },
          label = { Text("Device or your name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onSetProfileName(draftName)
            showEditNameDialog = false
          }
        ) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { showEditNameDialog = false }) { Text("Cancel") }
      }
    )
  }

  if (confirmClearHistory) {
    AlertDialog(
      onDismissRequest = { confirmClearHistory = false },
      containerColor = glass.surfaceWhite,
      title = { Text("Clear Scan History?") },
      text = {
        Text("This only clears Cleaner Pro's saved scan list and cleanup stats. Your actual files remain untouched.")
      },
      confirmButton = {
        TextButton(
          onClick = {
            confirmClearHistory = false
            onClearLocalHistory()
          }
        ) { Text("Clear") }
      },
      dismissButton = {
        TextButton(onClick = { confirmClearHistory = false }) { Text("Cancel") }
      }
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
