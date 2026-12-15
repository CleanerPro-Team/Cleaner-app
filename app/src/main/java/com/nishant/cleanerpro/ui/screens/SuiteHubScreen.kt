package com.nishant.cleanerpro.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentPasteOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.data.local.VaultItemEntity
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.InstalledAppInfo
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.CleanerUiState
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.components.LocalSensoryFeedback
import com.nishant.cleanerpro.ui.components.TallyCapsuleGauge
import com.nishant.cleanerpro.ui.components.TallyFilterChip
import com.nishant.cleanerpro.ui.components.TallySpringIconButton
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens

enum class SuiteSection(val key: String, val label: String) {
  APPS("APPS", "Apps"),
  DEVICE("DEVICE", "Device & Battery"),
  VAULT("VAULT", "Vault & Privacy"),
  AUTOMATION("AUTOMATION", "Automation")
}

@Composable
fun SuiteHubScreen(
  state: CleanerUiState,
  activeSectionKey: String,
  onSelectSectionKey: (String) -> Unit,
  isExpandedWidth: Boolean,
  onLoadApps: () -> Unit,
  onToggleSystemApps: (Boolean) -> Unit,
  onOpenAppInfo: (String) -> Unit,
  onUninstallApp: (String) -> Unit,
  onUninstallApps: (List<String>) -> Unit,
  onClearSelectedCaches: (List<InstalledAppInfo>) -> Unit,
  onDeleteTempApks: (List<IndexedFileItem>) -> Unit,
  onRequestUsageAccess: () -> Unit,
  onRefreshDeviceIntel: () -> Unit,
  onAddFileToVault: () -> Unit,
  onPreviewVaultItem: (VaultItemEntity) -> Unit,
  onRestoreVaultItem: (VaultItemEntity) -> Unit,
  onRestoreVaultItems: (List<VaultItemEntity>) -> Unit,
  onDeleteVaultItem: (VaultItemEntity) -> Unit,
  onDeleteVaultItems: (List<VaultItemEntity>) -> Unit,
  onSetAppLockPin: (String) -> Unit,
  onDisableAppLock: () -> Unit,
  onClearClipboard: () -> Unit,
  onRunAutomationNow: () -> Unit,
  onMarkAlertsRead: () -> Unit,
  onToggleBatteryFriendly: (Boolean) -> Unit,
  onToggleWeeklyReport: (Boolean) -> Unit,
  onToggleLargeFileAlert: (Boolean) -> Unit,
  onToggleDuplicateReminder: (Boolean) -> Unit,
  onToggleDownloadsMonitor: (Boolean) -> Unit,
  onExportBackup: () -> Unit,
  onImportBackup: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val sensory = LocalSensoryFeedback.current
  val section = remember(activeSectionKey) {
    SuiteSection.entries.firstOrNull { it.key == activeSectionKey } ?: SuiteSection.APPS
  }

  Column(modifier = modifier.fillMaxSize()) {
    Box(
      modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
      contentAlignment = Alignment.Center
    ) {
      LazyRow(
        modifier = Modifier.widthIn(max = if (isExpandedWidth) 1040.dp else 620.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        items(SuiteSection.entries) { item ->
          TallyFilterChip(
            selected = section == item,
            label = item.label,
            reduceMotion = state.settings.reduceMotion,
            onClick = { onSelectSectionKey(item.key) }
          )
        }
      }
    }

    when (section) {
      SuiteSection.APPS -> {
        AppsScreen(
          state = state,
          isExpandedWidth = isExpandedWidth,
          onLoadApps = onLoadApps,
          onToggleSystemApps = onToggleSystemApps,
          onOpenAppInfo = onOpenAppInfo,
          onUninstallApp = onUninstallApp,
          onUninstallApps = onUninstallApps,
          onClearSelectedCaches = onClearSelectedCaches,
          onDeleteTempApks = onDeleteTempApks,
          onRequestUsageAccess = onRequestUsageAccess,
          modifier = Modifier.weight(1f)
        )
      }
      SuiteSection.DEVICE -> {
        DeviceAndBatteryTab(
          state = state,
          isExpandedWidth = isExpandedWidth,
          onRefresh = onRefreshDeviceIntel,
          onRequestUsageAccess = onRequestUsageAccess,
          modifier = Modifier.weight(1f)
        )
      }
      SuiteSection.VAULT -> {
        VaultAndPrivacyTab(
          state = state,
          isExpandedWidth = isExpandedWidth,
          onAddFileToVault = onAddFileToVault,
          onPreviewVaultItem = onPreviewVaultItem,
          onRestoreVaultItem = onRestoreVaultItem,
          onRestoreVaultItems = onRestoreVaultItems,
          onDeleteVaultItem = onDeleteVaultItem,
          onDeleteVaultItems = onDeleteVaultItems,
          onSetAppLockPin = onSetAppLockPin,
          onDisableAppLock = onDisableAppLock,
          onClearClipboard = onClearClipboard,
          modifier = Modifier.weight(1f)
        )
      }
      SuiteSection.AUTOMATION -> {
        AutomationAndBackupTab(
          state = state,
          isExpandedWidth = isExpandedWidth,
          onRunAutomationNow = onRunAutomationNow,
          onMarkAlertsRead = onMarkAlertsRead,
          onToggleBatteryFriendly = onToggleBatteryFriendly,
          onToggleWeeklyReport = onToggleWeeklyReport,
          onToggleLargeFileAlert = onToggleLargeFileAlert,
          onToggleDuplicateReminder = onToggleDuplicateReminder,
          onToggleDownloadsMonitor = onToggleDownloadsMonitor,
          onExportBackup = onExportBackup,
          onImportBackup = onImportBackup,
          modifier = Modifier.weight(1f)
        )
      }
    }
  }
}

@Composable
private fun DeviceAndBatteryTab(
  state: CleanerUiState,
  isExpandedWidth: Boolean,
  onRefresh: () -> Unit,
  onRequestUsageAccess: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val sensory = LocalSensoryFeedback.current
  val dev = state.deviceIntelligence
  val haptics = state.settings.hapticsEnabled
  val reduceMotion = state.settings.reduceMotion

  LaunchedEffect(Unit) {
    while (true) {
      onRefresh()
      kotlinx.coroutines.delay(4_000L)
    }
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = if (isExpandedWidth) 1040.dp else 620.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Device & Battery", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
            Text("Live hardware, RAM, temperature & screen-on stats", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
          }
          TallySpringIconButton(
            onClick = onRefresh,
            icon = Icons.Outlined.Refresh,
            contentDescription = "Refresh telemetry",
            tint = glass.textPrimary,
            reduceMotion = reduceMotion
          )
        }
      }

      if (dev != null) {
        // RAM Card (Live Kernel Analytics + Historical Trend)
        item {
          val ratio = if (dev.ramTotalBytes > 0L) {
            (dev.ramUsedBytes.toFloat() / dev.ramTotalBytes.toFloat()).coerceIn(0f, 1f)
          } else {
            0f
          }
          GlassCard(elevated = true, hapticsEnabled = haptics, reduceMotion = reduceMotion, modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Memory, contentDescription = null, tint = glass.accentBlue)
                Text("Memory (RAM)", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
              }
              Text(
                text = "${dev.ramPressurePercent}% • ${dev.ramStatusLabel}",
                style = MaterialTheme.typography.labelMedium,
                color = if (dev.isLowMemory || dev.ramPressurePercent >= 85) glass.warningAmber else glass.accentMint,
                fontWeight = FontWeight.SemiBold
              )
            }
            Spacer(modifier = Modifier.height(8.dp))
            TallyCapsuleGauge(
              fraction = ratio,
              fillColor = if (dev.isLowMemory || dev.ramPressurePercent >= 85) glass.accentCoral else glass.accentBlue,
              secondaryColor = if (dev.isLowMemory || dev.ramPressurePercent >= 85) glass.warningAmber else glass.accentMint,
              height = 12.dp,
              reduceMotion = reduceMotion
            )
            Spacer(modifier = Modifier.height(10.dp))
            SpecRow("Kernel Usable RAM", FormatUtils.formatBinaryBytes(dev.ramTotalBytes))
            if (dev.ramAdvertisedTierLabel.isNotBlank()) {
              SpecRow("Physical RAM Tier", dev.ramAdvertisedTierLabel)
            }
            SpecRow("In-Use (Kernel + Apps)", FormatUtils.formatBinaryBytes(dev.ramUsedBytes))
            SpecRow("Available RAM", FormatUtils.formatBinaryBytes(dev.ramAvailBytes))
            if (dev.ramThresholdBytes > 0L) {
              SpecRow("Low-Memory Threshold", FormatUtils.formatBinaryBytes(dev.ramThresholdBytes))
            }

            val ramSamples = state.ramHistory.sortedBy { it.timestampMillis }.takeLast(18)
            if (ramSamples.size >= 2) {
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                text = "RAM Pressure History (${ramSamples.size} samples)",
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary
              )
              Spacer(modifier = Modifier.height(4.dp))
              val ramLineColor = glass.accentBlue
              Canvas(modifier = Modifier.fillMaxWidth().height(54.dp)) {
                val stepX = size.width / (ramSamples.size - 1).coerceAtLeast(1)
                val path = Path()
                ramSamples.forEachIndexed { idx, sample ->
                  val x = idx * stepX
                  val y = size.height - ((sample.pressurePercent / 100f) * size.height * 0.85f) - 4f
                  if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                  drawCircle(color = ramLineColor, radius = 3.dp.toPx(), center = Offset(x, y))
                }
                drawPath(path, color = ramLineColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
              }
            }
          }
        }

        // Battery Telemetry Card + Trend Chart
        item {
          GlassCard(hapticsEnabled = haptics, reduceMotion = reduceMotion, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Outlined.BatteryChargingFull, contentDescription = null, tint = glass.accentMint)
              Text("Battery Telemetry", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "${dev.batteryLevelPct}% • ${dev.batteryStatusLabel} (${dev.batteryPlugLabel})",
              style = MaterialTheme.typography.titleSmall,
              color = glass.textPrimary
            )
            Text(
              text = "Temp: ${dev.batteryTempCelsius}°C • Voltage: ${dev.batteryVoltageMv} mV • Health: ${dev.batteryHealthLabel} (${dev.batteryTechnology})",
              style = MaterialTheme.typography.bodySmall,
              color = glass.textSecondary
            )
            val ordered = state.batteryHistory.sortedBy { it.timestampMillis }.takeLast(14)
            if (ordered.size >= 2) {
              Spacer(modifier = Modifier.height(10.dp))
              val lineColor = glass.accentMint
              Canvas(modifier = Modifier.fillMaxWidth().height(54.dp)) {
                val stepX = size.width / (ordered.size - 1).coerceAtLeast(1)
                val path = Path()
                ordered.forEachIndexed { idx, sample ->
                  val x = idx * stepX
                  val y = size.height - ((sample.batteryPercent / 100f) * size.height * 0.85f) - 4f
                  if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                  drawCircle(color = lineColor, radius = 3.5.dp.toPx(), center = Offset(x, y))
                }
                drawPath(path, color = lineColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
              }
            }
          }
        }

        // CPU, Screen-On Time & Specs Card
        item {
          GlassCard(hapticsEnabled = haptics, reduceMotion = reduceMotion, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = glass.accentLavender)
              Text("Processor, Screen-On & Device Specs", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
            }
            Spacer(modifier = Modifier.height(8.dp))
            SpecRow("Model", dev.deviceModel)
            SpecRow("OS & Security", "${dev.androidVersionLabel} • Patch ${dev.securityPatch}")
            SpecRow("CPU / SoC", "${dev.cpuHardware} (${dev.cpuCores} cores)")
            SpecRow("ABIs", dev.cpuAbis)
            if (dev.cpuMaxFreqMhz != null || dev.cpuCurFreqMhz != null) {
              SpecRow("CPU Clock", "Current ${dev.cpuCurFreqMhz ?: "?"} MHz • Max ${dev.cpuMaxFreqMhz ?: "?"} MHz")
            }
            SpecRow("Storage Health", dev.storageHealthLabel)
            if (dev.screenOnTimeTodayMillis != null) {
              val mins = (dev.screenOnTimeTodayMillis / 60_000L).coerceAtLeast(0L)
              SpecRow("Screen-On Today", "${mins / 60}h ${mins % 60}m")
            } else {
              Spacer(modifier = Modifier.height(6.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = dev.screenOnStatsReason ?: "Usage access needed for screen-on time",
                  style = MaterialTheme.typography.bodySmall,
                  color = glass.warningAmber,
                  modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                GlassActionButton(text = "Allow", isPrimary = false, compact = true, hapticsEnabled = haptics, reduceMotion = reduceMotion, onClick = onRequestUsageAccess)
              }
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(92.dp)) }
    }
  }
}

@Composable
private fun VaultAndPrivacyTab(
  state: CleanerUiState,
  isExpandedWidth: Boolean,
  onAddFileToVault: () -> Unit,
  onPreviewVaultItem: (VaultItemEntity) -> Unit,
  onRestoreVaultItem: (VaultItemEntity) -> Unit,
  onRestoreVaultItems: (List<VaultItemEntity>) -> Unit,
  onDeleteVaultItem: (VaultItemEntity) -> Unit,
  onDeleteVaultItems: (List<VaultItemEntity>) -> Unit,
  onSetAppLockPin: (String) -> Unit,
  onDisableAppLock: () -> Unit,
  onClearClipboard: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val haptics = state.settings.hapticsEnabled
  val reduceMotion = state.settings.reduceMotion
  var showPinDialog by remember { mutableStateOf(false) }
  var selectedVaultIds by rememberSaveable { mutableStateOf(setOf<Long>()) }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = if (isExpandedWidth) 1040.dp else 620.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Private Vault & Security", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
            Text("Hardware-backed AES-256-GCM encryption & App Lock", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
          }
          GlassActionButton(
            text = "Lock File",
            icon = Icons.Outlined.Add,
            compact = true,
            hapticsEnabled = haptics,
            reduceMotion = reduceMotion,
            onClick = onAddFileToVault
          )
        }
      }

      // App Lock & Clipboard Card
      item {
        GlassCard(elevated = true, hapticsEnabled = haptics, reduceMotion = reduceMotion, modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              Text("App Lock PIN", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
              Text(
                text = if (state.settings.appLockEnabled) "Enabled (PBKDF2 salted local PIN)" else "Off — protect Cleaner Pro & your Vault",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              if (state.settings.appLockEnabled) {
                GlassActionButton(text = "Disable", isPrimary = false, compact = true, hapticsEnabled = haptics, reduceMotion = reduceMotion, onClick = onDisableAppLock)
              }
              GlassActionButton(
                text = if (state.settings.appLockEnabled) "Change" else "Set PIN",
                compact = true,
                hapticsEnabled = haptics,
                reduceMotion = reduceMotion,
                onClick = { showPinDialog = true }
              )
            }
          }
          Spacer(modifier = Modifier.height(12.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              Text("Clipboard Privacy", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
              Text(
                text = if (state.hasClipboardContent) "Clipboard currently holds copied data" else "Clipboard is clean",
                style = MaterialTheme.typography.bodySmall,
                color = if (state.hasClipboardContent) glass.warningAmber else glass.accentMint
              )
            }
            GlassActionButton(
              text = "Clear",
              icon = Icons.Outlined.ContentPasteOff,
              isPrimary = false,
              compact = true,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              onClick = onClearClipboard
            )
          }
        }
      }

      // Android 11-16 Protected Directory Boundary Card
      item {
        GlassCard(hapticsEnabled = haptics, reduceMotion = reduceMotion, modifier = Modifier.fillMaxWidth()) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Shield, contentDescription = null, tint = glass.accentMint)
            Text("Android Storage Protection", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
          }
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "Android 11–16 isolates Android/data and Android/obb. Cleaner Pro strictly respects OS boundaries and never attempts unsafe workarounds.",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
        }
      }

      if (state.vaultItems.isEmpty()) {
        item {
          GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Icon(Icons.Outlined.Lock, contentDescription = null, tint = glass.accentBlue)
              Spacer(modifier = Modifier.height(6.dp))
              Text("No files in Private Vault", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
              Text(
                text = "Tap Lock File above or lock sensitive documents from File Manager.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
              )
            }
          }
        }
      } else {
        val allVaultIds = state.vaultItems.map { it.id }.toSet()
        val activeVaultSelection = selectedVaultIds.intersect(allVaultIds)
        val allVaultSelected = allVaultIds.isNotEmpty() && activeVaultSelection.size == allVaultIds.size
        item {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "${state.vaultItems.size} encrypted file(s)",
              style = MaterialTheme.typography.bodySmall,
              color = glass.textSecondary,
              fontWeight = FontWeight.SemiBold
            )
            GlassActionButton(
              text = if (allVaultSelected) "Deselect All" else "Select All",
              isPrimary = false,
              compact = true,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              onClick = {
                selectedVaultIds = if (allVaultSelected) emptySet() else allVaultIds
              }
            )
          }
        }
        if (activeVaultSelection.isNotEmpty()) {
          val selectedVaultList = state.vaultItems.filter { it.id in activeVaultSelection }
          item {
            GlassCard(elevated = true, hapticsEnabled = haptics, reduceMotion = reduceMotion, contentPadding = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text("${selectedVaultList.size} selected", style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  GlassActionButton(
                    text = "Restore (${selectedVaultList.size})",
                    isPrimary = false,
                    compact = true,
                    hapticsEnabled = haptics,
                    reduceMotion = reduceMotion,
                    onClick = {
                      onRestoreVaultItems(selectedVaultList)
                      selectedVaultIds = emptySet()
                    }
                  )
                  GlassActionButton(
                    text = "Delete (${selectedVaultList.size})",
                    isDestructive = true,
                    compact = true,
                    hapticsEnabled = haptics,
                    reduceMotion = reduceMotion,
                    onClick = {
                      onDeleteVaultItems(selectedVaultList)
                      selectedVaultIds = emptySet()
                    }
                  )
                }
              }
            }
          }
        }
        items(state.vaultItems, key = { it.id }) { vaultItem ->
          val isSel = vaultItem.id in activeVaultSelection
          GlassCard(
            selected = isSel,
            onClick = {
              selectedVaultIds = if (isSel) activeVaultSelection - vaultItem.id else activeVaultSelection + vaultItem.id
            },
            hapticsEnabled = haptics,
            reduceMotion = reduceMotion,
            contentPadding = PaddingValues(12.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Checkbox(
                checked = isSel,
                onCheckedChange = {
                  selectedVaultIds = if (isSel) activeVaultSelection - vaultItem.id else activeVaultSelection + vaultItem.id
                }
              )
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                  text = vaultItem.originalName,
                  style = MaterialTheme.typography.titleMedium,
                  color = glass.textPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = "${FormatUtils.formatBytes(vaultItem.sizeBytes)} • AES-256-GCM • ${FormatUtils.formatShortDate(vaultItem.addedAtMillis)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = glass.accentMint
                )
              }
              Row {
                TallySpringIconButton(
                  onClick = { onPreviewVaultItem(vaultItem) },
                  icon = Icons.Outlined.OpenInNew,
                  contentDescription = "Open encrypted preview",
                  tint = glass.accentBlue,
                  reduceMotion = reduceMotion
                )
                TallySpringIconButton(
                  onClick = { onRestoreVaultItem(vaultItem) },
                  icon = Icons.Outlined.RestoreFromTrash,
                  contentDescription = "Decrypt and restore",
                  tint = glass.accentMint,
                  reduceMotion = reduceMotion
                )
                TallySpringIconButton(
                  onClick = { onDeleteVaultItem(vaultItem) },
                  icon = Icons.Outlined.DeleteOutline,
                  contentDescription = "Delete permanently",
                  tint = glass.dangerRed,
                  reduceMotion = reduceMotion
                )
              }
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(92.dp)) }
    }
  }

  if (showPinDialog) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showPinDialog = false },
      containerColor = glass.surfaceWhite,
      shape = RoundedCornerShape(24.dp),
      title = { Text("Set App Lock PIN") },
      text = {
        OutlinedTextField(
          value = pin,
          onValueChange = { next -> if (next.length <= 8 && next.all { it.isDigit() }) pin = next },
          label = { Text("4–8 Digit PIN") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        TextButton(
          enabled = pin.length >= 4,
          onClick = {
            onSetAppLockPin(pin)
            showPinDialog = false
          }
        ) { Text("Save PIN") }
      },
      dismissButton = {
        TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
      }
    )
  }
}

@Composable
private fun AutomationAndBackupTab(
  state: CleanerUiState,
  isExpandedWidth: Boolean,
  onRunAutomationNow: () -> Unit,
  onMarkAlertsRead: () -> Unit,
  onToggleBatteryFriendly: (Boolean) -> Unit,
  onToggleWeeklyReport: (Boolean) -> Unit,
  onToggleLargeFileAlert: (Boolean) -> Unit,
  onToggleDuplicateReminder: (Boolean) -> Unit,
  onToggleDownloadsMonitor: (Boolean) -> Unit,
  onExportBackup: () -> Unit,
  onImportBackup: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val haptics = state.settings.hapticsEnabled
  val reduceMotion = state.settings.reduceMotion

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = if (isExpandedWidth) 1040.dp else 620.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Smart Automation", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
            Text("Background WorkManager monitors & JSON backup", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
          }
          GlassActionButton(text = "Run Now", icon = Icons.Outlined.PlayArrow, compact = true, hapticsEnabled = haptics, reduceMotion = reduceMotion, onClick = onRunAutomationNow)
        }
      }

      item {
        GlassCard(elevated = true, hapticsEnabled = haptics, reduceMotion = reduceMotion, modifier = Modifier.fillMaxWidth()) {
          AutomationSwitch("Battery-friendly scheduling (skip low battery)", state.settings.batteryFriendlyScheduling, onToggleBatteryFriendly)
          AutomationSwitch("Weekly storage & junk report", state.settings.weeklyReportEnabled, onToggleWeeklyReport)
          AutomationSwitch("Large file alerts", state.settings.largeFileAlertEnabled, onToggleLargeFileAlert)
          AutomationSwitch("Duplicate checkup reminders", state.settings.duplicateReminderEnabled, onToggleDuplicateReminder)
          AutomationSwitch("Downloads folder growth monitor", state.settings.downloadsMonitorEnabled, onToggleDownloadsMonitor)
        }
      }

      // JSON Settings Backup & Restore
      item {
        GlassCard(hapticsEnabled = haptics, reduceMotion = reduceMotion, modifier = Modifier.fillMaxWidth()) {
          Text("Settings & Rules Backup", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "Export or restore your local account profile, scan rules, theme, and automation preferences as a JSON file.",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
          Spacer(modifier = Modifier.height(10.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassActionButton(text = "Export JSON", icon = Icons.Outlined.Upload, isPrimary = false, compact = true, hapticsEnabled = haptics, reduceMotion = reduceMotion, onClick = onExportBackup, modifier = Modifier.weight(1f))
            GlassActionButton(text = "Import JSON", icon = Icons.Outlined.Download, isPrimary = false, compact = true, hapticsEnabled = haptics, reduceMotion = reduceMotion, onClick = onImportBackup, modifier = Modifier.weight(1f))
          }
        }
      }

      // Automation Alerts Feed
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = glass.accentBlue)
            Text("Automation Insights", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
          }
          if (state.automationAlerts.any { !it.isRead }) {
            TextButton(onClick = onMarkAlertsRead) { Text("Mark Read") }
          }
        }
      }

      if (state.automationAlerts.isEmpty()) {
        item {
          GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Icon(Icons.Outlined.CleaningServices, contentDescription = null, tint = glass.accentMint)
              Text(
                text = "Tap Run Now above to generate your first storage & downloads checkup alert.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
              )
            }
          }
        }
      } else {
        items(state.automationAlerts, key = { it.id }) { alert ->
          GlassCard(
            selected = !alert.isRead,
            hapticsEnabled = haptics,
            reduceMotion = reduceMotion,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(text = alert.title, style = MaterialTheme.typography.titleSmall, color = glass.textPrimary, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = alert.body, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = FormatUtils.formatDateTime(alert.timestampMillis), style = MaterialTheme.typography.labelSmall, color = glass.textTertiary)
          }
        }
      }

      item { Spacer(modifier = Modifier.height(92.dp)) }
    }
  }
}

@Composable
private fun SpecRow(label: String, value: String) {
  val glass = LocalGlassTokens.current
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Text(text = label, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall,
      color = glass.textPrimary,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun AutomationSwitch(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit
) {
  val glass = LocalGlassTokens.current
  val sensory = LocalSensoryFeedback.current
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = glass.textPrimary,
      modifier = Modifier.weight(1f).padding(end = 10.dp)
    )
    Switch(
      checked = checked,
      onCheckedChange = { next ->
        sensory?.toggle(next)
        onCheckedChange(next)
      }
    )
  }
}
