package com.nishant.cleanerpro.engine

import java.io.File
import java.io.FileInputStream

enum class DetectedSignature(val label: String) {
  NONE("None"),
  SQLITE_DB("SQLite Database"),
  APK_OR_ZIP("ZIP / APK Container"),
  RAR_ARCHIVE("RAR Archive"),
  GZIP_ARCHIVE("GZIP Archive"),
  PDF_DOC("PDF Document"),
  JPEG_IMAGE("JPEG Image"),
  PNG_IMAGE("PNG Image"),
  GIF_IMAGE("GIF Image"),
  WEBP_IMAGE("WebP Image"),
  MP4_MEDIA("MP4 / ISO Media"),
  ELF_OR_DEX("Binary Executable"),
  UNKNOWN("Unrecognized Binary")
}

object FileSignatureInspector {

  private val sqliteHeader = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

  fun inspectFileHeader(file: File): DetectedSignature {
    if (!file.exists() || !file.isFile || !file.canRead() || file.length() <= 0L) {
      return DetectedSignature.NONE
    }
    return try {
      val buffer = ByteArray(16)
      val read = FileInputStream(file).use { it.read(buffer) }
      if (read <= 0) DetectedSignature.NONE else inspectBytes(buffer, read)
    } catch (_: Throwable) {
      DetectedSignature.NONE
    }
  }

  fun inspectBytes(header: ByteArray, length: Int = header.size): DetectedSignature {
    if (length <= 0) return DetectedSignature.NONE

    if (length >= sqliteHeader.size && header.sliceArray(0 until sqliteHeader.size).contentEquals(sqliteHeader)) {
      return DetectedSignature.SQLITE_DB
    }
    if (length >= 4 && header[0] == 0x25.toByte() && header[1] == 0x50.toByte() && header[2] == 0x44.toByte() && header[3] == 0x46.toByte()) {
      return DetectedSignature.PDF_DOC // %PDF
    }
    if (length >= 4 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() &&
      ((header[2] == 0x03.toByte() && header[3] == 0x04.toByte()) || (header[2] == 0x05.toByte() && header[3] == 0x06.toByte()))
    ) {
      return DetectedSignature.APK_OR_ZIP // PK..
    }
    if (length >= 4 && header[0] == 0x52.toByte() && header[1] == 0x61.toByte() && header[2] == 0x72.toByte() && header[3] == 0x21.toByte()) {
      return DetectedSignature.RAR_ARCHIVE // Rar!
    }
    if (length >= 2 && header[0] == 0x1F.toByte() && header[1] == 0x8B.toByte()) {
      return DetectedSignature.GZIP_ARCHIVE
    }
    if (length >= 3 && header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()) {
      return DetectedSignature.JPEG_IMAGE
    }
    if (length >= 8 &&
      header[0] == 0x89.toByte() && header[1] == 0x50.toByte() && header[2] == 0x4E.toByte() && header[3] == 0x47.toByte() &&
      header[4] == 0x0D.toByte() && header[5] == 0x0A.toByte() && header[6] == 0x1A.toByte() && header[7] == 0x0A.toByte()
    ) {
      return DetectedSignature.PNG_IMAGE
    }
    if (length >= 6) {
      val s6 = String(header, 0, 6, Charsets.US_ASCII)
      if (s6 == "GIF87a" || s6 == "GIF89a") return DetectedSignature.GIF_IMAGE
    }
    if (length >= 12) {
      val riff = String(header, 0, 4, Charsets.US_ASCII)
      val webp = String(header, 8, 4, Charsets.US_ASCII)
      if (riff == "RIFF" && webp == "WEBP") return DetectedSignature.WEBP_IMAGE
      val ftyp = String(header, 4, 4, Charsets.US_ASCII)
      if (ftyp == "ftyp") return DetectedSignature.MP4_MEDIA
    }
    if (length >= 4 &&
      ((header[0] == 0x7F.toByte() && header[1] == 0x45.toByte() && header[2] == 0x4C.toByte() && header[3] == 0x46.toByte()) ||
        (header[0] == 0x64.toByte() && header[1] == 0x65.toByte() && header[2] == 0x78.toByte() && header[3] == 0x0A.toByte()))
    ) {
      return DetectedSignature.ELF_OR_DEX
    }
    return DetectedSignature.UNKNOWN
  }
}
