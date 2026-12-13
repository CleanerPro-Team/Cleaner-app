package com.nishant.cleanerpro.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.CleanerUiState
import com.nishant.cleanerpro.ui.components.AnimatedStorageRing
import com.nishant.cleanerpro.ui.components.FileThumbnailTile
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens

@Composable
fun DashboardScreen(
  state: CleanerUiState,
  isExpandedWidth: Boolean,
  onStartDeepScan: () -> Unit,
  onQuickCleanSafe: () -> Unit,
  onOpenCleanCategory: (String) -> Unit,
  onOpenAiAssistant: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val greetingInfo = remember { currentTimeGreeting() }
  val displayName = state.settings.profileName.ifBlank { state.settings.deviceLabel }

  val safeBytes = remember(state.indexedFiles) {
    state.safeCandidates.sumOf { it.sizeBytes }
  }
  val topPicksBytes = remember(state.indexedFiles) {
    state.topPriorityPicks.sumOf { it.sizeBytes }
  }
  val dupesBytes = remember(state.duplicateGroups) {
    state.duplicateGroups.sumOf { it.wastedBytes }
  }
  val screenshotsBytes = remember(state.indexedFiles) {
    state.oldScreenshots.sumOf { it.sizeBytes }
  }
  val largeFilesBytes = remember(state.indexedFiles, state.settings.largeFileThresholdBytes) {
    state.largeFiles.sumOf { it.sizeBytes }
  }
  val blankBytes = remember(state.indexedFiles) {
    state.blankOrCorrupted.sumOf { it.sizeBytes }
  }
  val apkBytes = remember(state.apkMetadata) {
    state.apkMetadata.sumOf { it.fileItem.sizeBytes }
  }

  val haptics = state.settings.hapticsEnabled
  val reduceMotion = state.settings.reduceMotion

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
      // Top Bar with personalized time-of-day greeting, AI quick entry & local avatar
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
              text = greetingInfo.greeting,
              style = MaterialTheme.typography.bodySmall,
              color = glass.textSecondary
            )
            Text(
              text = displayName,
              style = MaterialTheme.typography.headlineSmall,
              color = glass.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            GlassCard(
              onClick = onOpenAiAssistant,
              cornerRadius = 50.dp,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
              modifier = Modifier.testTag("home_ai_button")
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.AutoAwesome,
                  contentDescription = "Ask AI Assistant",
                  tint = glass.accentBlue,
                  modifier = Modifier.size(18.dp)
                )
                Text(
                  text = "Ask AI",
                  style = MaterialTheme.typography.labelLarge,
                  color = glass.accentBlue
                )
              }
            }

            GlassCard(
              onClick = onOpenSettings,
              cornerRadius = 50.dp,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              contentPadding = PaddingValues(4.dp),
              modifier = Modifier.testTag("home_profile_button")
            ) {
              LocalAccountAvatar(
                name = state.settings.profileName,
                avatarId = state.settings.avatarId,
                size = 34.dp
              )
            }
          }
        }
      }

      // Hero Storage Card
      item {
        GlassCard(
          elevated = true,
          cornerRadius = 32.dp,
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(glass.surfaceSoft)
                .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
              Text(
                text = state.settings.deviceLabel,
                style = MaterialTheme.typography.labelMedium,
                color = glass.textSecondary
              )
            }
            Text(
              text = if (state.permissions.isAllFilesAccessGranted) "Deep Access On" else "Standard Access",
              style = MaterialTheme.typography.labelMedium,
              color = if (state.permissions.isAllFilesAccessGranted) glass.accentMint else glass.accentBlue,
              fontWeight = FontWeight.SemiBold
            )
          }

          Spacer(modifier = Modifier.height(10.dp))

          if (isExpandedWidth) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
              AnimatedStorageRing(
                totalBytes = state.totalStorageBytes,
                usedBytes = state.usedStorageBytes,
                freeBytes = state.freeStorageBytes,
                reduceMotion = reduceMotion
              )
              Column(modifier = Modifier.weight(1f)) {
                StorageNumbersSummary(state)
                Spacer(modifier = Modifier.height(16.dp))
                SmartScanHeroCta(
                  state = state,
                  safeBytes = safeBytes,
                  haptics = haptics,
                  reduceMotion = reduceMotion,
                  onStartDeepScan = onStartDeepScan,
                  onQuickCleanSafe = onQuickCleanSafe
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
                freeBytes = state.freeStorageBytes,
                reduceMotion = reduceMotion
              )
              Spacer(modifier = Modifier.height(12.dp))
              StorageNumbersSummary(state)
            }
          }
        }
      }

      if (!isExpandedWidth) {
        item {
          SmartScanHeroCta(
            state = state,
            safeBytes = safeBytes,
            haptics = haptics,
            reduceMotion = reduceMotion,
            onStartDeepScan = onStartDeepScan,
            onQuickCleanSafe = onQuickCleanSafe
          )
        }
      }

      // Small Win Insight Card
      if (state.topPriorityPicks.isNotEmpty()) {
        val picks = state.topPriorityPicks
        item {
          GlassCard(
            onClick = { onOpenCleanCategory("TOP_PICKS") },
            hapticsEnabled = haptics,
            reduceMotion = reduceMotion,
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "A small win for today",
                  style = MaterialTheme.typography.titleMedium,
                  color = glass.textPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = "${picks.size} items recommended for cleanup (${FormatUtils.formatBytes(topPicksBytes)}).",
                  style = MaterialTheme.typography.bodySmall,
                  color = glass.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                  text = "Review top picks →",
                  style = MaterialTheme.typography.labelLarge,
                  color = glass.accentBlue
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy((-12).dp)) {
                picks.take(3).forEach { item ->
                  FileThumbnailTile(item = item, size = 44.dp)
                }
              }
            }
          }
        }
      }

      // AI Storage Advisor Banner
      item {
        GlassCard(
          onClick = onOpenAiAssistant,
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Box(
              modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(glass.accentBlue.copy(alpha = 0.14f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = glass.accentBlue)
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "AI Storage Assistant",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
              )
              Text(
                text = "Ask what is safe to delete or how to free space fast",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
              )
            }
          }
        }
      }

      // 2-Column Quick Clean Grid
      item {
        Text(
          text = "Quick Clean",
          style = MaterialTheme.typography.titleLarge,
          color = glass.textPrimary
        )
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          QuickCleanTile(
            title = "Top Picks",
            value = if (state.latestSession == null) "Tap Scan" else FormatUtils.formatBytes(topPicksBytes),
            subtitle = "${state.topPriorityPicks.size} files",
            icon = Icons.Rounded.AutoAwesome,
            tint = glass.accentMint,
            haptics = haptics,
            reduceMotion = reduceMotion,
            onClick = { onOpenCleanCategory("TOP_PICKS") },
            modifier = Modifier.weight(1f).testTag("tile_top_picks")
          )
          QuickCleanTile(
            title = "Duplicates",
            value = if (state.latestSession == null) "Tap Scan" else FormatUtils.formatBytes(dupesBytes),
            subtitle = "${state.duplicateGroups.size} groups",
            icon = Icons.Outlined.ContentCopy,
            tint = glass.accentLavender,
            haptics = haptics,
            reduceMotion = reduceMotion,
            onClick = { onOpenCleanCategory("DUPLICATES") },
            modifier = Modifier.weight(1f).testTag("tile_duplicates")
          )
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          QuickCleanTile(
            title = "Screenshots",
            value = if (state.latestSession == null) "Tap Scan" else FormatUtils.formatBytes(screenshotsBytes),
            subtitle = "${state.oldScreenshots.size} old",
            icon = Icons.Outlined.Screenshot,
            tint = glass.accentSky,
            haptics = haptics,
            reduceMotion = reduceMotion,
            onClick = { onOpenCleanCategory("SCREENSHOTS") },
            modifier = Modifier.weight(1f).testTag("tile_screenshots")
          )
          QuickCleanTile(
            title = "Large Files",
            value = if (state.latestSession == null) "Tap Scan" else FormatUtils.formatBytes(largeFilesBytes),
            subtitle = "${state.largeFiles.size} large",
            icon = Icons.Outlined.VideoFile,
            tint = glass.accentPeach,
            haptics = haptics,
            reduceMotion = reduceMotion,
            onClick = { onOpenCleanCategory("LARGE_FILES") },
            modifier = Modifier.weight(1f).testTag("tile_large")
          )
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          QuickCleanTile(
            title = "Blank & Broken",
            value = if (state.latestSession == null) "Tap Scan" else "${state.blankOrCorrupted.size} items",
            subtitle = if (blankBytes > 0L) FormatUtils.formatBytes(blankBytes) else "0-byte & temp",
            icon = Icons.Outlined.BrokenImage,
            tint = glass.accentRose,
            haptics = haptics,
            reduceMotion = reduceMotion,
            onClick = { onOpenCleanCategory("BLANK") },
            modifier = Modifier.weight(1f).testTag("tile_blank")
          )
          QuickCleanTile(
            title = "APK Files",
            value = if (state.latestSession == null) "Tap Scan" else "${state.apkMetadata.size} found",
            subtitle = FormatUtils.formatBytes(apkBytes),
            icon = Icons.Outlined.Android,
            tint = glass.warningAmber,
            haptics = haptics,
            reduceMotion = reduceMotion,
            onClick = { onOpenCleanCategory("APKS") },
            modifier = Modifier.weight(1f).testTag("tile_apks")
          )
        }
      }

      // Real Storage Volumes Breakdown
      if (state.volumes.isNotEmpty()) {
        item {
          GlassCard(
            hapticsEnabled = haptics,
            reduceMotion = reduceMotion,
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(Icons.Outlined.SdStorage, contentDescription = null, tint = glass.accentBlue)
              Text(
                text = "Storage Details",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
              )
            }
            Spacer(modifier = Modifier.height(10.dp))
            state.volumes.forEach { vol ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Text(
                  text = vol.label,
                  style = MaterialTheme.typography.bodyMedium,
                  color = glass.textPrimary
                )
                Text(
                  text = "${FormatUtils.formatStorageBytes(vol.freeBytes)} free / ${FormatUtils.formatStorageBytes(vol.totalBytes)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = glass.textSecondary
                )
              }
            }
            if (state.latestSession != null) {
              Spacer(modifier = Modifier.height(6.dp))
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = glass.textTertiary, modifier = Modifier.size(14.dp))
                Text(
                  text = state.latestSession.coverageSummary,
                  style = MaterialTheme.typography.bodySmall,
                  color = glass.textTertiary
                )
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
private fun StorageNumbersSummary(state: CleanerUiState) {
  val glass = LocalGlassTokens.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceEvenly
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text("Used", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
      Text(
        text = FormatUtils.formatStorageBytes(state.usedStorageBytes),
        style = MaterialTheme.typography.titleMedium,
        color = glass.textPrimary,
        fontWeight = FontWeight.Bold
      )
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text("Free", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
      Text(
        text = FormatUtils.formatStorageBytes(state.freeStorageBytes),
        style = MaterialTheme.typography.titleMedium,
        color = glass.accentMint,
        fontWeight = FontWeight.Bold
      )
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text("Total", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
      Text(
        text = FormatUtils.formatStorageBytes(state.totalStorageBytes),
        style = MaterialTheme.typography.titleMedium,
        color = glass.textPrimary,
        fontWeight = FontWeight.Bold
      )
    }
  }
}

@Composable
private fun SmartScanHeroCta(
  state: CleanerUiState,
  safeBytes: Long,
  haptics: Boolean,
  reduceMotion: Boolean,
  onStartDeepScan: () -> Unit,
  onQuickCleanSafe: () -> Unit
) {
  val glass = LocalGlassTokens.current
  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      GlassActionButton(
        text = if (state.scanProgress.isScanning) "Scanning…" else "Smart Scan",
        icon = Icons.Rounded.AutoAwesome,
        enabled = !state.scanProgress.isScanning && !state.isDeleting,
        hapticsEnabled = haptics,
        reduceMotion = reduceMotion,
        onClick = onStartDeepScan,
        modifier = Modifier.weight(1f).height(54.dp).testTag("deep_scan_button")
      )
      GlassActionButton(
        text = if (state.isDeleting) {
          if (state.cleanupTotalCount > 0) "${state.cleanupProcessedCount}/${state.cleanupTotalCount}" else "Cleaning…"
        } else if (safeBytes > 0L) {
          "Clean ${FormatUtils.formatBytes(safeBytes)}"
        } else {
          "Quick Clean"
        },
        icon = Icons.Outlined.Bolt,
        isPrimary = false,
        enabled = !state.isDeleting && !state.scanProgress.isScanning,
        hapticsEnabled = haptics,
        reduceMotion = reduceMotion,
        onClick = onQuickCleanSafe,
        modifier = Modifier.weight(1f).height(54.dp).testTag("home_quick_clean_button")
      )
    }
    Spacer(modifier = Modifier.height(6.dp))
    val caption = if (state.latestSession != null) {
      "Last checked ${FormatUtils.formatDateTime(state.latestSession.completedAtMillis)}"
    } else {
      "Tap Smart Scan or Quick Clean to inspect & free real junk"
    }
    Text(
      text = caption,
      style = MaterialTheme.typography.bodySmall,
      color = glass.textSecondary
    )
  }
}

@Composable
private fun QuickCleanTile(
  title: String,
  value: String,
  subtitle: String,
  icon: ImageVector,
  tint: Color,
  haptics: Boolean,
  reduceMotion: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  GlassCard(
    onClick = onClick,
    hapticsEnabled = haptics,
    reduceMotion = reduceMotion,
    contentPadding = PaddingValues(16.dp),
    modifier = modifier
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = tint,
          modifier = Modifier.size(21.dp)
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = glass.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = value,
          style = MaterialTheme.typography.bodyMedium,
          color = glass.textPrimary,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = glass.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}
