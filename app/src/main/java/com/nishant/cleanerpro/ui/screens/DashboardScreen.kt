package com.nishant.cleanerpro.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.CleanerUiState
import com.nishant.cleanerpro.ui.components.AnimatedStorageRing
import com.nishant.cleanerpro.ui.components.FluidScanPulse
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens

@Composable
fun DashboardScreen(
  state: CleanerUiState,
  isExpandedWidth: Boolean,
  onStartDeepScan: () -> Unit,
  onCancelScan: () -> Unit,
  onNavigateToClean: () -> Unit,
  onNavigateToInspect: (Int) -> Unit,
  onNavigateToApps: () -> Unit,
  onNavigateToPermissions: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val categoryStats = remember(state.indexedFiles) {
    FileCategory.entries.map { cat ->
      val matching = state.indexedFiles.filter { it.category == cat }
      Triple(cat, matching.size, matching.sumOf { it.sizeBytes })
    }.filter { it.second > 0 }
      .sortedByDescending { it.third }
  }

  val safeBytes = remember(state.indexedFiles) {
    state.indexedFiles
      .filter { it.riskClassification == RiskClassification.SAFE_CANDIDATE }
      .sumOf { it.sizeBytes }
  }
  val dupesBytes = remember(state.duplicateGroups) {
    state.duplicateGroups.sumOf { it.wastedBytes }
  }
  val totalReclaimedHistory = remember(state.cleanupHistory) {
    state.cleanupHistory.sumOf { it.reclaimedExpectedBytes }
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
      modifier = Modifier
        .widthIn(max = if (isExpandedWidth) 1040.dp else 640.dp)
        .fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column {
            Text(
              text = "Cleaner Pro",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground
            )
            Text(
              text = "Offline storage telemetry & safe cleanup",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          GlassCard(
            onClick = onNavigateToPermissions,
            cornerRadius = 50.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier.testTag("dashboard_access_pill")
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = if (state.permissions.hasAnyBroadOrFolderAccess) {
                  Icons.Rounded.VerifiedUser
                } else {
                  Icons.Outlined.Shield
                },
                contentDescription = null,
                tint = if (state.permissions.hasAnyBroadOrFolderAccess) glass.safeTeal else glass.accentBlue,
                modifier = Modifier.size(16.dp)
              )
              Text(
                text = if (state.permissions.isAllFilesAccessGranted) {
                  "Full Shared Access"
                } else if (state.permissions.grantedSafTrees.isNotEmpty()) {
                  "${state.permissions.grantedSafTrees.size} SAF Folder(s)"
                } else {
                  "Access Scope"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
              )
            }
          }
        }
      }

      // Live scan pulse when active
      item {
        AnimatedVisibility(
          visible = state.scanProgress.isScanning,
          enter = fadeIn(),
          exit = fadeOut()
        ) {
          FluidScanPulse(
            phase = state.scanProgress.phase,
            location = state.scanProgress.currentLocation,
            scannedCount = state.scanProgress.scannedCount,
            indexedBytes = state.scanProgress.indexedBytes,
            onCancel = onCancelScan,
            modifier = Modifier.testTag("active_scan_pulse")
          )
        }
      }

      // Hero Storage Overview Card
      item {
        GlassCard(elevated = true, modifier = Modifier.fillMaxWidth()) {
          if (isExpandedWidth) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
              AnimatedStorageRing(
                totalBytes = state.totalStorageBytes,
                usedBytes = state.usedStorageBytes,
                reclaimableBytes = safeBytes
              )
              Column(modifier = Modifier.weight(1f)) {
                HeroStorageDetails(
                  state = state,
                  safeBytes = safeBytes,
                  onStartDeepScan = onStartDeepScan,
                  onNavigateToClean = onNavigateToClean
                )
              }
            }
          } else {
            Column(
              modifier = Modifier.fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              AnimatedStorageRing(
                totalBytes = state.totalStorageBytes,
                usedBytes = state.usedStorageBytes,
                reclaimableBytes = safeBytes
              )
              Spacer(modifier = Modifier.height(16.dp))
              HeroStorageDetails(
                state = state,
                safeBytes = safeBytes,
                onStartDeepScan = onStartDeepScan,
                onNavigateToClean = onNavigateToClean
              )
            }
          }
        }
      }

      // Quick Feature Tiles
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          QuickStatCard(
            title = "Safe Candidates",
            value = if (state.latestSession == null) "Not scanned" else FormatUtils.formatBytes(safeBytes),
            subtitle = "${state.safeCandidates.size} items",
            icon = Icons.Outlined.CleaningServices,
            accent = glass.safeTeal,
            onClick = onNavigateToClean,
            modifier = Modifier.weight(1f).testTag("tile_safe_candidates")
          )
          QuickStatCard(
            title = "Duplicates",
            value = if (state.latestSession == null) "Not scanned" else FormatUtils.formatBytes(dupesBytes),
            subtitle = "${state.duplicateGroups.size} SHA-256 groups",
            icon = Icons.Outlined.ContentCopy,
            accent = glass.accentIndigo,
            onClick = { onNavigateToInspect(0) },
            modifier = Modifier.weight(1f).testTag("tile_duplicates")
          )
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          QuickStatCard(
            title = "APK Installers",
            value = if (state.latestSession == null) "Not scanned" else "${state.apkMetadata.size} found",
            subtitle = FormatUtils.formatBytes(state.apkMetadata.sumOf { it.fileItem.sizeBytes }),
            icon = Icons.Outlined.Android,
            accent = glass.reviewAmber,
            onClick = { onNavigateToInspect(2) },
            modifier = Modifier.weight(1f).testTag("tile_apks")
          )
          QuickStatCard(
            title = "App Analyzer",
            value = if (state.installedApps.isEmpty()) "Inspect" else "${state.installedApps.size} apps",
            subtitle = if (state.permissions.isUsageAccessGranted) "Stats enabled" else "Usage stats optional",
            icon = Icons.Outlined.Radar,
            accent = glass.accentBlue,
            onClick = onNavigateToApps,
            modifier = Modifier.weight(1f).testTag("tile_apps")
          )
        }
      }

      // Storage Volumes Breakdown
      if (state.volumes.isNotEmpty()) {
        item {
          Text(
            text = "Storage Volumes",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
          )
        }
        items(state.volumes, key = { it.id }) { vol ->
          GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(glass.accentBlue.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.Outlined.SdStorage,
                  contentDescription = null,
                  tint = glass.accentBlue
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = vol.label,
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = "${FormatUtils.formatBytes(vol.usedBytes)} used of ${FormatUtils.formatBytes(vol.totalBytes)} • ${vol.measurementSource}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                val frac = if (vol.totalBytes > 0L) (vol.usedBytes.toFloat() / vol.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                LinearProgressIndicator(
                  progress = { frac },
                  modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                  color = glass.accentBlue,
                  trackColor = glass.glassBorderHairline.copy(alpha = 0.2f),
                  strokeCap = StrokeCap.Round
                )
              }
            }
          }
        }
      }

      // Indexed Category Breakdown
      item {
        Text(
          text = "Indexed Categories",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground
        )
      }

      if (categoryStats.isEmpty()) {
        item {
          GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Icon(
                imageVector = Icons.Outlined.FolderOpen,
                contentDescription = null,
                tint = glass.accentBlue
              )
              Column {
                Text(
                  text = "No scan snapshot yet",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = "Run Deep Scan to index accessible MediaStore items, SAF folders, and shared storage.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }
      } else {
        item {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(categoryStats, key = { it.first.name }) { (category, count, bytes) ->
              GlassCard(
                onClick = {
                  when (category) {
                    FileCategory.APK_INSTALLERS -> onNavigateToInspect(2)
                    FileCategory.TEMP_CACHE, FileCategory.EMPTY_DIRS -> onNavigateToClean()
                    else -> onNavigateToInspect(1)
                  }
                },
                modifier = Modifier.width(156.dp)
              ) {
                Icon(
                  imageVector = categoryIcon(category),
                  contentDescription = null,
                  tint = glass.accentBlue,
                  modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                  text = category.label,
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = FormatUtils.formatBytes(bytes),
                  style = MaterialTheme.typography.bodyMedium,
                  color = glass.accentBlue,
                  fontWeight = FontWeight.SemiBold
                )
                Text(
                  text = "$count items",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }
      }

      // Last Scan & Cleanup History Summary
      item {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(
              imageVector = Icons.Outlined.History,
              contentDescription = null,
              tint = glass.accentIndigo
            )
            Text(
              text = "Scan & Cleanup Ledger",
              style = MaterialTheme.typography.titleMedium
            )
          }
          Spacer(modifier = Modifier.height(10.dp))
          if (state.latestSession != null) {
            Text(
              text = "Last scan: ${FormatUtils.formatDateTime(state.latestSession.completedAtMillis)} (${state.latestSession.totalIndexedFiles} items)",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Coverage: ${state.latestSession.coverageSummary}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          } else {
            Text(
              text = "No completed scan recorded yet.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = "Total verified cleanup history: ${state.cleanupHistory.size} session(s) • ${FormatUtils.formatBytes(totalReclaimedHistory)} cleared",
            style = MaterialTheme.typography.bodySmall,
            color = glass.safeTeal,
            fontWeight = FontWeight.Medium
          )
        }
      }

      item { Spacer(modifier = Modifier.height(84.dp)) }
    }
  }
}

@Composable
private fun HeroStorageDetails(
  state: CleanerUiState,
  safeBytes: Long,
  onStartDeepScan: () -> Unit,
  onNavigateToClean: () -> Unit
) {
  val glass = LocalGlassTokens.current
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      MetricColumn("Total", FormatUtils.formatBytes(state.totalStorageBytes))
      MetricColumn("Used", FormatUtils.formatBytes(state.usedStorageBytes))
      MetricColumn("Free", FormatUtils.formatBytes(state.freeStorageBytes))
    }
    Spacer(modifier = Modifier.height(14.dp))
    if (!state.permissions.hasAnyBroadOrFolderAccess) {
      Text(
        text = "Tip: Grant a SAF folder or Shared Storage access in Access tab to scan Downloads & non-media files.",
        style = MaterialTheme.typography.bodySmall,
        color = glass.reviewAmber
      )
      Spacer(modifier = Modifier.height(12.dp))
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      GlassActionButton(
        text = if (state.scanProgress.isScanning) "Scanning..." else "Deep Scan",
        icon = Icons.Rounded.PlayArrow,
        enabled = !state.scanProgress.isScanning,
        onClick = onStartDeepScan,
        modifier = Modifier.weight(1f).testTag("deep_scan_button")
      )
      if (safeBytes > 0L) {
        GlassActionButton(
          text = "Review Safe",
          isPrimary = false,
          onClick = onNavigateToClean,
          modifier = Modifier.weight(1f).testTag("review_safe_button")
        )
      }
    }
  }
}

@Composable
private fun MetricColumn(label: String, value: String) {
  Column {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurface,
      fontWeight = FontWeight.Bold
    )
  }
}

@Composable
private fun QuickStatCard(
  title: String,
  value: String,
  subtitle: String,
  icon: ImageVector,
  accent: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  GlassCard(onClick = onClick, modifier = modifier) {
    Box(
      modifier = Modifier
        .size(36.dp)
        .clip(CircleShape)
        .background(accent.copy(alpha = 0.14f)),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(19.dp)
      )
    }
    Spacer(modifier = Modifier.height(10.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

private fun categoryIcon(category: FileCategory): ImageVector = when (category) {
  FileCategory.IMAGES -> Icons.Outlined.PhotoLibrary
  FileCategory.VIDEOS -> Icons.Outlined.VideoLibrary
  FileCategory.APK_INSTALLERS -> Icons.Outlined.Android
  FileCategory.TEMP_CACHE, FileCategory.EMPTY_DIRS -> Icons.Outlined.CleaningServices
  FileCategory.DOCUMENTS -> Icons.Outlined.InsertDriveFile
  else -> Icons.Outlined.Lock
}
