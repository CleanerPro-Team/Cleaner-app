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
  val cleanupScore: Int = 0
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
      .getOrDefault(RiskClassification.REVIEW_REQUIRED),
    riskReason = riskReason,
    sha256Hash = sha256Hash,
    cleanupScore = cleanupScore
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
    cleanupScore = cleanupScore
  )

fun SafTreeEntity.toDomain(): SafTreeGrant =
  SafTreeGrant(
    treeUri = treeUri,
    displayName = displayName,
    grantedAtMillis = grantedAtMillis
  )
