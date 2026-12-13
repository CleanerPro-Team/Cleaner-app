package com.nishant.cleanerpro

import com.nishant.cleanerpro.domain.model.AccessSource
import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.engine.DuplicateAnalyzer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DuplicateAnalyzerTest {

  @get:Rule
  val tempFolder = TemporaryFolder()

  @Test
  fun `groups exact sha256 duplicates and excludes same-size distinct content`() = runTest {
    val analyzer = DuplicateAnalyzer(context = null)

    val f1 = tempFolder.newFile("copy_a.bin").apply { writeText("IDENTICAL_PAYLOAD_123456") }
    val f2 = tempFolder.newFile("copy_b.bin").apply { writeText("IDENTICAL_PAYLOAD_123456") }
    val f3 = tempFolder.newFile("different.bin").apply { writeText("DIFFERENT_PAYLOAD_123456") }

    val items = listOf(f1, f2, f3).mapIndexed { idx, file ->
      toIndexed(idx, file)
    }

    val groups = analyzer.findDuplicates(items)
    assertEquals(1, groups.size)
    assertEquals(2, groups[0].items.size)
    assertEquals(f1.length(), groups[0].wastedBytes)
  }

  private fun toIndexed(idx: Int, file: File): IndexedFileItem =
    IndexedFileItem(
      uniqueKey = "fs:${file.absolutePath}",
      name = file.name,
      extension = file.extension,
      sizeBytes = file.length(),
      parentPath = file.parent ?: "",
      fullPathOrUri = file.absolutePath,
      contentUri = null,
      modifiedAtMillis = 1000L + idx,
      mimeType = null,
      category = FileCategory.OTHER,
      accessSource = AccessSource.DIRECT_FILESYSTEM,
      isDirectory = false,
      riskClassification = RiskClassification.REVIEW_REQUIRED,
      riskReason = "Test"
    )
}
