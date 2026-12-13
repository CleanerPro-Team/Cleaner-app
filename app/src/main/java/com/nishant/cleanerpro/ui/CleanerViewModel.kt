package com.nishant.cleanerpro.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nishant.cleanerpro.AppContainer
import com.nishant.cleanerpro.data.local.CleanupHistoryEntity
import com.nishant.cleanerpro.data.local.CleanerSettings
import com.nishant.cleanerpro.data.local.ScanSessionEntity
import com.nishant.cleanerpro.domain.model.AccessSource
import com.nishant.cleanerpro.domain.model.ApkMetadata
import com.nishant.cleanerpro.domain.model.CleanupExecutionResult
import com.nishant.cleanerpro.domain.model.DuplicateGroup
import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.InstalledAppInfo
import com.nishant.cleanerpro.domain.model.PermissionSnapshot
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.domain.model.ScanProgress
import com.nishant.cleanerpro.domain.model.StorageVolumeInfo
import com.nishant.cleanerpro.engine.CleanupPreparation
import com.nishant.cleanerpro.engine.JunkClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LargeFileSort {
  SIZE_DESC,
  DATE_DESC,
  NAME_ASC
}

data class CleanerUiState(
  val volumes: List<StorageVolumeInfo> = emptyList(),
  val permissions: PermissionSnapshot = PermissionSnapshot(
    androidVersion = 0,
    isAllFilesAccessSupported = false,
    isAllFilesAccessGranted = false,
    isLegacyStorageRequired = false,
    isLegacyStorageGranted = false,
    isUsageAccessGranted = false,
    grantedSafTrees = emptyList()
  ),
  val scanProgress: ScanProgress = ScanProgress(),
  val latestSession: ScanSessionEntity? = null,
  val indexedFiles: List<IndexedFileItem> = emptyList(),
  val duplicateGroups: List<DuplicateGroup> = emptyList(),
  val apkMetadata: List<ApkMetadata> = emptyList(),
  val installedApps: List<InstalledAppInfo> = emptyList(),
  val appsLoading: Boolean = false,
  val cleanupHistory: List<CleanupHistoryEntity> = emptyList(),
  val settings: CleanerSettings = CleanerSettings(),
  val selectedKeys: Set<String> = emptySet(),
  val pendingDeletionItems: List<IndexedFileItem>? = null,
  val pendingMediaConfirmation: CleanupPreparation.NeedsOsMediaConfirmation? = null,
  val lastCleanupResult: CleanupExecutionResult? = null,
  val photoPickerItems: List<IndexedFileItem> = emptyList(),
  val photoPickerDuplicates: List<DuplicateGroup> = emptyList(),
  val statusBanner: String? = null
) {
  val primaryVolume: StorageVolumeInfo?
    get() = volumes.firstOrNull { it.isPrimary } ?: volumes.firstOrNull()

  val totalStorageBytes: Long
    get() = volumes.sumOf { it.totalBytes }

  val freeStorageBytes: Long
    get() = volumes.sumOf { it.freeBytes }

  val usedStorageBytes: Long
    get() = volumes.sumOf { it.usedBytes }

  val safeCandidates: List<IndexedFileItem>
    get() = indexedFiles.filter { it.riskClassification == RiskClassification.SAFE_CANDIDATE }

  val reviewCandidates: List<IndexedFileItem>
    get() = indexedFiles.filter { it.riskClassification == RiskClassification.REVIEW_REQUIRED }

  val selectedItems: List<IndexedFileItem>
    get() = indexedFiles.filter { it.uniqueKey in selectedKeys }

  val selectedTotalBytes: Long
    get() = selectedItems.sumOf { it.sizeBytes }
}

class CleanerViewModel(
  private val appContext: Context,
  private val container: AppContainer
) : ViewModel() {

  private val _volumes = MutableStateFlow<List<StorageVolumeInfo>>(emptyList())
  private val _permissions = MutableStateFlow(container.permissionChecker.snapshot(emptyList()))
  private val _scanProgress = MutableStateFlow(ScanProgress())
  private val _duplicateGroups = MutableStateFlow<List<DuplicateGroup>>(emptyList())
  private val _apkMetadata = MutableStateFlow<List<ApkMetadata>>(emptyList())
  private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
  private val _appsLoading = MutableStateFlow(false)
  private val _selectedKeys = MutableStateFlow<Set<String>>(emptySet())
  private val _pendingDeletionItems = MutableStateFlow<List<IndexedFileItem>?>(null)
  private val _pendingMediaConfirmation = MutableStateFlow<CleanupPreparation.NeedsOsMediaConfirmation?>(null)
  private val _lastCleanupResult = MutableStateFlow<CleanupExecutionResult?>(null)
  private val _photoPickerItems = MutableStateFlow<List<IndexedFileItem>>(emptyList())
  private val _photoPickerDuplicates = MutableStateFlow<List<DuplicateGroup>>(emptyList())
  private val _statusBanner = MutableStateFlow<String?>(null)

  private var scanJob: Job? = null

  private val roomCombinedFlow = combine(
    container.repository.latestSession,
    container.repository.indexedFiles,
    container.repository.cleanupHistory,
    container.repository.safTrees,
    container.repository.settings
  ) { session, files, history, safTrees, settings ->
    RoomBundle(session, files, history, safTrees, settings)
  }

  private val transientCombinedFlow = combine(
    _volumes,
    _permissions,
    _scanProgress,
    _duplicateGroups,
    _apkMetadata
  ) { volumes, perms, progress, dupes, apks ->
    TransientBundle(volumes, perms, progress, dupes, apks)
  }

  private val selectionAndActionFlow = combine(
    _installedApps,
    _appsLoading,
    _selectedKeys,
    _pendingDeletionItems,
    _pendingMediaConfirmation
  ) { apps, loading, selected, pendingDel, pendingMedia ->
    ActionBundle(apps, loading, selected, pendingDel, pendingMedia)
  }

  private val extrasFlow = combine(
    _lastCleanupResult,
    _photoPickerItems,
    _photoPickerDuplicates,
    _statusBanner
  ) { cleanupRes, pickerItems, pickerDupes, banner ->
    ExtrasBundle(cleanupRes, pickerItems, pickerDupes, banner)
  }

  val uiState: StateFlow<CleanerUiState> = combine(
    roomCombinedFlow,
    transientCombinedFlow,
    selectionAndActionFlow,
    extrasFlow
  ) { room, transient, action, extras ->
    CleanerUiState(
      volumes = transient.volumes,
      permissions = transient.permissions.copy(grantedSafTrees = room.safTrees),
      scanProgress = transient.scanProgress,
      latestSession = room.latestSession,
      indexedFiles = room.indexedFiles,
      duplicateGroups = transient.duplicateGroups,
      apkMetadata = transient.apkMetadata,
      installedApps = action.installedApps,
      appsLoading = action.appsLoading,
      cleanupHistory = room.cleanupHistory,
      settings = room.settings,
      selectedKeys = action.selectedKeys,
      pendingDeletionItems = action.pendingDeletionItems,
      pendingMediaConfirmation = action.pendingMediaConfirmation,
      lastCleanupResult = extras.lastCleanupResult,
      photoPickerItems = extras.photoPickerItems,
      photoPickerDuplicates = extras.photoPickerDuplicates,
      statusBanner = extras.statusBanner
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = CleanerUiState()
  )

  init {
    refreshEnvironment()
    observeHydratedArtifacts()
  }

  private fun observeHydratedArtifacts() {
    viewModelScope.launch {
      container.repository.indexedFiles.collect { files ->
        val apks = files.filter { it.category == FileCategory.APK_INSTALLERS }
        if (apks.isNotEmpty()) {
          _apkMetadata.value = container.apkInspector.inspectApks(apks)
        } else {
          _apkMetadata.value = emptyList()
        }
        val preHashed = files.filter { !it.sha256Hash.isNullOrBlank() && !it.isDirectory && it.sizeBytes > 0 }
        if (preHashed.isNotEmpty()) {
          _duplicateGroups.value = preHashed
            .groupBy { it.sizeBytes to it.sha256Hash!! }
            .filterValues { it.size >= 2 }
            .map { (key, list) ->
              DuplicateGroup(sha256 = key.second, fileSizeBytes = key.first, items = list)
            }
            .sortedByDescending { it.wastedBytes }
        } else if (files.isEmpty()) {
          _duplicateGroups.value = emptyList()
        }
      }
    }
  }

  fun refreshEnvironment() {
    viewModelScope.launch(Dispatchers.IO) {
      val volumes = container.volumeInspector.inspectVolumes()
      val safTrees = container.repository.getSafTreesSnapshot()
      val perms = container.permissionChecker.snapshot(safTrees)
      _volumes.value = volumes
      _permissions.value = perms
    }
  }

  fun startDeepScan() {
    if (scanJob?.isActive == true) return
    scanJob = viewModelScope.launch {
      val startedAt = System.currentTimeMillis()
      _selectedKeys.value = emptySet()
      val volumes = withContext(Dispatchers.IO) { container.volumeInspector.inspectVolumes() }
      val safTrees = container.repository.getSafTreesSnapshot()
      val perms = container.permissionChecker.snapshot(safTrees)
      val settings = container.repository.settings.first()
      _volumes.value = volumes
      _permissions.value = perms

      _scanProgress.value = ScanProgress(
        isScanning = true,
        phase = "Starting Deep Scan",
        currentLocation = "Checking storage volumes"
      )

      try {
        val scanOut = container.scannerEngine.runDeepScan(
          volumes = volumes,
          permissions = perms,
          settings = settings,
          onProgress = { progress -> _scanProgress.value = progress }
        )

        var enrichedItems = scanOut.items

        // Run SHA-256 Duplicate analysis on size-matched groups
        _scanProgress.update {
          it.copy(
            phase = "Hashing Potential Duplicates (SHA-256)",
            currentLocation = "Comparing matching file sizes"
          )
        }
        val dupes = container.duplicateAnalyzer.findDuplicates(enrichedItems) { hashed ->
          _scanProgress.update { it.copy(duplicatesHashed = hashed) }
        }
        val hashLookup = dupes.flatMap { it.items }.associate { it.uniqueKey to it.sha256Hash }
        if (hashLookup.isNotEmpty()) {
          enrichedItems = enrichedItems.map { item ->
            val h = hashLookup[item.uniqueKey]
            if (h != null) item.copy(sha256Hash = h) else item
          }
        }
        _duplicateGroups.value = dupes

        // Inspect APK installers and enrich obsolete status
        val apkItems = enrichedItems.filter { it.category == FileCategory.APK_INSTALLERS }
        val apkMeta = if (apkItems.isNotEmpty()) {
          _scanProgress.update {
            it.copy(phase = "Inspecting APK Installers", currentLocation = "${apkItems.size} installer(s)")
          }
          container.apkInspector.inspectApks(apkItems)
        } else {
          emptyList()
        }
        _apkMetadata.value = apkMeta
        val redundantApkKeys = apkMeta
          .filter { it.isAlreadyInstalled && it.installedVersionCode != null && it.versionCode != null && it.installedVersionCode >= it.versionCode }
          .associateBy { it.fileItem.uniqueKey }

        if (redundantApkKeys.isNotEmpty()) {
          enrichedItems = enrichedItems.map { item ->
            val meta = redundantApkKeys[item.uniqueKey]
            if (meta != null) {
              item.copy(
                riskClassification = RiskClassification.SAFE_CANDIDATE,
                riskReason = "${meta.statusSummary}; installer file is redundant."
              )
            } else {
              item
            }
          }
        }

        val totalBytes = enrichedItems.filter { !it.isDirectory }.sumOf { it.sizeBytes }
        val safeBytes = enrichedItems
          .filter { it.riskClassification == RiskClassification.SAFE_CANDIDATE }
          .sumOf { it.sizeBytes }
        val reviewBytes = enrichedItems
          .filter { it.riskClassification == RiskClassification.REVIEW_REQUIRED }
          .sumOf { it.sizeBytes }
        val dupeWasted = dupes.sumOf { it.wastedBytes }
        val apkBytes = apkItems.sumOf { it.sizeBytes }

        val session = ScanSessionEntity(
          startedAtMillis = startedAt,
          completedAtMillis = System.currentTimeMillis(),
          totalIndexedFiles = enrichedItems.size,
          totalIndexedBytes = totalBytes,
          safeCandidateBytes = safeBytes,
          reviewRequiredBytes = reviewBytes,
          duplicateWastedBytes = dupeWasted,
          apkBytes = apkBytes,
          coverageSummary = scanOut.coverageSummary,
          wasCancelled = scanOut.wasCancelled
        )

        container.repository.saveScanSnapshot(session, enrichedItems)

        _scanProgress.value = ScanProgress(
          isScanning = false,
          phase = "Completed",
          scannedCount = enrichedItems.size,
          indexedBytes = totalBytes,
          duplicatesHashed = hashLookup.size
        )
        _statusBanner.value = "Indexed ${enrichedItems.size} items • ${dupes.size} duplicate group(s)"
      } catch (_: kotlinx.coroutines.CancellationException) {
        _scanProgress.value = ScanProgress(isScanning = false, phase = "Cancelled")
        _statusBanner.value = "Scan cancelled by user"
      } catch (e: Exception) {
        _scanProgress.value = ScanProgress(
          isScanning = false,
          phase = "Error",
          errorMessage = e.localizedMessage
        )
        _statusBanner.value = "Scan error: ${e.localizedMessage ?: "Unknown error"}"
      }
    }
  }

  fun cancelScan() {
    scanJob?.cancel()
    _scanProgress.value = ScanProgress(isScanning = false, phase = "Cancelled")
  }

  fun loadInstalledApps(forceRefresh: Boolean = false) {
    if (_appsLoading.value) return
    if (!forceRefresh && _installedApps.value.isNotEmpty()) return
    viewModelScope.launch {
      _appsLoading.value = true
      val showSystem = container.repository.settings.first().showSystemApps
      _permissions.value = container.permissionChecker.snapshot(container.repository.getSafTreesSnapshot())
      _installedApps.value = container.appAnalyzerEngine.loadLaunchableApps(showSystem)
      _appsLoading.value = false
    }
  }

  fun toggleShowSystemApps(show: Boolean) {
    viewModelScope.launch {
      container.repository.setShowSystemApps(show)
      _appsLoading.value = true
      _installedApps.value = container.appAnalyzerEngine.loadLaunchableApps(show)
      _appsLoading.value = false
    }
  }

  fun toggleSelection(uniqueKey: String) {
    _selectedKeys.update { current ->
      if (uniqueKey in current) current - uniqueKey else current + uniqueKey
    }
  }

  fun selectSafeCandidates() {
    val safeKeys = uiState.value.safeCandidates.map { it.uniqueKey }.toSet()
    _selectedKeys.update { it + safeKeys }
  }

  fun selectDuplicateExtrasInGroup(group: DuplicateGroup) {
    if (group.items.size <= 1) return
    // Never auto-select all copies: keep the first (canonical/oldest) copy unselected
    val extras = group.items.drop(1).map { it.uniqueKey }.toSet()
    _selectedKeys.update { it + extras }
  }

  fun clearSelection() {
    _selectedKeys.value = emptySet()
  }

  fun requestCleanupReview(items: List<IndexedFileItem>) {
    if (items.isEmpty()) return
    _pendingDeletionItems.value = items
  }

  fun dismissCleanupReview() {
    _pendingDeletionItems.value = null
  }

  fun confirmAndExecuteCleanup(allowProtectedOverride: Boolean) {
    val items = _pendingDeletionItems.value ?: return
    _pendingDeletionItems.value = null

    viewModelScope.launch {
      when (val prep = container.cleanupExecutor.prepareDeletion(items, allowProtectedOverride)) {
        is CleanupPreparation.NeedsOsMediaConfirmation -> {
          _pendingMediaConfirmation.value = prep
        }
        is CleanupPreparation.ReadyToExecuteDirect -> {
          val result = container.cleanupExecutor.executeCleanup(
            requestedItems = items,
            allowProtectedOverride = allowProtectedOverride
          )
          handleCleanupComplete(result)
        }
      }
    }
  }

  fun onMediaDeleteConfirmationResult(approved: Boolean, allowProtectedOverride: Boolean) {
    val prep = _pendingMediaConfirmation.value ?: return
    _pendingMediaConfirmation.value = null
    viewModelScope.launch {
      val allRequested = prep.remainingDirectItems + prep.mediaItemsPendingConfirmation
      val result = container.cleanupExecutor.executeCleanup(
        requestedItems = allRequested,
        allowProtectedOverride = allowProtectedOverride,
        alreadyConfirmedMediaItems = prep.mediaItemsPendingConfirmation,
        mediaDialogApproved = approved
      )
      handleCleanupComplete(result)
    }
  }

  private fun handleCleanupComplete(result: CleanupExecutionResult) {
    _lastCleanupResult.value = result
    val deletedKeys = result.outcomes
      .filter { it.status == com.nishant.cleanerpro.domain.model.DeletionStatus.DELETED }
      .map { it.item.uniqueKey }
      .toSet()
    _selectedKeys.update { it - deletedKeys }
    refreshEnvironment()
  }

  fun dismissCleanupResult() {
    _lastCleanupResult.value = null
  }

  fun registerSafTree(uri: Uri, displayName: String) {
    viewModelScope.launch {
      container.repository.addSafTree(uri.toString(), displayName)
      refreshEnvironment()
      _statusBanner.value = "Added SAF folder: $displayName"
    }
  }

  fun removeSafTree(treeUri: String) {
    viewModelScope.launch {
      container.repository.removeSafTree(treeUri)
      refreshEnvironment()
    }
  }

  fun inspectPhotoPickerUris(uris: List<Uri>) {
    if (uris.isEmpty()) return
    viewModelScope.launch(Dispatchers.IO) {
      val items = uris.mapIndexed { idx, uri ->
        var name = "Selected_Media_${idx + 1}"
        var size = 0L
        var mime: String? = null
        try {
          mime = appContext.contentResolver.getType(uri)
          appContext.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
            if (c.moveToFirst()) {
              if (nameIdx >= 0) name = c.getString(nameIdx) ?: name
              if (sizeIdx >= 0 && !c.isNull(sizeIdx)) size = c.getLong(sizeIdx)
            }
          }
        } catch (_: Exception) {
        }
        val ext = name.substringAfterLast('.', "")
        val cat = JunkClassifier.inferCategory(ext, mime)
        IndexedFileItem(
          uniqueKey = "picker:${uri}",
          name = name,
          extension = ext,
          sizeBytes = size,
          parentPath = "Android Photo Picker (Zero-Permission)",
          fullPathOrUri = uri.toString(),
          contentUri = uri.toString(),
          modifiedAtMillis = System.currentTimeMillis(),
          mimeType = mime,
          category = cat,
          accessSource = AccessSource.PHOTO_PICKER,
          isDirectory = false,
          riskClassification = RiskClassification.PROTECTED,
          riskReason = "Read-only inspection via Android Photo Picker."
        )
      }
      _photoPickerItems.value = items
      _photoPickerDuplicates.value = container.duplicateAnalyzer.findDuplicates(items)
    }
  }

  fun setLargeFileThresholdMb(mb: Long) {
    viewModelScope.launch {
      container.repository.setLargeFileThresholdBytes(mb * 1024L * 1024L)
    }
  }

  fun setOldDownloadDays(days: Int) {
    viewModelScope.launch {
      container.repository.setOldDownloadThresholdDays(days)
    }
  }

  fun setIncludeEmptyDirs(include: Boolean) {
    viewModelScope.launch {
      container.repository.setIncludeEmptyDirs(include)
    }
  }

  fun clearAllLocalHistory() {
    viewModelScope.launch {
      container.repository.clearAllLocalHistory()
      _duplicateGroups.value = emptyList()
      _apkMetadata.value = emptyList()
      _selectedKeys.value = emptySet()
      _statusBanner.value = "Cleared local scan index and cleanup history"
    }
  }

  fun dismissBanner() {
    _statusBanner.value = null
  }

  companion object {
    fun factory(appContext: Context, container: AppContainer): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return CleanerViewModel(appContext.applicationContext, container) as T
        }
      }
  }
}

private data class RoomBundle(
  val latestSession: ScanSessionEntity?,
  val indexedFiles: List<IndexedFileItem>,
  val cleanupHistory: List<CleanupHistoryEntity>,
  val safTrees: List<com.nishant.cleanerpro.domain.model.SafTreeGrant>,
  val settings: CleanerSettings
)

private data class TransientBundle(
  val volumes: List<StorageVolumeInfo>,
  val permissions: PermissionSnapshot,
  val scanProgress: ScanProgress,
  val duplicateGroups: List<DuplicateGroup>,
  val apkMetadata: List<ApkMetadata>
)

private data class ActionBundle(
  val installedApps: List<InstalledAppInfo>,
  val appsLoading: Boolean,
  val selectedKeys: Set<String>,
  val pendingDeletionItems: List<IndexedFileItem>?,
  val pendingMediaConfirmation: CleanupPreparation.NeedsOsMediaConfirmation?
)

private data class ExtrasBundle(
  val lastCleanupResult: CleanupExecutionResult?,
  val photoPickerItems: List<IndexedFileItem>,
  val photoPickerDuplicates: List<DuplicateGroup>,
  val statusBanner: String?
)
