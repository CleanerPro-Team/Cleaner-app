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
import com.nishant.cleanerpro.data.local.AutomationAlertEntity
import com.nishant.cleanerpro.data.local.BatteryTelemetryEntity
import com.nishant.cleanerpro.data.local.CleanerSettings
import com.nishant.cleanerpro.data.local.CleanupHistoryEntity
import com.nishant.cleanerpro.data.local.FavoriteFolderEntity
import com.nishant.cleanerpro.data.local.RecycleBinEntity
import com.nishant.cleanerpro.data.local.ScanSessionEntity
import com.nishant.cleanerpro.data.local.StorageSnapshotEntity
import com.nishant.cleanerpro.data.local.VaultItemEntity
import com.nishant.cleanerpro.domain.model.AccessSource
import com.nishant.cleanerpro.domain.model.ApkMetadata
import com.nishant.cleanerpro.domain.model.BlurryPhotoCandidate
import com.nishant.cleanerpro.domain.model.CleanupExecutionResult
import com.nishant.cleanerpro.domain.model.DeletionStatus
import com.nishant.cleanerpro.domain.model.DeviceIntelligenceSnapshot
import com.nishant.cleanerpro.domain.model.DuplicateGroup
import com.nishant.cleanerpro.domain.model.FileBrowserEntry
import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.InstalledAppInfo
import com.nishant.cleanerpro.domain.model.PermissionSnapshot
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.domain.model.SafTreeGrant
import com.nishant.cleanerpro.domain.model.ScanProgress
import com.nishant.cleanerpro.domain.model.SimilarPhotoGroup
import com.nishant.cleanerpro.domain.model.StorageVolumeInfo
import com.nishant.cleanerpro.domain.model.TreemapSegment
import com.nishant.cleanerpro.engine.AiChatTurn
import com.nishant.cleanerpro.engine.ArchiveInspectResult
import com.nishant.cleanerpro.engine.AutomationScheduler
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

private const val VM_TAG = "CleanerViewModel"

enum class LargeFileSort {
  SIZE_DESC,
  DATE_DESC,
  NAME_ASC
}

data class FileManagerPaneState(
  val currentPath: String = "",
  val activeSafUri: String? = null,
  val entries: List<FileBrowserEntry> = emptyList(),
  val selectedKeys: Set<String> = emptySet(),
  val loading: Boolean = false,
  val errorMessage: String? = null
)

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
  val similarPhotoGroups: List<SimilarPhotoGroup> = emptyList(),
  val blurryPhotos: List<BlurryPhotoCandidate> = emptyList(),
  val treemapSegments: List<TreemapSegment> = emptyList(),
  val apkMetadata: List<ApkMetadata> = emptyList(),
  val installedApps: List<InstalledAppInfo> = emptyList(),
  val appsLoading: Boolean = false,
  val cleanupHistory: List<CleanupHistoryEntity> = emptyList(),
  val storageSnapshots: List<StorageSnapshotEntity> = emptyList(),
  val recycleBinItems: List<RecycleBinEntity> = emptyList(),
  val vaultItems: List<VaultItemEntity> = emptyList(),
  val favoriteFolders: List<FavoriteFolderEntity> = emptyList(),
  val batteryHistory: List<BatteryTelemetryEntity> = emptyList(),
  val automationAlerts: List<AutomationAlertEntity> = emptyList(),
  val deviceIntelligence: DeviceIntelligenceSnapshot? = null,
  val primaryPane: FileManagerPaneState = FileManagerPaneState(),
  val secondaryPane: FileManagerPaneState = FileManagerPaneState(),
  val archiveInspectResult: Pair<FileBrowserEntry, ArchiveInspectResult>? = null,
  val hasClipboardContent: Boolean = false,
  val settings: CleanerSettings = CleanerSettings(),
  val isAppUnlocked: Boolean = false,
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
  val nlSearchResults: List<IndexedFileItem> = emptyList(),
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

  val screenRecordings: List<IndexedFileItem>
    get() = indexedFiles.filter { it.category == FileCategory.SCREEN_RECORDINGS }

  val whatsappMedia: List<IndexedFileItem>
    get() = indexedFiles.filter { it.category == FileCategory.WHATSAPP_MEDIA }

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
  private val _similarPhotoGroups = MutableStateFlow<List<SimilarPhotoGroup>>(emptyList())
  private val _blurryPhotos = MutableStateFlow<List<BlurryPhotoCandidate>>(emptyList())
  private val _treemapSegments = MutableStateFlow<List<TreemapSegment>>(emptyList())
  private val _apkMetadata = MutableStateFlow<List<ApkMetadata>>(emptyList())
  private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
  private val _appsLoading = MutableStateFlow(false)
  private val _deviceIntelligence = MutableStateFlow<DeviceIntelligenceSnapshot?>(null)
  private val _primaryPane = MutableStateFlow(FileManagerPaneState(currentPath = container.fileManager.defaultInternalRoot()))
  private val _secondaryPane = MutableStateFlow(FileManagerPaneState(currentPath = container.fileManager.defaultInternalRoot()))
  private val _archiveInspectResult = MutableStateFlow<Pair<FileBrowserEntry, ArchiveInspectResult>?>(null)
  private val _hasClipboardContent = MutableStateFlow(false)
  private val _isAppUnlocked = MutableStateFlow(false)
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
  private val _nlSearchResults = MutableStateFlow<List<IndexedFileItem>>(emptyList())
  private val _statusBanner = MutableStateFlow<String?>(null)

  private var scanJob: Job? = null
  private var aiJob: Job? = null
  private var lastAiUserMessage: String? = null
  private var pendingAllRequestedItems: List<IndexedFileItem> = emptyList()
  private var pendingAllowProtectedOverride: Boolean = false

  private val roomCoreFlow = combine(
    container.repository.latestSession,
    container.repository.indexedFiles,
    container.repository.cleanupHistory,
    container.repository.safTrees,
    container.repository.settings
  ) { session, files, history, safTrees, settings ->
    RoomCoreBundle(session, files, history, safTrees, settings)
  }

  private val roomSuiteFlow = combine(
    container.repository.storageSnapshots ?: flowOf(emptyList()),
    container.repository.recycleBinItems ?: flowOf(emptyList()),
    container.repository.vaultItems ?: flowOf(emptyList()),
    container.repository.favoriteFolders ?: flowOf(emptyList()),
    container.repository.batteryHistory ?: flowOf(emptyList())
  ) { snapshots, trash, vault, favs, battery ->
    RoomSuiteBundle(snapshots, trash, vault, favs, battery)
  }

  private val roomAlertsAndIntelFlow = combine(
    container.repository.automationAlerts ?: flowOf(emptyList()),
    _deviceIntelligence,
    _treemapSegments,
    _similarPhotoGroups,
    _blurryPhotos
  ) { alerts, intel, treemap, similar, blurry ->
    SuiteIntelBundle(alerts, intel, treemap, similar, blurry)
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

  private val fileManagerBundleFlow = combine(
    _primaryPane,
    _secondaryPane,
    _archiveInspectResult,
    _hasClipboardContent,
    _isAppUnlocked
  ) { primary, secondary, archive, clip, unlocked ->
    FileSecurityBundle(primary, secondary, archive, clip, unlocked)
  }

  private val extrasCoreFlow = combine(
    _isDeleting,
    _cleanupProgressPair,
    _lastCleanupResult,
    _previewItem
  ) { deleting, pair, lastRes, preview ->
    ExtrasCoreBundle(deleting, pair, lastRes, preview)
  }

  private val pickerAndNlFlow = combine(
    _photoPickerItems,
    _photoPickerDuplicates,
    _nlSearchResults
  ) { pickerItems, pickerDupes, nlResults ->
    PickerNlBundle(pickerItems, pickerDupes, nlResults)
  }

  private val aiFlow = combine(
    _aiMessages,
    _aiIsStreaming,
    _aiStreamingText,
    _statusBanner
  ) { msgs, streaming, streamText, banner ->
    AiBundle(msgs, streaming, streamText, banner)
  }

  private val roomAndSuiteMetaFlow = combine(
    roomCoreFlow,
    roomSuiteFlow,
    roomAlertsAndIntelFlow,
    fileManagerBundleFlow
  ) { core, suite, intel, filesSec ->
    MasterRoomBundle(core, suite, intel, filesSec)
  }

  private val runtimeUiMetaFlow = combine(
    transientCombinedFlow,
    selectionAndActionFlow,
    extrasCoreFlow,
    pickerAndNlFlow,
    aiFlow
  ) { transient, action, extras, pickerNl, ai ->
    MasterRuntimeBundle(transient, action, extras, pickerNl, ai)
  }

  val uiState: StateFlow<CleanerUiState> = combine(
    roomAndSuiteMetaFlow,
    runtimeUiMetaFlow
  ) { room, runtime ->
    val core = room.core
    val suite = room.suite
    val intel = room.intel
    val filesSec = room.filesSec
    val transient = runtime.transient
    val action = runtime.action
    val extras = runtime.extras
    val pickerNl = runtime.pickerNl
    val ai = runtime.ai

    CleanerUiState(
      volumes = transient.volumes,
      permissions = transient.permissions.copy(grantedSafTrees = core.safTrees),
      scanProgress = transient.scanProgress,
      latestSession = core.latestSession,
      indexedFiles = core.indexedFiles,
      duplicateGroups = transient.duplicateGroups,
      similarPhotoGroups = intel.similarPhotoGroups,
      blurryPhotos = intel.blurryPhotos,
      treemapSegments = intel.treemapSegments,
      apkMetadata = transient.apkMetadata,
      installedApps = action.installedApps,
      appsLoading = action.appsLoading,
      cleanupHistory = core.cleanupHistory,
      storageSnapshots = suite.storageSnapshots,
      recycleBinItems = suite.recycleBinItems,
      vaultItems = suite.vaultItems,
      favoriteFolders = suite.favoriteFolders,
      batteryHistory = suite.batteryHistory,
      automationAlerts = intel.automationAlerts,
      deviceIntelligence = intel.deviceIntelligence,
      primaryPane = filesSec.primaryPane,
      secondaryPane = filesSec.secondaryPane,
      archiveInspectResult = filesSec.archiveInspectResult,
      hasClipboardContent = filesSec.hasClipboardContent,
      settings = core.settings,
      isAppUnlocked = filesSec.isAppUnlocked || !core.settings.appLockEnabled,
      selectedKeys = action.selectedKeys,
      pendingDeletionItems = action.pendingDeletionItems,
      pendingMediaConfirmation = action.pendingMediaConfirmation,
      isDeleting = extras.isDeleting,
      cleanupProcessedCount = extras.progressPair.first,
      cleanupTotalCount = extras.progressPair.second,
      lastCleanupResult = extras.lastCleanupResult,
      previewItem = extras.previewItem,
      photoPickerItems = pickerNl.photoPickerItems,
      photoPickerDuplicates = pickerNl.photoPickerDuplicates,
      aiMessages = ai.messages,
      aiIsStreaming = ai.isStreaming,
      aiStreamingText = ai.streamingText,
      nlSearchResults = pickerNl.nlSearchResults,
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
    refreshFileManagerPanes()
    rescheduleAutomationFromSettings()
  }

  private fun observeHydratedArtifacts() {
    viewModelScope.launch {
      container.repository.indexedFiles.collect { files ->
        _treemapSegments.value = withContext(Dispatchers.Default) {
          container.storageIntelligence.buildTreemapSegments(files)
        }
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

  private fun rescheduleAutomationFromSettings() {
    viewModelScope.launch {
      val s = container.repository.settings.first()
      AutomationScheduler.schedulePeriodicChecks(
        context = appContext,
        enabled = s.remindersEnabled || s.weeklyReportEnabled || s.largeFileAlertEnabled || s.downloadsMonitorEnabled,
        intervalDays = s.reminderIntervalDays,
        batteryFriendly = s.batteryFriendlyScheduling
      )
    }
  }

  fun refreshEnvironment() {
    viewModelScope.launch(Dispatchers.IO) {
      val prevGranted = _permissions.value.isAllFilesAccessGranted
      val volumes = container.volumeInspector.inspectVolumes()
      val safTrees = container.repository.getSafTreesSnapshot()
      val perms = container.permissionChecker.snapshot(safTrees)
      val primary = volumes.firstOrNull { it.isPrimary } ?: volumes.firstOrNull()
      val devIntel = container.deviceIntelligence.captureSnapshot(primary)
      _volumes.value = volumes
      _permissions.value = perms
      _deviceIntelligence.value = devIntel
      _hasClipboardContent.value = container.privacyVault.hasClipboardContent()

      if (!prevGranted && perms.isAllFilesAccessGranted) {
        _statusBanner.value = "Deep Storage Access detected! Refreshing folders."
        loadPanePath(isSecondary = false, path = _primaryPane.value.currentPath)
        loadPanePath(isSecondary = true, path = _secondaryPane.value.currentPath)
      }
    }
  }

  fun refreshDeviceIntelligence() {
    viewModelScope.launch(Dispatchers.IO) {
      val primary = _volumes.value.firstOrNull { it.isPrimary } ?: _volumes.value.firstOrNull()
      val snap = container.deviceIntelligence.captureSnapshot(primary)
      _deviceIntelligence.value = snap
      _hasClipboardContent.value = container.privacyVault.hasClipboardContent()
      container.repository.recordBatteryTelemetry(
        BatteryTelemetryEntity(
          timestampMillis = System.currentTimeMillis(),
          batteryPercent = snap.batteryLevelPct,
          tempCelsius = snap.batteryTempCelsius,
          statusLabel = snap.batteryStatusLabel,
          plugLabel = snap.batteryPlugLabel,
          voltageMv = snap.batteryVoltageMv
        )
      )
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
            progressPercent = 82,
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

        _scanProgress.update {
          it.copy(
            progressPercent = 88,
            phase = "Analyzing similar & blurry photos…",
            currentLocation = "Perceptual photo check"
          )
        }
        val (similarGroups, blurryList) = container.storageIntelligence.analyzeVisualMedia(enrichedItems)
        _similarPhotoGroups.value = similarGroups
        _blurryPhotos.value = blurryList

        val apkItems = enrichedItems.filter { it.category == FileCategory.APK_INSTALLERS }
        val apkMeta = if (apkItems.isNotEmpty()) {
          _scanProgress.update {
            it.copy(
              progressPercent = 94,
              phase = "Auditing APK installers…",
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

        val primary = volumes.firstOrNull { it.isPrimary } ?: volumes.firstOrNull()
        if (primary != null && primary.totalBytes > 0L) {
          container.repository.recordStorageSnapshot(
            StorageSnapshotEntity(
              timestampMillis = System.currentTimeMillis(),
              totalBytes = primary.totalBytes,
              usedBytes = primary.usedBytes,
              freeBytes = primary.freeBytes,
              safeJunkBytes = safeBytes,
              duplicateBytes = dupeWasted
            )
          )
        }
        refreshDeviceIntelligence()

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

  // --- Recycle Bin ---

  fun moveIndexedItemsToTrash(items: List<IndexedFileItem>) {
    if (items.isEmpty()) return
    viewModelScope.launch {
      val entries = items.map { item ->
        FileBrowserEntry(
          key = item.uniqueKey,
          name = item.name,
          fullPathOrUri = item.fullPathOrUri,
          contentUri = item.contentUri,
          isDirectory = item.isDirectory,
          sizeBytes = item.sizeBytes,
          modifiedAtMillis = item.modifiedAtMillis,
          mimeType = item.mimeType,
          childCount = null,
          isSafEntry = item.accessSource == AccessSource.SAF_TREE
        )
      }
      val moved = container.fileManager.moveToRecycleBin(entries).getOrDefault(0)
      if (moved > 0) {
        container.repository.removeDeletedKeys(items.map { it.uniqueKey })
        _selectedKeys.update { it - items.map { f -> f.uniqueKey }.toSet() }
        refreshEnvironment()
        refreshFileManagerPanes()
        _statusBanner.value = "Moved $moved item(s) to Recycle Bin (kept 30 days)"
      } else {
        _statusBanner.value = "Selected files need permanent OS confirmation or are protected"
      }
    }
  }

  fun restoreTrashItem(item: RecycleBinEntity) {
    viewModelScope.launch {
      container.fileManager.restoreFromRecycleBin(item)
        .onSuccess { restoredPath ->
          refreshFileManagerPanes()
          _statusBanner.value = "Restored ${item.originalName} to ${File(restoredPath).parentFile?.name ?: "storage"}"
        }
        .onFailure {
          _statusBanner.value = it.localizedMessage ?: "Could not restore file"
        }
    }
  }

  fun purgeTrashItem(item: RecycleBinEntity) {
    viewModelScope.launch {
      container.fileManager.permanentlyDeleteFromRecycleBin(item)
      _statusBanner.value = "Permanently removed ${item.originalName}"
    }
  }

  fun emptyRecycleBin() {
    viewModelScope.launch {
      val count = container.fileManager.emptyRecycleBin()
      _statusBanner.value = "Emptied $count item(s) from Recycle Bin"
    }
  }

  // --- Professional File Manager ---

  fun refreshFileManagerPanes() {
    loadPanePath(isSecondary = false, path = _primaryPane.value.currentPath)
    loadPanePath(isSecondary = true, path = _secondaryPane.value.currentPath)
  }

  fun loadPanePath(isSecondary: Boolean, path: String) {
    val flow = if (isSecondary) _secondaryPane else _primaryPane
    viewModelScope.launch {
      flow.update { it.copy(currentPath = path, activeSafUri = null, loading = true, errorMessage = null) }
      val (entries, err) = container.fileManager.listDirectory(path)
      flow.update {
        it.copy(
          entries = entries,
          selectedKeys = emptySet(),
          loading = false,
          errorMessage = err
        )
      }
    }
  }

  fun loadPaneSafTree(isSecondary: Boolean, treeUri: String, label: String) {
    val flow = if (isSecondary) _secondaryPane else _primaryPane
    viewModelScope.launch {
      flow.update { it.copy(currentPath = label, activeSafUri = treeUri, loading = true, errorMessage = null) }
      val (entries, err) = container.fileManager.listSafTreeRoot(treeUri)
      flow.update {
        it.copy(
          entries = entries,
          selectedKeys = emptySet(),
          loading = false,
          errorMessage = err
        )
      }
    }
  }

  fun navigatePaneUp(isSecondary: Boolean) {
    val flow = if (isSecondary) _secondaryPane else _primaryPane
    val current = flow.value
    if (current.activeSafUri != null) {
      loadPanePath(isSecondary, container.fileManager.defaultInternalRoot())
      return
    }
    val parent = File(current.currentPath).parentFile
    val rootPath = container.fileManager.defaultInternalRoot()
    if (parent != null && current.currentPath != rootPath && parent.canRead()) {
      loadPanePath(isSecondary, parent.absolutePath)
    }
  }

  fun togglePaneEntrySelection(isSecondary: Boolean, key: String) {
    val flow = if (isSecondary) _secondaryPane else _primaryPane
    flow.update { state ->
      val next = if (key in state.selectedKeys) state.selectedKeys - key else state.selectedKeys + key
      state.copy(selectedKeys = next)
    }
  }

  fun clearPaneSelection(isSecondary: Boolean) {
    val flow = if (isSecondary) _secondaryPane else _primaryPane
    flow.update { it.copy(selectedKeys = emptySet()) }
  }

  fun createFolderInPane(isSecondary: Boolean, folderName: String) {
    val pane = (if (isSecondary) _secondaryPane else _primaryPane).value
    if (pane.activeSafUri != null) {
      _statusBanner.value = "Folder creation is supported in direct internal/SD folders"
      return
    }
    viewModelScope.launch {
      container.fileManager.createFolder(pane.currentPath, folderName)
        .onSuccess {
          loadPanePath(isSecondary, pane.currentPath)
          _statusBanner.value = "Created folder ${it.name}"
        }
        .onFailure {
          _statusBanner.value = it.localizedMessage ?: "Could not create folder"
        }
    }
  }

  fun renameFileEntry(isSecondary: Boolean, entry: FileBrowserEntry, newName: String) {
    val pane = (if (isSecondary) _secondaryPane else _primaryPane).value
    viewModelScope.launch {
      container.fileManager.renameEntry(entry, newName)
        .onSuccess {
          if (pane.activeSafUri != null) loadPaneSafTree(isSecondary, pane.activeSafUri, pane.currentPath)
          else loadPanePath(isSecondary, pane.currentPath)
          _statusBanner.value = "Renamed to $newName"
        }
        .onFailure { _statusBanner.value = it.localizedMessage ?: "Rename failed" }
    }
  }

  fun batchRenamePaneSelected(isSecondary: Boolean, prefix: String) {
    val pane = (if (isSecondary) _secondaryPane else _primaryPane).value
    val selected = pane.entries.filter { it.key in pane.selectedKeys }
    if (selected.isEmpty()) return
    viewModelScope.launch {
      container.fileManager.batchRename(selected, prefix)
        .onSuccess { count ->
          loadPanePath(isSecondary, pane.currentPath)
          _statusBanner.value = "Batch renamed $count file(s)"
        }
        .onFailure { _statusBanner.value = it.localizedMessage ?: "Batch rename failed" }
    }
  }

  fun copyOrMoveSelectedBetweenPanes(fromSecondary: Boolean, move: Boolean) {
    val srcPane = (if (fromSecondary) _secondaryPane else _primaryPane).value
    val dstPane = (if (fromSecondary) _primaryPane else _secondaryPane).value
    val entries = srcPane.entries.filter { it.key in srcPane.selectedKeys }
    if (entries.isEmpty()) return
    if (dstPane.activeSafUri != null) {
      _statusBanner.value = "Switch the destination pane to an internal/SD folder first"
      return
    }
    viewModelScope.launch {
      container.fileManager.copyOrMoveFiles(entries, dstPane.currentPath, move)
        .onSuccess { count ->
          refreshFileManagerPanes()
          _statusBanner.value = if (move) "Moved $count item(s)" else "Copied $count item(s)"
        }
        .onFailure { _statusBanner.value = it.localizedMessage ?: "Transfer failed" }
    }
  }

  fun movePaneSelectedToTrash(isSecondary: Boolean) {
    val pane = (if (isSecondary) _secondaryPane else _primaryPane).value
    val entries = pane.entries.filter { it.key in pane.selectedKeys }
    if (entries.isEmpty()) return
    viewModelScope.launch {
      container.fileManager.moveToRecycleBin(entries)
        .onSuccess { count ->
          if (pane.activeSafUri != null) loadPaneSafTree(isSecondary, pane.activeSafUri, pane.currentPath)
          else loadPanePath(isSecondary, pane.currentPath)
          _statusBanner.value = "Moved $count item(s) to Recycle Bin"
        }
        .onFailure { _statusBanner.value = it.localizedMessage ?: "Move to trash failed" }
    }
  }

  fun compressPaneSelectedToZip(isSecondary: Boolean, archiveName: String) {
    val pane = (if (isSecondary) _secondaryPane else _primaryPane).value
    val entries = pane.entries.filter { it.key in pane.selectedKeys }
    if (entries.isEmpty() || pane.activeSafUri != null) return
    val cleanZip = if (archiveName.endsWith(".zip", true)) archiveName.trim() else "${archiveName.trim()}.zip"
    val outPath = File(pane.currentPath, cleanZip).absolutePath
    viewModelScope.launch {
      container.fileManager.compressEntriesToZip(entries, outPath)
        .onSuccess {
          loadPanePath(isSecondary, pane.currentPath)
          _statusBanner.value = "Created ${it.name}"
        }
        .onFailure { _statusBanner.value = it.localizedMessage ?: "Compression failed" }
    }
  }

  fun inspectArchiveEntry(entry: FileBrowserEntry) {
    viewModelScope.launch {
      val res = container.fileManager.inspectArchive(entry)
      _archiveInspectResult.value = entry to res
    }
  }

  fun dismissArchiveInspect() {
    _archiveInspectResult.value = null
  }

  fun extractArchiveEntry(isSecondary: Boolean, entry: FileBrowserEntry) {
    val pane = (if (isSecondary) _secondaryPane else _primaryPane).value
    val dest = File(entry.fullPathOrUri).parent ?: pane.currentPath
    viewModelScope.launch {
      container.fileManager.extractZipArchive(entry.fullPathOrUri, dest)
        .onSuccess { count ->
          _archiveInspectResult.value = null
          loadPanePath(isSecondary, pane.currentPath)
          _statusBanner.value = "Extracted $count file(s)"
        }
        .onFailure { _statusBanner.value = it.localizedMessage ?: "ZIP extraction failed" }
    }
  }

  fun toggleFavoriteFolder(pathOrUri: String, displayName: String, isSafTree: Boolean) {
    viewModelScope.launch {
      val currentlyFav = uiState.value.favoriteFolders.any { it.pathOrUri == pathOrUri }
      container.repository.toggleFavoriteFolder(pathOrUri, displayName, isSafTree, currentlyFav)
      _statusBanner.value = if (currentlyFav) "Removed from Favorites" else "Pinned $displayName to Favorites"
    }
  }

  fun setDualPaneFiles(enabled: Boolean) {
    viewModelScope.launch { container.repository.setDualPaneFiles(enabled) }
  }

  fun setFileGridMode(enabled: Boolean) {
    viewModelScope.launch { container.repository.setFileGridMode(enabled) }
  }

  // --- Privacy Vault, App Lock & Clipboard ---

  fun lockFileEntryInVault(isSecondary: Boolean, entry: FileBrowserEntry) {
    viewModelScope.launch {
      val src = entry.contentUri ?: entry.fullPathOrUri
      container.privacyVault.lockFileIntoVault(src, entry.name, entry.mimeType)
        .onSuccess {
          refreshFileManagerPanes()
          _statusBanner.value = "Encrypted ${entry.name} inside Private Vault"
        }
        .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not lock file" }
    }
  }

  fun lockPickedUriInVault(uri: Uri) {
    viewModelScope.launch {
      var name = "Vault_Item"
      val mime = appContext.contentResolver.getType(uri)
      runCatching {
        appContext.contentResolver.query(uri, null, null, null, null)?.use { c ->
          val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (c.moveToFirst() && idx >= 0) name = c.getString(idx) ?: name
        }
      }
      container.privacyVault.lockFileIntoVault(uri.toString(), name, mime)
        .onSuccess { _statusBanner.value = "Encrypted $name inside Private Vault" }
        .onFailure { _statusBanner.value = it.localizedMessage ?: "Vault import failed" }
    }
  }

  fun restoreVaultItem(item: VaultItemEntity) {
    viewModelScope.launch {
      container.privacyVault.restoreVaultItemToStorage(item)
        .onSuccess { _statusBanner.value = "Decrypted & restored ${item.originalName}" }
        .onFailure { _statusBanner.value = it.localizedMessage ?: "Restore failed" }
    }
  }

  fun deleteVaultItem(item: VaultItemEntity) {
    viewModelScope.launch {
      container.privacyVault.deleteVaultItemPermanently(item)
      _statusBanner.value = "Removed ${item.originalName} from Vault"
    }
  }

  fun clearClipboardSafely() {
    val cleared = container.privacyVault.clearClipboardSafely()
    _hasClipboardContent.value = container.privacyVault.hasClipboardContent()
    _statusBanner.value = if (cleared) "System clipboard cleared" else "Clipboard already empty"
  }

  fun setAppLockPin(pin: String) {
    viewModelScope.launch {
      if (pin.trim().length < 4) {
        _statusBanner.value = "Enter at least a 4-digit PIN"
        return@launch
      }
      container.repository.setAppLockPin(pin)
      _isAppUnlocked.value = true
      _statusBanner.value = "App Lock PIN saved"
    }
  }

  fun unlockWithPin(pin: String, onResult: (Boolean) -> Unit) {
    viewModelScope.launch {
      val ok = container.repository.verifyAppLockPin(pin)
      if (ok) _isAppUnlocked.value = true
      onResult(ok)
    }
  }

  fun disableAppLock() {
    viewModelScope.launch {
      container.repository.clearAppLock()
      _isAppUnlocked.value = true
      _statusBanner.value = "App Lock disabled"
    }
  }

  // --- Installed Apps ---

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

  // --- Selection & Cleanup ---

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

  fun selectSimilarExtrasInGroup(group: SimilarPhotoGroup) {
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
    refreshFileManagerPanes()
  }

  fun dismissCleanupResult() {
    _lastCleanupResult.value = null
  }

  fun registerSafTree(uri: Uri, displayName: String) {
    val blockedReason = container.permissionChecker.validateSafTreeUri(uri)
    if (blockedReason != null) {
      _statusBanner.value = blockedReason
      return
    }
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

  fun postBannerMessage(message: String) {
    _statusBanner.value = message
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

  // --- AI Storage Assistant & Natural-Language File Search ---

  fun runNaturalLanguageSearch(query: String) {
    val clean = query.trim()
    if (clean.isBlank()) {
      _nlSearchResults.value = emptyList()
      return
    }
    viewModelScope.launch(Dispatchers.Default) {
      _nlSearchResults.value = container.storageIntelligence.naturalLanguageFileSearch(
        files = uiState.value.indexedFiles,
        query = clean
      )
    }
  }

  fun sendAiMessage(userText: String) {
    val cleanMsg = userText.trim()
    if (cleanMsg.isEmpty() || _aiIsStreaming.value) return
    lastAiUserMessage = cleanMsg

    // Also run instant local natural-language file match for queries like "large videos" or "whatsapp pdfs"
    runNaturalLanguageSearch(cleanMsg)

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
    _nlSearchResults.value = emptyList()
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
      WhatsApp Media: ${s.whatsappMedia.size} files (${FormatUtils.formatBytes(s.whatsappMedia.sumOf { it.sizeBytes })})
      Similar Photos: ${s.similarPhotoGroups.size} groups
      Blurry Photos: ${s.blurryPhotos.size} candidates
      Duplicates: ${s.duplicateGroups.size} groups (${FormatUtils.formatBytes(s.duplicateGroups.sumOf { it.wastedBytes })} reclaimable)
      APK Installers: ${s.apkMetadata.size} files
      Largest Files: $topLarge
      Top Heavy Apps: $topApps
    """.trimIndent()
  }

  // --- Smart Automation & Backup ---

  fun runAutomationCheckNow() {
    AutomationScheduler.runImmediateCheck(appContext)
    _statusBanner.value = "Smart checkup queued in background"
  }

  fun markAutomationAlertsRead() {
    viewModelScope.launch { container.repository.markAutomationAlertsRead() }
  }

  fun setBatteryFriendlyScheduling(enabled: Boolean) {
    viewModelScope.launch {
      container.repository.setBatteryFriendlyScheduling(enabled)
      rescheduleAutomationFromSettings()
    }
  }

  fun setWeeklyReportEnabled(enabled: Boolean) {
    viewModelScope.launch {
      container.repository.setWeeklyReportEnabled(enabled)
      rescheduleAutomationFromSettings()
    }
  }

  fun setLargeFileAlertEnabled(enabled: Boolean) {
    viewModelScope.launch {
      container.repository.setLargeFileAlertEnabled(enabled)
      rescheduleAutomationFromSettings()
    }
  }

  fun setDuplicateReminderEnabled(enabled: Boolean) {
    viewModelScope.launch {
      container.repository.setDuplicateReminderEnabled(enabled)
      rescheduleAutomationFromSettings()
    }
  }

  fun setDownloadsMonitorEnabled(enabled: Boolean) {
    viewModelScope.launch {
      container.repository.setDownloadsMonitorEnabled(enabled)
      rescheduleAutomationFromSettings()
    }
  }

  fun exportBackupJson(uri: Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      val s = uiState.value.settings
      val json = JSONObject().apply {
        put("version", 1)
        put("exportedAtMillis", System.currentTimeMillis())
        put("profileName", s.profileName)
        put("deviceLabel", s.deviceLabel)
        put("avatarId", s.avatarId)
        put("storageGoalFreeGb", s.storageGoalFreeGb)
        put("themeMode", s.themeMode.name)
        put("hapticsEnabled", s.hapticsEnabled)
        put("soundEffectsEnabled", s.soundEffectsEnabled)
        put("reduceMotion", s.reduceMotion)
        put("remindersEnabled", s.remindersEnabled)
        put("reminderIntervalDays", s.reminderIntervalDays)
        put("batteryFriendlyScheduling", s.batteryFriendlyScheduling)
        put("weeklyReportEnabled", s.weeklyReportEnabled)
        put("largeFileAlertEnabled", s.largeFileAlertEnabled)
        put("duplicateReminderEnabled", s.duplicateReminderEnabled)
        put("downloadsMonitorEnabled", s.downloadsMonitorEnabled)
        put("largeFileThresholdBytes", s.largeFileThresholdBytes)
        put("screenshotAgeDays", s.screenshotAgeDays)
        put("includeEmptyDirs", s.includeEmptyDirs)
      }
      runCatching {
        appContext.contentResolver.openOutputStream(uri)?.use { out ->
          out.write(json.toString(2).toByteArray(Charsets.UTF_8))
        } ?: error("Cannot write destination file")
      }.onSuccess {
        _statusBanner.value = "Settings backup exported"
      }.onFailure {
        _statusBanner.value = "Export failed: ${it.localizedMessage ?: "Permission denied"}"
      }
    }
  }

  fun importBackupJson(uri: Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
        val raw = appContext.contentResolver.openInputStream(uri)?.use {
          it.bufferedReader().readText()
        } ?: error("Cannot read backup file")
        val json = JSONObject(raw)
        val profile = json.optString("profileName", "")
        val device = json.optString("deviceLabel", "My Phone")
        val avatar = json.optInt("avatarId", 0)
        val goal = json.optInt("storageGoalFreeGb", 10)
        container.repository.saveLocalAccount(profile, device, avatar, goal)
        runCatching {
          val mode = AppThemeMode.valueOf(json.optString("themeMode", AppThemeMode.LIGHT.name))
          container.repository.setThemeMode(mode)
        }
        container.repository.setHapticsEnabled(json.optBoolean("hapticsEnabled", true))
        container.repository.setSoundEffectsEnabled(json.optBoolean("soundEffectsEnabled", true))
        container.repository.setReduceMotion(json.optBoolean("reduceMotion", false))
        container.repository.setRemindersEnabled(json.optBoolean("remindersEnabled", false))
        container.repository.setReminderIntervalDays(json.optInt("reminderIntervalDays", 3))
        container.repository.setBatteryFriendlyScheduling(json.optBoolean("batteryFriendlyScheduling", true))
        container.repository.setWeeklyReportEnabled(json.optBoolean("weeklyReportEnabled", true))
        container.repository.setLargeFileAlertEnabled(json.optBoolean("largeFileAlertEnabled", true))
        container.repository.setDuplicateReminderEnabled(json.optBoolean("duplicateReminderEnabled", true))
        container.repository.setDownloadsMonitorEnabled(json.optBoolean("downloadsMonitorEnabled", true))
        container.repository.setLargeFileThresholdBytes(json.optLong("largeFileThresholdBytes", 50L * 1024L * 1024L))
        container.repository.setScreenshotAgeDays(json.optInt("screenshotAgeDays", 30))
        container.repository.setIncludeEmptyDirs(json.optBoolean("includeEmptyDirs", true))
      }.onSuccess {
        rescheduleAutomationFromSettings()
        _statusBanner.value = "Backup restored cleanly"
      }.onFailure {
        _statusBanner.value = "Invalid backup file: ${it.localizedMessage ?: "Check JSON"}"
      }
    }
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

  fun setSoundEffectsEnabled(enabled: Boolean) {
    viewModelScope.launch { container.repository.setSoundEffectsEnabled(enabled) }
  }

  fun setReduceMotion(reduce: Boolean) {
    viewModelScope.launch { container.repository.setReduceMotion(reduce) }
  }

  fun setRemindersEnabled(enabled: Boolean) {
    viewModelScope.launch {
      val days = container.repository.settings.first().reminderIntervalDays
      container.repository.setRemindersEnabled(enabled)
      NotificationHelper.scheduleReminders(appContext, enabled, days)
      rescheduleAutomationFromSettings()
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
      rescheduleAutomationFromSettings()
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
      _similarPhotoGroups.value = emptyList()
      _blurryPhotos.value = emptyList()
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

private data class RoomCoreBundle(
  val latestSession: ScanSessionEntity?,
  val indexedFiles: List<IndexedFileItem>,
  val cleanupHistory: List<CleanupHistoryEntity>,
  val safTrees: List<SafTreeGrant>,
  val settings: CleanerSettings
)

private data class RoomSuiteBundle(
  val storageSnapshots: List<StorageSnapshotEntity>,
  val recycleBinItems: List<RecycleBinEntity>,
  val vaultItems: List<VaultItemEntity>,
  val favoriteFolders: List<FavoriteFolderEntity>,
  val batteryHistory: List<BatteryTelemetryEntity>
)

private data class SuiteIntelBundle(
  val automationAlerts: List<AutomationAlertEntity>,
  val deviceIntelligence: DeviceIntelligenceSnapshot?,
  val treemapSegments: List<TreemapSegment>,
  val similarPhotoGroups: List<SimilarPhotoGroup>,
  val blurryPhotos: List<BlurryPhotoCandidate>
)

private data class FileSecurityBundle(
  val primaryPane: FileManagerPaneState,
  val secondaryPane: FileManagerPaneState,
  val archiveInspectResult: Pair<FileBrowserEntry, ArchiveInspectResult>?,
  val hasClipboardContent: Boolean,
  val isAppUnlocked: Boolean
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

private data class ExtrasCoreBundle(
  val isDeleting: Boolean,
  val progressPair: Pair<Int, Int>,
  val lastCleanupResult: CleanupExecutionResult?,
  val previewItem: IndexedFileItem?
)

private data class PickerNlBundle(
  val photoPickerItems: List<IndexedFileItem>,
  val photoPickerDuplicates: List<DuplicateGroup>,
  val nlSearchResults: List<IndexedFileItem>
)

private data class AiBundle(
  val messages: List<AiChatTurn>,
  val isStreaming: Boolean,
  val streamingText: String,
  val banner: String?
)

private data class MasterRoomBundle(
  val core: RoomCoreBundle,
  val suite: RoomSuiteBundle,
  val intel: SuiteIntelBundle,
  val filesSec: FileSecurityBundle
)

private data class MasterRuntimeBundle(
  val transient: TransientBundle,
  val action: ActionBundle,
  val extras: ExtrasCoreBundle,
  val pickerNl: PickerNlBundle,
  val ai: AiBundle
)
