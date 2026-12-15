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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.VerticalSplit
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.domain.model.FileBrowserEntry
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.CleanerUiState
import com.nishant.cleanerpro.ui.FileManagerPaneState
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.components.LocalSensoryFeedback
import com.nishant.cleanerpro.ui.components.SkeletonGlassRow
import com.nishant.cleanerpro.ui.components.TallyFilterChip
import com.nishant.cleanerpro.ui.components.TallySpringIconButton
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens
import java.io.File

private enum class FileSortOption(val label: String) {
  NAME_ASC("Name"),
  SIZE_DESC("Largest"),
  DATE_DESC("Newest")
}

@Composable
fun FilesScreen(
  state: CleanerUiState,
  isExpandedWidth: Boolean,
  onBrowsePath: (isSecondary: Boolean, path: String) -> Unit,
  onBrowseSafTree: (isSecondary: Boolean, treeUri: String, label: String) -> Unit,
  onNavigateUp: (isSecondary: Boolean) -> Unit,
  onToggleSelect: (isSecondary: Boolean, key: String) -> Unit,
  onSelectAll: (isSecondary: Boolean, visibleKeys: List<String>) -> Unit,
  onClearSelection: (isSecondary: Boolean) -> Unit,
  onCreateFolder: (isSecondary: Boolean, name: String) -> Unit,
  onRenameEntry: (isSecondary: Boolean, entry: FileBrowserEntry, newName: String) -> Unit,
  onBatchRenameSelected: (isSecondary: Boolean, prefix: String) -> Unit,
  onCopyOrMoveBetweenPanes: (fromSecondary: Boolean, move: Boolean) -> Unit,
  onMoveSelectedToTrash: (isSecondary: Boolean) -> Unit,
  onDeleteSelectedPermanently: (isSecondary: Boolean) -> Unit,
  onMoveEntryToTrash: (isSecondary: Boolean, entry: FileBrowserEntry) -> Unit,
  onDeleteEntryPermanently: (isSecondary: Boolean, entry: FileBrowserEntry) -> Unit,
  onCompressSelectedToZip: (isSecondary: Boolean, zipName: String) -> Unit,
  onInspectArchive: (FileBrowserEntry) -> Unit,
  onExtractArchive: (isSecondary: Boolean, entry: FileBrowserEntry) -> Unit,
  onDismissArchiveInspect: () -> Unit,
  onToggleFavoriteFolder: (pathOrUri: String, displayName: String, isSafTree: Boolean) -> Unit,
  onLockEntryInVault: (isSecondary: Boolean, entry: FileBrowserEntry) -> Unit,
  onOpenEntryExternal: (FileBrowserEntry) -> Unit,
  onShareEntry: (FileBrowserEntry) -> Unit,
  onShareSelected: (isSecondary: Boolean) -> Unit,
  onSetDualPane: (Boolean) -> Unit,
  onSetGridMode: (Boolean) -> Unit,
  onAddSafFolder: () -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val sensory = LocalSensoryFeedback.current
  val haptics = state.settings.hapticsEnabled
  val reduceMotion = state.settings.reduceMotion
  val dualPane = state.settings.dualPaneFiles
  val gridMode = state.settings.fileGridMode

  var activePaneIdx by rememberSaveable { mutableIntStateOf(0) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var sortOption by rememberSaveable { mutableStateOf(FileSortOption.NAME_ASC) }

  var showCreateFolderDialog by remember { mutableStateOf(false) }
  var showBatchRenameDialog by remember { mutableStateOf(false) }
  var showZipDialog by remember { mutableStateOf(false) }
  var showPermanentDeleteDialog by remember { mutableStateOf(false) }
  var singleDeleteTarget by remember { mutableStateOf<Pair<Boolean, FileBrowserEntry>?>(null) }
  var renameTarget by remember { mutableStateOf<Pair<Boolean, FileBrowserEntry>?>(null) }

  val targetIsSecondary = dualPane && activePaneIdx == 1
  val activePane = if (targetIsSecondary) state.secondaryPane else state.primaryPane

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = if (isExpandedWidth) 1140.dp else 640.dp)
        .fillMaxSize()
        .padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      // Header + Toolbar
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "File Manager",
            style = MaterialTheme.typography.headlineMedium,
            color = glass.textPrimary
          )
          Text(
            text = if (dualPane) "Dual-Pane • Copy & Move across folders" else "Browse, ZIP/RAR inspect, Vault & Trash",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
          )
        }
        Row {
          TallySpringIconButton(
            onClick = { showCreateFolderDialog = true },
            icon = Icons.Outlined.CreateNewFolder,
            contentDescription = "New Folder",
            tint = glass.accentBlue,
            reduceMotion = reduceMotion
          )
          TallySpringIconButton(
            onClick = {
              sensory?.toggle(!gridMode)
              onSetGridMode(!gridMode)
            },
            icon = if (gridMode) Icons.Outlined.ViewList else Icons.Outlined.GridView,
            contentDescription = "Toggle grid or list view",
            tint = glass.textPrimary,
            reduceMotion = reduceMotion
          )
          TallySpringIconButton(
            onClick = {
              sensory?.toggle(!dualPane)
              onSetDualPane(!dualPane)
            },
            icon = Icons.Outlined.VerticalSplit,
            contentDescription = "Toggle dual pane",
            tint = if (dualPane) glass.accentBlue else glass.textPrimary,
            reduceMotion = reduceMotion
          )
        }
      }

      // Search & Sort Strip
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Filter current folder…") },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = glass.textSecondary) },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            TallySpringIconButton(
              onClick = { searchQuery = "" },
              icon = Icons.Outlined.Close,
              contentDescription = "Clear",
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
        modifier = Modifier.fillMaxWidth()
      )

      // Quick Volumes + Favorites + Sort
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        state.volumes.forEach { vol ->
          val path = vol.path
          if (!path.isNullOrBlank()) {
            item(key = "vol_${vol.id}") {
              TallyFilterChip(
                selected = activePane.currentPath.startsWith(path) && activePane.activeSafUri == null,
                label = if (vol.isRemovable) "${vol.label} (SD)" else "Internal",
                reduceMotion = reduceMotion,
                onClick = { onBrowsePath(targetIsSecondary, path) }
              )
            }
          }
        }
        state.permissions.grantedSafTrees.forEach { tree ->
          item(key = "saf_${tree.treeUri}") {
            TallyFilterChip(
              selected = activePane.activeSafUri == tree.treeUri,
              label = tree.displayName,
              reduceMotion = reduceMotion,
              onClick = { onBrowseSafTree(targetIsSecondary, tree.treeUri, tree.displayName) }
            )
          }
        }
        state.favoriteFolders.forEach { fav ->
          item(key = "fav_${fav.pathOrUri}") {
            TallyFilterChip(
              selected = activePane.currentPath == fav.pathOrUri || activePane.activeSafUri == fav.pathOrUri,
              label = fav.displayName,
              leadingIcon = Icons.Outlined.Star,
              reduceMotion = reduceMotion,
              onClick = {
                if (fav.isSafTree) onBrowseSafTree(targetIsSecondary, fav.pathOrUri, fav.displayName)
                else onBrowsePath(targetIsSecondary, fav.pathOrUri)
              }
            )
          }
        }
        items(FileSortOption.entries) { opt ->
          TallyFilterChip(
            selected = sortOption == opt,
            label = "Sort: ${opt.label}",
            reduceMotion = reduceMotion,
            onClick = { sortOption = opt }
          )
        }
        item {
          TallyFilterChip(
            selected = false,
            label = "+ Folder",
            leadingIcon = Icons.Outlined.FolderOpen,
            reduceMotion = reduceMotion,
            onClick = onAddSafFolder
          )
        }
      }

      if (dualPane) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          TallyFilterChip(
            selected = activePaneIdx == 0,
            label = "Pane A: ${File(state.primaryPane.currentPath).name.ifBlank { "Root" }}",
            reduceMotion = reduceMotion,
            onClick = { activePaneIdx = 0 }
          )
          TallyFilterChip(
            selected = activePaneIdx == 1,
            label = "Pane B: ${File(state.secondaryPane.currentPath).name.ifBlank { "Root" }}",
            reduceMotion = reduceMotion,
            onClick = { activePaneIdx = 1 }
          )
        }
      }

      // Main Single or Dual Pane Content
      if (dualPane && isExpandedWidth) {
        Row(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          FileBrowserPaneView(
            title = "Pane A",
            pane = state.primaryPane,
            isFocused = activePaneIdx == 0,
            searchQuery = searchQuery,
            sortOption = sortOption,
            gridMode = gridMode,
            isFavorite = state.favoriteFolders.any {
              it.pathOrUri == (state.primaryPane.activeSafUri ?: state.primaryPane.currentPath)
            },
            haptics = haptics,
            reduceMotion = reduceMotion,
            onFocus = { activePaneIdx = 0 },
            onNavigateUp = { onNavigateUp(false) },
            onOpenDir = { entry ->
              if (entry.isSafEntry && entry.contentUri != null) {
                onBrowseSafTree(false, entry.contentUri, entry.name)
              } else {
                onBrowsePath(false, entry.fullPathOrUri)
              }
            },
            onToggleSelect = { onToggleSelect(false, it) },
            onSelectAll = { onSelectAll(false, it) },
            onToggleFavorite = {
              val id = state.primaryPane.activeSafUri ?: state.primaryPane.currentPath
              val label = File(state.primaryPane.currentPath).name.ifBlank { state.primaryPane.currentPath }
              onToggleFavoriteFolder(id, label, state.primaryPane.activeSafUri != null)
            },
            onOpenExternal = onOpenEntryExternal,
            onShare = onShareEntry,
            onRename = { renameTarget = false to it },
            onMoveToTrash = { onMoveEntryToTrash(false, it) },
            onDeletePermanently = { singleDeleteTarget = false to it },
            onInspectArchive = onInspectArchive,
            onLockVault = { onLockEntryInVault(false, it) },
            modifier = Modifier.weight(1f).fillMaxSize()
          )
          FileBrowserPaneView(
            title = "Pane B",
            pane = state.secondaryPane,
            isFocused = activePaneIdx == 1,
            searchQuery = searchQuery,
            sortOption = sortOption,
            gridMode = gridMode,
            isFavorite = state.favoriteFolders.any {
              it.pathOrUri == (state.secondaryPane.activeSafUri ?: state.secondaryPane.currentPath)
            },
            haptics = haptics,
            reduceMotion = reduceMotion,
            onFocus = { activePaneIdx = 1 },
            onNavigateUp = { onNavigateUp(true) },
            onOpenDir = { entry ->
              if (entry.isSafEntry && entry.contentUri != null) {
                onBrowseSafTree(true, entry.contentUri, entry.name)
              } else {
                onBrowsePath(true, entry.fullPathOrUri)
              }
            },
            onToggleSelect = { onToggleSelect(true, it) },
            onSelectAll = { onSelectAll(true, it) },
            onToggleFavorite = {
              val id = state.secondaryPane.activeSafUri ?: state.secondaryPane.currentPath
              val label = File(state.secondaryPane.currentPath).name.ifBlank { state.secondaryPane.currentPath }
              onToggleFavoriteFolder(id, label, state.secondaryPane.activeSafUri != null)
            },
            onOpenExternal = onOpenEntryExternal,
            onShare = onShareEntry,
            onRename = { renameTarget = true to it },
            onMoveToTrash = { onMoveEntryToTrash(true, it) },
            onDeletePermanently = { singleDeleteTarget = true to it },
            onInspectArchive = onInspectArchive,
            onLockVault = { onLockEntryInVault(true, it) },
            modifier = Modifier.weight(1f).fillMaxSize()
          )
        }
      } else {
        FileBrowserPaneView(
          title = if (dualPane) (if (targetIsSecondary) "Pane B" else "Pane A") else "Folder",
          pane = activePane,
          isFocused = true,
          searchQuery = searchQuery,
          sortOption = sortOption,
          gridMode = gridMode,
          isFavorite = state.favoriteFolders.any {
            it.pathOrUri == (activePane.activeSafUri ?: activePane.currentPath)
          },
          haptics = haptics,
          reduceMotion = reduceMotion,
          onFocus = {},
          onNavigateUp = { onNavigateUp(targetIsSecondary) },
          onOpenDir = { entry ->
            if (entry.isSafEntry && entry.contentUri != null) {
              onBrowseSafTree(targetIsSecondary, entry.contentUri, entry.name)
            } else {
              onBrowsePath(targetIsSecondary, entry.fullPathOrUri)
            }
          },
          onToggleSelect = { onToggleSelect(targetIsSecondary, it) },
          onSelectAll = { onSelectAll(targetIsSecondary, it) },
          onToggleFavorite = {
            val id = activePane.activeSafUri ?: activePane.currentPath
            val label = File(activePane.currentPath).name.ifBlank { activePane.currentPath }
            onToggleFavoriteFolder(id, label, activePane.activeSafUri != null)
          },
          onOpenExternal = onOpenEntryExternal,
          onShare = onShareEntry,
          onRename = { renameTarget = targetIsSecondary to it },
          onMoveToTrash = { onMoveEntryToTrash(targetIsSecondary, it) },
          onDeletePermanently = { singleDeleteTarget = targetIsSecondary to it },
          onInspectArchive = onInspectArchive,
          onLockVault = { onLockEntryInVault(targetIsSecondary, it) },
          modifier = Modifier.weight(1f).fillMaxWidth()
        )
      }

      // Multi-select File Operations Bar
      if (activePane.selectedKeys.isNotEmpty()) {
        GlassCard(
          elevated = true,
          cornerRadius = 24.dp,
          hapticsEnabled = haptics,
          reduceMotion = reduceMotion,
          contentPadding = PaddingValues(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (isExpandedWidth) 6.dp else 88.dp)
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "${activePane.selectedKeys.size} selected",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
              )
              TextButton(onClick = { onClearSelection(targetIsSecondary) }) {
                Text("Clear")
              }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              if (dualPane) {
                item {
                  GlassActionButton(
                    text = if (targetIsSecondary) "Copy → A" else "Copy → B",
                    icon = Icons.Outlined.ContentCopy,
                    isPrimary = false,
                    compact = true,
                    hapticsEnabled = haptics,
                    reduceMotion = reduceMotion,
                    onClick = { onCopyOrMoveBetweenPanes(targetIsSecondary, false) }
                  )
                }
                item {
                  GlassActionButton(
                    text = if (targetIsSecondary) "Move → A" else "Move → B",
                    icon = Icons.Outlined.DriveFileMove,
                    isPrimary = false,
                    compact = true,
                    hapticsEnabled = haptics,
                    reduceMotion = reduceMotion,
                    onClick = { onCopyOrMoveBetweenPanes(targetIsSecondary, true) }
                  )
                }
              }
              item {
                GlassActionButton(
                  text = "Batch Rename",
                  icon = Icons.Outlined.DriveFileRenameOutline,
                  isPrimary = false,
                  compact = true,
                  hapticsEnabled = haptics,
                  reduceMotion = reduceMotion,
                  onClick = { showBatchRenameDialog = true }
                )
              }
              item {
                GlassActionButton(
                  text = "ZIP",
                  icon = Icons.Outlined.Archive,
                  isPrimary = false,
                  compact = true,
                  hapticsEnabled = haptics,
                  reduceMotion = reduceMotion,
                  onClick = { showZipDialog = true }
                )
              }
              item {
                GlassActionButton(
                  text = "Share",
                  icon = Icons.Outlined.Share,
                  isPrimary = false,
                  compact = true,
                  hapticsEnabled = haptics,
                  reduceMotion = reduceMotion,
                  onClick = { onShareSelected(targetIsSecondary) }
                )
              }
              item {
                GlassActionButton(
                  text = "Trash",
                  icon = Icons.Outlined.DeleteOutline,
                  isPrimary = false,
                  compact = true,
                  hapticsEnabled = haptics,
                  reduceMotion = reduceMotion,
                  onClick = { onMoveSelectedToTrash(targetIsSecondary) }
                )
              }
              item {
                GlassActionButton(
                  text = "Delete",
                  icon = Icons.Outlined.DeleteForever,
                  isDestructive = true,
                  compact = true,
                  hapticsEnabled = haptics,
                  reduceMotion = reduceMotion,
                  onClick = { showPermanentDeleteDialog = true }
                )
              }
            }
          }
        }
      } else {
        Spacer(modifier = Modifier.height(if (isExpandedWidth) 4.dp else 80.dp))
      }
    }
  }

  // Create Folder Dialog
  if (showPermanentDeleteDialog) {
    AlertDialog(
      onDismissRequest = { showPermanentDeleteDialog = false },
      containerColor = glass.surfaceWhite,
      shape = RoundedCornerShape(24.dp),
      title = { Text("Delete Permanently?") },
      text = {
        Text(
          "Permanently delete ${activePane.selectedKeys.size} selected item(s)? This bypasses Recycle Bin and cannot be undone.",
          style = MaterialTheme.typography.bodyMedium,
          color = glass.textSecondary
        )
      },
      confirmButton = {
        TextButton(onClick = {
          showPermanentDeleteDialog = false
          onDeleteSelectedPermanently(targetIsSecondary)
        }) { Text("Delete Forever", color = glass.dangerRed) }
      },
      dismissButton = {
        TextButton(onClick = { showPermanentDeleteDialog = false }) { Text("Cancel") }
      }
    )
  }

  singleDeleteTarget?.let { (isSec, targetEntry) ->
    AlertDialog(
      onDismissRequest = { singleDeleteTarget = null },
      containerColor = glass.surfaceWhite,
      shape = RoundedCornerShape(24.dp),
      title = { Text("Delete Permanently?") },
      text = {
        Text(
          "Permanently delete \"${targetEntry.name}\"? This cannot be undone.",
          style = MaterialTheme.typography.bodyMedium,
          color = glass.textSecondary
        )
      },
      confirmButton = {
        TextButton(onClick = {
          singleDeleteTarget = null
          onDeleteEntryPermanently(isSec, targetEntry)
        }) { Text("Delete Forever", color = glass.dangerRed) }
      },
      dismissButton = {
        TextButton(onClick = { singleDeleteTarget = null }) { Text("Cancel") }
      }
    )
  }

  if (showCreateFolderDialog) {
    var folderName by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showCreateFolderDialog = false },
      containerColor = glass.surfaceWhite,
      shape = RoundedCornerShape(24.dp),
      title = { Text("Create New Folder") },
      text = {
        OutlinedTextField(
          value = folderName,
          onValueChange = { folderName = it },
          label = { Text("Folder Name") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        TextButton(onClick = {
          onCreateFolder(targetIsSecondary, folderName)
          showCreateFolderDialog = false
        }) { Text("Create") }
      },
      dismissButton = {
        TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") }
      }
    )
  }

  // Rename Dialog
  renameTarget?.let { (isSec, entry) ->
    var newName by remember(entry.key) { mutableStateOf(entry.name) }
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      containerColor = glass.surfaceWhite,
      shape = RoundedCornerShape(24.dp),
      title = { Text("Rename Item") },
      text = {
        OutlinedTextField(
          value = newName,
          onValueChange = { newName = it },
          label = { Text("New Name") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        TextButton(onClick = {
          onRenameEntry(isSec, entry, newName)
          renameTarget = null
        }) { Text("Rename") }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
      }
    )
  }

  // Batch Rename Dialog
  if (showBatchRenameDialog) {
    var prefix by remember { mutableStateOf("Document") }
    AlertDialog(
      onDismissRequest = { showBatchRenameDialog = false },
      containerColor = glass.surfaceWhite,
      shape = RoundedCornerShape(24.dp),
      title = { Text("Batch Rename Selected") },
      text = {
        OutlinedTextField(
          value = prefix,
          onValueChange = { prefix = it },
          label = { Text("Prefix (creates Prefix_1, Prefix_2…)") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        TextButton(onClick = {
          onBatchRenameSelected(targetIsSecondary, prefix)
          showBatchRenameDialog = false
        }) { Text("Apply") }
      },
      dismissButton = {
        TextButton(onClick = { showBatchRenameDialog = false }) { Text("Cancel") }
      }
    )
  }

  // Compress ZIP Dialog
  if (showZipDialog) {
    var zipName by remember { mutableStateOf("Archive_${System.currentTimeMillis() / 1000}") }
    AlertDialog(
      onDismissRequest = { showZipDialog = false },
      containerColor = glass.surfaceWhite,
      shape = RoundedCornerShape(24.dp),
      title = { Text("Compress to ZIP") },
      text = {
        OutlinedTextField(
          value = zipName,
          onValueChange = { zipName = it },
          label = { Text("ZIP File Name") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        TextButton(onClick = {
          onCompressSelectedToZip(targetIsSecondary, zipName)
          showZipDialog = false
        }) { Text("Compress") }
      },
      dismissButton = {
        TextButton(onClick = { showZipDialog = false }) { Text("Cancel") }
      }
    )
  }

  // Archive Inspect / Extract Dialog
  state.archiveInspectResult?.let { (entry, inspect) ->
    AlertDialog(
      onDismissRequest = onDismissArchiveInspect,
      containerColor = glass.surfaceWhite,
      shape = RoundedCornerShape(24.dp),
      title = { Text(inspect.formatLabel) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(entry.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text(inspect.note, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
          if (inspect.entriesPreview.isNotEmpty()) {
            Text(
              text = inspect.entriesPreview.take(10).joinToString("\n"),
              style = MaterialTheme.typography.bodySmall,
              color = glass.textPrimary
            )
          }
        }
      },
      confirmButton = {
        if (entry.name.endsWith(".zip", true)) {
          TextButton(onClick = { onExtractArchive(targetIsSecondary, entry) }) {
            Text("Extract Here")
          }
        } else {
          TextButton(onClick = {
            onDismissArchiveInspect()
            onOpenEntryExternal(entry)
          }) {
            Text("Open External")
          }
        }
      },
      dismissButton = {
        TextButton(onClick = onDismissArchiveInspect) { Text("Close") }
      }
    )
  }
}

@Composable
private fun FileBrowserPaneView(
  title: String,
  pane: FileManagerPaneState,
  isFocused: Boolean,
  searchQuery: String,
  sortOption: FileSortOption,
  gridMode: Boolean,
  isFavorite: Boolean,
  haptics: Boolean,
  reduceMotion: Boolean,
  onFocus: () -> Unit,
  onNavigateUp: () -> Unit,
  onOpenDir: (FileBrowserEntry) -> Unit,
  onToggleSelect: (String) -> Unit,
  onSelectAll: (List<String>) -> Unit,
  onToggleFavorite: () -> Unit,
  onOpenExternal: (FileBrowserEntry) -> Unit,
  onShare: (FileBrowserEntry) -> Unit,
  onRename: (FileBrowserEntry) -> Unit,
  onMoveToTrash: (FileBrowserEntry) -> Unit,
  onDeletePermanently: (FileBrowserEntry) -> Unit,
  onInspectArchive: (FileBrowserEntry) -> Unit,
  onLockVault: (FileBrowserEntry) -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val q = searchQuery.trim().lowercase()
  val filtered = remember(pane.entries, q, sortOption) {
    val base = if (q.isEmpty()) pane.entries else pane.entries.filter { it.name.lowercase().contains(q) }
    when (sortOption) {
      FileSortOption.NAME_ASC -> base.sortedWith(compareByDescending<FileBrowserEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
      FileSortOption.SIZE_DESC -> base.sortedWith(compareByDescending<FileBrowserEntry> { it.isDirectory }.thenByDescending { it.sizeBytes })
      FileSortOption.DATE_DESC -> base.sortedWith(compareByDescending<FileBrowserEntry> { it.isDirectory }.thenByDescending { it.modifiedAtMillis })
    }
  }

  val paneShape = RoundedCornerShape(24.dp)
  Column(
    modifier = modifier
      .clip(paneShape)
      .background(if (isFocused) glass.glassCard else glass.surfaceSoft.copy(alpha = 0.55f))
      .border(1.5.dp, if (isFocused) glass.hairlineStrong else glass.hairline, paneShape)
      .clickable { onFocus() }
      .padding(10.dp)
  ) {
    // Path Breadcrumb Bar
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f)
      ) {
        TallySpringIconButton(
          onClick = onNavigateUp,
          icon = Icons.AutoMirrored.Outlined.ArrowBack,
          contentDescription = "Parent folder",
          tint = glass.textPrimary,
          reduceMotion = reduceMotion
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "$title • ${File(pane.currentPath).name.ifBlank { pane.currentPath }}",
            style = MaterialTheme.typography.titleSmall,
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = pane.currentPath,
            style = MaterialTheme.typography.labelSmall,
            color = glass.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
      Row {
        if (filtered.isNotEmpty()) {
          val allSelected = filtered.all { it.key in pane.selectedKeys }
          TallySpringIconButton(
            onClick = {
              onFocus()
              onSelectAll(filtered.map { it.key })
            },
            icon = Icons.Outlined.SelectAll,
            contentDescription = if (allSelected) "Deselect all" else "Select all",
            tint = if (allSelected) glass.accentBlue else glass.textSecondary,
            reduceMotion = reduceMotion
          )
        }
        TallySpringIconButton(
          onClick = onToggleFavorite,
          icon = if (isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
          contentDescription = "Favorite folder",
          tint = if (isFavorite) glass.warningAmber else glass.textSecondary,
          reduceMotion = reduceMotion
        )
      }
    }

    if (!pane.errorMessage.isNullOrBlank()) {
      GlassCard(
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
      ) {
        Text(text = pane.errorMessage, style = MaterialTheme.typography.bodySmall, color = glass.warningAmber)
      }
    } else if (pane.loading && filtered.isEmpty()) {
      LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
      ) {
        items(6) { SkeletonGlassRow() }
      }
    } else if (filtered.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
          text = "This folder is empty",
          style = MaterialTheme.typography.bodyMedium,
          color = glass.textSecondary
        )
      }
    } else if (gridMode) {
      LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 132.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
      ) {
        items(filtered, key = { it.key }) { entry ->
          FileEntryGridCard(
            entry = entry,
            selected = entry.key in pane.selectedKeys,
            haptics = haptics,
            reduceMotion = reduceMotion,
            onClick = {
              onFocus()
              if (entry.isDirectory) onOpenDir(entry) else onOpenExternal(entry)
            },
            onToggleSelect = {
              onFocus()
              onToggleSelect(entry.key)
            }
          )
        }
      }
    } else {
      LazyColumn(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxSize()
      ) {
        items(filtered, key = { it.key }) { entry ->
          FileEntryRow(
            entry = entry,
            selected = entry.key in pane.selectedKeys,
            haptics = haptics,
            reduceMotion = reduceMotion,
            onClick = {
              onFocus()
              if (entry.isDirectory) onOpenDir(entry)
              else if (entry.name.endsWith(".zip", true) || entry.name.endsWith(".rar", true)) onInspectArchive(entry)
              else onOpenExternal(entry)
            },
            onToggleSelect = {
              onFocus()
              onToggleSelect(entry.key)
            },
            onShare = { onShare(entry) },
            onRename = { onRename(entry) },
            onMoveToTrash = { onMoveToTrash(entry) },
            onDeletePermanently = { onDeletePermanently(entry) },
            onInspectArchive = { onInspectArchive(entry) },
            onLockVault = { onLockVault(entry) }
          )
        }
      }
    }
  }
}

@Composable
private fun FileEntryRow(
  entry: FileBrowserEntry,
  selected: Boolean,
  haptics: Boolean,
  reduceMotion: Boolean,
  onClick: () -> Unit,
  onToggleSelect: () -> Unit,
  onShare: () -> Unit,
  onRename: () -> Unit,
  onMoveToTrash: () -> Unit,
  onDeletePermanently: () -> Unit,
  onInspectArchive: () -> Unit,
  onLockVault: () -> Unit
) {
  val glass = LocalGlassTokens.current
  var showMenu by remember { mutableStateOf(false) }

  GlassCard(
    selected = selected,
    onClick = onClick,
    hapticsEnabled = haptics,
    reduceMotion = reduceMotion,
    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Checkbox(checked = selected, onCheckedChange = { onToggleSelect() })
      Icon(
        imageVector = entryIcon(entry),
        contentDescription = null,
        tint = if (entry.isDirectory) glass.accentBlue else glass.accentMint,
        modifier = Modifier.size(28.dp)
      )
      Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
        Text(
          text = entry.name,
          style = MaterialTheme.typography.titleSmall,
          color = glass.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = if (entry.isDirectory) {
            entry.childCount?.let { "$it item(s)" } ?: "Folder"
          } else {
            "${FormatUtils.formatBytes(entry.sizeBytes)} • ${FormatUtils.formatShortDate(entry.modifiedAtMillis)}"
          },
          style = MaterialTheme.typography.bodySmall,
          color = glass.textSecondary
        )
      }
      Box {
        TallySpringIconButton(
          onClick = { showMenu = true },
          icon = Icons.Outlined.MoreVert,
          contentDescription = "More file actions",
          tint = glass.textSecondary,
          reduceMotion = reduceMotion
        )
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
          DropdownMenuItem(
            text = { Text("Rename") },
            leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
            onClick = { showMenu = false; onRename() }
          )
          if (!entry.isDirectory) {
            DropdownMenuItem(
              text = { Text("Share") },
              leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
              onClick = { showMenu = false; onShare() }
            )
            DropdownMenuItem(
              text = { Text("Lock in Private Vault") },
              leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
              onClick = { showMenu = false; onLockVault() }
            )
            if (entry.name.endsWith(".zip", true) || entry.name.endsWith(".rar", true)) {
              DropdownMenuItem(
                text = { Text("Inspect / Extract Archive") },
                leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
                onClick = { showMenu = false; onInspectArchive() }
              )
            }
          }
          DropdownMenuItem(
            text = { Text("Move to Trash") },
            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
            onClick = { showMenu = false; onMoveToTrash() }
          )
          DropdownMenuItem(
            text = { Text("Delete Permanently", color = glass.dangerRed) },
            leadingIcon = { Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = glass.dangerRed) },
            onClick = { showMenu = false; onDeletePermanently() }
          )
        }
      }
    }
  }
}

@Composable
private fun FileEntryGridCard(
  entry: FileBrowserEntry,
  selected: Boolean,
  haptics: Boolean,
  reduceMotion: Boolean,
  onClick: () -> Unit,
  onToggleSelect: () -> Unit
) {
  val glass = LocalGlassTokens.current
  GlassCard(
    selected = selected,
    onClick = onClick,
    hapticsEnabled = haptics,
    reduceMotion = reduceMotion,
    contentPadding = PaddingValues(10.dp),
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(
        imageVector = entryIcon(entry),
        contentDescription = null,
        tint = if (entry.isDirectory) glass.accentBlue else glass.accentMint,
        modifier = Modifier.size(28.dp)
      )
      Checkbox(checked = selected, onCheckedChange = { onToggleSelect() })
    }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = entry.name,
      style = MaterialTheme.typography.bodyMedium,
      color = glass.textPrimary,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis
    )
    Text(
      text = if (entry.isDirectory) "Folder" else FormatUtils.formatBytes(entry.sizeBytes),
      style = MaterialTheme.typography.labelSmall,
      color = glass.textSecondary
    )
  }
}

private fun entryIcon(entry: FileBrowserEntry) = when {
  entry.isDirectory -> Icons.Outlined.Folder
  entry.mimeType?.startsWith("image/") == true -> Icons.Outlined.Image
  entry.mimeType?.startsWith("video/") == true -> Icons.Outlined.VideoFile
  entry.mimeType?.startsWith("audio/") == true -> Icons.Outlined.MusicNote
  entry.name.endsWith(".zip", true) || entry.name.endsWith(".rar", true) -> Icons.Outlined.Archive
  else -> Icons.Outlined.Description
}
