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
import java.io.File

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
    val cacheDir = tempFolder.newFolder("cache")
    val safeFile = File(cacheDir, "stale.tmp").apply {
      writeBytes(ByteArray(2048))
      setLastModified(System.currentTimeMillis() - 5L * 3_600_000L)
    }
    val protectedFile = tempFolder.newFile("family_photo.jpg").apply { writeBytes(ByteArray(4096)) }

    val safeItem = IndexedFileItem(
      uniqueKey = "fs:${safeFile.absolutePath}",
      name = safeFile.name,
      extension = "tmp",
      sizeBytes = safeFile.length(),
      parentPath = safeFile.parent ?: "",
      fullPathOrUri = safeFile.absolutePath,
      contentUri = null,
      modifiedAtMillis = safeFile.lastModified(),
      mimeType = null,
      category = FileCategory.TEMP_CACHE,
      accessSource = AccessSource.DIRECT_FILESYSTEM,
      isDirectory = false,
      riskClassification = RiskClassification.SAFE_CANDIDATE,
      riskReason = "Verified temp file"
    )
    val protectedItem = IndexedFileItem(
      uniqueKey = "fs:${protectedFile.absolutePath}",
      name = protectedFile.name,
      extension = "jpg",
      sizeBytes = protectedFile.length(),
      parentPath = protectedFile.parent ?: "",
      fullPathOrUri = protectedFile.absolutePath,
      contentUri = null,
      modifiedAtMillis = protectedFile.lastModified(),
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
    assertEquals(2048L, result.reclaimedSelectedBytes)
    assertEquals(2048L, result.verifiedDeletedBytes)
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

  @Test
  fun `pre-deletion revalidation skips active temp file and size-mutated file`() = runTest {
    val cacheDir = tempFolder.newFolder("cache")
    val activeFile = File(cacheDir, "active_session.tmp").apply {
      writeBytes(ByteArray(1024))
      // Recently modified (now)
    }
    val mutatedFile = File(cacheDir, "changed.tmp").apply {
      writeBytes(ByteArray(2048))
      setLastModified(System.currentTimeMillis() - 5L * 3_600_000L)
    }

    val activeItem = IndexedFileItem(
      uniqueKey = "fs:${activeFile.absolutePath}",
      name = activeFile.name,
      extension = "tmp",
      sizeBytes = activeFile.length(),
      parentPath = activeFile.parent ?: "",
      fullPathOrUri = activeFile.absolutePath,
      contentUri = null,
      modifiedAtMillis = activeFile.lastModified(),
      mimeType = null,
      category = FileCategory.TEMP_CACHE,
      accessSource = AccessSource.DIRECT_FILESYSTEM,
      isDirectory = false,
      riskClassification = RiskClassification.SAFE_CANDIDATE,
      riskReason = "Stale claim"
    )

    val mutatedItem = IndexedFileItem(
      uniqueKey = "fs:${mutatedFile.absolutePath}",
      name = mutatedFile.name,
      extension = "tmp",
      sizeBytes = 512L, // Size mismatch vs 2048L on disk
      parentPath = mutatedFile.parent ?: "",
      fullPathOrUri = mutatedFile.absolutePath,
      contentUri = null,
      modifiedAtMillis = mutatedFile.lastModified(),
      mimeType = null,
      category = FileCategory.TEMP_CACHE,
      accessSource = AccessSource.DIRECT_FILESYSTEM,
      isDirectory = false,
      riskClassification = RiskClassification.SAFE_CANDIDATE,
      riskReason = "Stale size"
    )

    val result = executor.executeCleanup(
      requestedItems = listOf(activeItem, mutatedItem),
      allowProtectedOverride = false
    )

    assertEquals(0, result.deletedCount)
    assertEquals(2, result.skippedCount)
    assertTrue(activeFile.exists())
    assertTrue(mutatedFile.exists())
  }
}
