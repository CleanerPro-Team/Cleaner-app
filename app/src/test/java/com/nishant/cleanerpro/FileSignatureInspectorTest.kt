package com.nishant.cleanerpro

import com.nishant.cleanerpro.engine.DetectedSignature
import com.nishant.cleanerpro.engine.FileSignatureInspector
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileSignatureInspectorTest {

  @get:Rule
  val tempFolder = TemporaryFolder()

  @Test
  fun `detects SQLite, PDF, APK_ZIP, PNG, JPEG, and unknown magic-byte signatures`() {
    val sqliteBytes = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
    assertEquals(DetectedSignature.SQLITE_DB, FileSignatureInspector.inspectBytes(sqliteBytes))

    val pdfBytes = "%PDF-1.7\n".toByteArray(Charsets.US_ASCII)
    assertEquals(DetectedSignature.PDF_DOC, FileSignatureInspector.inspectBytes(pdfBytes))

    val zipBytes = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00)
    assertEquals(DetectedSignature.APK_OR_ZIP, FileSignatureInspector.inspectBytes(zipBytes))

    val pngBytes = byteArrayOf(
      0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00
    )
    assertEquals(DetectedSignature.PNG_IMAGE, FileSignatureInspector.inspectBytes(pngBytes))

    val jpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
    assertEquals(DetectedSignature.JPEG_IMAGE, FileSignatureInspector.inspectBytes(jpegBytes))

    val unknownBytes = byteArrayOf(0x01, 0x02, 0x03, 0x04)
    assertEquals(DetectedSignature.UNKNOWN, FileSignatureInspector.inspectBytes(unknownBytes))
  }

  @Test
  fun `inspectFileHeader detects disguised sqlite database saved with bak extension`() {
    val disguised = tempFolder.newFile("disguised.bak")
    disguised.writeBytes("SQLite format 3\u0000extra_table_bytes".toByteArray(Charsets.US_ASCII))
    assertEquals(DetectedSignature.SQLITE_DB, FileSignatureInspector.inspectFileHeader(disguised))
  }
}
