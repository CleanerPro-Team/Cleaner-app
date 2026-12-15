package com.nishant.cleanerpro.domain.model

enum class FileCategory(val label: String) {
  TEMP_CACHE("Temp & Cache"),
  BLANK_CORRUPTED("Blank & Broken"),
  EMPTY_DIRS("Empty Folders"),
  SCREENSHOTS("Old Screenshots"),
  SCREEN_RECORDINGS("Screen Recordings"),
  WHATSAPP_MEDIA("WhatsApp Media"),
  OLD_DOWNLOADS("Old Downloads"),
  APK_INSTALLERS("APK Installers"),
  IMAGES("Photos"),
  VIDEOS("Videos"),
  AUDIO("Audio"),
  DOCUMENTS("Documents"),
  ARCHIVES("Archives"),
  OTHER("Other Files")
}

enum class RiskClassification(val label: String) {
  SAFE_CANDIDATE("Verified Safe"),
  REVIEW_REQUIRED("Review Required"),
  PROTECTED("Protected")
}

enum class AccessSource(val label: String) {
  MEDIA_STORE("Device Media"),
  SAF_TREE("Selected Folder"),
  DIRECT_FILESYSTEM("Shared Storage"),
  PHOTO_PICKER("Picked Photos")
}

data class StorageVolumeInfo(
  val id: String,
  val label: String,
  val path: String?,
  val isPrimary: Boolean,
  val isRemovable: Boolean,
  val totalBytes: Long,
  val freeBytes: Long,
  val usedBytes: Long,
  val reservedBytes: Long = 0L,
  val hardwareNominalBytes: Long? = null,
  val mountState: String = "mounted",
  val measurementSource: String
)

data class IndexedFileItem(
  val uniqueKey: String,
  val name: String,
  val extension: String,
  val sizeBytes: Long,
  val parentPath: String,
  val fullPathOrUri: String,
  val contentUri: String?,
  val modifiedAtMillis: Long,
  val mimeType: String?,
  val category: FileCategory,
  val accessSource: AccessSource,
  val isDirectory: Boolean,
  val riskClassification: RiskClassification,
  val riskReason: String,
  val sha256Hash: String? = null,
  val cleanupScore: Int = 0,
  val confidencePercent: Int = 50,
  val confidenceLabel: String = "Medium",
  val detectionSource: String = "Rules"
)

data class DuplicateGroup(
  val sha256: String,
  val fileSizeBytes: Long,
  val items: List<IndexedFileItem>
) {
  val wastedBytes: Long
    get() = if (items.size > 1) fileSizeBytes * (items.size - 1) else 0L
}

data class SimilarPhotoGroup(
  val groupId: String,
  val items: List<IndexedFileItem>,
  val maxHammingDistance: Int
) {
  val potentialSavingsBytes: Long
    get() = items.drop(1).sumOf { it.sizeBytes }
}

data class BlurryPhotoCandidate(
  val item: IndexedFileItem,
  val sharpnessScore: Double,
  val summary: String
)

data class TreemapSegment(
  val id: String,
  val label: String,
  val bytes: Long,
  val fraction: Float,
  val itemCount: Int,
  val categoryFilterKey: String
)

data class ExifMetadataInfo(
  val widthPx: Int?,
  val heightPx: Int?,
  val cameraMakeModel: String?,
  val dateTaken: String?,
  val aperture: String?,
  val exposureTime: String?,
  val iso: String?,
  val focalLength: String?,
  val hasGpsTag: Boolean
)

data class ApkMetadata(
  val fileItem: IndexedFileItem,
  val packageName: String?,
  val appLabel: String?,
  val versionName: String?,
  val versionCode: Long?,
  val minSdk: Int?,
  val targetSdk: Int?,
  val isAlreadyInstalled: Boolean,
  val installedVersionCode: Long?,
  val statusSummary: String,
  val requestedPermissions: List<String> = emptyList(),
  val sensitivePermissions: List<String> = emptyList(),
  val securityWarning: String? = null,
  val signingSha256: String? = null
)

data class InstalledAppInfo(
  val packageName: String,
  val appName: String,
  val versionName: String?,
  val versionCode: Long,
  val firstInstallTime: Long,
  val lastUpdateTime: Long,
  val isSystemApp: Boolean,
  val appBytes: Long?,
  val dataBytes: Long?,
  val cacheBytes: Long?,
  val externalCacheBytes: Long?,
  val statsAvailable: Boolean,
  val statsUnavailableReason: String?,
  val lastTimeUsedMillis: Long? = null,
  val requestedPermissions: List<String> = emptyList(),
  val sensitivePermissions: List<String> = emptyList(),
  val isEnabled: Boolean = true,
  val isBrokenOrStub: Boolean = false,
  val brokenReason: String? = null,
  val accessibleCacheBytes: Long = 0L,
  val accessibleCachePaths: List<String> = emptyList()
) {
  val totalMeasuredBytes: Long?
    get() = if (statsAvailable) {
      (appBytes ?: 0L) + (dataBytes ?: 0L) + (cacheBytes ?: 0L)
    } else {
      null
    }

  val totalReclaimableCacheBytes: Long
    get() = maxOf(cacheBytes ?: 0L, accessibleCacheBytes)
}

data class SafTreeGrant(
  val treeUri: String,
  val displayName: String,
  val grantedAtMillis: Long
)

data class PermissionSnapshot(
  val androidVersion: Int,
  val isAllFilesAccessSupported: Boolean,
  val isAllFilesAccessGranted: Boolean,
  val isLegacyStorageRequired: Boolean,
  val isLegacyStorageGranted: Boolean,
  val isMediaReadGranted: Boolean = false,
  val isUsageAccessGranted: Boolean,
  val isNotificationPermissionRequired: Boolean,
  val isNotificationPermissionGranted: Boolean,
  val grantedSafTrees: List<SafTreeGrant>,
  val accessibleLocations: List<String> = emptyList()
) {
  val hasAnyBroadOrFolderAccess: Boolean
    get() = isAllFilesAccessGranted || isLegacyStorageGranted || isMediaReadGranted || grantedSafTrees.isNotEmpty()
}

data class ScanProgress(
  val isScanning: Boolean = false,
  val progressPercent: Int = 0,
  val phase: String = "Ready",
  val currentLocation: String = "",
  val scannedCount: Int = 0,
  val indexedBytes: Long = 0L,
  val clutterBytesFound: Long = 0L,
  val duplicatesHashed: Int = 0,
  val canCancel: Boolean = true,
  val errorMessage: String? = null
)

enum class DeletionStatus {
  DELETED,
  FAILED,
  SKIPPED
}

data class CleanupItemOutcome(
  val item: IndexedFileItem,
  val status: DeletionStatus,
  val message: String
)

data class CleanupExecutionResult(
  val requestedCount: Int,
  val deletedCount: Int,
  val failedCount: Int,
  val skippedCount: Int,
  val reclaimedSelectedBytes: Long,
  val verifiedDeletedBytes: Long = reclaimedSelectedBytes,
  val detectedCandidatesBytes: Long = 0L,
  val reclaimableCandidatesBytes: Long = 0L,
  val storageFreeBeforeBytes: Long,
  val storageFreeAfterBytes: Long,
  val outcomes: List<CleanupItemOutcome>
) {
  val measuredStorageDeltaBytes: Long
    get() = (storageFreeAfterBytes - storageFreeBeforeBytes).coerceAtLeast(0L)
}

data class DeviceIntelligenceSnapshot(
  val ramTotalBytes: Long,
  val ramAvailBytes: Long,
  val ramUsedBytes: Long = (ramTotalBytes - ramAvailBytes).coerceAtLeast(0L),
  val ramThresholdBytes: Long = 0L,
  val ramPressurePercent: Int = 0,
  val ramStatusLabel: String = "Healthy",
  val ramAdvertisedTierLabel: String = "",
  val isLowMemory: Boolean,
  val cpuCores: Int,
  val cpuHardware: String,
  val cpuAbis: String,
  val cpuMaxFreqMhz: Int?,
  val cpuCurFreqMhz: Int?,
  val batteryLevelPct: Int,
  val batteryTempCelsius: Float,
  val batteryVoltageMv: Int,
  val batteryStatusLabel: String,
  val batteryPlugLabel: String,
  val batteryHealthLabel: String,
  val batteryTechnology: String,
  val screenOnTimeTodayMillis: Long?,
  val screenOnStatsReason: String?,
  val deviceModel: String,
  val androidVersionLabel: String,
  val securityPatch: String,
  val storageHealthLabel: String,
  val storageFreePercent: Int
)

data class FileBrowserEntry(
  val key: String,
  val name: String,
  val fullPathOrUri: String,
  val contentUri: String?,
  val isDirectory: Boolean,
  val sizeBytes: Long,
  val modifiedAtMillis: Long,
  val mimeType: String?,
  val childCount: Int?,
  val isSafEntry: Boolean = false,
  val isWritable: Boolean = true
)
