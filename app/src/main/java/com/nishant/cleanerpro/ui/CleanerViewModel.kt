package com.nishant.cleanerpro.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nishant.cleanerpro.AppContainer
import com.nishant.cleanerpro.data.local.AppThemeMode
import com.nishant.cleanerpro.data.local.CleanupHistoryEntity
import com.nishant.cleanerpro.data.local.CleanerSettings
import com.nishant.cleanerpro.data.local.ScanSessionEntity
import com.nishant.cleanerpro.domain.model.AccessSource
import com.nishant.cleanerpro.domain.model.ApkMetadata
import com.nishant.cleanerpro.domain.model.CleanupExecutionResult
import com.nishant.cleanerpro.domain.model.DeletionStatus
import com.nishant.cleanerpro.domain.model.DuplicateGroup
import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.InstalledAppInfo
import com.nishant.cleanerpro.domain.model.PermissionSnapshot
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.domain.model.SafTreeGrant
import com.nishant.cleanerpro.domain.model.ScanProgress
import com.nishant.cleanerpro.domain.model.StorageVolumeInfo
import com.nishant.cleanerpro.engine.AiChatTurn
import com.nishant.cleanerpro.engine.CleanupPreparation
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.engine.JunkClassifier
import com.nishant.cleanerpro.engine.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private const val VM_TAG = "CleanerViewModel"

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
    isNotificationPermissionRequired = false,
    isNotificationPermissionGranted = false,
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
  val isDeleting: Boolean = false,
  val cleanupProcessedCount: Int = 0,
  val cleanupTotalCount: Int = 0,
  val lastCleanupResult: CleanupExecutionResult? = null,
  val previewItem: IndexedFileItem? = null,
  val photoPickerItems: List<IndexedFileItem> = emptyList(),
  val photoPickerDuplicates: List<DuplicateGroup> = emptyList(),
  val aiMessages: List<AiChatTurn> = emptyList(),
  val aiIsStreaming: Boolean = false,
  val aiStreamingText: String = "",
  val statusBanner: String? = null
) {
  val primaryVolume: StorageVolumeInfo?
    get() = volumes.firstOrNull { it.isPrimary } ?: volumes.firstOrNull()

  val totalStorageBytes: Long
    get() = primaryVolume?.totalBytes ?: 0L

  val freeStorageBytes: Long
    get() = primaryVolume?.freeBytes ?: 0L

  val usedStorageBytes: Long
    get() = primaryVolume?.usedBytes ?: 0L

  val safeCandidates: List<IndexedFileItem>
    get() = indexedFiles.filter { it.riskClassification == RiskClassification.SAFE_CANDIDATE }

  val topPriorityPicks: List<IndexedFileItem>
    get() = indexedFiles
      .filter { it.cleanupScore >= 68 }
      .sortedWith(compareByDescending<IndexedFileItem> { it.cleanupScore }.thenByDescending { it.sizeBytes })

  val oldScreenshots: List<IndexedFileItem>
    get() = indexedFiles.filter { it.category == FileCategory.SCREENSHOTS }

  val blankOrCorrupted: List<IndexedFileItem>
    get() = indexedFiles.filter { it.category == FileCategory.BLANK_CORRUPTED }

  val oldDownloads: List<IndexedFileItem>
    get() = indexedFiles.filter { it.category == FileCategory.OLD_DOWNLOADS }

  val tempAndEmpty: List<IndexedFileItem>
    get() = indexedFiles.filter {
      it.category == FileCategory.TEMP_CACHE || it.category == FileCategory.EMPTY_DIRS
    }

  val largeFiles: List<IndexedFileItem>
    get() = indexedFiles.filter {
      !it.isDirectory && it.sizeBytes >= settings.largeFileThresholdBytes
    }.sortedByDescending { it.sizeBytes }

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
  private val _isDeleting = MutableStateFlow(false)
  private val _cleanupProgressPair = MutableStateFlow(0 to 0)
  private val _lastCleanupResult = MutableStateFlow<CleanupExecutionResult?>(null)
  private val _previewItem = MutableStateFlow<IndexedFileItem?>(null)
  private val _photoPickerItems = MutableStateFlow<List<IndexedFileItem>>(emptyList())
  private val _photoPickerDuplicates = MutableStateFlow<List<DuplicateGroup>>(emptyList())
  private val _aiMessages = MutableStateFlow<List<AiChatTurn>>(emptyList())
  private val _aiIsStreaming = MutableStateFlow(false)
  private val _aiStreamingText = MutableStateFlow("")
  private val _statusBanner = MutableStateFlow<String?>(null)

  private var scanJob: Job? = null
  private var aiJob: Job? = null
  private var lastAiUserMessage: String? = null
  private var pendingAllRequestedItems: List<IndexedFileItem> = emptyList()
  private var pendingAllowProtectedOverride: Boolean = false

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
    _isDeleting,
    _cleanupProgressPair,
    _lastCleanupResult,
    _previewItem,
    _photoPickerItems,
    _photoPickerDuplicates
  ) { arr ->
    ExtrasBundle(
      isDeleting = arr[0] as Boolean,
      progressPair = arr[1] as Pair<Int, Int>,
      lastCleanupResult = arr[2] as CleanupExecutionResult?,
      previewItem = arr[3] as IndexedFileItem?,
      photoPickerItems = arr[4] as List<IndexedFileItem>,
      photoPickerDuplicates = arr[5] as List<DuplicateGroup>
    )
  }

  private val aiFlow = combine(
    _aiMessages,
    _aiIsStreaming,
    _aiStreamingText,
    _statusBanner
  ) { msgs, streaming, streamText, banner ->
    AiBundle(msgs, streaming, streamText, banner)
  }

  val uiState: StateFlow<CleanerUiState> = combine(
    roomCombinedFlow,
    transientCombinedFlow,
    selectionAndActionFlow,
    extrasFlow,
    aiFlow
  ) { room, transient, action, extras, ai ->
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
      isDeleting = extras.isDeleting,
      cleanupProcessedCount = extras.progressPair.first,
      cleanupTotalCount = extras.progressPair.second,
      lastCleanupResult = extras.lastCleanupResult,
      previewItem = extras.previewItem,
      photoPickerItems = extras.photoPickerItems,
      photoPickerDuplicates = extras.photoPickerDuplicates,
      aiMessages = ai.messages,
      aiIsStreaming = ai.isStreaming,
      aiStreamingText = ai.streamingText,
      statusBanner = ai.banner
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

  fun startDeepScan(quickCleanAfter: Boolean = false) {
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
        progressPercent = 4,
        phase = "Preparing device checkup…",
        currentLocation = "Measuring storage"
      )

      try {
        val scanOut = container.scannerEngine.runDeepScan(
          volumes = volumes,
          permissions = perms,
          settings = settings,
          onProgress = { progress -> _scanProgress.value = progress }
        )

        var enrichedItems = scanOut.items

        _scanProgress.update {
          it.copy(
            progressPercent = 86,
            phase = "Finding exact duplicates…",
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
            if (h != null) {
              item.copy(
                sha256Hash = h,
                cleanupScore = maxOf(item.cleanupScore, 78)
              )
            } else {
              item
            }
          }
        }
        _duplicateGroups.value = dupes

        val apkItems = enrichedItems.filter { it.category == FileCategory.APK_INSTALLERS }
        val apkMeta = if (apkItems.isNotEmpty()) {
          _scanProgress.update {
            it.copy(
              progressPercent = 94,
              phase = "Checking app installers…",
              currentLocation = "${apkItems.size} APK file(s)"
            )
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
                riskReason = "${meta.statusSummary} — safe to remove.",
                cleanupScore = 88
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
          progressPercent = 100,
          phase = "Done",
          scannedCount = enrichedItems.size,
          indexedBytes = totalBytes,
          clutterBytesFound = safeBytes + dupeWasted,
          duplicatesHashed = hashLookup.size
        )

        if (quickCleanAfter) {
          val safeNow = enrichedItems.filter { it.riskClassification == RiskClassification.SAFE_CANDIDATE }
          if (safeNow.isNotEmpty()) {
            executeImmediateItems(safeNow, allowProtectedOverride = false)
          } else {
            _statusBanner.value = "Your phone has no temporary junk files right now"
          }
        }
      } catch (_: CancellationException) {
        _scanProgress.value = ScanProgress(isScanning = false, phase = "Cancelled")
        _statusBanner.value = "Scan stopped"
      } catch (e: Throwable) {
        _scanProgress.value = ScanProgress(
          isScanning = false,
          phase = "Error",
          errorMessage = e.localizedMessage
        )
        _statusBanner.value = "Couldn't finish scan: ${e.localizedMessage ?: "Please try again"}"
      }
    }
  }

  fun cancelScan() {
    scanJob?.cancel()
    _scanProgress.value = ScanProgress(isScanning = false, phase = "Cancelled")
  }

  fun quickCleanSafeNow() {
    if (_isDeleting.value) return
    val safeNow = uiState.value.safeCandidates
    if (safeNow.isEmpty()) {
      if (uiState.value.latestSession == null) {
        startDeepScan(quickCleanAfter = true)
      } else {
        _statusBanner.value = "No temporary junk files found to clean"
      }
      return
    }
    executeImmediateItems(safeNow, allowProtectedOverride = false)
  }

  private fun executeImmediateItems(
    items: List<IndexedFileItem>,
    allowProtectedOverride: Boolean
  ) {
    if (items.isEmpty() || _isDeleting.value) return
    pendingAllRequestedItems = items
    pendingAllowProtectedOverride = allowProtectedOverride

    viewModelScope.launch {
      _isDeleting.value = true
      _cleanupProgressPair.value = 0 to items.size
      try {
        when (val prep = withContext(Dispatchers.IO) {
          container.cleanupExecutor.prepareDeletion(items, allowProtectedOverride)
        }) {
          is CleanupPreparation.NeedsOsMediaConfirmation -> {
            _pendingMediaConfirmation.value = prep
          }
          is CleanupPreparation.ReadyToExecuteDirect -> {
            val result = container.cleanupExecutor.executeCleanup(
              requestedItems = items,
              allowProtectedOverride = allowProtectedOverride,
              onProgress = { done, total -> _cleanupProgressPair.value = done to total }
            )
            handleCleanupComplete(result)
          }
        }
      } catch (t: Throwable) {
        _isDeleting.value = false
        _cleanupProgressPair.value = 0 to 0
        pendingAllRequestedItems = emptyList()
        _statusBanner.value = "Cleanup couldn't start: ${t.localizedMessage ?: "Try fewer items"}"
      }
    }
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

  fun selectItems(items: List<IndexedFileItem>) {
    val keys = items.map { it.uniqueKey }.toSet()
    _selectedKeys.update { it + keys }
  }

  fun selectSafeCandidates() {
    val safeKeys = uiState.value.safeCandidates.map { it.uniqueKey }.toSet()
    _selectedKeys.update { it + safeKeys }
  }

  fun selectDuplicateExtrasInGroup(group: DuplicateGroup) {
    if (group.items.size <= 1) return
    val extras = group.items.drop(1).map { it.uniqueKey }.toSet()
    _selectedKeys.update { it + extras }
  }

  fun selectAllDuplicateExtras() {
    val extras = uiState.value.duplicateGroups.flatMap { it.items.drop(1) }.map { it.uniqueKey }.toSet()
    _selectedKeys.update { it + extras }
  }

  fun clearSelection() {
    _selectedKeys.value = emptySet()
  }

  fun openPreview(item: IndexedFileItem) {
    _previewItem.value = item
  }

  fun closePreview() {
    _previewItem.value = null
  }

  fun requestCleanupReview(items: List<IndexedFileItem>) {
    if (items.isEmpty() || _isDeleting.value) return
    _pendingDeletionItems.value = items
  }

  fun dismissCleanupReview() {
    _pendingDeletionItems.value = null
  }

  fun confirmAndExecuteCleanup(allowProtectedOverride: Boolean) {
    val items = _pendingDeletionItems.value ?: return
    _pendingDeletionItems.value = null
    executeImmediateItems(items, allowProtectedOverride)
  }

  fun onMediaDeleteConfirmationResult(approved: Boolean) {
    val currentPrep = _pendingMediaConfirmation.value ?: run {
      _isDeleting.value = false
      return
    }
    _pendingMediaConfirmation.value = null

    viewModelScope.launch {
      try {
        val nextBatch = withContext(Dispatchers.IO) {
          container.cleanupExecutor.prepareNextMediaBatch(currentPrep, approved)
        }
        if (nextBatch != null) {
          _pendingMediaConfirmation.value = nextBatch
          return@launch
        }

        val confirmedMediaItems = if (approved) {
          currentPrep.accumulatedConfirmedItems + currentPrep.currentBatchItems
        } else {
          currentPrep.accumulatedConfirmedItems
        }
        val result = container.cleanupExecutor.executeCleanup(
          requestedItems = pendingAllRequestedItems,
          allowProtectedOverride = pendingAllowProtectedOverride,
          alreadyConfirmedMediaItems = confirmedMediaItems,
          onProgress = { done, total -> _cleanupProgressPair.value = done to total }
        )
        handleCleanupComplete(result)
      } catch (t: Throwable) {
        _isDeleting.value = false
        _cleanupProgressPair.value = 0 to 0
        pendingAllRequestedItems = emptyList()
        _statusBanner.value = "Cleanup error: ${t.localizedMessage ?: "Some items remained"}"
      }
    }
  }

  fun onMediaDeleteLaunchFailed(message: String?) {
    _pendingMediaConfirmation.value = null
    _isDeleting.value = false
    _cleanupProgressPair.value = 0 to 0
    pendingAllRequestedItems = emptyList()
    _statusBanner.value = "Could not open Android delete confirmation: ${message ?: "Try again"}"
  }

  private fun handleCleanupComplete(result: CleanupExecutionResult) {
    _isDeleting.value = false
    _cleanupProgressPair.value = 0 to 0
    pendingAllRequestedItems = emptyList()
    _lastCleanupResult.value = result
    val deletedKeys = result.outcomes
      .filter { it.status == DeletionStatus.DELETED }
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
      _statusBanner.value = "Folder added: $displayName"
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
        var name = "Photo_${idx + 1}"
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
          uniqueKey = "picker:$uri",
          name = name,
          extension = ext,
          sizeBytes = size,
          parentPath = "Picked Photos",
          fullPathOrUri = uri.toString(),
          contentUri = uri.toString(),
          modifiedAtMillis = System.currentTimeMillis(),
          mimeType = mime,
          category = cat,
          accessSource = AccessSource.PHOTO_PICKER,
          isDirectory = false,
          riskClassification = RiskClassification.PROTECTED,
          riskReason = "View-only comparison from Photo Picker."
        )
      }
      _photoPickerItems.value = items
      _photoPickerDuplicates.value = container.duplicateAnalyzer.findDuplicates(items)
    }
  }

  // --- AI Storage Assistant (Firebase AI Logic) ---

  fun sendAiMessage(userText: String) {
    val cleanMsg = userText.trim()
    if (cleanMsg.isEmpty() || _aiIsStreaming.value) return
    lastAiUserMessage = cleanMsg

    val historyBeforeUser = _aiMessages.value
    val userTurn = AiChatTurn(id = UUID.randomUUID().toString(), isUser = true, text = cleanMsg)
    _aiMessages.value = historyBeforeUser + userTurn
    _aiIsStreaming.value = true
    _aiStreamingText.value = ""

    aiJob?.cancel()
    aiJob = viewModelScope.launch {
      try {
        val snapshotContext = buildRealDeviceContextForAi()
        var latestReply = ""
        container.aiAssistant.streamChatReply(
          history = historyBeforeUser,
          userMessage = cleanMsg,
          deviceSnapshotContext = snapshotContext
        ).collect { partial ->
          latestReply = partial
          _aiStreamingText.value = partial
        }

        if (latestReply.isNotBlank()) {
          _aiMessages.update {
            it + AiChatTurn(id = UUID.randomUUID().toString(), isUser = false, text = latestReply)
          }
        } else {
          _aiMessages.update {
            it + AiChatTurn(
              id = UUID.randomUUID().toString(),
              isUser = false,
              text = "AI returned an empty response. Please try again.",
              isError = true
            )
          }
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(VM_TAG, "AI Assistant timed out", e)
        _aiMessages.update {
          it + AiChatTurn(
            id = UUID.randomUUID().toString(),
            isUser = false,
            text = "Request timed out. Check your internet connection and tap Retry.",
            isError = true
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(VM_TAG, "AI Assistant failed", e)
        _aiMessages.update {
          it + AiChatTurn(
            id = UUID.randomUUID().toString(),
            isUser = false,
            text = e.localizedMessage ?: "AI Assistant couldn't connect right now.",
            isError = true
          )
        }
      } finally {
        _aiIsStreaming.value = false
        _aiStreamingText.value = ""
      }
    }
  }

  fun retryLastAiMessage() {
    val last = lastAiUserMessage ?: return
    if (_aiIsStreaming.value) return
    _aiMessages.update { list ->
      list.dropLastWhile { it.isError || (it.isUser && it.text == last) }
    }
    sendAiMessage(last)
  }

  fun clearAiChat() {
    aiJob?.cancel()
    _aiIsStreaming.value = false
    _aiStreamingText.value = ""
    _aiMessages.value = emptyList()
    lastAiUserMessage = null
  }

  private fun buildRealDeviceContextForAi(): String {
    val s = uiState.value
    val topLarge = s.largeFiles.take(5).joinToString("; ") {
      "${it.name} (${FormatUtils.formatBytes(it.sizeBytes)})"
    }.ifBlank { "None scanned" }
    val topApps = s.installedApps
      .filter { it.statsAvailable }
      .sortedByDescending { it.totalMeasuredBytes ?: 0L }
      .take(5)
      .joinToString("; ") {
        "${it.appName} (${FormatUtils.formatBytes(it.totalMeasuredBytes ?: 0L)}, cache ${FormatUtils.formatBytes(it.cacheBytes ?: 0L)})"
      }.ifBlank { "App sizes not loaded yet" }

    return """
      User Name: ${s.settings.profileName.ifBlank { "Not set" }}
      Device: ${s.settings.deviceLabel}
      Total Internal Storage: ${FormatUtils.formatStorageBytes(s.totalStorageBytes)}
      Used Storage: ${FormatUtils.formatStorageBytes(s.usedStorageBytes)}
      Free Storage: ${FormatUtils.formatStorageBytes(s.freeStorageBytes)}
      Last Deep Scan: ${s.latestSession?.let { FormatUtils.formatDateTime(it.completedAtMillis) } ?: "Not scanned yet"}
      Total Scanned Files: ${s.indexedFiles.size}
      Safe Temporary Junk: ${s.safeCandidates.size} files (${FormatUtils.formatBytes(s.safeCandidates.sumOf { it.sizeBytes })})
      Blank & Broken Files: ${s.blankOrCorrupted.size} files
      Old Screenshots: ${s.oldScreenshots.size} files (${FormatUtils.formatBytes(s.oldScreenshots.sumOf { it.sizeBytes })})
      Old Downloads: ${s.oldDownloads.size} files (${FormatUtils.formatBytes(s.oldDownloads.sumOf { it.sizeBytes })})
      Duplicates: ${s.duplicateGroups.size} groups (${FormatUtils.formatBytes(s.duplicateGroups.sumOf { it.wastedBytes })} reclaimable)
      APK Installers: ${s.apkMetadata.size} files
      Largest Files: $topLarge
      Top Heavy Apps: $topApps
    """.trimIndent()
  }

  // --- Local Account & Settings ---

  fun saveLocalAccount(
    name: String,
    deviceLabel: String,
    avatarId: Int,
    storageGoalFreeGb: Int
  ) {
    viewModelScope.launch {
      container.repository.saveLocalAccount(name, deviceLabel, avatarId, storageGoalFreeGb)
      _statusBanner.value = "Local account saved on device"
    }
  }

  fun clearLocalAccount() {
    viewModelScope.launch {
      container.repository.clearLocalAccount()
      _statusBanner.value = "Local account reset"
    }
  }

  fun setProfileName(name: String) {
    viewModelScope.launch { container.repository.setProfileName(name) }
  }

  fun setThemeMode(mode: AppThemeMode) {
    viewModelScope.launch { container.repository.setThemeMode(mode) }
  }

  fun setHapticsEnabled(enabled: Boolean) {
    viewModelScope.launch { container.repository.setHapticsEnabled(enabled) }
  }

  fun setReduceMotion(reduce: Boolean) {
    viewModelScope.launch { container.repository.setReduceMotion(reduce) }
  }

  fun setRemindersEnabled(enabled: Boolean) {
    viewModelScope.launch {
      val days = container.repository.settings.first().reminderIntervalDays
      container.repository.setRemindersEnabled(enabled)
      NotificationHelper.scheduleReminders(appContext, enabled, days)
      refreshEnvironment()
      if (enabled) {
        NotificationHelper.postStorageCheckupNotification(appContext)
      }
    }
  }

  fun setReminderIntervalDays(days: Int) {
    viewModelScope.launch {
      val enabled = container.repository.settings.first().remindersEnabled
      container.repository.setReminderIntervalDays(days)
      if (enabled) {
        NotificationHelper.scheduleReminders(appContext, true, days)
      }
    }
  }

  fun completeOnboarding() {
    viewModelScope.launch { container.repository.setOnboardingCompleted(true) }
  }

  fun setLargeFileThresholdMb(mb: Long) {
    viewModelScope.launch { container.repository.setLargeFileThresholdBytes(mb * 1024L * 1024L) }
  }

  fun setOldDownloadDays(days: Int) {
    viewModelScope.launch { container.repository.setOldDownloadThresholdDays(days) }
  }

  fun setScreenshotAgeDays(days: Int) {
    viewModelScope.launch { container.repository.setScreenshotAgeDays(days) }
  }

  fun setIncludeEmptyDirs(include: Boolean) {
    viewModelScope.launch { container.repository.setIncludeEmptyDirs(include) }
  }

  fun clearAllLocalHistory() {
    viewModelScope.launch {
      container.repository.clearAllLocalHistory()
      _duplicateGroups.value = emptyList()
      _apkMetadata.value = emptyList()
      _selectedKeys.value = emptySet()
      _statusBanner.value = "Local scan history cleared"
    }
  }

  fun sendTestReminderNotification() {
    NotificationHelper.postStorageCheckupNotification(appContext)
    _statusBanner.value = "Storage checkup notification sent"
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
  val safTrees: List<SafTreeGrant>,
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
  val isDeleting: Boolean,
  val progressPair: Pair<Int, Int>,
  val lastCleanupResult: CleanupExecutionResult?,
  val previewItem: IndexedFileItem?,
  val photoPickerItems: List<IndexedFileItem>,
  val photoPickerDuplicates: List<DuplicateGroup>
)

private data class AiBundle(
  val messages: List<AiChatTurn>,
  val isStreaming: Boolean,
  val streamingText: String,
  val banner: String?
)
