package com.nishant.cleanerpro.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nishant.cleanerpro.domain.model.AccessSource
import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.domain.model.SafTreeGrant

@Entity(tableName = "scan_sessions")
data class ScanSessionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val startedAtMillis: Long,
  val completedAtMillis: Long,
  val totalIndexedFiles: Int,
  val totalIndexedBytes: Long,
  val safeCandidateBytes: Long,
  val reviewRequiredBytes: Long,
  val duplicateWastedBytes: Long,
  val apkBytes: Long,
  val coverageSummary: String,
  val wasCancelled: Boolean
)

@Entity(
  tableName = "indexed_files",
  indices = [
    Index(value = ["category"]),
    Index(value = ["sizeBytes"]),
    Index(value = ["sha256Hash"]),
    Index(value = ["riskClassification"])
  ]
)
data class IndexedFileEntity(
  @PrimaryKey val uniqueKey: String,
  val sessionId: Long,
  val name: String,
  val extension: String,
  val sizeBytes: Long,
  val parentPath: String,
  val fullPathOrUri: String,
  val contentUri: String?,
  val modifiedAtMillis: Long,
  val mimeType: String?,
  val category: String,
  val accessSource: String,
  val isDirectory: Boolean,
  val riskClassification: String,
  val riskReason: String,
  val sha256Hash: String?,
  val cleanupScore: Int = 0,
  val confidencePercent: Int = 50,
  val confidenceLabel: String = "Medium",
  val detectionSource: String = "Rules"
)

@Entity(tableName = "cleanup_history")
data class CleanupHistoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val timestampMillis: Long,
  val requestedCount: Int,
  val deletedCount: Int,
  val failedCount: Int,
  val skippedCount: Int,
  val reclaimedExpectedBytes: Long,
  val storageFreeBeforeBytes: Long,
  val storageFreeAfterBytes: Long,
  val summaryDetails: String
)

@Entity(tableName = "saf_trees")
data class SafTreeEntity(
  @PrimaryKey val treeUri: String,
  val displayName: String,
  val grantedAtMillis: Long
)

@Entity(
  tableName = "storage_snapshots",
  indices = [Index(value = ["timestampMillis"])]
)
data class StorageSnapshotEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val timestampMillis: Long,
  val totalBytes: Long,
  val usedBytes: Long,
  val freeBytes: Long,
  val safeJunkBytes: Long,
  val duplicateBytes: Long
)

@Entity(tableName = "recycle_bin")
data class RecycleBinEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val originalName: String,
  val originalPath: String,
  val trashFilePath: String,
  val sizeBytes: Long,
  val deletedAtMillis: Long,
  val expiresAtMillis: Long,
  val mimeType: String?
)

@Entity(tableName = "vault_items")
data class VaultItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val originalName: String,
  val vaultFilePath: String,
  val originalPath: String,
  val mimeType: String?,
  val sizeBytes: Long,
  val addedAtMillis: Long,
  val ivBase64: String
)

@Entity(tableName = "favorite_folders")
data class FavoriteFolderEntity(
  @PrimaryKey val pathOrUri: String,
  val displayName: String,
  val isSafTree: Boolean,
  val addedAtMillis: Long
)

@Entity(
  tableName = "battery_telemetry",
  indices = [Index(value = ["timestampMillis"])]
)
data class BatteryTelemetryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val timestampMillis: Long,
  val batteryPercent: Int,
  val tempCelsius: Float,
  val statusLabel: String,
  val plugLabel: String,
  val voltageMv: Int
)

@Entity(
  tableName = "ram_telemetry",
  indices = [Index(value = ["timestampMillis"])]
)
data class RamTelemetryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val timestampMillis: Long,
  val totalRamBytes: Long,
  val availRamBytes: Long,
  val usedRamBytes: Long,
  val pressurePercent: Int
)

@Entity(tableName = "automation_alerts")
data class AutomationAlertEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val timestampMillis: Long,
  val alertType: String,
  val title: String,
  val body: String,
  val isRead: Boolean = false
)

fun IndexedFileEntity.toDomain(): IndexedFileItem =
  IndexedFileItem(
    uniqueKey = uniqueKey,
    name = name,
    extension = extension,
    sizeBytes = sizeBytes,
    parentPath = parentPath,
    fullPathOrUri = fullPathOrUri,
    contentUri = contentUri,
    modifiedAtMillis = modifiedAtMillis,
    mimeType = mimeType,
    category = runCatching { FileCategory.valueOf(category) }.getOrDefault(FileCategory.OTHER),
    accessSource = runCatching { AccessSource.valueOf(accessSource) }
      .getOrDefault(AccessSource.MEDIA_STORE),
    isDirectory = isDirectory,
    riskClassification = runCatching { RiskClassification.valueOf(riskClassification) }
      .getOrDefault(RiskClassification.PROTECTED),
    riskReason = riskReason,
    sha256Hash = sha256Hash,
    cleanupScore = cleanupScore,
    confidencePercent = confidencePercent,
    confidenceLabel = confidenceLabel,
    detectionSource = detectionSource
  )

fun IndexedFileItem.toEntity(sessionId: Long): IndexedFileEntity =
  IndexedFileEntity(
    uniqueKey = uniqueKey,
    sessionId = sessionId,
    name = name,
    extension = extension,
    sizeBytes = sizeBytes,
    parentPath = parentPath,
    fullPathOrUri = fullPathOrUri,
    contentUri = contentUri,
    modifiedAtMillis = modifiedAtMillis,
    mimeType = mimeType,
    category = category.name,
    accessSource = accessSource.name,
    isDirectory = isDirectory,
    riskClassification = riskClassification.name,
    riskReason = riskReason,
    sha256Hash = sha256Hash,
    cleanupScore = cleanupScore,
    confidencePercent = confidencePercent,
    confidenceLabel = confidenceLabel,
    detectionSource = detectionSource
  )

fun SafTreeEntity.toDomain(): SafTreeGrant =
  SafTreeGrant(
    treeUri = treeUri,
    displayName = displayName,
    grantedAtMillis = grantedAtMillis
  )
