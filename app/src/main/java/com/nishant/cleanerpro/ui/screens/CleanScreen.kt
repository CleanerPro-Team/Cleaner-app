package com.nishant.cleanerpro.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.domain.model.ApkMetadata
import com.nishant.cleanerpro.domain.model.DuplicateGroup
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.CleanerUiState
import com.nishant.cleanerpro.ui.LargeFileSort
import com.nishant.cleanerpro.ui.components.FileThumbnailTile
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.components.RiskBadge
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens

enum class CleanCategoryFilter(val key: String, val label: String) {
  TOP_PICKS("TOP_PICKS", "Top Picks"),
  TEMP_CACHE("TEMP_CACHE", "Temp & Cache"),
  DUPLICATES("DUPLICATES", "Duplicates"),
  SCREENSHOTS("SCREENSHOTS", "Old Screenshots"),
  BLANK("BLANK", "Blank & Broken"),
  LARGE_FILES("LARGE_FILES", "Large Files"),
  OLD_DOWNLOADS("OLD_DOWNLOADS", "Old Downloads"),
  APKS("APKS", "APK Files")
}

@Composable
fun CleanScreen(
  state: CleanerUiState,
  activeCategoryKey: String,
  onSelectCategoryKey: (String) -> Unit,
  isExpandedWidth: Boolean,
  onToggleSelect: (String) -> Unit,
  onSelectItems: (List<IndexedFileItem>) -> Unit,
  onSelectAllSafe: () -> Unit,
  onSelectDuplicateExtras: (DuplicateGroup) -> Unit,
  onSelectAllDuplicateExtras: () -> Unit,
  onClearSelection: () -> Unit,
  onPreviewItem: (IndexedFileItem) -> Unit,
  onReviewCleanup: (List<IndexedFileItem>) -> Unit,
  onSetLargeThresholdMb: (Long) -> Unit,
  onLaunchPhotoPicker: () -> Unit,
  onStartDeepScan: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val activeFilter = remember(activeCategoryKey) {
    CleanCategoryFilter.entries.firstOrNull { it.key == activeCategoryKey } ?: CleanCategoryFilter.TOP_PICKS
  }
  var largeSort by remember { mutableStateOf(LargeFileSort.SIZE_DESC) }

  val filteredFiles = remember(
    state.indexedFiles,
    activeFilter,
    state.settings.largeFileThresholdBytes,
    largeSort
  ) {
    when (activeFilter) {
      CleanCategoryFilter.TOP_PICKS -> state.topPriorityPicks
      CleanCategoryFilter.TEMP_CACHE -> state.tempAndEmpty
      CleanCategoryFilter.SCREENSHOTS -> state.oldScreenshots
      CleanCategoryFilter.BLANK -> state.blankOrCorrupted
      CleanCategoryFilter.OLD_DOWNLOADS -> state.oldDownloads
      CleanCategoryFilter.LARGE_FILES -> {
        val base = state.largeFiles
        when (largeSort) {
          LargeFileSort.SIZE_DESC -> base.sortedByDescending { it.sizeBytes }
          LargeFileSort.DATE_DESC -> base.sortedByDescending { it.modifiedAtMillis }
          LargeFileSort.NAME_ASC -> base.sortedBy { it.name.lowercase() }
        }
      }
      CleanCategoryFilter.DUPLICATES, CleanCategoryFilter.APKS -> emptyList()
    }
  }

  val haptics = state.settings.hapticsEnabled
  val reduceMotion = state.settings.reduceMotion

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = if (isExpandedWidth) 1040.dp else 620.dp)
        .fillMaxSize()
    ) {
      LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        item {
          Text(
            text = "Smart Clean",
            style = MaterialTheme.typography.headlineMedium,
            color = glass.textPrimary
          )
          Text(
            text = "Tap any thumbnail to preview original file before removing",
            style = MaterialTheme.typography.bodyMedium,
            color = glass.textSecondary
          )
        }

        item {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CleanCategoryFilter.entries) { filter ->
              FilterChip(
                selected = activeFilter == filter,
                onClick = { onSelectCategoryKey(filter.key) },
                label = { Text(filter.label) },
                modifier = Modifier.testTag("clean_filter_${filter.key.lowercase()}")
              )
            }
          }
        }

        // Context Banner for active category
        when (activeFilter) {
          CleanCategoryFilter.TOP_PICKS -> {
            if (state.safeCandidates.isNotEmpty() || state.topPriorityPicks.isNotEmpty()) {
              item {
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
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                      Text(
                        text = "${state.safeCandidates.size} safe clutter files",
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                      )
                      Text(
                        text = "${FormatUtils.formatBytes(state.safeCandidates.sumOf { it.sizeBytes })} ready to clear safely",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.accentMint,
                        fontWeight = FontWeight.SemiBold
                      )
                    }
                    GlassActionButton(
                      text = "Select Safe",
                      icon = Icons.Outlined.CheckCircle,
                      isPrimary = false,
                      hapticsEnabled = haptics,
                      reduceMotion = reduceMotion,
                      onClick = onSelectAllSafe,
                      modifier = Modifier.testTag("select_safe_button")
                    )
                  }
                }
              }
            }
          }
          CleanCategoryFilter.DUPLICATES -> {
            item {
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
                  Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                      text = "Compare Photos Privately",
                      style = MaterialTheme.typography.titleMedium,
                      color = glass.textPrimary
                    )
                    Text(
                      text = "Pick photos with Android Photo Picker to find exact copies without extra permissions.",
                      style = MaterialTheme.typography.bodySmall,
                      color = glass.textSecondary
                    )
                  }
                  GlassActionButton(
                    text = "Pick Photos",
                    icon = Icons.Outlined.PhotoLibrary,
                    isPrimary = false,
                    hapticsEnabled = haptics,
                    reduceMotion = reduceMotion,
                    onClick = onLaunchPhotoPicker
                  )
                }
                if (state.duplicateGroups.isNotEmpty()) {
                  Spacer(modifier = Modifier.height(10.dp))
                  GlassActionButton(
                    text = "Keep 1 Copy in All Groups",
                    isPrimary = false,
                    hapticsEnabled = haptics,
                    reduceMotion = reduceMotion,
                    onClick = onSelectAllDuplicateExtras,
                    modifier = Modifier.fillMaxWidth()
                  )
                }
              }
            }
          }
          CleanCategoryFilter.LARGE_FILES -> {
            val thresholdMb = state.settings.largeFileThresholdBytes / (1024L * 1024L)
            item {
              GlassCard(
                hapticsEnabled = haptics,
                reduceMotion = reduceMotion,
                modifier = Modifier.fillMaxWidth()
              ) {
                Text(
                  text = "Minimum Size (${thresholdMb} MB)",
                  style = MaterialTheme.typography.titleMedium,
                  color = glass.textPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  items(listOf(10L, 50L, 100L, 250L)) { mb ->
                    FilterChip(
                      selected = thresholdMb == mb,
                      onClick = { onSetLargeThresholdMb(mb) },
                      label = { Text("$mb MB") }
                    )
                  }
                  items(LargeFileSort.entries) { mode ->
                    val label = when (mode) {
                      LargeFileSort.SIZE_DESC -> "Largest"
                      LargeFileSort.DATE_DESC -> "Newest"
                      LargeFileSort.NAME_ASC -> "Name"
                    }
                    FilterChip(
                      selected = largeSort == mode,
                      onClick = { largeSort = mode },
                      label = { Text(label) }
                    )
                  }
                }
              }
            }
          }
          CleanCategoryFilter.SCREENSHOTS, CleanCategoryFilter.BLANK, CleanCategoryFilter.OLD_DOWNLOADS, CleanCategoryFilter.TEMP_CACHE -> {
            if (filteredFiles.isNotEmpty()) {
              item {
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
                    Text(
                      text = "${filteredFiles.size} item(s) • ${FormatUtils.formatBytes(filteredFiles.sumOf { it.sizeBytes })}",
                      style = MaterialTheme.typography.titleMedium,
                      color = glass.textPrimary
                    )
                    GlassActionButton(
                      text = "Select All",
                      isPrimary = false,
                      hapticsEnabled = haptics,
                      reduceMotion = reduceMotion,
                      onClick = { onSelectItems(filteredFiles) }
                    )
                  }
                }
              }
            }
          }
          else -> Unit
        }

        // Content List
        when (activeFilter) {
          CleanCategoryFilter.DUPLICATES -> {
            if (state.photoPickerDuplicates.isNotEmpty()) {
              items(state.photoPickerDuplicates, key = { "picker_${it.sha256}" }) { group ->
                DuplicateGroupGlassCard(
                  group = group,
                  selectedKeys = state.selectedKeys,
                  readOnly = true,
                  haptics = haptics,
                  reduceMotion = reduceMotion,
                  onToggleSelect = {},
                  onSelectExtras = {},
                  onPreview = onPreviewItem
                )
              }
            }
            if (state.duplicateGroups.isEmpty()) {
              item {
                EmptyCleanCard(
                  hasScanned = state.latestSession != null,
                  message = "No exact duplicate files found yet.",
                  onScan = onStartDeepScan
                )
              }
            } else {
              items(state.duplicateGroups, key = { "${it.fileSizeBytes}_${it.sha256}" }) { group ->
                DuplicateGroupGlassCard(
                  group = group,
                  selectedKeys = state.selectedKeys,
                  readOnly = false,
                  haptics = haptics,
                  reduceMotion = reduceMotion,
                  onToggleSelect = onToggleSelect,
                  onSelectExtras = { onSelectDuplicateExtras(group) },
                  onPreview = onPreviewItem
                )
              }
            }
          }
          CleanCategoryFilter.APKS -> {
            if (state.apkMetadata.isEmpty()) {
              item {
                EmptyCleanCard(
                  hasScanned = state.latestSession != null,
                  message = "No APK installer files found.",
                  onScan = onStartDeepScan
                )
              }
            } else {
              items(state.apkMetadata, key = { it.fileItem.uniqueKey }) { apk ->
                ApkGlassCard(
                  apk = apk,
                  selected = apk.fileItem.uniqueKey in state.selectedKeys,
                  haptics = haptics,
                  reduceMotion = reduceMotion,
                  onToggleSelect = { onToggleSelect(apk.fileItem.uniqueKey) },
                  onPreview = { onPreviewItem(apk.fileItem) }
                )
              }
            }
          }
          else -> {
            if (filteredFiles.isEmpty()) {
              item {
                EmptyCleanCard(
                  hasScanned = state.latestSession != null,
                  message = "Nothing found in ${activeFilter.label}.",
                  onScan = onStartDeepScan
                )
              }
            } else {
              items(filteredFiles, key = { it.uniqueKey }) { item ->
                CleanFileGlassRow(
                  item = item,
                  isSelected = item.uniqueKey in state.selectedKeys,
                  haptics = haptics,
                  reduceMotion = reduceMotion,
                  onToggleSelect = { onToggleSelect(item.uniqueKey) },
                  onPreview = { onPreviewItem(item) }
                )
              }
            }
          }
        }

        item { Spacer(modifier = Modifier.height(100.dp)) }
      }

      AnimatedVisibility(visible = state.selectedItems.isNotEmpty() || state.isDeleting) {
        SelectionActionBar(
          selectedCount = state.selectedItems.size,
          selectedBytes = state.selectedTotalBytes,
          isDeleting = state.isDeleting,
          haptics = haptics,
          reduceMotion = reduceMotion,
          onClear = onClearSelection,
          onReview = { onReviewCleanup(state.selectedItems) },
          modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 92.dp)
        )
      }
    }
  }
}

@Composable
private fun CleanFileGlassRow(
  item: IndexedFileItem,
  isSelected: Boolean,
  haptics: Boolean,
  reduceMotion: Boolean,
  onToggleSelect: () -> Unit,
  onPreview: () -> Unit
) {
  val glass = LocalGlassTokens.current
  GlassCard(
    selected = isSelected,
    onClick = onToggleSelect,
    hapticsEnabled = haptics,
    reduceMotion = reduceMotion,
    contentPadding = PaddingValues(12.dp),
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Checkbox(
        checked = isSelected,
        onCheckedChange = { onToggleSelect() }
      )
      FileThumbnailTile(
        item = item,
        size = 48.dp,
        onClick = onPreview
      )
      Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
        Text(
          text = item.name,
          style = MaterialTheme.typography.titleMedium,
          color = glass.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = item.riskReason,
          style = MaterialTheme.typography.bodySmall,
          color = glass.textSecondary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          RiskBadge(risk = item.riskClassification)
          Text(
            text = if (item.isDirectory) "Empty folder" else FormatUtils.formatBytes(item.sizeBytes),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = glass.textPrimary
          )
        }
      }
      IconButton(onClick = onPreview) {
        Icon(
          imageVector = Icons.Outlined.Visibility,
          contentDescription = "Preview file",
          tint = glass.textSecondary
        )
      }
    }
  }
}

@Composable
private fun DuplicateGroupGlassCard(
  group: DuplicateGroup,
  selectedKeys: Set<String>,
  readOnly: Boolean,
  haptics: Boolean,
  reduceMotion: Boolean,
  onToggleSelect: (String) -> Unit,
  onSelectExtras: () -> Unit,
  onPreview: (IndexedFileItem) -> Unit
) {
  val glass = LocalGlassTokens.current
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
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "${group.items.size} identical copies",
          style = MaterialTheme.typography.titleMedium,
          color = glass.textPrimary
        )
        Text(
          text = "${FormatUtils.formatBytes(group.fileSizeBytes)} each • Save ${FormatUtils.formatBytes(group.wastedBytes)}",
          style = MaterialTheme.typography.bodySmall,
          color = glass.accentLavender,
          fontWeight = FontWeight.SemiBold
        )
      }
      if (!readOnly) {
        GlassActionButton(
          text = "Keep 1",
          isPrimary = false,
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          onClick = onSelectExtras
        )
      }
    }
    Spacer(modifier = Modifier.height(10.dp))
    group.items.forEachIndexed { idx, item ->
      val checked = item.uniqueKey in selectedKeys
      Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (!readOnly) {
          Checkbox(checked = checked, onCheckedChange = { onToggleSelect(item.uniqueKey) })
        }
        FileThumbnailTile(item = item, size = 40.dp, onClick = { onPreview(item) })
        Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
          Text(
            text = if (idx == 0) "${item.name} (Best to keep)" else item.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = item.parentPath,
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        IconButton(onClick = { onPreview(item) }) {
          Icon(
            imageVector = Icons.Outlined.Visibility,
            contentDescription = "Preview copy",
            tint = glass.textSecondary,
            modifier = Modifier.size(20.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun ApkGlassCard(
  apk: ApkMetadata,
  selected: Boolean,
  haptics: Boolean,
  reduceMotion: Boolean,
  onToggleSelect: () -> Unit,
  onPreview: () -> Unit
) {
  val glass = LocalGlassTokens.current
  GlassCard(
    selected = selected,
    onClick = onToggleSelect,
    hapticsEnabled = haptics,
    reduceMotion = reduceMotion,
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Checkbox(checked = selected, onCheckedChange = { onToggleSelect() })
      FileThumbnailTile(item = apk.fileItem, size = 46.dp, onClick = onPreview)
      Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
        Text(
          text = apk.appLabel ?: apk.fileItem.name,
          style = MaterialTheme.typography.titleMedium,
          color = glass.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "${FormatUtils.formatBytes(apk.fileItem.sizeBytes)} • ${apk.statusSummary}",
          style = MaterialTheme.typography.bodySmall,
          color = if (apk.isAlreadyInstalled) glass.accentMint else glass.warningAmber,
          fontWeight = FontWeight.SemiBold
        )
        Text(
          text = apk.fileItem.parentPath,
          style = MaterialTheme.typography.bodySmall,
          color = glass.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
private fun EmptyCleanCard(
  hasScanned: Boolean,
  message: String,
  onScan: () -> Unit
) {
  val glass = LocalGlassTokens.current
  GlassCard(modifier = Modifier.fillMaxWidth()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Icon(Icons.Outlined.CleaningServices, contentDescription = null, tint = glass.accentBlue)
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = if (hasScanned) message else "Run Smart Scan first",
        style = MaterialTheme.typography.titleMedium,
        color = glass.textPrimary
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Your personal camera photos and documents are always kept safe.",
        style = MaterialTheme.typography.bodySmall,
        color = glass.textSecondary
      )
      if (!hasScanned) {
        Spacer(modifier = Modifier.height(12.dp))
        GlassActionButton(text = "Start Smart Scan", onClick = onScan)
      }
    }
  }
}

@Composable
fun SelectionActionBar(
  selectedCount: Int,
  selectedBytes: Long,
  isDeleting: Boolean,
  haptics: Boolean,
  reduceMotion: Boolean,
  onClear: () -> Unit,
  onReview: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  GlassCard(
    elevated = true,
    cornerRadius = 26.dp,
    hapticsEnabled = haptics,
    reduceMotion = reduceMotion,
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    modifier = modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = if (isDeleting) "Cleaning…" else "$selectedCount selected",
          style = MaterialTheme.typography.titleMedium,
          color = glass.textPrimary
        )
        Text(
          text = FormatUtils.formatBytes(selectedBytes),
          style = MaterialTheme.typography.bodySmall,
          color = glass.accentBlue,
          fontWeight = FontWeight.SemiBold
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassActionButton(
          text = "Clear",
          isPrimary = false,
          enabled = !isDeleting,
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          onClick = onClear
        )
        GlassActionButton(
          text = if (isDeleting) "Working…" else "Clean",
          icon = Icons.Outlined.DeleteOutline,
          isDestructive = true,
          enabled = !isDeleting && selectedCount > 0,
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          onClick = onReview,
          modifier = Modifier.testTag("review_clean_button")
        )
      }
    }
  }
}
