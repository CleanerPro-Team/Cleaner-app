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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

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
    private const val PARALLEL_WORKERS = 8
  }

  fun prepareDeletion(
    selectedItems: List<IndexedFileItem>,
    allowProtectedOverride: Boolean
  ): CleanupPreparation {
    val eligible = if (allowProtectedOverride) {
      selectedItems
    } else {
      selectedItems.filter { it.riskClassification == RiskClassification.SAFE_CANDIDATE }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val mediaItemsNeedingDialog = mutableListOf<IndexedFileItem>()
      val directItems = mutableListOf<IndexedFileItem>()

      for (item in eligible) {
        val file = File(item.fullPathOrUri)
        val canDirectDelete = when (item.accessSource) {
          AccessSource.DIRECT_FILESYSTEM, AccessSource.SAF_TREE -> true
          AccessSource.MEDIA_STORE -> !file.exists() || file.canWrite()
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

    return CleanupPreparation.ReadyToExecuteDirect(eligible)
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
    alreadyConfirmedMediaItems: List<IndexedFileItem> = emptyList(),
    detectedCandidatesBytes: Long = 0L,
    reclaimableCandidatesBytes: Long = 0L,
    onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> }
  ): CleanupExecutionResult = withContext(Dispatchers.IO) {
    val freeBefore = volumeInspector.primaryFreeBytes()
    val totalCount = requestedItems.size
    val processedCounter = AtomicInteger(0)

    val confirmedSet = alreadyConfirmedMediaItems.map { it.uniqueKey }.toHashSet()
    val immediateOutcomes = ArrayList<CleanupItemOutcome>()
    val workItems = ArrayList<IndexedFileItem>(requestedItems.size)

    for (item in requestedItems) {
      val isAutoAllowed = allowProtectedOverride || item.riskClassification == RiskClassification.SAFE_CANDIDATE
      when {
        !isAutoAllowed -> {
          immediateOutcomes.add(
            CleanupItemOutcome(
              item = item,
              status = DeletionStatus.SKIPPED,
              message = "Protected or unverified file kept safe."
            )
          )
          processedCounter.incrementAndGet()
        }
        item.uniqueKey in confirmedSet -> {
          val localFile = File(item.fullPathOrUri)
          val stillPresentOnDisk = item.accessSource != AccessSource.SAF_TREE && localFile.exists()
          immediateOutcomes.add(
            if (stillPresentOnDisk) {
              CleanupItemOutcome(
                item = item,
                status = DeletionStatus.FAILED,
                message = "File still exists after Android prompt."
              )
            } else {
              CleanupItemOutcome(
                item = item,
                status = DeletionStatus.DELETED,
                message = "Verified removed via Android confirmation."
              )
            }
          )
          processedCounter.incrementAndGet()
        }
        else -> workItems.add(item)
      }
    }

    onProgress(processedCounter.get(), totalCount)

    // Execute direct & SAF deletions concurrently in bounded worker chunks for instant multi-file cleanup
    val chunkSize = ((workItems.size + PARALLEL_WORKERS - 1) / PARALLEL_WORKERS).coerceAtLeast(1)
    val parallelResults = if (workItems.isEmpty()) {
      emptyList()
    } else {
      coroutineScope {
        workItems.chunked(chunkSize).map { chunk ->
          async(Dispatchers.IO) {
            val localOutcomes = ArrayList<CleanupItemOutcome>(chunk.size)
            val bulkMediaIds = ArrayList<String>()
            val visiblePaths = ArrayList<String>()

            for (item in chunk) {
              val outcome = deleteSingleItemFast(item, allowProtectedOverride, bulkMediaIds, visiblePaths)
              localOutcomes.add(outcome)
              val done = processedCounter.incrementAndGet()
              if (done % 25 == 0 || done == totalCount) {
                onProgress(done, totalCount)
              }
            }
            Triple(localOutcomes, bulkMediaIds, visiblePaths)
          }
        }.awaitAll()
      }
    }

    val allOutcomes = ArrayList<CleanupItemOutcome>(requestedItems.size)
    allOutcomes.addAll(immediateOutcomes)
    val allBulkMediaIds = ArrayList<String>()
    val pathsToNotifyMediaScanner = ArrayList<String>()

    for ((localOutcomes, ids, paths) in parallelResults) {
      allOutcomes.addAll(localOutcomes)
      allBulkMediaIds.addAll(ids)
      pathsToNotifyMediaScanner.addAll(paths)
    }

    // Bulk-clean MediaStore index rows in chunks of 200 instead of 1-by-1 IPC
    if (allBulkMediaIds.isNotEmpty()) {
      val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
      } else {
        MediaStore.Files.getContentUri("external")
      }
      allBulkMediaIds.chunked(200).forEach { idBatch ->
        runCatching {
          val where = "${MediaStore.Files.FileColumns._ID} IN (${idBatch.joinToString(",")})"
          context.contentResolver.delete(collection, where, null)
        }
      }
    }

    val selectedEligibleBytes = requestedItems
      .filter { allowProtectedOverride || it.riskClassification == RiskClassification.SAFE_CANDIDATE }
      .sumOf { it.sizeBytes }

    var deletedCount = 0
    var failedCount = 0
    var skippedCount = 0
    var verifiedDeletedBytes = 0L
    val deletedKeys = ArrayList<String>(allOutcomes.size)

    for (outcome in allOutcomes) {
      when (outcome.status) {
        DeletionStatus.DELETED -> {
          deletedCount++
          verifiedDeletedBytes += outcome.item.sizeBytes
          deletedKeys.add(outcome.item.uniqueKey)
        }
        DeletionStatus.FAILED -> failedCount++
        DeletionStatus.SKIPPED -> skippedCount++
      }
    }

    // Update Room DB first so UI disappears items immediately
    runCatching { repository.removeDeletedKeys(deletedKeys) }

    // Async notify MediaScanner only for visible non-hidden media files
    if (pathsToNotifyMediaScanner.isNotEmpty()) {
      pathsToNotifyMediaScanner.chunked(120).forEach { chunk ->
        runCatching {
          MediaScannerConnection.scanFile(context, chunk.toTypedArray(), null, null)
        }
      }
    }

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
          reclaimedExpectedBytes = verifiedDeletedBytes,
          storageFreeBeforeBytes = freeBefore,
          storageFreeAfterBytes = freeAfter,
          summaryDetails = summaryText
        )
      )
    }

    onProgress(totalCount, totalCount)

    CleanupExecutionResult(
      requestedCount = requestedItems.size,
      deletedCount = deletedCount,
      failedCount = failedCount,
      skippedCount = skippedCount,
      reclaimedSelectedBytes = selectedEligibleBytes,
      verifiedDeletedBytes = verifiedDeletedBytes,
      detectedCandidatesBytes = detectedCandidatesBytes,
      reclaimableCandidatesBytes = reclaimableCandidatesBytes,
      storageFreeBeforeBytes = freeBefore,
      storageFreeAfterBytes = freeAfter,
      outcomes = allOutcomes
    )
  }

  private fun revalidateBeforeDeletion(
    item: IndexedFileItem,
    allowProtectedOverride: Boolean,
    nowMillis: Long = System.currentTimeMillis()
  ): String? {
    if (allowProtectedOverride) return null

    if (item.riskClassification != RiskClassification.SAFE_CANDIDATE) {
      return "Skipped by safety rule: file is not verified safe."
    }

    if (item.accessSource == AccessSource.DIRECT_FILESYSTEM || item.accessSource == AccessSource.MEDIA_STORE) {
      val file = File(item.fullPathOrUri)
      if (!file.exists()) return null

      // Never recursively delete directories; only empty verified cache folders are ever deleted
      if (file.isDirectory) {
        if (file.listFiles()?.isNotEmpty() == true) {
          return "Skipped: folder is no longer empty."
        }
        val dirDecision = JunkClassifier.classify(
          name = file.name,
          extension = "",
          parentPath = file.parent ?: item.parentPath,
          sizeBytes = 0L,
          modifiedAtMillis = file.lastModified(),
          mimeType = null,
          isDirectory = true,
          largeFileThresholdBytes = Long.MAX_VALUE,
          oldDownloadThresholdDays = 30,
          nowMillis = nowMillis
        )
        return if (dirDecision.risk != RiskClassification.SAFE_CANDIDATE) {
          "Skipped: ${dirDecision.reason}"
        } else {
          null
        }
      }

      // Check canonical parent matches expected directory to block symlink/path drift
      val expectedParentCanon = runCatching { File(item.parentPath).canonicalPath }.getOrNull()
      val actualParentCanon = runCatching { file.parentFile?.canonicalPath }.getOrNull()
      if (expectedParentCanon != null && actualParentCanon != null && expectedParentCanon != actualParentCanon) {
        return "Skipped: file storage location changed since scan."
      }

      val liveSize = file.length().coerceAtLeast(0L)
      if (liveSize != item.sizeBytes) {
        return "Skipped: file size changed since scan (possibly active)."
      }

      val liveMod = file.lastModified()
      if (item.modifiedAtMillis > 0L && liveMod > 0L && liveMod != item.modifiedAtMillis) {
        return "Skipped: file was modified after scan (possibly active)."
      }

      val effectiveMod = if (liveMod > 0L) liveMod else item.modifiedAtMillis
      val headerSig = if (liveSize > 0L) FileSignatureInspector.inspectFileHeader(file) else DetectedSignature.NONE
      val liveDecision = JunkClassifier.classify(
        name = file.name,
        extension = file.extension.ifBlank { item.extension },
        parentPath = file.parent ?: item.parentPath,
        sizeBytes = liveSize,
        modifiedAtMillis = effectiveMod,
        mimeType = item.mimeType,
        isDirectory = false,
        largeFileThresholdBytes = Long.MAX_VALUE,
        oldDownloadThresholdDays = 30,
        nowMillis = nowMillis,
        headerSignature = headerSig
      )
      if (liveDecision.risk != RiskClassification.SAFE_CANDIDATE) {
        return "Skipped by live safety check: ${liveDecision.reason}"
      }
      return null
    }

    // Re-run classifier rules for SAF entries
    val safDecision = JunkClassifier.classify(
      name = item.name,
      extension = item.extension,
      parentPath = item.parentPath,
      sizeBytes = item.sizeBytes,
      modifiedAtMillis = item.modifiedAtMillis,
      mimeType = item.mimeType,
      isDirectory = item.isDirectory,
      largeFileThresholdBytes = Long.MAX_VALUE,
      oldDownloadThresholdDays = 30,
      nowMillis = nowMillis
    )
    return if (safDecision.risk != RiskClassification.SAFE_CANDIDATE) {
      "Skipped by live safety check: ${safDecision.reason}"
    } else {
      null
    }
  }

  private fun deleteSingleItemFast(
    item: IndexedFileItem,
    allowProtectedOverride: Boolean,
    bulkMediaIdsToPurge: MutableList<String>,
    visiblePathsToScan: MutableList<String>
  ): CleanupItemOutcome {
    val revalidationError = revalidateBeforeDeletion(item, allowProtectedOverride)
    if (revalidationError != null) {
      return CleanupItemOutcome(
        item = item,
        status = DeletionStatus.SKIPPED,
        message = revalidationError
      )
    }

    val (status, message) = try {
      when (item.accessSource) {
        AccessSource.DIRECT_FILESYSTEM -> {
          val file = File(item.fullPathOrUri)
          if (!file.exists()) {
            DeletionStatus.DELETED to "Already removed."
          } else if (file.isDirectory && file.listFiles()?.isNotEmpty() == true) {
            DeletionStatus.SKIPPED to "Folder is no longer empty."
          } else {
            val ok = file.delete()
            if (ok || !file.exists()) {
              val lower = item.fullPathOrUri.lowercase()
              if (!item.isDirectory && !lower.contains("/.") && !lower.contains("/cache")) {
                visiblePathsToScan.add(item.fullPathOrUri)
              }
              DeletionStatus.DELETED to "Removed from storage."
            } else {
              DeletionStatus.FAILED to "Storage denied deletion."
            }
          }
        }
        AccessSource.SAF_TREE -> {
          val uriStr = item.contentUri
            ?: return CleanupItemOutcome(item, DeletionStatus.FAILED, "Missing folder link.")
          val ok = DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(uriStr))
          if (ok) {
            DeletionStatus.DELETED to "Removed from selected folder."
          } else {
            DeletionStatus.FAILED to "Folder provider could not delete."
          }
        }
        AccessSource.MEDIA_STORE -> {
          val file = File(item.fullPathOrUri)
          if (!file.exists()) {
            extractMediaId(item.uniqueKey)?.let { bulkMediaIdsToPurge.add(it) }
            DeletionStatus.DELETED to "Already removed."
          } else if (file.canWrite() && file.delete()) {
            extractMediaId(item.uniqueKey)?.let { bulkMediaIdsToPurge.add(it) }
            DeletionStatus.DELETED to "Removed from storage."
          } else {
            val uriStr = item.contentUri
              ?: return CleanupItemOutcome(item, DeletionStatus.FAILED, "Missing media reference.")
            val rows = context.contentResolver.delete(Uri.parse(uriStr), null, null)
            if (rows > 0) {
              DeletionStatus.DELETED to "Removed from media library."
            } else {
              DeletionStatus.FAILED to "Needs Android confirmation or permission."
            }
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

    return CleanupItemOutcome(item = item, status = status, message = message)
  }

  private fun extractMediaId(uniqueKey: String): String? {
    if (!uniqueKey.startsWith("ms:")) return null
    val raw = uniqueKey.removePrefix("ms:")
    return raw.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
  }
}
