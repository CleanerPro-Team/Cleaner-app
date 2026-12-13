package com.nishant.cleanerpro.engine

import android.app.PendingIntent
import android.app.RecoverableSecurityException
import android.content.Context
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
    val mediaItemsPendingConfirmation: List<IndexedFileItem>,
    val remainingDirectItems: List<IndexedFileItem>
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

  fun prepareDeletion(selectedItems: List<IndexedFileItem>, allowProtectedOverride: Boolean): CleanupPreparation {
    val eligible = if (allowProtectedOverride) {
      selectedItems
    } else {
      selectedItems.filter { it.riskClassification != RiskClassification.PROTECTED }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val mediaUrisRequiringDialog = mutableListOf<Uri>()
      val mediaItemsPending = mutableListOf<IndexedFileItem>()
      val directItems = mutableListOf<IndexedFileItem>()

      for (item in eligible) {
        val file = File(item.fullPathOrUri)
        val canDirectDelete = item.accessSource == AccessSource.DIRECT_FILESYSTEM ||
          item.accessSource == AccessSource.SAF_TREE ||
          (file.exists() && file.canWrite())

        if (canDirectDelete) {
          directItems.add(item)
        } else if (item.accessSource == AccessSource.MEDIA_STORE && item.contentUri != null) {
          mediaUrisRequiringDialog.add(Uri.parse(item.contentUri))
          mediaItemsPending.add(item)
        } else {
          directItems.add(item)
        }
      }

      if (mediaUrisRequiringDialog.isNotEmpty()) {
        val pendingIntent = MediaStore.createDeleteRequest(
          context.contentResolver,
          mediaUrisRequiringDialog
        )
        return CleanupPreparation.NeedsOsMediaConfirmation(
          pendingIntent = pendingIntent,
          mediaItemsPendingConfirmation = mediaItemsPending,
          remainingDirectItems = directItems
        )
      }
    }

    return CleanupPreparation.ReadyToExecuteDirect(selectedItems)
  }

  suspend fun executeCleanup(
    requestedItems: List<IndexedFileItem>,
    allowProtectedOverride: Boolean,
    alreadyConfirmedMediaItems: List<IndexedFileItem> = emptyList(),
    mediaDialogApproved: Boolean = false
  ): CleanupExecutionResult = withContext(Dispatchers.IO) {
    val freeBefore = volumeInspector.primaryFreeBytes()
    val outcomes = mutableListOf<CleanupItemOutcome>()
    val deletedKeys = mutableListOf<String>()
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
            message = "Skipped: protected item requires explicit review confirmation."
          )
        )
        continue
      }

      if (item.uniqueKey in confirmedSet) {
        if (mediaDialogApproved) {
          deletedCount++
          reclaimedExpectedBytes += item.sizeBytes
          deletedKeys.add(item.uniqueKey)
          outcomes.add(
            CleanupItemOutcome(
              item = item,
              status = DeletionStatus.DELETED,
              message = "Deleted via Android MediaStore confirmation."
            )
          )
        } else {
          skippedCount++
          outcomes.add(
            CleanupItemOutcome(
              item = item,
              status = DeletionStatus.SKIPPED,
              message = "User cancelled Android deletion confirmation."
            )
          )
        }
        continue
      }

      val (status, message) = deleteSingleItem(item)
      when (status) {
        DeletionStatus.DELETED -> {
          deletedCount++
          reclaimedExpectedBytes += item.sizeBytes
          deletedKeys.add(item.uniqueKey)
        }
        DeletionStatus.FAILED -> failedCount++
        DeletionStatus.SKIPPED -> skippedCount++
      }
      outcomes.add(CleanupItemOutcome(item = item, status = status, message = message))
    }

    repository.removeDeletedKeys(deletedKeys)
    val freeAfter = volumeInspector.primaryFreeBytes()

    val summaryText = buildString {
      append("Deleted $deletedCount of ${requestedItems.size} items")
      if (skippedCount > 0) append(" • $skippedCount skipped")
      if (failedCount > 0) append(" • $failedCount failed")
    }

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
            return DeletionStatus.DELETED to "File already absent from disk."
          }
          if (file.isDirectory && file.listFiles()?.isNotEmpty() == true) {
            return DeletionStatus.SKIPPED to "Directory is no longer empty; skipped."
          }
          val ok = file.delete()
          if (ok && !file.exists()) {
            DeletionStatus.DELETED to "Verified deleted from shared storage."
          } else {
            DeletionStatus.FAILED to "Filesystem denied delete permission."
          }
        }
        AccessSource.SAF_TREE -> {
          val uriStr = item.contentUri
            ?: return DeletionStatus.FAILED to "Missing SAF document URI."
          val ok = DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(uriStr))
          if (ok) {
            DeletionStatus.DELETED to "Verified deleted via SAF document provider."
          } else {
            DeletionStatus.FAILED to "SAF provider could not delete item."
          }
        }
        AccessSource.MEDIA_STORE -> {
          val file = File(item.fullPathOrUri)
          if (file.exists() && file.canWrite() && file.delete()) {
            return DeletionStatus.DELETED to "Verified deleted from storage."
          }
          val uriStr = item.contentUri
            ?: return DeletionStatus.FAILED to "Missing MediaStore URI."
          val rows = context.contentResolver.delete(Uri.parse(uriStr), null, null)
          if (rows > 0) {
            DeletionStatus.DELETED to "Verified deleted via MediaStore."
          } else {
            DeletionStatus.FAILED to "MediaStore reported 0 rows deleted."
          }
        }
        AccessSource.PHOTO_PICKER -> {
          DeletionStatus.SKIPPED to "Photo Picker grants read-only access."
        }
      }
    } catch (rse: RecoverableSecurityException) {
      DeletionStatus.FAILED to "Scoped storage confirmation required (${rse.userAction.title})."
    } catch (se: SecurityException) {
      DeletionStatus.FAILED to "Access denied by Android scoped storage: ${se.localizedMessage ?: "SecurityException"}"
    } catch (e: Exception) {
      DeletionStatus.FAILED to (e.localizedMessage ?: "Deletion failed")
    }
  }
}
