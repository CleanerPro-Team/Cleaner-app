package com.nishant.cleanerpro.engine

import android.app.PendingIntent
import android.app.RecoverableSecurityException
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.nishant.cleanerpro.data.local.CleanupHistoryEntity
import com.nishant.cleanerpro.data.local.CleanerRepository
import com.nishant.cleanerpro.domain.model.AccessSource
import com.nishant.cleanerpro.domain.model.CleanupExecutionResult
import com.nishant.cleanerpro.domain.model.CleanupItemOutcome
import com.nishant.cleanerpro.domain.model.DeletionStatus
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.RiskClassification
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

sealed class CleanupPreparation {
  data class NeedsOsMediaConfirmation(
    val pendingIntent: PendingIntent,
    val currentBatchItems: List<IndexedFileItem>,
    val remainingMediaBatches: List<List<IndexedFileItem>>,
    val directItems: List<IndexedFileItem>,
    val accumulatedConfirmedItems: List<IndexedFileItem>,
    val totalBatches: Int,
    val currentBatchIndex: Int
  ) : CleanupPreparation()

  data class ReadyToExecuteDirect(
    val items: List<IndexedFileItem>
  ) : CleanupPreparation()
}

class CleanupExecutor(
  private val context: Context,
  private val volumeInspector: StorageVolumeInspector,
  private val repository: CleanerRepository
) {

  companion object {
    // Keep MediaStore.createDeleteRequest batches small to prevent Binder TransactionTooLargeException
    private const val MAX_MEDIA_URIS_PER_BATCH = 60
  }

  fun prepareDeletion(
    selectedItems: List<IndexedFileItem>,
    allowProtectedOverride: Boolean
  ): CleanupPreparation {
    val eligible = if (allowProtectedOverride) {
      selectedItems
    } else {
      selectedItems.filter { it.riskClassification != RiskClassification.PROTECTED }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val mediaItemsNeedingDialog = mutableListOf<IndexedFileItem>()
      val directItems = mutableListOf<IndexedFileItem>()

      for (item in eligible) {
        val file = File(item.fullPathOrUri)
        val canDirectDelete = when (item.accessSource) {
          AccessSource.DIRECT_FILESYSTEM, AccessSource.SAF_TREE -> true
          AccessSource.MEDIA_STORE -> file.exists() && file.canWrite()
          AccessSource.PHOTO_PICKER -> true
        }

        if (canDirectDelete) {
          directItems.add(item)
        } else if (item.accessSource == AccessSource.MEDIA_STORE && item.contentUri != null) {
          mediaItemsNeedingDialog.add(item)
        } else {
          directItems.add(item)
        }
      }

      if (mediaItemsNeedingDialog.isNotEmpty()) {
        val batches = mediaItemsNeedingDialog.chunked(MAX_MEDIA_URIS_PER_BATCH)
        val firstBatch = batches.first()
        val remainingBatches = batches.drop(1)
        val pendingIntent = createBatchPendingIntent(firstBatch)
        if (pendingIntent != null) {
          return CleanupPreparation.NeedsOsMediaConfirmation(
            pendingIntent = pendingIntent,
            currentBatchItems = firstBatch,
            remainingMediaBatches = remainingBatches,
            directItems = directItems,
            accumulatedConfirmedItems = emptyList(),
            totalBatches = batches.size,
            currentBatchIndex = 1
          )
        }
      }
    }

    return CleanupPreparation.ReadyToExecuteDirect(selectedItems)
  }

  fun prepareNextMediaBatch(
    previous: CleanupPreparation.NeedsOsMediaConfirmation,
    approvedCurrentBatch: Boolean
  ): CleanupPreparation.NeedsOsMediaConfirmation? {
    val updatedConfirmed = if (approvedCurrentBatch) {
      previous.accumulatedConfirmedItems + previous.currentBatchItems
    } else {
      previous.accumulatedConfirmedItems
    }
    if (previous.remainingMediaBatches.isEmpty()) return null
    val nextBatch = previous.remainingMediaBatches.first()
    val pendingIntent = createBatchPendingIntent(nextBatch) ?: return null
    return CleanupPreparation.NeedsOsMediaConfirmation(
      pendingIntent = pendingIntent,
      currentBatchItems = nextBatch,
      remainingMediaBatches = previous.remainingMediaBatches.drop(1),
      directItems = previous.directItems,
      accumulatedConfirmedItems = updatedConfirmed,
      totalBatches = previous.totalBatches,
      currentBatchIndex = previous.currentBatchIndex + 1
    )
  }

  private fun createBatchPendingIntent(batch: List<IndexedFileItem>): PendingIntent? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
    return try {
      val uris = batch.mapNotNull { it.contentUri?.let(Uri::parse) }
      if (uris.isEmpty()) null
      else MediaStore.createDeleteRequest(context.contentResolver, uris)
    } catch (_: Throwable) {
      null
    }
  }

  suspend fun executeCleanup(
    requestedItems: List<IndexedFileItem>,
    allowProtectedOverride: Boolean,
    alreadyConfirmedMediaItems: List<IndexedFileItem> = emptyList()
  ): CleanupExecutionResult = withContext(Dispatchers.IO) {
    val freeBefore = volumeInspector.primaryFreeBytes()
    val outcomes = ArrayList<CleanupItemOutcome>(requestedItems.size)
    val deletedKeys = ArrayList<String>(requestedItems.size)
    val pathsToNotifyMediaScanner = ArrayList<String>()
    var deletedCount = 0
    var failedCount = 0
    var skippedCount = 0
    var reclaimedExpectedBytes = 0L

    val confirmedSet = alreadyConfirmedMediaItems.map { it.uniqueKey }.toHashSet()

    for (item in requestedItems) {
      if (item.riskClassification == RiskClassification.PROTECTED && !allowProtectedOverride) {
        skippedCount++
        outcomes.add(
          CleanupItemOutcome(
            item = item,
            status = DeletionStatus.SKIPPED,
            message = "Protected file kept safe."
          )
        )
        continue
      }

      if (item.uniqueKey in confirmedSet) {
        deletedCount++
        reclaimedExpectedBytes += item.sizeBytes
        deletedKeys.add(item.uniqueKey)
        outcomes.add(
          CleanupItemOutcome(
            item = item,
            status = DeletionStatus.DELETED,
            message = "Removed via Android confirmation."
          )
        )
        continue
      }

      val (status, message) = deleteSingleItem(item)
      when (status) {
        DeletionStatus.DELETED -> {
          deletedCount++
          reclaimedExpectedBytes += item.sizeBytes
          deletedKeys.add(item.uniqueKey)
          if (item.accessSource == AccessSource.DIRECT_FILESYSTEM && !item.isDirectory) {
            pathsToNotifyMediaScanner.add(item.fullPathOrUri)
          }
        }
        DeletionStatus.FAILED -> failedCount++
        DeletionStatus.SKIPPED -> skippedCount++
      }
      outcomes.add(CleanupItemOutcome(item = item, status = status, message = message))
    }

    if (pathsToNotifyMediaScanner.isNotEmpty()) {
      pathsToNotifyMediaScanner.chunked(100).forEach { chunk ->
        runCatching {
          MediaScannerConnection.scanFile(context, chunk.toTypedArray(), null, null)
        }
      }
    }

    runCatching { repository.removeDeletedKeys(deletedKeys) }
    val freeAfter = volumeInspector.primaryFreeBytes()

    val summaryText = buildString {
      append("Cleaned $deletedCount item(s)")
      if (skippedCount > 0) append(" • $skippedCount skipped")
      if (failedCount > 0) append(" • $failedCount couldn't be removed")
    }

    runCatching {
      repository.recordCleanupHistory(
        CleanupHistoryEntity(
          timestampMillis = System.currentTimeMillis(),
          requestedCount = requestedItems.size,
          deletedCount = deletedCount,
          failedCount = failedCount,
          skippedCount = skippedCount,
          reclaimedExpectedBytes = reclaimedExpectedBytes,
          storageFreeBeforeBytes = freeBefore,
          storageFreeAfterBytes = freeAfter,
          summaryDetails = summaryText
        )
      )
    }

    CleanupExecutionResult(
      requestedCount = requestedItems.size,
      deletedCount = deletedCount,
      failedCount = failedCount,
      skippedCount = skippedCount,
      reclaimedSelectedBytes = reclaimedExpectedBytes,
      storageFreeBeforeBytes = freeBefore,
      storageFreeAfterBytes = freeAfter,
      outcomes = outcomes
    )
  }

  private fun deleteSingleItem(item: IndexedFileItem): Pair<DeletionStatus, String> {
    return try {
      when (item.accessSource) {
        AccessSource.DIRECT_FILESYSTEM -> {
          val file = File(item.fullPathOrUri)
          if (!file.exists()) {
            return DeletionStatus.DELETED to "Already removed."
          }
          if (file.isDirectory && file.listFiles()?.isNotEmpty() == true) {
            return DeletionStatus.SKIPPED to "Folder is no longer empty."
          }
          val ok = file.delete()
          if (ok && !file.exists()) {
            DeletionStatus.DELETED to "Removed from storage."
          } else {
            DeletionStatus.FAILED to "Storage denied deletion."
          }
        }
        AccessSource.SAF_TREE -> {
          val uriStr = item.contentUri
            ?: return DeletionStatus.FAILED to "Missing folder link."
          val ok = DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(uriStr))
          if (ok) {
            DeletionStatus.DELETED to "Removed from selected folder."
          } else {
            DeletionStatus.FAILED to "Folder provider could not delete."
          }
        }
        AccessSource.MEDIA_STORE -> {
          val file = File(item.fullPathOrUri)
          if (file.exists() && file.canWrite() && file.delete()) {
            item.contentUri?.let { uriStr ->
              runCatching { context.contentResolver.delete(Uri.parse(uriStr), null, null) }
            }
            return DeletionStatus.DELETED to "Removed from storage."
          }
          val uriStr = item.contentUri
            ?: return DeletionStatus.FAILED to "Missing media reference."
          val rows = context.contentResolver.delete(Uri.parse(uriStr), null, null)
          if (rows > 0) {
            DeletionStatus.DELETED to "Removed from media library."
          } else {
            DeletionStatus.FAILED to "Needs Android confirmation or permission."
          }
        }
        AccessSource.PHOTO_PICKER -> {
          DeletionStatus.SKIPPED to "Picked photos are view-only."
        }
      }
    } catch (_: RecoverableSecurityException) {
      DeletionStatus.FAILED to "Permission needed to remove this item."
    } catch (_: SecurityException) {
      DeletionStatus.FAILED to "Protected by Android storage rules."
    } catch (t: Throwable) {
      DeletionStatus.FAILED to (t.localizedMessage ?: "Could not delete item.")
    }
  }
}
