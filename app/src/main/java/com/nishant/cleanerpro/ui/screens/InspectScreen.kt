package com.nishant.cleanerpro.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nishant.cleanerpro.domain.model.ApkMetadata
import com.nishant.cleanerpro.domain.model.DuplicateGroup
import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.CleanerUiState
import com.nishant.cleanerpro.ui.LargeFileSort
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens
import java.io.File

@Composable
fun InspectScreen(
  state: CleanerUiState,
  selectedTab: Int,
  onSelectTab: (Int) -> Unit,
  isExpandedWidth: Boolean,
  onToggleSelect: (String) -> Unit,
  onSelectDuplicateExtras: (DuplicateGroup) -> Unit,
  onClearSelection: () -> Unit,
  onReviewCleanup: (List<IndexedFileItem>) -> Unit,
  onSetLargeThresholdMb: (Long) -> Unit,
  onLaunchPhotoPicker: () -> Unit,
  modifier: Modifier = Modifier
) {
  val tabs = listOf("Duplicates", "Large Files", "APKs")

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = if (isExpandedWidth) 1040.dp else 640.dp)
        .fillMaxSize()
    ) {
      Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
        Text(
          text = "Inspect & Analyze",
          style = MaterialTheme.typography.headlineMedium
        )
        Spacer(modifier = Modifier.height(10.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          tabs.forEachIndexed { index, label ->
            SegmentedButton(
              selected = selectedTab == index,
              onClick = { onSelectTab(index) },
              shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
              modifier = Modifier.testTag("inspect_tab_$index")
            ) {
              Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }

      Box(modifier = Modifier.weight(1f)) {
        when (selectedTab) {
          0 -> DuplicatesTab(
            state = state,
            onToggleSelect = onToggleSelect,
            onSelectExtras = onSelectDuplicateExtras,
            onLaunchPhotoPicker = onLaunchPhotoPicker
          )
          1 -> LargeFilesTab(
            state = state,
            onToggleSelect = onToggleSelect,
            onSetLargeThresholdMb = onSetLargeThresholdMb
          )
          else -> ApkManagerTab(
            state = state,
            onToggleSelect = onToggleSelect,
            onDeleteSingleApk = { onReviewCleanup(listOf(it)) }
          )
        }
      }

      AnimatedVisibility(visible = state.selectedItems.isNotEmpty()) {
        SelectionActionBar(
          selectedCount = state.selectedItems.size,
          selectedBytes = state.selectedTotalBytes,
          onClear = onClearSelection,
          onReview = { onReviewCleanup(state.selectedItems) },
          modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 88.dp)
        )
      }
    }
  }
}

@Composable
private fun DuplicatesTab(
  state: CleanerUiState,
  onToggleSelect: (String) -> Unit,
  onSelectExtras: (DuplicateGroup) -> Unit,
  onLaunchPhotoPicker: () -> Unit
) {
  val glass = LocalGlassTokens.current
  LazyColumn(
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
              text = "Zero-Permission Photo Compare",
              style = MaterialTheme.typography.titleMedium
            )
            Text(
              text = "Pick photos or videos with Android Photo Picker to verify exact SHA-256 duplicates without storage permissions.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          GlassActionButton(
            text = "Pick Media",
            icon = Icons.Outlined.PhotoLibrary,
            isPrimary = false,
            onClick = onLaunchPhotoPicker,
            modifier = Modifier.testTag("photo_picker_compare_button")
          )
        }
        if (state.photoPickerItems.isNotEmpty()) {
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "Picked ${state.photoPickerItems.size} item(s) • ${state.photoPickerDuplicates.size} exact duplicate group(s)",
            style = MaterialTheme.typography.bodySmall,
            color = glass.accentBlue,
            fontWeight = FontWeight.SemiBold
          )
        }
      }
    }

    if (state.photoPickerDuplicates.isNotEmpty()) {
      items(state.photoPickerDuplicates, key = { "picker_${it.sha256}" }) { group ->
        DuplicateGroupCard(
          group = group,
          selectedKeys = state.selectedKeys,
          readOnlyNotice = "Selected via Photo Picker (read-only). Use system Gallery or Deep Scan to manage files.",
          onToggleSelect = {},
          onSelectExtras = {}
        )
      }
    }

    if (state.duplicateGroups.isEmpty()) {
      item {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = glass.accentIndigo)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "No SHA-256 confirmed duplicates indexed",
              style = MaterialTheme.typography.titleMedium
            )
            Text(
              text = "Duplicates are grouped by byte size and verified with SHA-256. Never auto-deletes all copies.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    } else {
      items(state.duplicateGroups, key = { "${it.fileSizeBytes}_${it.sha256}" }) { group ->
        DuplicateGroupCard(
          group = group,
          selectedKeys = state.selectedKeys,
          readOnlyNotice = null,
          onToggleSelect = onToggleSelect,
          onSelectExtras = { onSelectExtras(group) }
        )
      }
    }

    item { Spacer(modifier = Modifier.height(92.dp)) }
  }
}

@Composable
private fun DuplicateGroupCard(
  group: DuplicateGroup,
  selectedKeys: Set<String>,
  readOnlyNotice: String?,
  onToggleSelect: (String) -> Unit,
  onSelectExtras: () -> Unit
) {
  val glass = LocalGlassTokens.current
  GlassCard(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "${group.items.size} identical copies • ${FormatUtils.formatBytes(group.fileSizeBytes)} each",
          style = MaterialTheme.typography.titleMedium
        )
        Text(
          text = "SHA-256: ${group.sha256.take(16)}… • Reclaimable: ${FormatUtils.formatBytes(group.wastedBytes)}",
          style = MaterialTheme.typography.labelSmall,
          color = glass.accentIndigo
        )
      }
      if (readOnlyNotice == null) {
        GlassActionButton(
          text = "Keep 1",
          isPrimary = false,
          onClick = onSelectExtras
        )
      }
    }

    if (readOnlyNotice != null) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = readOnlyNotice,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }

    Spacer(modifier = Modifier.height(10.dp))
    group.items.forEachIndexed { index, item ->
      val checked = item.uniqueKey in selectedKeys
      Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (readOnlyNotice == null) {
          Checkbox(
            checked = checked,
            onCheckedChange = { onToggleSelect(item.uniqueKey) }
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (index == 0) "${item.name} (Primary copy)" else item.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = item.fullPathOrUri,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}

@Composable
private fun LargeFilesTab(
  state: CleanerUiState,
  onToggleSelect: (String) -> Unit,
  onSetLargeThresholdMb: (Long) -> Unit
) {
  val glass = LocalGlassTokens.current
  var sortMode by remember { mutableStateOf(LargeFileSort.SIZE_DESC) }
  var selectedCategory by remember { mutableStateOf<FileCategory?>(null) }

  val thresholdMb = state.settings.largeFileThresholdBytes / (1024L * 1024L)
  val largeFiles = remember(state.indexedFiles, state.settings.largeFileThresholdBytes, sortMode, selectedCategory) {
    val base = state.indexedFiles.filter {
      !it.isDirectory &&
        it.sizeBytes >= state.settings.largeFileThresholdBytes &&
        (selectedCategory == null || it.category == selectedCategory)
    }
    when (sortMode) {
      LargeFileSort.SIZE_DESC -> base.sortedByDescending { it.sizeBytes }
      LargeFileSort.DATE_DESC -> base.sortedByDescending { it.modifiedAtMillis }
      LargeFileSort.NAME_ASC -> base.sortedBy { it.name.lowercase() }
    }
  }

  LazyColumn(
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "Minimum Size Threshold (${thresholdMb} MB)",
          style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(listOf(10L, 50L, 100L, 250L)) { mb ->
            FilterChip(
              selected = thresholdMb == mb,
              onClick = { onSetLargeThresholdMb(mb) },
              label = { Text("${mb} MB") }
            )
          }
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(LargeFileSort.entries) { mode ->
            val label = when (mode) {
              LargeFileSort.SIZE_DESC -> "Largest"
              LargeFileSort.DATE_DESC -> "Newest"
              LargeFileSort.NAME_ASC -> "Name"
            }
            FilterChip(
              selected = sortMode == mode,
              onClick = { sortMode = mode },
              label = { Text(label) }
            )
          }
          item {
            FilterChip(
              selected = selectedCategory == null,
              onClick = { selectedCategory = null },
              label = { Text("All Types") }
            )
          }
          items(listOf(FileCategory.VIDEOS, FileCategory.ARCHIVES, FileCategory.DOCUMENTS, FileCategory.IMAGES)) { cat ->
            FilterChip(
              selected = selectedCategory == cat,
              onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
              label = { Text(cat.label) }
            )
          }
        }
      }
    }

    if (largeFiles.isEmpty()) {
      item {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Icon(Icons.Outlined.Storage, contentDescription = null, tint = glass.accentBlue)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "No indexed files >= ${thresholdMb} MB",
              style = MaterialTheme.typography.titleMedium
            )
            Text(
              text = "Lower the threshold or run Deep Scan to inspect larger files.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    } else {
      items(largeFiles, key = { it.uniqueKey }) { item ->
        val selected = item.uniqueKey in state.selectedKeys
        val previewModel = remember(item.uniqueKey) {
          if (item.category == FileCategory.IMAGES || item.category == FileCategory.VIDEOS) {
            val f = File(item.fullPathOrUri)
            if (f.exists() && f.canRead()) f else item.contentUri
          } else {
            null
          }
        }
        GlassCard(
          selected = selected,
          onClick = { onToggleSelect(item.uniqueKey) },
          modifier = Modifier.fillMaxWidth(),
          contentPadding = PaddingValues(14.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Checkbox(checked = selected, onCheckedChange = { onToggleSelect(item.uniqueKey) })
            if (previewModel != null) {
              AsyncImage(
                model = previewModel,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(46.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(glass.glassSurfaceSubtle)
              )
            }
            Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
              Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = "${FormatUtils.formatBytes(item.sizeBytes)} • ${item.category.label} • ${FormatUtils.formatShortDate(item.modifiedAtMillis)}",
                style = MaterialTheme.typography.bodySmall,
                color = glass.accentBlue,
                fontWeight = FontWeight.SemiBold
              )
              Text(
                text = item.fullPathOrUri,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(92.dp)) }
  }
}

@Composable
private fun ApkManagerTab(
  state: CleanerUiState,
  onToggleSelect: (String) -> Unit,
  onDeleteSingleApk: (IndexedFileItem) -> Unit
) {
  val glass = LocalGlassTokens.current
  LazyColumn(
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    if (state.apkMetadata.isEmpty()) {
      item {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Icon(Icons.Outlined.Android, contentDescription = null, tint = glass.reviewAmber)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "No APK installers indexed",
              style = MaterialTheme.typography.titleMedium
            )
            Text(
              text = "Grant a SAF folder (such as Downloads) or Shared Storage access to inspect .apk installers.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    } else {
      items(state.apkMetadata, key = { it.fileItem.uniqueKey }) { apk ->
        ApkItemCard(
          apk = apk,
          selected = apk.fileItem.uniqueKey in state.selectedKeys,
          onToggleSelect = { onToggleSelect(apk.fileItem.uniqueKey) },
          onDelete = { onDeleteSingleApk(apk.fileItem) }
        )
      }
    }
    item { Spacer(modifier = Modifier.height(92.dp)) }
  }
}

@Composable
private fun ApkItemCard(
  apk: ApkMetadata,
  selected: Boolean,
  onToggleSelect: () -> Unit,
  onDelete: () -> Unit
) {
  val glass = LocalGlassTokens.current
  GlassCard(
    selected = selected,
    onClick = onToggleSelect,
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Checkbox(checked = selected, onCheckedChange = { onToggleSelect() })
      Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
        Text(
          text = apk.appLabel ?: apk.fileItem.name,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = buildString {
            append(apk.packageName ?: apk.fileItem.name)
            if (!apk.versionName.isNullOrBlank()) append(" • v${apk.versionName}")
            if (apk.versionCode != null) append(" (${apk.versionCode})")
          },
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "${FormatUtils.formatBytes(apk.fileItem.sizeBytes)} • ${apk.statusSummary}",
          style = MaterialTheme.typography.bodySmall,
          color = if (apk.isAlreadyInstalled) glass.safeTeal else glass.reviewAmber,
          fontWeight = FontWeight.SemiBold
        )
        Text(
          text = apk.fileItem.fullPathOrUri,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      IconButton(onClick = onDelete) {
        Icon(
          imageVector = Icons.Outlined.DeleteOutline,
          contentDescription = "Delete APK installer",
          tint = glass.dangerRose
        )
      }
    }
  }
}
