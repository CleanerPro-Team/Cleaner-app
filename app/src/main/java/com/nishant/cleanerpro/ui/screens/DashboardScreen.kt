package com.nishant.cleanerpro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Timeline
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.data.local.StorageSnapshotEntity
import com.nishant.cleanerpro.domain.model.TreemapSegment
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.engine.PersonalizationMessageEngine
import com.nishant.cleanerpro.data.remote.FirebaseAccountState
import com.nishant.cleanerpro.ui.CleanerUiState
import com.nishant.cleanerpro.ui.OptimizeProgressState
import com.nishant.cleanerpro.ui.components.AnimatedStorageRing
import com.nishant.cleanerpro.ui.components.FileThumbnailTile
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.components.LocalSensoryFeedback
import com.nishant.cleanerpro.ui.components.SkeletonGlassRow
import com.nishant.cleanerpro.ui.components.StaggeredTallyReveal
import com.nishant.cleanerpro.ui.components.TallyCapsuleGauge
import com.nishant.cleanerpro.ui.components.TallyRollingBytesText
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens

@Composable
fun DashboardScreen(
  state: CleanerUiState,
  optimizeState: OptimizeProgressState = OptimizeProgressState(),
  firebaseAccount: FirebaseAccountState = FirebaseAccountState(),
  isExpandedWidth: Boolean,
  onStartDeepScan: () -> Unit,
  onQuickCleanSafe: () -> Unit,
  onRunOptimize: () -> Unit = {},
  onOpenCleanCategory: (String) -> Unit,
  onOpenFiles: () -> Unit,
  onOpenSuiteSection: (String) -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val sensory = LocalSensoryFeedback.current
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

  val greetingBundle = remember(
    state.settings.profileName,
    state.settings.greetingStyle,
    state.freeStorageBytes,
    state.totalStorageBytes,
    state.settings.storageGoalFreeGb,
    safeBytes,
    state.settings.launchCount
  ) {
    PersonalizationMessageEngine.buildGreetingBundle(
      profileName = state.settings.profileName,
      greetingStyle = state.settings.greetingStyle,
      freeBytes = state.freeStorageBytes,
      totalBytes = state.totalStorageBytes,
      goalFreeGb = state.settings.storageGoalFreeGb,
      safeJunkBytes = safeBytes,
      variantSeed = state.settings.launchCount
    )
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
              text = greetingBundle.headlineMessage,
              style = MaterialTheme.typography.headlineSmall,
              color = glass.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = if (state.settings.profileName.isNotBlank()) {
                "${greetingBundle.statusInsight}"
              } else {
                "$displayName • ${greetingBundle.statusInsight}"
              },
              style = MaterialTheme.typography.bodySmall,
              color = glass.textSecondary,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
          }
          // Top Bar with personalized time-of-day greeting & local avatar
          GlassCard(
            onClick = onOpenSettings,
            cornerRadius = 18.dp,
            elevated = true,
            hapticsEnabled = haptics,
            reduceMotion = reduceMotion,
            contentPadding = PaddingValues(5.dp),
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

      // Hero Storage Card
      item {
        StaggeredTallyReveal(index = 0, reduceMotion = reduceMotion) {
          val usedFraction = if (state.totalStorageBytes > 0L) {
            (state.usedStorageBytes.toFloat() / state.totalStorageBytes.toFloat()).coerceIn(0f, 1f)
          } else {
            0f
          }
          val usedPct = (usedFraction * 100f).toInt()
          GlassCard(
            elevated = true,
            cornerRadius = 24.dp,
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
                  .clip(RoundedCornerShape(10.dp))
                  .background(glass.surfaceSoft)
                  .padding(horizontal = 12.dp, vertical = 5.dp)
              ) {
                Text(
                  text = state.settings.deviceLabel,
                  style = MaterialTheme.typography.labelMedium,
                  color = glass.textPrimary
                )
              }
              Text(
                text = if (state.permissions.isAllFilesAccessGranted) "DEEP ACCESS ON" else "STANDARD ACCESS",
                style = MaterialTheme.typography.labelSmall,
                color = if (state.permissions.isAllFilesAccessGranted) glass.accentMint else glass.accentBlue,
                fontWeight = FontWeight.Bold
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
                  reduceMotion = reduceMotion,
                  isOptimizing = optimizeState.isOptimizing,
                  optimizeProgress = optimizeState.progress,
                  optimizeStage = optimizeState.stageLabel,
                  onOptimizeClick = onRunOptimize
                )
                Column(modifier = Modifier.weight(1f)) {
                  StorageNumbersSummary(state, reduceMotion = reduceMotion)
                  Spacer(modifier = Modifier.height(12.dp))
                  TallyCapsuleGauge(
                    fraction = usedFraction,
                    fillColor = if (usedPct >= 80) glass.accentCoral else glass.accentBlue,
                    secondaryColor = if (usedPct >= 80) glass.warningAmber else glass.accentMint,
                    height = 12.dp,
                    reduceMotion = reduceMotion
                  )
                  Spacer(modifier = Modifier.height(16.dp))
                  SmartScanHeroCta(
                    state = state,
                    safeBytes = safeBytes,
                    haptics = haptics,
                    reduceMotion = reduceMotion,
                    onStartDeepScan = {
                      sensory?.scanStart()
                      onStartDeepScan()
                    },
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
                  reduceMotion = reduceMotion,
                  isOptimizing = optimizeState.isOptimizing,
                  optimizeProgress = optimizeState.progress,
                  optimizeStage = optimizeState.stageLabel,
                  onOptimizeClick = onRunOptimize
                )
                Spacer(modifier = Modifier.height(12.dp))
                StorageNumbersSummary(state, reduceMotion = reduceMotion)
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = "Storage Capacity Used",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary
                  )
                  Text(
                    text = "$usedPct%",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (usedPct >= 80) glass.accentCoral else glass.accentBlue,
                    fontWeight = FontWeight.Bold
                  )
                }
                Spacer(modifier = Modifier.height(6.dp))
                TallyCapsuleGauge(
                  fraction = usedFraction,
                  fillColor = if (usedPct >= 80) glass.accentCoral else glass.accentBlue,
                  secondaryColor = if (usedPct >= 80) glass.warningAmber else glass.accentMint,
                  height = 12.dp,
                  reduceMotion = reduceMotion
                )
              }
            }
          }
        }
      }

      if (!isExpandedWidth) {
        item {
          StaggeredTallyReveal(index = 1, reduceMotion = reduceMotion) {
            SmartScanHeroCta(
              state = state,
              safeBytes = safeBytes,
              haptics = haptics,
              reduceMotion = reduceMotion,
              onStartDeepScan = {
                sensory?.scanStart()
                onStartDeepScan()
              },
              onQuickCleanSafe = onQuickCleanSafe
            )
          }
        }
      }

      // Small Win Insight Card
      if (state.topPriorityPicks.isNotEmpty()) {
        val picks = state.topPriorityPicks
        item {
          StaggeredTallyReveal(index = 2, reduceMotion = reduceMotion) {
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
                    color = glass.accentCoral
                  )
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = "${picks.size} verified temporary files ready (${FormatUtils.formatBytes(topPicksBytes)}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                  )
                  Spacer(modifier = Modifier.height(8.dp))
                  Text(
                    text = "Review safe picks →",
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
      }

      // Local Offline Intelligence Guarantee Banner
      item {
        GlassCard(
          onClick = { onOpenSuiteSection("DEVICE") },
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
                .background(glass.accentMint.copy(alpha = 0.14f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(Icons.Outlined.Memory, contentDescription = null, tint = glass.accentMint)
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "100% Local Storage & RAM Engine",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
              )
              Text(
                text = "Magic-byte verification, live memory analytics & zero cloud uploads",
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
        StaggeredTallyReveal(index = 3, reduceMotion = reduceMotion) {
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
      }

      item {
        StaggeredTallyReveal(index = 4, reduceMotion = reduceMotion) {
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
      }

      item {
        StaggeredTallyReveal(index = 5, reduceMotion = reduceMotion) {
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
      }

      // Interactive Storage Treemap Card
      if (state.treemapSegments.isNotEmpty()) {
        item {
          StaggeredTallyReveal(index = 6, reduceMotion = reduceMotion) {
            StorageTreemapCard(
              segments = state.treemapSegments,
              haptics = haptics,
              reduceMotion = reduceMotion,
              onSelectSegment = { seg -> onOpenCleanCategory(seg.categoryFilterKey) }
            )
          }
        }
      }

      // Real Storage Growth Timeline Card
      item {
        StorageGrowthTimelineCard(
          snapshots = state.storageSnapshots,
          haptics = haptics,
          reduceMotion = reduceMotion
        )
      }

      // Smart Media & WhatsApp Strip
      if (state.latestSession != null) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            QuickCleanTile(
              title = "WhatsApp",
              value = FormatUtils.formatBytes(state.whatsappMedia.sumOf { it.sizeBytes }),
              subtitle = "${state.whatsappMedia.size} media",
              icon = Icons.Outlined.PhotoLibrary,
              tint = glass.accentMint,
              haptics = haptics,
              reduceMotion = reduceMotion,
              onClick = { onOpenCleanCategory("WHATSAPP") },
              modifier = Modifier.weight(1f)
            )
            QuickCleanTile(
              title = "Similar Photos",
              value = "${state.similarPhotoGroups.size} sets",
              subtitle = "${state.blurryPhotos.size} blurry shots",
              icon = Icons.Outlined.Screenshot,
              tint = glass.accentSky,
              haptics = haptics,
              reduceMotion = reduceMotion,
              onClick = { onOpenCleanCategory("SIMILAR") },
              modifier = Modifier.weight(1f)
            )
          }
        }
      }

      // Device Management Suite Quick Hub
      item {
        Text(
          text = "Device Suite",
          style = MaterialTheme.typography.titleLarge,
          color = glass.textPrimary
        )
      }

      item {
        val dev = state.deviceIntelligence
        val unreadAlerts = state.automationAlerts.count { !it.isRead }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            QuickCleanTile(
              title = "File Manager",
              value = "Dual Pane",
              subtitle = "ZIP, Copy, Trash",
              icon = Icons.Outlined.FolderOpen,
              tint = glass.accentBlue,
              haptics = haptics,
              reduceMotion = reduceMotion,
              onClick = onOpenFiles,
              modifier = Modifier.weight(1f)
            )
            QuickCleanTile(
              title = "Private Vault",
              value = "${state.vaultItems.size} locked",
              subtitle = if (state.settings.appLockEnabled) "App Lock On" else "AES-256 Vault",
              icon = Icons.Outlined.Lock,
              tint = glass.accentMint,
              haptics = haptics,
              reduceMotion = reduceMotion,
              onClick = { onOpenSuiteSection("VAULT") },
              modifier = Modifier.weight(1f)
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            QuickCleanTile(
              title = "Device & Battery",
              value = dev?.let { "${it.batteryLevelPct}% • ${it.batteryTempCelsius}°C" } ?: "Inspecting",
              subtitle = dev?.let { "RAM ${FormatUtils.formatBytes(it.ramAvailBytes)} free" } ?: "CPU & Storage health",
              icon = Icons.Outlined.BatteryChargingFull,
              tint = glass.accentLavender,
              haptics = haptics,
              reduceMotion = reduceMotion,
              onClick = { onOpenSuiteSection("DEVICE") },
              modifier = Modifier.weight(1f)
            )
            QuickCleanTile(
              title = "Automation",
              value = if (unreadAlerts > 0) "$unreadAlerts alerts" else "Scheduled",
              subtitle = "Backup & Reports",
              icon = Icons.Outlined.NotificationsActive,
              tint = glass.accentPeach,
              haptics = haptics,
              reduceMotion = reduceMotion,
              onClick = { onOpenSuiteSection("AUTOMATION") },
              modifier = Modifier.weight(1f)
            )
          }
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
                text = "Storage Details (StatFs & StorageManager)",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
              )
            }
            Spacer(modifier = Modifier.height(10.dp))
            state.volumes.forEachIndexed { idx, vol ->
              if (idx > 0) Spacer(modifier = Modifier.height(10.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = if (vol.isRemovable) "${vol.label} (SD Card)" else vol.label,
                  style = MaterialTheme.typography.titleSmall,
                  color = glass.textPrimary,
                  fontWeight = FontWeight.SemiBold
                )
                Text(
                  text = vol.hardwareNominalBytes?.let {
                    "${FormatUtils.formatStorageBytes(it)} hardware tier"
                  } ?: vol.mountState,
                  style = MaterialTheme.typography.labelSmall,
                  color = glass.accentBlue
                )
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Filesystem Total: ${FormatUtils.formatDualStorage(vol.totalBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
              )
              Text(
                text = "Available: ${FormatUtils.formatDualStorage(vol.freeBytes)} • Used: ${FormatUtils.formatBinaryBytes(vol.usedBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = glass.accentMint
              )
              if (vol.reservedBytes > 0L) {
                Text(
                  text = "OS Reserved / Root-Only: ${FormatUtils.formatBinaryBytes(vol.reservedBytes)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = glass.textTertiary
                )
              }
            }
            if (state.latestSession != null) {
              Spacer(modifier = Modifier.height(8.dp))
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
private fun StorageTreemapCard(
  segments: List<TreemapSegment>,
  haptics: Boolean,
  reduceMotion: Boolean,
  onSelectSegment: (TreemapSegment) -> Unit
) {
  val glass = LocalGlassTokens.current
  val sensory = LocalSensoryFeedback.current
  val palette = listOf(
    glass.accentBlue,
    glass.accentMint,
    glass.accentLavender,
    glass.accentPeach,
    glass.accentSky,
    glass.warningAmber,
    glass.accentRose
  )

  GlassCard(
    hapticsEnabled = haptics,
    reduceMotion = reduceMotion,
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Outlined.Memory, contentDescription = null, tint = glass.accentBlue, modifier = Modifier.size(18.dp))
        Text(text = "Storage Treemap", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
      }
      Text(text = "Tap any block", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
    }
    Spacer(modifier = Modifier.height(10.dp))

    // Interactive segmented proportional treemap bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(34.dp)
        .clip(RoundedCornerShape(14.dp)),
      horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
      segments.take(6).forEachIndexed { idx, seg ->
        val color = palette[idx % palette.size]
        Box(
          modifier = Modifier
            .weight(seg.fraction.coerceAtLeast(0.05f))
            .fillMaxHeight()
            .background(color)
            .clickable {
              sensory?.chip()
              onSelectSegment(seg)
            }
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
    segments.take(5).forEachIndexed { idx, seg ->
      val color = palette[idx % palette.size]
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .clickable {
            sensory?.chip()
            onSelectSegment(seg)
          }
          .padding(vertical = 4.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
          Text(text = seg.label, style = MaterialTheme.typography.bodySmall, color = glass.textPrimary)
        }
        Text(
          text = "${FormatUtils.formatBytes(seg.bytes)} (${seg.itemCount})",
          style = MaterialTheme.typography.bodySmall,
          color = glass.textSecondary,
          fontWeight = FontWeight.SemiBold
        )
      }
    }
  }
}

@Composable
private fun StorageGrowthTimelineCard(
  snapshots: List<StorageSnapshotEntity>,
  haptics: Boolean,
  reduceMotion: Boolean
) {
  val glass = LocalGlassTokens.current
  val ordered = remember(snapshots) { snapshots.sortedBy { it.timestampMillis }.takeLast(14) }
  GlassCard(
    hapticsEnabled = haptics,
    reduceMotion = reduceMotion,
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Outlined.Timeline, contentDescription = null, tint = glass.accentMint, modifier = Modifier.size(18.dp))
        Text(text = "Storage Timeline", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
      }
      if (ordered.isNotEmpty()) {
        Text(
          text = "${ordered.size} scan point(s)",
          style = MaterialTheme.typography.bodySmall,
          color = glass.textSecondary
        )
      }
    }
    Spacer(modifier = Modifier.height(8.dp))
    if (ordered.size < 2) {
      Text(
        text = "Cleaner Pro logs a real snapshot after each Smart Scan & scheduled checkup so you can see storage growth over time.",
        style = MaterialTheme.typography.bodySmall,
        color = glass.textSecondary
      )
    } else {
      val minUsed = ordered.minOf { it.usedBytes }
      val maxUsed = ordered.maxOf { it.usedBytes }.coerceAtLeast(minUsed + 1L)
      val lineColor = glass.accentBlue
      val dotColor = glass.accentMint
      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .height(64.dp)
          .padding(horizontal = 6.dp, vertical = 6.dp)
      ) {
        val stepX = size.width / (ordered.size - 1).coerceAtLeast(1)
        val path = Path()
        ordered.forEachIndexed { idx, snap ->
          val normY = ((snap.usedBytes - minUsed).toDouble() / (maxUsed - minUsed).toDouble()).toFloat()
          val x = idx * stepX
          val y = size.height - (normY * size.height * 0.85f) - (size.height * 0.08f)
          if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
          drawCircle(color = dotColor, radius = 4.dp.toPx(), center = Offset(x, y))
        }
        drawPath(path = path, color = lineColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
      }
      val delta = ordered.last().usedBytes - ordered.first().usedBytes
      val deltaText = when {
        delta > 0L -> "+${FormatUtils.formatBytes(delta)} used since ${FormatUtils.formatShortDate(ordered.first().timestampMillis)}"
        delta < 0L -> "${FormatUtils.formatBytes(-delta)} freed since ${FormatUtils.formatShortDate(ordered.first().timestampMillis)}"
        else -> "Storage usage steady since ${FormatUtils.formatShortDate(ordered.first().timestampMillis)}"
      }
      Text(
        text = deltaText,
        style = MaterialTheme.typography.bodySmall,
        color = if (delta <= 0L) glass.accentMint else glass.warningAmber,
        fontWeight = FontWeight.Medium
      )
    }
  }
}

@Composable
private fun StorageNumbersSummary(
  state: CleanerUiState,
  reduceMotion: Boolean = false
) {
  val glass = LocalGlassTokens.current
  val primary = state.primaryVolume
  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Used", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
        TallyRollingBytesText(
          bytes = state.usedStorageBytes,
          formatter = FormatUtils::formatBinaryBytes,
          style = MaterialTheme.typography.titleMedium,
          color = glass.textPrimary,
          reduceMotion = reduceMotion
        )
        TallyRollingBytesText(
          bytes = state.usedStorageBytes,
          formatter = FormatUtils::formatStorageBytes,
          style = MaterialTheme.typography.labelSmall,
          color = glass.textTertiary,
          fontWeight = FontWeight.Medium,
          reduceMotion = reduceMotion
        )
      }
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Available", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
        TallyRollingBytesText(
          bytes = state.freeStorageBytes,
          formatter = FormatUtils::formatBinaryBytes,
          style = MaterialTheme.typography.titleMedium,
          color = glass.accentMint,
          reduceMotion = reduceMotion
        )
        TallyRollingBytesText(
          bytes = state.freeStorageBytes,
          formatter = FormatUtils::formatStorageBytes,
          style = MaterialTheme.typography.labelSmall,
          color = glass.textTertiary,
          fontWeight = FontWeight.Medium,
          reduceMotion = reduceMotion
        )
      }
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Partition", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
        TallyRollingBytesText(
          bytes = state.totalStorageBytes,
          formatter = FormatUtils::formatBinaryBytes,
          style = MaterialTheme.typography.titleMedium,
          color = glass.textPrimary,
          reduceMotion = reduceMotion
        )
        Text(
          text = primary?.hardwareNominalBytes?.let {
            "${FormatUtils.formatStorageBytes(it)} variant"
          } ?: FormatUtils.formatStorageBytes(state.totalStorageBytes),
          style = MaterialTheme.typography.labelSmall,
          color = glass.textTertiary
        )
      }
    }
    if (state.reservedStorageBytes > 0L) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "OS Reserved / Root-Only: ${FormatUtils.formatBinaryBytes(state.reservedStorageBytes)}",
        style = MaterialTheme.typography.labelSmall,
        color = glass.textTertiary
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
        modifier = Modifier.weight(1f).testTag("deep_scan_button")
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
        modifier = Modifier.weight(1f).testTag("home_quick_clean_button")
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
