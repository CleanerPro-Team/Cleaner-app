package com.nishant.cleanerpro

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.nishant.cleanerpro.data.local.CleanerDatabase
import com.nishant.cleanerpro.data.local.CleanerPreferences
import com.nishant.cleanerpro.data.local.CleanerRepository
import com.nishant.cleanerpro.data.local.ScanSessionEntity
import com.nishant.cleanerpro.domain.model.AccessSource
import com.nishant.cleanerpro.domain.model.DeletionStatus
import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.engine.CleanupExecutor
import com.nishant.cleanerpro.engine.StorageVolumeInspector
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CleanupExecutorAndRoomTest {

  @get:Rule
  val tempFolder = TemporaryFolder()

  private lateinit var db: CleanerDatabase
  private lateinit var repo: CleanerRepository
  private lateinit var executor: CleanupExecutor

  @Before
  fun setup() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, CleanerDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    repo = CleanerRepository(
      scanDao = db.scanDao(),
      cleanupHistoryDao = db.cleanupHistoryDao(),
      safTreeDao = db.safTreeDao(),
      preferences = CleanerPreferences(context)
    )
    executor = CleanupExecutor(context, StorageVolumeInspector(context), repo)
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `cleanup deletes safe file, skips protected file, and records history in Room`() = runTest {
    val safeFile = tempFolder.newFile("stale.tmp").apply { writeBytes(ByteArray(2048)) }
    val protectedFile = tempFolder.newFile("family_photo.jpg").apply { writeBytes(ByteArray(4096)) }

    val safeItem = IndexedFileItem(
      uniqueKey = "fs:${safeFile.absolutePath}",
      name = safeFile.name,
      extension = "tmp",
      sizeBytes = safeFile.length(),
      parentPath = safeFile.parent ?: "",
      fullPathOrUri = safeFile.absolutePath,
      contentUri = null,
      modifiedAtMillis = 1000L,
      mimeType = null,
      category = FileCategory.TEMP_CACHE,
      accessSource = AccessSource.DIRECT_FILESYSTEM,
      isDirectory = false,
      riskClassification = RiskClassification.SAFE_CANDIDATE,
      riskReason = "Temp"
    )
    val protectedItem = IndexedFileItem(
      uniqueKey = "fs:${protectedFile.absolutePath}",
      name = protectedFile.name,
      extension = "jpg",
      sizeBytes = protectedFile.length(),
      parentPath = protectedFile.parent ?: "",
      fullPathOrUri = protectedFile.absolutePath,
      contentUri = null,
      modifiedAtMillis = 1000L,
      mimeType = "image/jpeg",
      category = FileCategory.IMAGES,
      accessSource = AccessSource.DIRECT_FILESYSTEM,
      isDirectory = false,
      riskClassification = RiskClassification.PROTECTED,
      riskReason = "Personal photo"
    )

    repo.saveScanSnapshot(
      ScanSessionEntity(
        startedAtMillis = 100L,
        completedAtMillis = 200L,
        totalIndexedFiles = 2,
        totalIndexedBytes = 6144L,
        safeCandidateBytes = 2048L,
        reviewRequiredBytes = 0L,
        duplicateWastedBytes = 0L,
        apkBytes = 0L,
        coverageSummary = "Test",
        wasCancelled = false
      ),
      listOf(safeItem, protectedItem)
    )

    val result = executor.executeCleanup(
      requestedItems = listOf(safeItem, protectedItem),
      allowProtectedOverride = false
    )

    assertEquals(1, result.deletedCount)
    assertEquals(1, result.skippedCount)
    assertEquals(0, result.failedCount)
    assertFalse(safeFile.exists())
    assertTrue(protectedFile.exists())
    val safeOutcome = result.outcomes.first { it.item.uniqueKey == safeItem.uniqueKey }
    val protectedOutcome = result.outcomes.first { it.item.uniqueKey == protectedItem.uniqueKey }
    assertEquals(DeletionStatus.DELETED, safeOutcome.status)
    assertEquals(DeletionStatus.SKIPPED, protectedOutcome.status)

    val remaining = repo.indexedFiles.first()
    assertEquals(1, remaining.size)
    assertEquals(protectedItem.uniqueKey, remaining[0].uniqueKey)

    val history = repo.cleanupHistory.first()
    assertEquals(1, history.size)
    assertEquals(2048L, history[0].reclaimedExpectedBytes)
  }
}
