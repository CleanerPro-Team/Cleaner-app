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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.data.local.RecycleBinEntity
import com.nishant.cleanerpro.domain.model.ApkMetadata
import com.nishant.cleanerpro.domain.model.BlurryPhotoCandidate
import com.nishant.cleanerpro.domain.model.DuplicateGroup
import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.domain.model.SimilarPhotoGroup
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.CleanerUiState
import com.nishant.cleanerpro.ui.components.FileThumbnailTile
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.components.LocalSensoryFeedback
import com.nishant.cleanerpro.ui.components.RiskBadge
import com.nishant.cleanerpro.ui.components.StaggeredTallyReveal
import com.nishant.cleanerpro.ui.components.TallyCapsuleGauge
import com.nishant.cleanerpro.ui.components.TallyFilterChip
import com.nishant.cleanerpro.ui.components.TallyRollingBytesText
import com.nishant.cleanerpro.ui.components.TallySpringIconButton
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens

enum class CleanCategoryFilter(val key: String, val label: String) {
  TOP_PICKS("TOP_PICKS", "Top Picks"),
  ALL("ALL", "All Files"),
  TEMP_CACHE("TEMP_CACHE", "Temp & Cache"),
  DUPLICATES("DUPLICATES", "Duplicates"),
  SIMILAR("SIMILAR", "Similar Photos"),
  BLURRY("BLURRY", "Blurry"),
  SCREENSHOTS("SCREENSHOTS", "Old Screenshots"),
  RECORDINGS("RECORDINGS", "Recordings"),
  WHATSAPP("WHATSAPP", "WhatsApp"),
  BLANK("BLANK", "Blank & Broken"),
  LARGE_FILES("LARGE_FILES", "Large Files"),
  OLD_DOWNLOADS("OLD_DOWNLOADS", "Old Downloads"),
  APKS("APKS", "APK Files"),
  TRASH("TRASH", "Recycle Bin")
}

enum class CleanSortOrder(val label: String) {
  RECOMMENDED("Best to Clean"),
  SIZE_DESC("Largest"),
  SIZE_ASC("Smallest"),
  DATE_DESC("Newest"),
  DATE_ASC("Oldest"),
  NAME_ASC("Name A–Z")
}

enum class CleanRiskFilter(val label: String) {
  ALL("All Risk"),
  SAFE_ONLY("Safe Only"),
  REVIEW_ONLY("Review"),
  PROTECTED_ONLY("Protected")
}

enum class CleanMediaTypeFilter(val label: String) {
  ALL("All Types"),
  IMAGES("Images"),
  VIDEOS("Videos"),
  AUDIO("Audio"),
  DOCS("Documents"),
  ARCHIVES("Archives"),
  CACHE_TEMP("Temp/Empty")
}

@Composable
fun CleanScreen(
  state: CleanerUiState,
  activeCategoryKey: String,
  onSelectCategoryKey: (String) -> Unit,
  isExpandedWidth: Boolean,
  onToggleSelect: (String) -> Unit,
  onSelectItems: (List<IndexedFileItem>) -> Unit,
  onToggleSelectAll: (List<IndexedFileItem>) -> Unit,
  onSelectAllSafe: () -> Unit,
  onQuickCleanSafe: () -> Unit,
  onSelectDuplicateExtras: (DuplicateGroup) -> Unit,
  onSelectSimilarExtras: (SimilarPhotoGroup) -> Unit,
  onSelectAllDuplicateExtras: () -> Unit,
  onClearSelection: () -> Unit,
  onPreviewItem: (IndexedFileItem) -> Unit,
  onReviewCleanup: (List<IndexedFileItem>) -> Unit,
  onMoveToTrash: (List<IndexedFileItem>) -> Unit,
  onRestoreTrashItem: (RecycleBinEntity) -> Unit,
  onRestoreTrashItems: (List<RecycleBinEntity>) -> Unit,
  onPurgeTrashItem: (RecycleBinEntity) -> Unit,
  onPurgeTrashItems: (List<RecycleBinEntity>) -> Unit,
  onEmptyRecycleBin: () -> Unit,
  onSetLargeThresholdMb: (Long) -> Unit,
  onLaunchPhotoPicker: () -> Unit,
  onStartDeepScan: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val sensory = LocalSensoryFeedback.current
  val activeFilter = remember(activeCategoryKey) {
    CleanCategoryFilter.entries.firstOrNull { it.key == activeCategoryKey } ?: CleanCategoryFilter.TOP_PICKS
  }

  var searchQuery by rememberSaveable { mutableStateOf("") }
  var showAdvancedFilters by rememberSaveable { mutableStateOf(false) }
  var riskFilter by rememberSaveable { mutableStateOf(CleanRiskFilter.ALL) }
  var typeFilter by rememberSaveable { mutableStateOf(CleanMediaTypeFilter.ALL) }
  var sortOrder by rememberSaveable { mutableStateOf(CleanSortOrder.RECOMMENDED) }
  var selectedTrashIds by rememberSaveable { mutableStateOf(setOf<Long>()) }

  val normalizedQuery = remember(searchQuery) { searchQuery.trim().lowercase() }

  val filteredFiles = remember(
    state.indexedFiles,
    activeFilter,
    state.settings.largeFileThresholdBytes,
    normalizedQuery,
    riskFilter,
    typeFilter,
    sortOrder
  ) {
    val categoryBase = when (activeFilter) {
      CleanCategoryFilter.TOP_PICKS -> state.topPriorityPicks
      CleanCategoryFilter.ALL -> state.indexedFiles
      CleanCategoryFilter.TEMP_CACHE -> state.tempAndEmpty
      CleanCategoryFilter.SCREENSHOTS -> state.oldScreenshots
      CleanCategoryFilter.RECORDINGS -> state.screenRecordings
      CleanCategoryFilter.WHATSAPP -> state.whatsappMedia
      CleanCategoryFilter.BLANK -> state.blankOrCorrupted
      CleanCategoryFilter.OLD_DOWNLOADS -> state.oldDownloads
      CleanCategoryFilter.LARGE_FILES -> state.largeFiles
      CleanCategoryFilter.DUPLICATES, CleanCategoryFilter.SIMILAR, CleanCategoryFilter.BLURRY,
      CleanCategoryFilter.APKS, CleanCategoryFilter.TRASH -> emptyList()
    }

    val searched = categoryBase.filter { item ->
      val matchesQuery = if (normalizedQuery.isEmpty()) {
        true
      } else {
        item.name.lowercase().contains(normalizedQuery) ||
          item.extension.lowercase().contains(normalizedQuery) ||
          item.parentPath.lowercase().contains(normalizedQuery) ||
          item.riskReason.lowercase().contains(normalizedQuery)
      }
      val matchesRisk = when (riskFilter) {
        CleanRiskFilter.ALL -> true
        CleanRiskFilter.SAFE_ONLY -> item.riskClassification == RiskClassification.SAFE_CANDIDATE
        CleanRiskFilter.REVIEW_ONLY -> item.riskClassification == RiskClassification.REVIEW_REQUIRED
        CleanRiskFilter.PROTECTED_ONLY -> item.riskClassification == RiskClassification.PROTECTED
      }
      val matchesType = when (typeFilter) {
        CleanMediaTypeFilter.ALL -> true
        CleanMediaTypeFilter.IMAGES -> item.category == FileCategory.IMAGES ||
          item.category == FileCategory.SCREENSHOTS ||
          (item.category == FileCategory.WHATSAPP_MEDIA && item.mimeType?.startsWith("image/") == true)
        CleanMediaTypeFilter.VIDEOS -> item.category == FileCategory.VIDEOS ||
          item.category == FileCategory.SCREEN_RECORDINGS ||
          (item.category == FileCategory.WHATSAPP_MEDIA && item.mimeType?.startsWith("video/") == true)
        CleanMediaTypeFilter.AUDIO -> item.category == FileCategory.AUDIO
        CleanMediaTypeFilter.DOCS -> item.category == FileCategory.DOCUMENTS
        CleanMediaTypeFilter.ARCHIVES -> item.category == FileCategory.ARCHIVES
        CleanMediaTypeFilter.CACHE_TEMP ->
          item.category == FileCategory.TEMP_CACHE ||
            item.category == FileCategory.EMPTY_DIRS ||
            item.category == FileCategory.BLANK_CORRUPTED
      }
      matchesQuery && matchesRisk && matchesType
    }

    when (sortOrder) {
      CleanSortOrder.RECOMMENDED -> searched.sortedWith(
        compareByDescending<IndexedFileItem> { it.cleanupScore }.thenByDescending { it.sizeBytes }
      )
      CleanSortOrder.SIZE_DESC -> searched.sortedByDescending { it.sizeBytes }
      CleanSortOrder.SIZE_ASC -> searched.sortedBy { it.sizeBytes }
      CleanSortOrder.DATE_DESC -> searched.sortedByDescending { it.modifiedAtMillis }
      CleanSortOrder.DATE_ASC -> searched.sortedBy { it.modifiedAtMillis }
      CleanSortOrder.NAME_ASC -> searched.sortedBy { it.name.lowercase() }
    }
  }

  val filteredDuplicateGroups = remember(state.duplicateGroups, normalizedQuery) {
    if (normalizedQuery.isEmpty()) state.duplicateGroups
    else state.duplicateGroups.filter { group ->
      group.items.any {
        it.name.lowercase().contains(normalizedQuery) ||
          it.parentPath.lowercase().contains(normalizedQuery)
      }
    }
  }

  val filteredApks = remember(state.apkMetadata, normalizedQuery, sortOrder) {
    val base = if (normalizedQuery.isEmpty()) {
      state.apkMetadata
    } else {
      state.apkMetadata.filter { apk ->
        (apk.appLabel?.lowercase()?.contains(normalizedQuery) == true) ||
          apk.fileItem.name.lowercase().contains(normalizedQuery) ||
          apk.fileItem.parentPath.lowercase().contains(normalizedQuery)
      }
    }
    when (sortOrder) {
      CleanSortOrder.SIZE_DESC -> base.sortedByDescending { it.fileItem.sizeBytes }
      CleanSortOrder.SIZE_ASC -> base.sortedBy { it.fileItem.sizeBytes }
      CleanSortOrder.NAME_ASC -> base.sortedBy { (it.appLabel ?: it.fileItem.name).lowercase() }
      else -> base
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
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Smart Clean",
                style = MaterialTheme.typography.headlineMedium,
                color = glass.textPrimary
              )
              Text(
                text = "Search, filter & tap any thumbnail to preview",
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary
              )
            }
            TallySpringIconButton(
              onClick = { showAdvancedFilters = !showAdvancedFilters },
              icon = Icons.Outlined.Tune,
              contentDescription = "Filter and sort options",
              tint = if (showAdvancedFilters || riskFilter != CleanRiskFilter.ALL || typeFilter != CleanMediaTypeFilter.ALL) {
                glass.accentBlue
              } else {
                glass.textPrimary
              },
              reduceMotion = reduceMotion,
              modifier = Modifier.testTag("toggle_filters_button")
            )
          }
        }

        // Search Bar
        item {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search file name, folder, extension (.pdf, .mp4)…") },
            leadingIcon = {
              Icon(Icons.Outlined.Search, contentDescription = "Search files", tint = glass.textSecondary)
            },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                TallySpringIconButton(
                  onClick = { searchQuery = "" },
                  icon = Icons.Outlined.Close,
                  contentDescription = "Clear search",
                  tint = glass.textSecondary,
                  reduceMotion = reduceMotion
                )
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = glass.glassCard,
              unfocusedContainerColor = glass.glassCard,
              focusedBorderColor = glass.accentBlue,
              unfocusedBorderColor = glass.hairlineStrong
            ),
            modifier = Modifier.fillMaxWidth().testTag("clean_search_input")
          )
        }

        // Category Pills
        item {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CleanCategoryFilter.entries) { filter ->
              TallyFilterChip(
                selected = activeFilter == filter,
                label = filter.label,
                accentColor = if (filter == CleanCategoryFilter.TOP_PICKS) glass.accentCoral else glass.accentBlue,
                reduceMotion = reduceMotion,
                onClick = { onSelectCategoryKey(filter.key) },
                modifier = Modifier.testTag("clean_filter_${filter.key.lowercase()}")
              )
            }
          }
        }

        // Expandable Filter & Sort Controls
        if (showAdvancedFilters) {
          item {
            GlassCard(
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              contentPadding = PaddingValues(14.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = "Safety & Risk",
                style = MaterialTheme.typography.labelLarge,
                color = glass.textPrimary
              )
              Spacer(modifier = Modifier.height(6.dp))
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CleanRiskFilter.entries) { rf ->
                  TallyFilterChip(
                    selected = riskFilter == rf,
                    label = rf.label,
                    reduceMotion = reduceMotion,
                    onClick = { riskFilter = rf }
                  )
                }
              }
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                text = "File Type",
                style = MaterialTheme.typography.labelLarge,
                color = glass.textPrimary
              )
              Spacer(modifier = Modifier.height(6.dp))
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CleanMediaTypeFilter.entries) { tf ->
                  TallyFilterChip(
                    selected = typeFilter == tf,
                    label = tf.label,
                    reduceMotion = reduceMotion,
                    onClick = { typeFilter = tf }
                  )
                }
              }
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                text = "Sort By",
                style = MaterialTheme.typography.labelLarge,
                color = glass.textPrimary
              )
              Spacer(modifier = Modifier.height(6.dp))
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CleanSortOrder.entries) { so ->
                  TallyFilterChip(
                    selected = sortOrder == so,
                    label = so.label,
                    reduceMotion = reduceMotion,
                    onClick = { sortOrder = so }
                  )
                }
              }
            }
          }
        }

        // Context Banner for active category + 1-Tap Quick Clean
        when (activeFilter) {
          CleanCategoryFilter.TOP_PICKS, CleanCategoryFilter.TEMP_CACHE -> {
            if (state.safeCandidates.isNotEmpty()) {
              val safeTotal = state.safeCandidates.sumOf { it.sizeBytes }
              item {
                StaggeredTallyReveal(index = 0, reduceMotion = reduceMotion) {
                  GlassCard(
                    elevated = true,
                    hapticsEnabled = haptics,
                    reduceMotion = reduceMotion,
                    modifier = Modifier.fillMaxWidth()
                  ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                          Text(
                            text = "${state.safeCandidates.size} verified temporary files",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textPrimary
                          )
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                          ) {
                            TallyRollingBytesText(
                              bytes = safeTotal,
                              style = MaterialTheme.typography.titleLarge,
                              color = glass.accentCoral,
                              reduceMotion = reduceMotion
                            )
                            Text(
                              text = "safe to clean",
                              style = MaterialTheme.typography.bodySmall,
                              color = glass.accentMint,
                              fontWeight = FontWeight.SemiBold
                            )
                          }
                          Text(
                            text = "Personal media, documents & APKs remain protected",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary
                          )
                        }
                        GlassActionButton(
                          text = "Review Safe",
                          icon = Icons.Outlined.CheckCircle,
                          isPrimary = false,
                          compact = true,
                          hapticsEnabled = haptics,
                          reduceMotion = reduceMotion,
                          onClick = { onReviewCleanup(state.safeCandidates) },
                          modifier = Modifier.testTag("review_safe_button")
                        )
                      }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                      GlassActionButton(
                        text = "Select Safe",
                        icon = Icons.Outlined.CheckCircle,
                        isPrimary = false,
                        compact = true,
                        hapticsEnabled = haptics,
                        reduceMotion = reduceMotion,
                        onClick = onSelectAllSafe,
                        modifier = Modifier.weight(0.9f).testTag("select_safe_button")
                      )
                      GlassActionButton(
                        text = if (state.isDeleting) {
                          "Cleaning ${state.cleanupProcessedCount}/${state.cleanupTotalCount}…"
                        } else {
                          "Quick Clean (${FormatUtils.formatBytes(safeTotal)})"
                        },
                        icon = Icons.Outlined.Bolt,
                        enabled = !state.isDeleting,
                        hapticsEnabled = haptics,
                        reduceMotion = reduceMotion,
                        onClick = onQuickCleanSafe,
                        modifier = Modifier.weight(1.3f).testTag("quick_clean_safe_button")
                      )
                    }
                  }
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
                      text = "Pick photos with Android Photo Picker to find exact copies.",
                      style = MaterialTheme.typography.bodySmall,
                      color = glass.textSecondary
                    )
                  }
                  GlassActionButton(
                    text = "Pick Photos",
                    icon = Icons.Outlined.PhotoLibrary,
                    isPrimary = false,
                    compact = true,
                    hapticsEnabled = haptics,
                    reduceMotion = reduceMotion,
                    onClick = onLaunchPhotoPicker
                  )
                }
                if (filteredDuplicateGroups.isNotEmpty()) {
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
                    TallyFilterChip(
                      selected = thresholdMb == mb,
                      label = "$mb MB",
                      reduceMotion = reduceMotion,
                      onClick = { onSetLargeThresholdMb(mb) }
                    )
                  }
                }
              }
            }
          }
          else -> Unit
        }

        // Visible results bar for quick batch selection
        val specialTabs = setOf(
          CleanCategoryFilter.DUPLICATES,
          CleanCategoryFilter.SIMILAR,
          CleanCategoryFilter.BLURRY,
          CleanCategoryFilter.APKS,
          CleanCategoryFilter.TRASH
        )
        if (activeFilter !in specialTabs && filteredFiles.isNotEmpty()) {
          item {
            val safeVisibleCount = remember(filteredFiles) {
              filteredFiles.count { it.riskClassification == RiskClassification.SAFE_CANDIDATE }
            }
            val allVisibleSelected = filteredFiles.all { it.uniqueKey in state.selectedKeys }
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "${filteredFiles.size} file(s) • ${FormatUtils.formatBytes(filteredFiles.sumOf { it.sizeBytes })}",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
              )
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (safeVisibleCount > 0) {
                  GlassActionButton(
                    text = "Safe ($safeVisibleCount)",
                    isPrimary = false,
                    compact = true,
                    hapticsEnabled = haptics,
                    reduceMotion = reduceMotion,
                    onClick = { onSelectItems(filteredFiles) },
                    modifier = Modifier.testTag("select_visible_safe_button")
                  )
                }
                GlassActionButton(
                  text = if (allVisibleSelected) "Deselect All" else "Select All",
                  isPrimary = false,
                  compact = true,
                  hapticsEnabled = haptics,
                  reduceMotion = reduceMotion,
                  onClick = { onToggleSelectAll(filteredFiles) },
                  modifier = Modifier.testTag("select_all_visible_button")
                )
              }
            }
          }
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
            if (filteredDuplicateGroups.isEmpty()) {
              item {
                EmptyCleanCard(
                  hasScanned = state.latestSession != null,
                  message = if (normalizedQuery.isNotEmpty()) "No duplicates matching \"$searchQuery\"." else "No exact duplicate files found yet.",
                  onScan = onStartDeepScan
                )
              }
            } else {
              val allDupItems = filteredDuplicateGroups.flatMap { it.items }
              val allDupSelected = allDupItems.isNotEmpty() && allDupItems.all { it.uniqueKey in state.selectedKeys }
              item {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = "${filteredDuplicateGroups.size} group(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary,
                    fontWeight = FontWeight.SemiBold
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassActionButton(
                      text = "Select Extras",
                      isPrimary = false,
                      compact = true,
                      hapticsEnabled = haptics,
                      reduceMotion = reduceMotion,
                      onClick = onSelectAllDuplicateExtras
                    )
                    GlassActionButton(
                      text = if (allDupSelected) "Deselect All" else "Select All",
                      isPrimary = false,
                      compact = true,
                      hapticsEnabled = haptics,
                      reduceMotion = reduceMotion,
                      onClick = { onToggleSelectAll(allDupItems) }
                    )
                  }
                }
              }
              items(filteredDuplicateGroups, key = { "${it.fileSizeBytes}_${it.sha256}" }) { group ->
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
          CleanCategoryFilter.SIMILAR -> {
            if (state.similarPhotoGroups.isEmpty()) {
              item {
                EmptyCleanCard(
                  hasScanned = state.latestSession != null,
                  message = "No burst/similar photo clusters detected in your recent photos.",
                  onScan = onStartDeepScan
                )
              }
            } else {
              val allSimilarItems = state.similarPhotoGroups.flatMap { it.items }
              val allSimilarSelected = allSimilarItems.isNotEmpty() && allSimilarItems.all { it.uniqueKey in state.selectedKeys }
              item {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = "${state.similarPhotoGroups.size} group(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary,
                    fontWeight = FontWeight.SemiBold
                  )
                  GlassActionButton(
                    text = if (allSimilarSelected) "Deselect All" else "Select All",
                    isPrimary = false,
                    compact = true,
                    hapticsEnabled = haptics,
                    reduceMotion = reduceMotion,
                    onClick = { onToggleSelectAll(allSimilarItems) }
                  )
                }
              }
              items(state.similarPhotoGroups, key = { it.groupId }) { group ->
                SimilarPhotoGroupCard(
                  group = group,
                  selectedKeys = state.selectedKeys,
                  haptics = haptics,
                  reduceMotion = reduceMotion,
                  onToggleSelect = onToggleSelect,
                  onKeepBest = { onSelectSimilarExtras(group) },
                  onPreview = onPreviewItem
                )
              }
            }
          }
          CleanCategoryFilter.BLURRY -> {
            if (state.blurryPhotos.isEmpty()) {
              item {
                EmptyCleanCard(
                  hasScanned = state.latestSession != null,
                  message = "No blurry camera shots detected.",
                  onScan = onStartDeepScan
                )
              }
            } else {
              val blurryItems = state.blurryPhotos.map { it.item }
              val allBlurrySelected = blurryItems.all { it.uniqueKey in state.selectedKeys }
              item {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = "${blurryItems.size} blurry shot(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary,
                    fontWeight = FontWeight.SemiBold
                  )
                  GlassActionButton(
                    text = if (allBlurrySelected) "Deselect All" else "Select All",
                    isPrimary = false,
                    compact = true,
                    hapticsEnabled = haptics,
                    reduceMotion = reduceMotion,
                    onClick = { onToggleSelectAll(blurryItems) }
                  )
                }
              }
              items(state.blurryPhotos, key = { it.item.uniqueKey }) { candidate ->
                BlurryPhotoGlassCard(
                  candidate = candidate,
                  isSelected = candidate.item.uniqueKey in state.selectedKeys,
                  haptics = haptics,
                  reduceMotion = reduceMotion,
                  onToggleSelect = { onToggleSelect(candidate.item.uniqueKey) },
                  onPreview = { onPreviewItem(candidate.item) }
                )
              }
            }
          }
          CleanCategoryFilter.APKS -> {
            if (filteredApks.isEmpty()) {
              item {
                EmptyCleanCard(
                  hasScanned = state.latestSession != null,
                  message = if (normalizedQuery.isNotEmpty()) "No APKs matching \"$searchQuery\"." else "No APK installer files found.",
                  onScan = onStartDeepScan
                )
              }
            } else {
              val apkItems = filteredApks.map { it.fileItem }
              val allApksSelected = apkItems.all { it.uniqueKey in state.selectedKeys }
              item {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = "${apkItems.size} APK file(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary,
                    fontWeight = FontWeight.SemiBold
                  )
                  GlassActionButton(
                    text = if (allApksSelected) "Deselect All" else "Select All",
                    isPrimary = false,
                    compact = true,
                    hapticsEnabled = haptics,
                    reduceMotion = reduceMotion,
                    onClick = { onToggleSelectAll(apkItems) }
                  )
                }
              }
              items(filteredApks, key = { it.fileItem.uniqueKey }) { apk ->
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
          CleanCategoryFilter.TRASH -> {
            if (state.recycleBinItems.isNotEmpty()) {
              val allTrashIds = state.recycleBinItems.map { it.id }.toSet()
              val activeTrashSelection = selectedTrashIds.intersect(allTrashIds)
              val allTrashSelected = allTrashIds.isNotEmpty() && activeTrashSelection.size == allTrashIds.size
              item {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = "${state.recycleBinItems.size} item(s) • Auto-purged after 30 days",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary,
                    modifier = Modifier.weight(1f)
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassActionButton(
                      text = if (allTrashSelected) "Deselect All" else "Select All",
                      isPrimary = false,
                      compact = true,
                      hapticsEnabled = haptics,
                      reduceMotion = reduceMotion,
                      onClick = {
                        selectedTrashIds = if (allTrashSelected) emptySet() else allTrashIds
                      }
                    )
                    GlassActionButton(
                      text = "Empty All",
                      isDestructive = true,
                      compact = true,
                      hapticsEnabled = haptics,
                      reduceMotion = reduceMotion,
                      onClick = {
                        selectedTrashIds = emptySet()
                        onEmptyRecycleBin()
                      }
                    )
                  }
                }
              }
              if (activeTrashSelection.isNotEmpty()) {
                val selectedTrashList = state.recycleBinItems.filter { it.id in activeTrashSelection }
                item {
                  GlassCard(elevated = true, hapticsEnabled = haptics, reduceMotion = reduceMotion, contentPadding = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Text(
                        text = "${selectedTrashList.size} selected",
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.textPrimary
                      )
                      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlassActionButton(
                          text = "Restore (${selectedTrashList.size})",
                          isPrimary = false,
                          compact = true,
                          hapticsEnabled = haptics,
                          reduceMotion = reduceMotion,
                          onClick = {
                            onRestoreTrashItems(selectedTrashList)
                            selectedTrashIds = emptySet()
                          }
                        )
                        GlassActionButton(
                          text = "Delete (${selectedTrashList.size})",
                          isDestructive = true,
                          compact = true,
                          hapticsEnabled = haptics,
                          reduceMotion = reduceMotion,
                          onClick = {
                            onPurgeTrashItems(selectedTrashList)
                            selectedTrashIds = emptySet()
                          }
                        )
                      }
                    }
                  }
                }
              }
              items(state.recycleBinItems, key = { it.id }) { trash ->
                RecycleBinRowCard(
                  item = trash,
                  selected = trash.id in activeTrashSelection,
                  haptics = haptics,
                  reduceMotion = reduceMotion,
                  onToggleSelect = {
                    selectedTrashIds = if (trash.id in activeTrashSelection) {
                      activeTrashSelection - trash.id
                    } else {
                      activeTrashSelection + trash.id
                    }
                  },
                  onRestore = { onRestoreTrashItem(trash) },
                  onPurge = { onPurgeTrashItem(trash) }
                )
              }
            } else {
              item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                  ) {
                    Icon(Icons.Outlined.RestoreFromTrash, contentDescription = null, tint = glass.accentMint)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Recycle Bin is empty", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text(
                      text = "Use Trash on selected files to keep a 30-day safety copy before permanent removal.",
                      style = MaterialTheme.typography.bodySmall,
                      color = glass.textSecondary
                    )
                  }
                }
              }
            }
          }
          else -> {
            if (filteredFiles.isEmpty()) {
              item {
                EmptyCleanCard(
                  hasScanned = state.latestSession != null,
                  message = if (normalizedQuery.isNotEmpty()) {
                    "No files matching \"$searchQuery\" in ${activeFilter.label}."
                  } else {
                    "Nothing found in ${activeFilter.label}."
                  },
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
          processedCount = state.cleanupProcessedCount,
          totalCount = state.cleanupTotalCount,
          haptics = haptics,
          reduceMotion = reduceMotion,
          onClear = onClearSelection,
          onMoveToTrash = { onMoveToTrash(state.selectedItems) },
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
        size = 50.dp,
        onClick = onPreview
      )
      Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
        val typeTag = remember(item.uniqueKey) {
          when {
            item.isDirectory -> "Folder"
            item.extension.isNotBlank() -> "${item.category.label} • .${item.extension.uppercase()}"
            else -> item.category.label
          }
        }
        Text(
          text = item.name,
          style = MaterialTheme.typography.titleMedium,
          color = glass.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = item.fullPathOrUri,
          style = MaterialTheme.typography.labelSmall,
          color = glass.textTertiary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "$typeTag — ${item.riskReason}",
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
          val sizeDisplay = if (item.isDirectory) {
            "Empty folder"
          } else if (item.sizeBytes < 1024L) {
            FormatUtils.formatExactBytes(item.sizeBytes)
          } else {
            "${FormatUtils.formatBinaryBytes(item.sizeBytes)} (${FormatUtils.formatDecimalBytes(item.sizeBytes)})"
          }
          Text(
            text = sizeDisplay,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "Modified ${FormatUtils.formatDateTime(item.modifiedAtMillis)} • ${item.confidenceLabel} (${item.confidencePercent}%) • ${item.detectionSource}",
          style = MaterialTheme.typography.labelSmall,
          color = glass.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      TallySpringIconButton(
        onClick = onPreview,
        icon = Icons.Outlined.Visibility,
        contentDescription = "Preview file",
        tint = glass.textSecondary,
        reduceMotion = reduceMotion
      )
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
          compact = true,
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
        FileThumbnailTile(item = item, size = 44.dp, onClick = { onPreview(item) })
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
        TallySpringIconButton(
          onClick = { onPreview(item) },
          icon = Icons.Outlined.Visibility,
          contentDescription = "Preview copy",
          tint = glass.textSecondary,
          reduceMotion = reduceMotion
        )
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
      FileThumbnailTile(item = apk.fileItem, size = 48.dp, onClick = onPreview)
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
        if (!apk.securityWarning.isNullOrBlank()) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(top = 2.dp)
          ) {
            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = glass.dangerRed, modifier = Modifier.size(14.dp))
            Text(
              text = apk.securityWarning,
              style = MaterialTheme.typography.labelSmall,
              color = glass.dangerRed
            )
          }
        } else if (apk.sensitivePermissions.isNotEmpty()) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(top = 2.dp)
          ) {
            Icon(Icons.Outlined.Shield, contentDescription = null, tint = glass.textSecondary, modifier = Modifier.size(13.dp))
            Text(
              text = "Permissions: ${apk.sensitivePermissions.take(3).joinToString(", ")}",
              style = MaterialTheme.typography.labelSmall,
              color = glass.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
        Text(
          text = buildString {
            append(apk.fileItem.parentPath)
            if (!apk.signingSha256.isNullOrBlank()) {
              append(" • Sig ${apk.signingSha256}")
            }
          },
          style = MaterialTheme.typography.bodySmall,
          color = glass.textTertiary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
private fun SimilarPhotoGroupCard(
  group: SimilarPhotoGroup,
  selectedKeys: Set<String>,
  haptics: Boolean,
  reduceMotion: Boolean,
  onToggleSelect: (String) -> Unit,
  onKeepBest: () -> Unit,
  onPreview: (IndexedFileItem) -> Unit
) {
  val glass = LocalGlassTokens.current
  GlassCard(hapticsEnabled = haptics, reduceMotion = reduceMotion, modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "${group.items.size} visually similar photos",
          style = MaterialTheme.typography.titleMedium,
          color = glass.textPrimary
        )
        Text(
          text = "Potential savings ${FormatUtils.formatBytes(group.potentialSavingsBytes)}",
          style = MaterialTheme.typography.bodySmall,
          color = glass.accentSky,
          fontWeight = FontWeight.SemiBold
        )
      }
      GlassActionButton(
        text = "Keep Best",
        isPrimary = false,
        compact = true,
        hapticsEnabled = haptics,
        reduceMotion = reduceMotion,
        onClick = onKeepBest
      )
    }
    Spacer(modifier = Modifier.height(8.dp))
    group.items.forEachIndexed { idx, item ->
      Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Checkbox(
          checked = item.uniqueKey in selectedKeys,
          onCheckedChange = { onToggleSelect(item.uniqueKey) }
        )
        FileThumbnailTile(item = item, size = 48.dp, onClick = { onPreview(item) })
        Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
          Text(
            text = if (idx == 0) "${item.name} (Largest / Best)" else item.name,
            style = MaterialTheme.typography.bodyMedium,
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = "${FormatUtils.formatBytes(item.sizeBytes)} • ${item.parentPath}",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}

@Composable
private fun BlurryPhotoGlassCard(
  candidate: BlurryPhotoCandidate,
  isSelected: Boolean,
  haptics: Boolean,
  reduceMotion: Boolean,
  onToggleSelect: () -> Unit,
  onPreview: () -> Unit
) {
  val glass = LocalGlassTokens.current
  val item = candidate.item
  GlassCard(
    selected = isSelected,
    onClick = onToggleSelect,
    hapticsEnabled = haptics,
    reduceMotion = reduceMotion,
    contentPadding = PaddingValues(12.dp),
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Checkbox(checked = isSelected, onCheckedChange = { onToggleSelect() })
      FileThumbnailTile(item = item, size = 50.dp, onClick = onPreview)
      Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
        Text(
          text = item.name,
          style = MaterialTheme.typography.titleMedium,
          color = glass.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "${candidate.summary} • ${FormatUtils.formatBytes(item.sizeBytes)}",
          style = MaterialTheme.typography.bodySmall,
          color = glass.warningAmber
        )
      }
      TallySpringIconButton(
        onClick = onPreview,
        icon = Icons.Outlined.Visibility,
        contentDescription = "Preview",
        tint = glass.textSecondary,
        reduceMotion = reduceMotion
      )
    }
  }
}

@Composable
private fun RecycleBinRowCard(
  item: RecycleBinEntity,
  selected: Boolean,
  haptics: Boolean,
  reduceMotion: Boolean,
  onToggleSelect: () -> Unit,
  onRestore: () -> Unit,
  onPurge: () -> Unit
) {
  val glass = LocalGlassTokens.current
  GlassCard(
    selected = selected,
    onClick = onToggleSelect,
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
      Checkbox(checked = selected, onCheckedChange = { onToggleSelect() })
      Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
        Text(
          text = item.originalName,
          style = MaterialTheme.typography.titleMedium,
          color = glass.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "${FormatUtils.formatBytes(item.sizeBytes)} • Expires ${FormatUtils.formatShortDate(item.expiresAtMillis)}",
          style = MaterialTheme.typography.bodySmall,
          color = glass.textSecondary
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        GlassActionButton(
          text = "Restore",
          isPrimary = false,
          compact = true,
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          onClick = onRestore
        )
        TallySpringIconButton(
          onClick = onPurge,
          icon = Icons.Outlined.DeleteOutline,
          contentDescription = "Delete forever",
          tint = glass.dangerRed,
          reduceMotion = reduceMotion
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
  processedCount: Int,
  totalCount: Int,
  haptics: Boolean,
  reduceMotion: Boolean,
  onClear: () -> Unit,
  onMoveToTrash: () -> Unit,
  onReview: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  GlassCard(
    elevated = true,
    cornerRadius = 24.dp,
    hapticsEnabled = haptics,
    reduceMotion = reduceMotion,
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    modifier = modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = if (isDeleting) {
            if (totalCount > 0) "Cleaning $processedCount / $totalCount…" else "Cleaning…"
          } else {
            "$selectedCount selected"
          },
          style = MaterialTheme.typography.titleMedium,
          color = glass.textPrimary
        )
        TallyRollingBytesText(
          bytes = selectedBytes,
          style = MaterialTheme.typography.bodySmall,
          color = glass.accentBlue,
          fontWeight = FontWeight.SemiBold,
          reduceMotion = reduceMotion
        )
        if (isDeleting && totalCount > 0) {
          Spacer(modifier = Modifier.height(6.dp))
          TallyCapsuleGauge(
            fraction = processedCount.toFloat() / totalCount.toFloat(),
            fillColor = glass.accentCoral,
            secondaryColor = glass.accentMint,
            height = 12.dp,
            reduceMotion = reduceMotion
          )
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TallySpringIconButton(
          onClick = onClear,
          enabled = !isDeleting,
          icon = Icons.Outlined.Close,
          contentDescription = "Clear selection",
          tint = glass.textSecondary,
          reduceMotion = reduceMotion
        )
        GlassActionButton(
          text = "Trash",
          isPrimary = false,
          compact = true,
          enabled = !isDeleting && selectedCount > 0,
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          onClick = onMoveToTrash
        )
        GlassActionButton(
          text = if (isDeleting) "…" else "Clean",
          icon = Icons.Outlined.DeleteOutline,
          isDestructive = true,
          compact = true,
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
