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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FolderDelete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.CleanerUiState
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens

private enum class RationaleTopic {
  ALL_FILES,
  LEGACY_STORAGE,
  USAGE_ACCESS
}

@Composable
fun AccessAnalyticsScreen(
  state: CleanerUiState,
  isExpandedWidth: Boolean,
  onAddSafFolder: () -> Unit,
  onRemoveSafFolder: (String) -> Unit,
  onRequestAllFilesAccess: () -> Unit,
  onRequestLegacyStorage: () -> Unit,
  onRequestUsageAccess: () -> Unit,
  onOpenAppSettings: () -> Unit,
  onToggleIncludeEmptyDirs: (Boolean) -> Unit,
  onClearLocalHistory: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  var activeRationale by remember { mutableStateOf<RationaleTopic?>(null) }
  var confirmClearHistory by remember { mutableStateOf(false) }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .widthIn(max = if (isExpandedWidth) 1040.dp else 640.dp)
        .fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      item {
        Text(
          text = "Permissions & Analytics",
          style = MaterialTheme.typography.headlineMedium
        )
        Text(
          text = "Least-privilege access controls, coverage honesty & offline privacy",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      // SAF Folder Grants (Zero Dangerous Permissions)
      item {
        GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              Text(
                text = "Storage Access Framework (SAF)",
                style = MaterialTheme.typography.titleMedium
              )
              Text(
                text = "Grant persistent access to Downloads, Documents, or SD cards without broad storage permissions.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            GlassActionButton(
              text = "Add Folder",
              icon = Icons.Outlined.CreateNewFolder,
              onClick = onAddSafFolder,
              modifier = Modifier.testTag("add_saf_folder_button")
            )
          }

          if (state.permissions.grantedSafTrees.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            state.permissions.grantedSafTrees.forEach { grant ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(text = grant.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                  Text(
                    text = "Granted ${FormatUtils.formatShortDate(grant.grantedAtMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                IconButton(onClick = { onRemoveSafFolder(grant.treeUri) }) {
                  Icon(Icons.Outlined.FolderDelete, contentDescription = "Revoke SAF folder")
                }
              }
            }
          }
        }
      }

      // All Files / Legacy Storage Access Card
      item {
        val granted = if (state.permissions.isAllFilesAccessSupported) {
          state.permissions.isAllFilesAccessGranted
        } else {
          state.permissions.isLegacyStorageGranted
        }
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              Text(
                text = if (state.permissions.isAllFilesAccessSupported) {
                  "Shared Storage Access (All Files)"
                } else {
                  "Shared Storage Permission (API ${state.permissions.androidVersion})"
                },
                style = MaterialTheme.typography.titleMedium
              )
              Text(
                text = if (granted) {
                  "Granted • Inspects eligible shared directories; private Android/data & system partitions remain protected by Android."
                } else {
                  "Not granted • Optional for deep shared-folder scanning (Downloads, APKs, temp artifacts)."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) glass.safeTeal else MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            GlassActionButton(
              text = if (granted) "Settings" else "Review",
              isPrimary = !granted,
              onClick = {
                if (granted) {
                  onOpenAppSettings()
                } else {
                  activeRationale = if (state.permissions.isAllFilesAccessSupported) {
                    RationaleTopic.ALL_FILES
                  } else {
                    RationaleTopic.LEGACY_STORAGE
                  }
                }
              },
              modifier = Modifier.testTag("storage_permission_button")
            )
          }
        }
      }

      // Usage Access Card
      item {
        val granted = state.permissions.isUsageAccessGranted
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              Text(
                text = "App Usage Access (StorageStatsManager)",
                style = MaterialTheme.typography.titleMedium
              )
              Text(
                text = if (granted) {
                  "Granted • App Analyzer displays real APK, Data, and Cache bytes."
                } else {
                  "Not granted • Required by Android to query per-app APK, Data, and Cache breakdown."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) glass.safeTeal else MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            GlassActionButton(
              text = if (granted) "Settings" else "Review",
              isPrimary = !granted,
              onClick = {
                if (granted) onRequestUsageAccess() else activeRationale = RationaleTopic.USAGE_ACCESS
              },
              modifier = Modifier.testTag("usage_permission_button")
            )
          }
        }
      }

      // Transparent Analytics Summary
      item {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Analytics, contentDescription = null, tint = glass.accentBlue)
            Text(text = "Storage & Scan Analytics", style = MaterialTheme.typography.titleMedium)
          }
          Spacer(modifier = Modifier.height(10.dp))
          AnalyticsRow("Hardware Total (Volume API)", FormatUtils.formatBytes(state.totalStorageBytes))
          AnalyticsRow("Hardware Used (Volume API)", FormatUtils.formatBytes(state.usedStorageBytes))
          AnalyticsRow("Hardware Free (Volume API)", FormatUtils.formatBytes(state.freeStorageBytes))
          AnalyticsRow(
            "Accessible Indexed Files",
            "${state.latestSession?.totalIndexedFiles ?: 0} items (${FormatUtils.formatBytes(state.latestSession?.totalIndexedBytes ?: 0L)})"
          )
          AnalyticsRow(
            "Safe Candidate Potential",
            FormatUtils.formatBytes(state.latestSession?.safeCandidateBytes ?: 0L)
          )
          AnalyticsRow(
            "Duplicate Wasted Bytes",
            FormatUtils.formatBytes(state.latestSession?.duplicateWastedBytes ?: 0L)
          )
          AnalyticsRow(
            "Cumulative Cleared (History)",
            FormatUtils.formatBytes(state.cleanupHistory.sumOf { it.reclaimedExpectedBytes })
          )
        }
      }

      // Scan Preferences & Privacy Controls
      item {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.PrivacyTip, contentDescription = null, tint = glass.safeTeal)
            Text(text = "Offline Privacy & Controls", style = MaterialTheme.typography.titleMedium)
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "100% offline-first: zero network permission, zero telemetry, and file contents never leave your device. Only local metadata is stored in Room.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Spacer(modifier = Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Detect empty shared folders",
              style = MaterialTheme.typography.bodyMedium
            )
            Switch(
              checked = state.settings.includeEmptyDirs,
              onCheckedChange = onToggleIncludeEmptyDirs
            )
          }
          Spacer(modifier = Modifier.height(10.dp))
          GlassActionButton(
            text = "Clear Local Scan & Cleanup History",
            icon = Icons.Outlined.DeleteSweep,
            isPrimary = false,
            onClick = { confirmClearHistory = true },
            modifier = Modifier.fillMaxWidth().testTag("clear_history_button")
          )
        }
      }

      if (state.cleanupHistory.isNotEmpty()) {
        item {
          Text(
            text = "Recent Cleanup Verification Log",
            style = MaterialTheme.typography.titleMedium
          )
        }
        items(state.cleanupHistory.take(10), key = { it.id }) { entry ->
          GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(
              text = entry.summaryDetails,
              style = MaterialTheme.typography.titleMedium
            )
            Text(
              text = "${FormatUtils.formatDateTime(entry.timestampMillis)} • Cleared ${FormatUtils.formatBytes(entry.reclaimedExpectedBytes)}",
              style = MaterialTheme.typography.bodySmall,
              color = glass.safeTeal
            )
            Text(
              text = "Free before: ${FormatUtils.formatBytes(entry.storageFreeBeforeBytes)} → after: ${FormatUtils.formatBytes(entry.storageFreeAfterBytes)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }

      item { Spacer(modifier = Modifier.height(88.dp)) }
    }
  }

  activeRationale?.let { topic ->
    PermissionRationaleDialog(
      topic = topic,
      onDismiss = { activeRationale = null },
      onProceed = {
        activeRationale = null
        when (topic) {
          RationaleTopic.ALL_FILES -> onRequestAllFilesAccess()
          RationaleTopic.LEGACY_STORAGE -> onRequestLegacyStorage()
          RationaleTopic.USAGE_ACCESS -> onRequestUsageAccess()
        }
      }
    )
  }

  if (confirmClearHistory) {
    AlertDialog(
      onDismissRequest = { confirmClearHistory = false },
      icon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
      title = { Text("Clear Local History?") },
      text = {
        Text("Removes the cached Room scan index and cleanup verification history. No files on storage are touched.")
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
private fun AnalyticsRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurface
    )
  }
}

@Composable
private fun PermissionRationaleDialog(
  topic: RationaleTopic,
  onDismiss: () -> Unit,
  onProceed: () -> Unit
) {
  val (title, body) = when (topic) {
    RationaleTopic.ALL_FILES -> "All Files Access Explanation" to
      "Purpose: Inspect shared folders (Downloads, Documents, APKs, temp files) beyond MediaStore.\n\nLimitations: Android still protects private app data (Android/data) and system partitions without root.\n\nRevocation: You can revoke this anytime in System Settings → Special app access → All files access."
    RationaleTopic.LEGACY_STORAGE -> "Shared Storage Permission" to
      "Purpose: Scan shared directories and safely remove user-approved items on Android 10 and earlier.\n\nRevocation: Revoke anytime in App Info → Permissions."
    RationaleTopic.USAGE_ACCESS -> "Usage Access Explanation" to
      "Purpose: Allows Android StorageStatsManager to read real per-app APK, Data, and Cache sizes.\n\nLimitations: Cleaner Pro never reads app usage history or uploads data.\n\nRevocation: Revoke anytime in Settings → Usage access."
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(Icons.Outlined.Shield, contentDescription = null) },
    title = { Text(title) },
    text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
    confirmButton = {
      TextButton(onClick = onProceed) { Text("Continue") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Not Now") }
    }
  )
}
