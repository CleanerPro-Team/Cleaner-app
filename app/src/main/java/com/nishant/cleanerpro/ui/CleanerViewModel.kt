package com.nishant.cleanerpro.ui

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nishant.cleanerpro.AppContainer
import com.nishant.cleanerpro.data.remote.FirebaseAccountState
import com.nishant.cleanerpro.data.local.AppThemeMode
import com.nishant.cleanerpro.data.local.AutomationAlertEntity
import com.nishant.cleanerpro.data.local.BatteryTelemetryEntity
import com.nishant.cleanerpro.data.local.CleanerSettings
import com.nishant.cleanerpro.data.local.CleanupHistoryEntity
import com.nishant.cleanerpro.data.local.FavoriteFolderEntity
import com.nishant.cleanerpro.data.local.RamTelemetryEntity
import com.nishant.cleanerpro.data.local.RecycleBinEntity
import com.nishant.cleanerpro.data.local.ScanSessionEntity
import com.nishant.cleanerpro.data.local.StorageSnapshotEntity
import com.nishant.cleanerpro.data.local.VaultItemEntity
import com.nishant.cleanerpro.domain.model.AccessSource
import com.nishant.cleanerpro.domain.model.ApkMetadata
import com.nishant.cleanerpro.domain.model.AppHealthDiagnostics
import com.nishant.cleanerpro.domain.model.BlurryPhotoCandidate
import com.nishant.cleanerpro.domain.model.CleanupExecutionResult
import com.nishant.cleanerpro.domain.model.DeletionStatus
import com.nishant.cleanerpro.domain.model.DeviceIntelligenceSnapshot
import com.nishant.cleanerpro.domain.model.DuplicateGroup
import com.nishant.cleanerpro.domain.model.FileBrowserEntry
import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.GreetingStyle
import com.nishant.cleanerpro.domain.model.HapticStrength
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.InstalledAppInfo
import com.nishant.cleanerpro.domain.model.PermissionSnapshot
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.domain.model.SafTreeGrant
import com.nishant.cleanerpro.domain.model.ScanProgress
import com.nishant.cleanerpro.domain.model.SimilarPhotoGroup
import com.nishant.cleanerpro.domain.model.SoundTheme
import com.nishant.cleanerpro.domain.model.StorageVolumeInfo
import com.nishant.cleanerpro.domain.model.TreemapSegment
import com.nishant.cleanerpro.engine.AppResilienceBrain
import com.nishant.cleanerpro.engine.ArchiveInspectResult
import com.nishant.cleanerpro.engine.AutomationScheduler
import com.nishant.cleanerpro.engine.CleanupPreparation
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.engine.JunkClassifier
import com.nishant.cleanerpro.engine.NotificationHelper
import com.nishant.cleanerpro.engine.ReminderScheduleCalculator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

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

data class OptimizeProgressState(
  val isOptimizing: Boolean = false,
  val progress: Float = 0f,
  val stageLabel: String = "",
  val lastReclaimedBytes: Long? = null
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
  val ramHistory: List<RamTelemetryEntity> = emptyList(),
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
  val statusBanner: String? = null,
  val precomputedBreakdown: CategorizedFilesBreakdown? = null
) {
  val primaryVolume: StorageVolumeInfo?
    get() = volumes.firstOrNull { it.isPrimary } ?: volumes.firstOrNull()

  val totalStorageBytes: Long
    get() = primaryVolume?.totalBytes ?: 0L

  val freeStorageBytes: Long
    get() = primaryVolume?.freeBytes ?: 0L

  val usedStorageBytes: Long
    get() = primaryVolume?.usedBytes ?: 0L

  val reservedStorageBytes: Long
    get() = primaryVolume?.reservedBytes ?: 0L

  val safeCandidates: List<IndexedFileItem>
    get() = precomputedBreakdown?.safeCandidates
      ?: indexedFiles.filter { it.riskClassification == RiskClassification.SAFE_CANDIDATE }

  val topPriorityPicks: List<IndexedFileItem>
    get() = precomputedBreakdown?.topPriorityPicks ?: indexedFiles
      .filter { it.riskClassification == RiskClassification.SAFE_CANDIDATE }
      .sortedWith(compareByDescending<IndexedFileItem> { it.cleanupScore }.thenByDescending { it.sizeBytes })

  val oldScreenshots: List<IndexedFileItem>
    get() = precomputedBreakdown?.oldScreenshots
      ?: indexedFiles.filter { it.category == FileCategory.SCREENSHOTS }

  val screenRecordings: List<IndexedFileItem>
    get() = precomputedBreakdown?.screenRecordings
      ?: indexedFiles.filter { it.category == FileCategory.SCREEN_RECORDINGS }

  val whatsappMedia: List<IndexedFileItem>
    get() = precomputedBreakdown?.whatsappMedia
      ?: indexedFiles.filter { it.category == FileCategory.WHATSAPP_MEDIA }

  val blankOrCorrupted: List<IndexedFileItem>
    get() = precomputedBreakdown?.blankOrCorrupted
      ?: indexedFiles.filter { it.category == FileCategory.BLANK_CORRUPTED }

  val oldDownloads: List<IndexedFileItem>
    get() = precomputedBreakdown?.oldDownloads
      ?: indexedFiles.filter { it.category == FileCategory.OLD_DOWNLOADS }

  val tempAndEmpty: List<IndexedFileItem>
    get() = precomputedBreakdown?.tempAndEmpty ?: indexedFiles.filter {
      it.category == FileCategory.TEMP_CACHE || it.category == FileCategory.EMPTY_DIRS
    }

  val largeFiles: List<IndexedFileItem>
    get() = precomputedBreakdown?.largeFiles ?: indexedFiles.filter {
      !it.isDirectory && it.sizeBytes >= settings.largeFileThresholdBytes
    }.sortedByDescending { it.sizeBytes }

  val selectedItems: List<IndexedFileItem>
    get() = if (selectedKeys.isEmpty()) emptyList() else indexedFiles.filter { it.uniqueKey in selectedKeys }

  val selectedTotalBytes: Long
    get() = selectedItems.sumOf { it.sizeBytes }

  val appHealth: AppHealthDiagnostics
    get() = AppHealthDiagnostics(
      schemaVersion = settings.schemaVersion,
      lastMigrationSummary = AppResilienceBrain.lastMigrationSummary,
      recoveredErrorCount = AppResilienceBrain.recoveredErrorCount(),
      lastRecoveredError = AppResilienceBrain.latestRecoveredError(),
      notificationStatusSummary = when {
        !settings.remindersEnabled -> "Reminders paused"
        permissions.isNotificationPermissionRequired && !permissions.isNotificationPermissionGranted ->
          "Notification permission needed"
        else -> "Every ${settings.reminderIntervalDays}d at ${
          ReminderScheduleCalculator.formatPreferredTime(settings.reminderHour, settings.reminderMinute)
        }"
      },
      storageAccessSummary = if (permissions.isAllFilesAccessGranted || permissions.isLegacyStorageGranted) {
        "Deep Access active"
      } else {
        "Scoped / Media access"
      }
    )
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
  private val _statusBanner = MutableStateFlow<String?>(null)
  private val _breakdown = MutableStateFlow(CategorizedFilesBreakdown())
  private val _optimizeState = MutableStateFlow(OptimizeProgressState())
  val optimizeState: StateFlow<OptimizeProgressState> = _optimizeState
  val firebaseAccount: StateFlow<FirebaseAccountState> = container.authManager.accountState

  private var scanJob: Job? = null
  private var lastApkKeysSignature: Set<String> = emptySet()
  private var lastTelemetryWriteAtMillis: Long = 0L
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

  private val pickerAndRamFlow = combine(
    _photoPickerItems,
    _photoPickerDuplicates,
    container.repository.ramHistory ?: flowOf(emptyList()),
    _statusBanner,
    _breakdown
  ) { pickerItems, pickerDupes, ramHist, banner, breakdown ->
    PickerRamBundle(pickerItems, pickerDupes, ramHist, banner, breakdown)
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
    pickerAndRamFlow
  ) { transient, action, extras, pickerRam ->
    MasterRuntimeBundle(transient, action, extras, pickerRam)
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
    val pickerRam = runtime.pickerRam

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
      ramHistory = pickerRam.ramHistory,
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
      photoPickerItems = pickerRam.photoPickerItems,
      photoPickerDuplicates = pickerRam.photoPickerDuplicates,
      statusBanner = pickerRam.banner,
      precomputedBreakdown = pickerRam.breakdown
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = CleanerUiState()
  )

  init {
    viewModelScope.launch(Dispatchers.IO) {
      AppResilienceBrain.guardSuspend("SchemaInit", Unit) {
        container.repository.incrementLaunchCountAndMigrateSchema()
      }
    }
    refreshEnvironment()
    observeHydratedArtifacts()
    refreshFileManagerPanes()
    rescheduleAutomationFromSettings()
  }

  private fun observeHydratedArtifacts() {
    viewModelScope.launch {
      combine(
        container.repository.indexedFiles,
        container.repository.settings.map { it.largeFileThresholdBytes }.distinctUntilChanged()
      ) { files, largeThresholdBytes ->
        files to largeThresholdBytes
      }.collect { (files, largeThresholdBytes) ->
        _breakdown.value = withContext(Dispatchers.Default) {
          buildCategorizedBreakdown(files, largeThresholdBytes)
        }
        _treemapSegments.value = withContext(Dispatchers.Default) {
          container.storageIntelligence.buildTreemapSegments(files)
        }
        val apks = files.filter { it.category == FileCategory.APK_INSTALLERS }
        val apkSig = apks.map { it.uniqueKey }.toSet()
        if (apkSig != lastApkKeysSignature) {
          lastApkKeysSignature = apkSig
          _apkMetadata.value = if (apks.isNotEmpty()) {
            withContext(Dispatchers.IO) {
              container.apkInspector.inspectApks(apks)
            }
          } else {
            emptyList()
          }
        }
        val dupes = withContext(Dispatchers.Default) {
          val preHashed = files.filter { !it.sha256Hash.isNullOrBlank() && !it.isDirectory && it.sizeBytes > 0 }
          if (preHashed.isNotEmpty()) {
            preHashed
              .groupBy { it.sizeBytes to it.sha256Hash!! }
              .filterValues { it.size >= 2 }
              .map { (key, list) ->
                DuplicateGroup(sha256 = key.second, fileSizeBytes = key.first, items = list)
              }
              .sortedByDescending { it.wastedBytes }
          } else {
            emptyList()
          }
        }
        if (dupes.isNotEmpty() || files.isEmpty()) {
          _duplicateGroups.value = dupes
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
      val now = System.currentTimeMillis()
      if (now - lastTelemetryWriteAtMillis >= 20_000L) {
        lastTelemetryWriteAtMillis = now
        container.repository.recordBatteryTelemetry(
          BatteryTelemetryEntity(
            timestampMillis = now,
            batteryPercent = snap.batteryLevelPct,
            tempCelsius = snap.batteryTempCelsius,
            statusLabel = snap.batteryStatusLabel,
            plugLabel = snap.batteryPlugLabel,
            voltageMv = snap.batteryVoltageMv
          )
        )
        if (snap.ramTotalBytes > 0L) {
          container.repository.recordRamTelemetry(
            RamTelemetryEntity(
              timestampMillis = now,
              totalRamBytes = snap.ramTotalBytes,
              availRamBytes = snap.ramAvailBytes,
              usedRamBytes = snap.ramUsedBytes,
              pressurePercent = snap.ramPressurePercent
            )
          )
        }
      }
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

  fun runOneClickOptimize() {
    if (_optimizeState.value.isOptimizing) return
    viewModelScope.launch {
      _optimizeState.value = OptimizeProgressState(
        isOptimizing = true,
        progress = 0.14f,
        stageLabel = "Scanning safe caches…"
      )

      var reclaimedBytes = 0L
      var cleanedCount = 0

      // 1. Clean accessible app caches safely (never touches personal files)
      val apps = _installedApps.value.ifEmpty {
        val showSystem = container.repository.settings.first().showSystemApps
        container.appAnalyzerEngine.loadLaunchableApps(showSystem).also { _installedApps.value = it }
      }
      _optimizeState.value = _optimizeState.value.copy(progress = 0.46f, stageLabel = "Clearing app caches…")
      val (clearedApps, appCacheBytes) = container.appAnalyzerEngine.clearAccessibleAppCaches(apps)
      reclaimedBytes += appCacheBytes
      cleanedCount += clearedApps

      // 2. Clean verified SAFE_CANDIDATE temp/log/empty junk items (never personal photos/docs/videos)
      _optimizeState.value = _optimizeState.value.copy(progress = 0.78f, stageLabel = "Removing temp & empty junk…")
      val safeItems = uiState.value.safeCandidates.filter {
        it.riskClassification == RiskClassification.SAFE_CANDIDATE
      }
      if (safeItems.isNotEmpty()) {
        val prep = withContext(Dispatchers.IO) {
          container.cleanupExecutor.prepareDeletion(safeItems, allowProtectedOverride = false)
        }
        if (prep is CleanupPreparation.ReadyToExecuteDirect) {
          val s = uiState.value
          val detected = s.latestSession?.let { it.safeCandidateBytes + it.reviewRequiredBytes + it.duplicateWastedBytes } ?: 0L
          val reclaimable = s.safeCandidates.sumOf { it.sizeBytes }
          val result = container.cleanupExecutor.executeCleanup(
            requestedItems = safeItems,
            allowProtectedOverride = false,
            detectedCandidatesBytes = detected,
            reclaimableCandidatesBytes = reclaimable
          )
          reclaimedBytes += result.verifiedDeletedBytes
          cleanedCount += result.deletedCount
        }
      }

      _optimizeState.value = OptimizeProgressState(
        isOptimizing = false,
        progress = 1f,
        stageLabel = "Optimized",
        lastReclaimedBytes = reclaimedBytes
      )
      refreshEnvironment()
      container.authManager.syncCleanupSummary(reclaimedBytes, cleanedCount)
      _statusBanner.value = if (reclaimedBytes > 0L) {
        "Optimized! Safely freed ${FormatUtils.formatBytes(reclaimedBytes)} (personal files untouched)"
      } else {
        "Device cache is already clean — all personal files protected"
      }
    }
  }

  fun signInWithGoogle(activity: Activity, onDone: (Boolean, String?) -> Unit = { _, _ -> }) {
    viewModelScope.launch {
      container.authManager.signInWithGoogle(activity)
        .onSuccess { acc ->
          if (!acc.displayName.isNullOrBlank()) {
            container.repository.setProfileName(acc.displayName)
          }
          _statusBanner.value = "Signed in as ${acc.email ?: acc.displayName ?: "Google Account"}"
          onDone(true, null)
        }
        .onFailure { err ->
          val msg = err.localizedMessage ?: "Google sign-in failed"
          _statusBanner.value = msg
          onDone(false, msg)
        }
    }
  }

  fun sendPhoneOtp(
    activity: Activity,
    phoneNumber: String,
    isResend: Boolean = false,
    onCodeSent: (String) -> Unit,
    onAutoVerified: () -> Unit,
    onError: (String) -> Unit
  ) {
    container.authManager.sendPhoneOtp(
      activity = activity,
      rawPhoneNumber = phoneNumber,
      isResend = isResend,
      onCodeSent = { verId ->
        _statusBanner.value = "OTP sent to $phoneNumber"
        onCodeSent(verId)
      },
      onAutoVerified = { acc ->
        _statusBanner.value = "Phone verified: ${acc.phoneNumber ?: phoneNumber}"
        onAutoVerified()
      },
      onError = { msg ->
        _statusBanner.value = msg
        onError(msg)
      }
    )
  }

  fun verifyPhoneOtp(
    verificationId: String,
    otpCode: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
  ) {
    container.authManager.verifyPhoneOtp(
      verificationId = verificationId,
      otpCode = otpCode,
      onSuccess = { acc ->
        _statusBanner.value = "Phone OTP verified: ${acc.phoneNumber ?: ""}"
        onSuccess()
      },
      onError = { msg ->
        _statusBanner.value = msg
        onError(msg)
      }
    )
  }

  fun signOutFirebase() {
    container.authManager.signOut()
    _statusBanner.value = "Signed out"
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
            val s = uiState.value
            val detected = s.latestSession?.let { it.safeCandidateBytes + it.reviewRequiredBytes + it.duplicateWastedBytes } ?: 0L
            val reclaimable = s.safeCandidates.sumOf { it.sizeBytes }
            val result = container.cleanupExecutor.executeCleanup(
              requestedItems = items,
              allowProtectedOverride = allowProtectedOverride,
              detectedCandidatesBytes = detected,
              reclaimableCandidatesBytes = reclaimable,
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

  fun restoreTrashItems(items: List<RecycleBinEntity>) {
    if (items.isEmpty()) return
    viewModelScope.launch {
      var restored = 0
      for (item in items) {
        if (container.fileManager.restoreFromRecycleBin(item).isSuccess) restored++
      }
      refreshFileManagerPanes()
      _statusBanner.value = "Restored $restored item(s) from Recycle Bin"
    }
  }

  fun purgeTrashItem(item: RecycleBinEntity) {
    viewModelScope.launch {
      container.fileManager.permanentlyDeleteFromRecycleBin(item)
      _statusBanner.value = "Permanently removed ${item.originalName}"
    }
  }

  fun purgeTrashItems(items: List<RecycleBinEntity>) {
    if (items.isEmpty()) return
    viewModelScope.launch {
      for (item in items) {
        container.fileManager.permanentlyDeleteFromRecycleBin(item)
      }
      _statusBanner.value = "Permanently deleted ${items.size} item(s) from Recycle Bin"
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

  fun selectAllPaneEntries(isSecondary: Boolean, keys: List<String>) {
    val flow = if (isSecondary) _secondaryPane else _primaryPane
    flow.update { state ->
      val keySet = keys.toSet()
      val allSelected = keySet.isNotEmpty() && keySet.all { it in state.selectedKeys }
      state.copy(selectedKeys = if (allSelected) state.selectedKeys - keySet else state.selectedKeys + keySet)
    }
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

  fun deletePaneSelectedPermanently(isSecondary: Boolean) {
    val pane = (if (isSecondary) _secondaryPane else _primaryPane).value
    val entries = pane.entries.filter { it.key in pane.selectedKeys }
    if (entries.isEmpty()) return
    viewModelScope.launch {
      container.fileManager.deletePermanently(entries)
        .onSuccess { count ->
          if (pane.activeSafUri != null) loadPaneSafTree(isSecondary, pane.activeSafUri, pane.currentPath)
          else loadPanePath(isSecondary, pane.currentPath)
          _statusBanner.value = "Permanently deleted $count item(s)"
        }
        .onFailure { _statusBanner.value = it.localizedMessage ?: "Permanent delete failed" }
    }
  }

  fun moveSinglePaneEntryToTrash(isSecondary: Boolean, entry: FileBrowserEntry) {
    val pane = (if (isSecondary) _secondaryPane else _primaryPane).value
    viewModelScope.launch {
      container.fileManager.moveToRecycleBin(listOf(entry))
        .onSuccess {
          if (pane.activeSafUri != null) loadPaneSafTree(isSecondary, pane.activeSafUri, pane.currentPath)
          else loadPanePath(isSecondary, pane.currentPath)
          _statusBanner.value = "Moved ${entry.name} to Recycle Bin"
        }
        .onFailure { _statusBanner.value = it.localizedMessage ?: "Move to trash failed" }
    }
  }

  fun deleteSinglePaneEntryPermanently(isSecondary: Boolean, entry: FileBrowserEntry) {
    val pane = (if (isSecondary) _secondaryPane else _primaryPane).value
    viewModelScope.launch {
      container.fileManager.deletePermanently(listOf(entry))
        .onSuccess {
          if (pane.activeSafUri != null) loadPaneSafTree(isSecondary, pane.activeSafUri, pane.currentPath)
          else loadPanePath(isSecondary, pane.currentPath)
          _statusBanner.value = "Permanently deleted ${entry.name}"
        }
        .onFailure { _statusBanner.value = it.localizedMessage ?: "Permanent delete failed" }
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

  fun restoreVaultItems(items: List<VaultItemEntity>) {
    if (items.isEmpty()) return
    viewModelScope.launch {
      var restored = 0
      for (item in items) {
        if (container.privacyVault.restoreVaultItemToStorage(item).isSuccess) restored++
      }
      _statusBanner.value = "Decrypted & restored $restored item(s)"
    }
  }

  fun deleteVaultItem(item: VaultItemEntity) {
    viewModelScope.launch {
      container.privacyVault.deleteVaultItemPermanently(item)
      _statusBanner.value = "Removed ${item.originalName} from Vault"
    }
  }

  fun deleteVaultItems(items: List<VaultItemEntity>) {
    if (items.isEmpty()) return
    viewModelScope.launch {
      for (item in items) {
        container.privacyVault.deleteVaultItemPermanently(item)
      }
      _statusBanner.value = "Permanently deleted ${items.size} item(s) from Vault"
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

  fun clearSelectedAppCaches(
    apps: List<InstalledAppInfo>,
    onGuideSystemCache: (List<String>) -> Unit
  ) {
    if (apps.isEmpty()) return
    viewModelScope.launch {
      val (clearedCount, reclaimedBytes) = container.appAnalyzerEngine.clearAccessibleAppCaches(apps)
      val showSystem = container.repository.settings.first().showSystemApps
      _installedApps.value = container.appAnalyzerEngine.loadLaunchableApps(showSystem)
      val remainingSystemCachePackages = apps
        .filter { (it.cacheBytes ?: 0L) > 0L && it.packageName != appContext.packageName }
        .map { it.packageName }

      if (reclaimedBytes > 0L && remainingSystemCachePackages.isEmpty()) {
        _statusBanner.value = "Permanently cleared ${FormatUtils.formatBytes(reclaimedBytes)} cache across $clearedCount app(s)"
      } else if (reclaimedBytes > 0L) {
        _statusBanner.value = "Cleared ${FormatUtils.formatBytes(reclaimedBytes)} accessible cache; opening system cache for ${remainingSystemCachePackages.size} app(s)"
        onGuideSystemCache(remainingSystemCachePackages)
      } else if (remainingSystemCachePackages.isNotEmpty()) {
        _statusBanner.value = "Android protects other apps' internal cache — tap Clear Cache in App Info"
        onGuideSystemCache(remainingSystemCachePackages)
      } else {
        _statusBanner.value = "Selected apps have no removable cache"
      }
    }
  }

  // --- Selection & Cleanup ---

  fun toggleSelection(uniqueKey: String) {
    _selectedKeys.update { current ->
      if (uniqueKey in current) current - uniqueKey else current + uniqueKey
    }
  }

  fun selectItems(items: List<IndexedFileItem>) {
    val safeSelectable = JunkClassifier.filterBatchSelectable(items)
    if (safeSelectable.isEmpty() && items.isNotEmpty()) {
      _statusBanner.value = "Only verified temporary & cache files can be auto-selected. Personal files stay protected."
      return
    }
    val keys = safeSelectable.map { it.uniqueKey }.toSet()
    _selectedKeys.update { it + keys }
  }

  fun toggleSelectAllItems(items: List<IndexedFileItem>) {
    if (items.isEmpty()) return
    val targetKeys = items.map { it.uniqueKey }.toSet()
    _selectedKeys.update { current ->
      if (targetKeys.all { it in current }) current - targetKeys else current + targetKeys
    }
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
        val s = uiState.value
        val detected = s.latestSession?.let { it.safeCandidateBytes + it.reviewRequiredBytes + it.duplicateWastedBytes } ?: 0L
        val reclaimable = s.safeCandidates.sumOf { it.sizeBytes }
        val result = container.cleanupExecutor.executeCleanup(
          requestedItems = pendingAllRequestedItems,
          allowProtectedOverride = pendingAllowProtectedOverride,
          alreadyConfirmedMediaItems = confirmedMediaItems,
          detectedCandidatesBytes = detected,
          reclaimableCandidatesBytes = reclaimable,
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
    container.authManager.syncCleanupSummary(result.verifiedDeletedBytes, result.deletedCount)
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
        put("version", AppResilienceBrain.CURRENT_SETTINGS_SCHEMA_VERSION)
        put("exportedAtMillis", System.currentTimeMillis())
        put("profileName", s.profileName)
        put("deviceLabel", s.deviceLabel)
        put("avatarId", s.avatarId)
        put("storageGoalFreeGb", s.storageGoalFreeGb)
        put("themeMode", s.themeMode.name)
        put("hapticsEnabled", s.hapticsEnabled)
        put("hapticStrength", s.hapticStrength.name)
        put("soundEffectsEnabled", s.soundEffectsEnabled)
        put("soundTheme", s.soundTheme.name)
        put("openingAnimationEnabled", s.openingAnimationEnabled)
        put("greetingStyle", s.greetingStyle.name)
        put("reduceMotion", s.reduceMotion)
        put("remindersEnabled", s.remindersEnabled)
        put("reminderIntervalDays", s.reminderIntervalDays)
        put("reminderHour", s.reminderHour)
        put("reminderMinute", s.reminderMinute)
        put("batteryFriendlyScheduling", s.batteryFriendlyScheduling)
        put("weeklyReportEnabled", s.weeklyReportEnabled)
        put("largeFileAlertEnabled", s.largeFileAlertEnabled)
        put("duplicateReminderEnabled", s.duplicateReminderEnabled)
        put("downloadsMonitorEnabled", s.downloadsMonitorEnabled)
        put("largeFileThresholdBytes", s.largeFileThresholdBytes)
        put("oldDownloadThresholdDays", s.oldDownloadThresholdDays)
        put("screenshotAgeDays", s.screenshotAgeDays)
        put("includeEmptyDirs", s.includeEmptyDirs)
      }
      runCatching {
        appContext.contentResolver.openOutputStream(uri)?.use { out ->
          out.write(json.toString(2).toByteArray(Charsets.UTF_8))
        } ?: error("Cannot write destination file")
      }.onSuccess {
        _statusBanner.value = "Settings backup (v${AppResilienceBrain.CURRENT_SETTINGS_SCHEMA_VERSION}) exported"
      }.onFailure {
        AppResilienceBrain.recordRecovery("BackupExport", it)
        _statusBanner.value = "Export failed: ${it.localizedMessage ?: "Permission denied"}"
      }
    }
  }

  fun importBackupJson(uri: Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      val raw = runCatching {
        appContext.contentResolver.openInputStream(uri)?.use {
          it.bufferedReader().readText()
        } ?: error("Cannot read backup file")
      }.getOrElse { err ->
        AppResilienceBrain.recordRecovery("BackupRead", err)
        _statusBanner.value = "Could not open backup: ${err.localizedMessage ?: "Permission denied"}"
        return@launch
      }

      AppResilienceBrain.parseAndMigrateBackupJson(raw)
        .onSuccess { m ->
          container.repository.saveLocalAccount(m.profileName, m.deviceLabel, m.avatarId, m.storageGoalFreeGb)
          container.repository.setThemeMode(m.themeMode)
          container.repository.setHapticsEnabled(m.hapticsEnabled)
          container.repository.setHapticStrength(m.hapticStrength)
          container.repository.setSoundEffectsEnabled(m.soundEffectsEnabled)
          container.repository.setSoundTheme(m.soundTheme)
          container.repository.setOpeningAnimationEnabled(m.openingAnimationEnabled)
          container.repository.setGreetingStyle(m.greetingStyle)
          container.repository.setReduceMotion(m.reduceMotion)
          container.repository.setRemindersEnabled(m.remindersEnabled)
          container.repository.setReminderIntervalDays(m.reminderIntervalDays)
          container.repository.setReminderTime(m.reminderHour, m.reminderMinute)
          container.repository.setBatteryFriendlyScheduling(m.batteryFriendlyScheduling)
          container.repository.setWeeklyReportEnabled(m.weeklyReportEnabled)
          container.repository.setLargeFileAlertEnabled(m.largeFileAlertEnabled)
          container.repository.setDuplicateReminderEnabled(m.duplicateReminderEnabled)
          container.repository.setDownloadsMonitorEnabled(m.downloadsMonitorEnabled)
          container.repository.setLargeFileThresholdBytes(m.largeFileThresholdBytes)
          container.repository.setOldDownloadThresholdDays(m.oldDownloadThresholdDays)
          container.repository.setScreenshotAgeDays(m.screenshotAgeDays)
          container.repository.setIncludeEmptyDirs(m.includeEmptyDirs)
          NotificationHelper.scheduleReminders(
            context = appContext,
            enabled = m.remindersEnabled,
            intervalDays = m.reminderIntervalDays,
            preferredHour = m.reminderHour,
            preferredMinute = m.reminderMinute
          )
          rescheduleAutomationFromSettings()
          _statusBanner.value = if (m.migratedFromVersion < m.schemaVersion) {
            "Upgraded v${m.migratedFromVersion} backup cleanly"
          } else {
            "Backup restored cleanly"
          }
        }
        .onFailure { err ->
          _statusBanner.value = "Invalid backup file: ${err.localizedMessage ?: "Check JSON"}"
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

  fun setHapticStrength(strength: HapticStrength) {
    viewModelScope.launch { container.repository.setHapticStrength(strength) }
  }

  fun setSoundEffectsEnabled(enabled: Boolean) {
    viewModelScope.launch { container.repository.setSoundEffectsEnabled(enabled) }
  }

  fun setSoundTheme(theme: SoundTheme) {
    viewModelScope.launch { container.repository.setSoundTheme(theme) }
  }

  fun setOpeningAnimationEnabled(enabled: Boolean) {
    viewModelScope.launch { container.repository.setOpeningAnimationEnabled(enabled) }
  }

  fun setGreetingStyle(style: GreetingStyle) {
    viewModelScope.launch { container.repository.setGreetingStyle(style) }
  }

  fun setReduceMotion(reduce: Boolean) {
    viewModelScope.launch { container.repository.setReduceMotion(reduce) }
  }

  fun setRemindersEnabled(enabled: Boolean) {
    viewModelScope.launch(Dispatchers.IO) {
      val current = container.repository.settings.first()
      container.repository.setRemindersEnabled(enabled)
      NotificationHelper.scheduleReminders(
        context = appContext,
        enabled = enabled,
        intervalDays = current.reminderIntervalDays,
        preferredHour = current.reminderHour,
        preferredMinute = current.reminderMinute
      )
      rescheduleAutomationFromSettings()
      refreshEnvironment()
      if (enabled) {
        val posted = NotificationHelper.postStorageCheckupNotification(appContext, bypassCooldown = true)
        if (!posted && !NotificationHelper.hasNotificationPermission(appContext)) {
          _statusBanner.value = "Allow Notifications in Settings to receive scheduled alerts"
        }
      }
    }
  }

  fun setReminderIntervalDays(days: Int) {
    viewModelScope.launch(Dispatchers.IO) {
      val current = container.repository.settings.first()
      container.repository.setReminderIntervalDays(days)
      if (current.remindersEnabled) {
        NotificationHelper.scheduleReminders(
          context = appContext,
          enabled = true,
          intervalDays = days,
          preferredHour = current.reminderHour,
          preferredMinute = current.reminderMinute
        )
      }
      rescheduleAutomationFromSettings()
    }
  }

  fun setReminderTime(hour: Int, minute: Int) {
    viewModelScope.launch(Dispatchers.IO) {
      val current = container.repository.settings.first()
      container.repository.setReminderTime(hour, minute)
      if (current.remindersEnabled) {
        NotificationHelper.scheduleReminders(
          context = appContext,
          enabled = true,
          intervalDays = current.reminderIntervalDays,
          preferredHour = hour,
          preferredMinute = minute
        )
      }
      _statusBanner.value = "Reminder time set to ${ReminderScheduleCalculator.formatPreferredTime(hour, minute)}"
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
    viewModelScope.launch(Dispatchers.IO) {
      val sent = NotificationHelper.postStorageCheckupNotification(appContext, bypassCooldown = true)
      _statusBanner.value = if (sent) {
        "Personalized storage checkup notification sent"
      } else {
        "Notification permission is required to post alerts"
      }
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

private data class PickerRamBundle(
  val photoPickerItems: List<IndexedFileItem>,
  val photoPickerDuplicates: List<DuplicateGroup>,
  val ramHistory: List<RamTelemetryEntity>,
  val banner: String?,
  val breakdown: CategorizedFilesBreakdown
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
  val pickerRam: PickerRamBundle
)

data class CategorizedFilesBreakdown(
  val safeCandidates: List<IndexedFileItem> = emptyList(),
  val topPriorityPicks: List<IndexedFileItem> = emptyList(),
  val oldScreenshots: List<IndexedFileItem> = emptyList(),
  val screenRecordings: List<IndexedFileItem> = emptyList(),
  val whatsappMedia: List<IndexedFileItem> = emptyList(),
  val blankOrCorrupted: List<IndexedFileItem> = emptyList(),
  val oldDownloads: List<IndexedFileItem> = emptyList(),
  val tempAndEmpty: List<IndexedFileItem> = emptyList(),
  val largeFiles: List<IndexedFileItem> = emptyList()
)

private fun buildCategorizedBreakdown(
  files: List<IndexedFileItem>,
  largeFileThresholdBytes: Long
): CategorizedFilesBreakdown {
  if (files.isEmpty()) return CategorizedFilesBreakdown()
  val safe = ArrayList<IndexedFileItem>()
  val topPicks = ArrayList<IndexedFileItem>()
  val screenshots = ArrayList<IndexedFileItem>()
  val recordings = ArrayList<IndexedFileItem>()
  val whatsapp = ArrayList<IndexedFileItem>()
  val blank = ArrayList<IndexedFileItem>()
  val oldDl = ArrayList<IndexedFileItem>()
  val tempEmpty = ArrayList<IndexedFileItem>()
  val large = ArrayList<IndexedFileItem>()

  for (item in files) {
    if (item.riskClassification == RiskClassification.SAFE_CANDIDATE) {
      safe.add(item)
      topPicks.add(item)
    }
    when (item.category) {
      FileCategory.SCREENSHOTS -> screenshots.add(item)
      FileCategory.SCREEN_RECORDINGS -> recordings.add(item)
      FileCategory.WHATSAPP_MEDIA -> whatsapp.add(item)
      FileCategory.BLANK_CORRUPTED -> blank.add(item)
      FileCategory.OLD_DOWNLOADS -> oldDl.add(item)
      FileCategory.TEMP_CACHE, FileCategory.EMPTY_DIRS -> tempEmpty.add(item)
      else -> Unit
    }
    if (!item.isDirectory && item.sizeBytes >= largeFileThresholdBytes) {
      large.add(item)
    }
  }

  topPicks.sortWith(compareByDescending<IndexedFileItem> { it.cleanupScore }.thenByDescending { it.sizeBytes })
  large.sortByDescending { it.sizeBytes }

  return CategorizedFilesBreakdown(
    safeCandidates = safe,
    topPriorityPicks = topPicks,
    oldScreenshots = screenshots,
    screenRecordings = recordings,
    whatsappMedia = whatsapp,
    blankOrCorrupted = blank,
    oldDownloads = oldDl,
    tempAndEmpty = tempEmpty,
    largeFiles = large
  )
}
