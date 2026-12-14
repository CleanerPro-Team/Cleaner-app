package com.nishant.cleanerpro.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.ExifInterface
import android.net.Uri
import com.nishant.cleanerpro.domain.model.BlurryPhotoCandidate
import com.nishant.cleanerpro.domain.model.ExifMetadataInfo
import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.SimilarPhotoGroup
import com.nishant.cleanerpro.domain.model.TreemapSegment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlin.math.abs

class StorageIntelligenceEngine(private val context: Context) {

  @OptIn(ExperimentalCoroutinesApi::class)
  private val mediaWorkerDispatcher = Dispatchers.IO.limitedParallelism(2)

  fun buildTreemapSegments(files: List<IndexedFileItem>): List<TreemapSegment> {
    if (files.isEmpty()) return emptyList()
    val nonDir = files.filter { !it.isDirectory && it.sizeBytes > 0L }
    val total = nonDir.sumOf { it.sizeBytes }.coerceAtLeast(1L)

    data class BucketSpec(
      val id: String,
      val label: String,
      val filterKey: String,
      val predicate: (IndexedFileItem) -> Boolean
    )

    val specs = listOf(
      BucketSpec("videos", "Videos & Recordings", "LARGE_FILES") {
        it.category == FileCategory.VIDEOS || it.category == FileCategory.SCREEN_RECORDINGS
      },
      BucketSpec("photos", "Photos & Screenshots", "SCREENSHOTS") {
        it.category == FileCategory.IMAGES || it.category == FileCategory.SCREENSHOTS
      },
      BucketSpec("whatsapp", "WhatsApp Media", "WHATSAPP") {
        it.category == FileCategory.WHATSAPP_MEDIA
      },
      BucketSpec("junk", "Temp & Broken", "TEMP_CACHE") {
        it.category == FileCategory.TEMP_CACHE || it.category == FileCategory.BLANK_CORRUPTED
      },
      BucketSpec("apks", "APK Installers", "APKS") {
        it.category == FileCategory.APK_INSTALLERS
      },
      BucketSpec("downloads", "Downloads & Archives", "OLD_DOWNLOADS") {
        it.category == FileCategory.OLD_DOWNLOADS || it.category == FileCategory.ARCHIVES
      },
      BucketSpec("docs", "Documents", "ALL") {
        it.category == FileCategory.DOCUMENTS
      },
      BucketSpec("audio", "Audio & Other", "ALL") {
        it.category == FileCategory.AUDIO || it.category == FileCategory.OTHER
      }
    )

    return specs.mapNotNull { spec ->
      val matched = nonDir.filter(spec.predicate)
      val bytes = matched.sumOf { it.sizeBytes }
      if (bytes <= 0L) null
      else TreemapSegment(
        id = spec.id,
        label = spec.label,
        bytes = bytes,
        fraction = (bytes.toDouble() / total.toDouble()).toFloat().coerceIn(0.02f, 1f),
        itemCount = matched.size,
        categoryFilterKey = spec.filterKey
      )
    }.sortedByDescending { it.bytes }
  }

  /**
   * Computes 64-bit Perceptual Difference Hashes (dHash) and Laplacian edge-variance
   * sharpness on accessible photos to detect visually similar clusters and blurry shots.
   */
  suspend fun analyzeVisualMedia(
    files: List<IndexedFileItem>
  ): Pair<List<SimilarPhotoGroup>, List<BlurryPhotoCandidate>> = withContext(Dispatchers.IO) {
    val imageCandidates = files
      .asSequence()
      .filter {
        !it.isDirectory &&
          it.sizeBytes > 12_000L &&
          (it.category == FileCategory.IMAGES || it.category == FileCategory.SCREENSHOTS ||
            (it.category == FileCategory.WHATSAPP_MEDIA && it.mimeType?.startsWith("image/") == true))
      }
      .sortedByDescending { it.modifiedAtMillis }
      .take(180)
      .toList()

    val perPhotoResults = coroutineScope {
      imageCandidates.map { item ->
        async(mediaWorkerDispatcher) {
          coroutineContext.ensureActive()
          val bmp = decodeSmallBitmap(item, targetMaxSide = 96) ?: return@async null
          try {
            val dHash = computeDHash64(bmp)
            val blurryCandidate = if (item.category != FileCategory.SCREENSHOTS) {
              val sharpness = computeLaplacianVariance(bmp)
              if (sharpness < 145.0) {
                BlurryPhotoCandidate(
                  item = item,
                  sharpnessScore = sharpness,
                  summary = "Low edge sharpness (${sharpness.toInt()}) — possibly out of focus"
                )
              } else {
                null
              }
            } else {
              null
            }
            (item to dHash) to blurryCandidate
          } finally {
            bmp.recycle()
          }
        }
      }.awaitAll().filterNotNull()
    }

    val hashedItems = perPhotoResults.map { it.first }
    val blurryList = perPhotoResults.mapNotNull { it.second }.toMutableList()

    // Cluster similar photos by Hamming distance <= 7
    val used = BooleanArray(hashedItems.size)
    val similarGroups = mutableListOf<SimilarPhotoGroup>()
    for (i in hashedItems.indices) {
      if (used[i]) continue
      val (anchor, anchorHash) = hashedItems[i]
      val cluster = mutableListOf(anchor)
      var maxDist = 0
      for (j in (i + 1) until hashedItems.size) {
        if (used[j]) continue
        val dist = java.lang.Long.bitCount(anchorHash xor hashedItems[j].second)
        if (dist <= 7) {
          used[j] = true
          cluster.add(hashedItems[j].first)
          if (dist > maxDist) maxDist = dist
        }
      }
      if (cluster.size >= 2) {
        used[i] = true
        val sortedCluster = cluster.sortedByDescending { it.sizeBytes }
        similarGroups.add(
          SimilarPhotoGroup(
            groupId = "sim_${anchor.uniqueKey}",
            items = sortedCluster,
            maxHammingDistance = maxDist
          )
        )
      }
    }

    similarGroups.sortByDescending { it.potentialSavingsBytes }
    blurryList.sortBy { it.sharpnessScore }
    similarGroups to blurryList
  }

  fun readExifMetadata(item: IndexedFileItem): ExifMetadataInfo? {
    return runCatching {
      val exif = openExif(item) ?: return null
      val width = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0).takeIf { it > 0 }
      val height = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0).takeIf { it > 0 }
      val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim()
      val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()
      val camera = listOfNotNull(make, model).distinct().joinToString(" ").ifBlank { null }
      val dateTaken = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
        ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
      val aperture = exif.getAttribute(ExifInterface.TAG_APERTURE_VALUE)
        ?: exif.getAttribute(ExifInterface.TAG_F_NUMBER)
      val exposure = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)
      val iso = exif.getAttribute("PhotographicSensitivity")
        ?: exif.getAttribute("ISOSpeedRatings")
      val focal = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)
      val hasGps = exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE) != null

      if (width == null && camera == null && dateTaken == null && !hasGps) {
        null
      } else {
        ExifMetadataInfo(
          widthPx = width,
          heightPx = height,
          cameraMakeModel = camera,
          dateTaken = dateTaken,
          aperture = aperture?.let { "f/$it" },
          exposureTime = exposure?.let { "${it}s" },
          iso = iso?.let { "ISO $it" },
          focalLength = focal?.let { "${it}mm" },
          hasGpsTag = hasGps
        )
      }
    }.getOrNull()
  }

  fun naturalLanguageFileSearch(files: List<IndexedFileItem>, query: String): List<IndexedFileItem> {
    val q = query.trim().lowercase(Locale.ROOT)
    if (q.isBlank()) return emptyList()

    var minBytes = 0L
    val mbMatch = Regex("(?:over|above|larger than|bigger than|>|>=)?\\s*(\\d+)\\s*mb").find(q)
    if (mbMatch != null) {
      minBytes = (mbMatch.groupValues[1].toLongOrNull() ?: 0L) * 1024L * 1024L
    } else if ("large" in q || "big" in q || "huge" in q) {
      minBytes = 25L * 1024L * 1024L
    }

    val gbMatch = Regex("(\\d+)\\s*gb").find(q)
    if (gbMatch != null) {
      minBytes = (gbMatch.groupValues[1].toLongOrNull() ?: 0L) * 1024L * 1024L * 1024L
    }

    val now = System.currentTimeMillis()
    val minAgeDays = when {
      "old" in q || "last month" in q || "month" in q -> 30
      "week" in q -> 7
      else -> 0
    }

    val wantVideo = "video" in q || "mp4" in q || "movie" in q || "recording" in q
    val wantImage = "photo" in q || "image" in q || "pic" in q || "jpg" in q || "png" in q
    val wantScreenshot = "screenshot" in q
    val wantWhatsApp = "whatsapp" in q
    val wantApk = "apk" in q || "installer" in q
    val wantPdfDoc = "pdf" in q || "doc" in q || "document" in q
    val wantDownload = "download" in q
    val wantTemp = "temp" in q || "junk" in q || "cache" in q || "blank" in q || "empty" in q
    val wantDuplicate = "duplicate" in q || "copy" in q || "copies" in q

    val keywords = q.split(Regex("\\s+")).filter { word ->
      word.length >= 2 && word !in setOf(
        "find", "show", "me", "my", "all", "files", "file", "over", "above", "than",
        "larger", "bigger", "large", "big", "huge", "old", "from", "last", "the", "with", "in"
      ) && !word.endsWith("mb") && !word.endsWith("gb")
    }

    return files.filter { item ->
      if (minBytes > 0L && item.sizeBytes < minBytes) return@filter false
      if (minAgeDays > 0 && FormatUtils.formatRelativeAgeDays(item.modifiedAtMillis, now) < minAgeDays) {
        return@filter false
      }
      if (wantVideo && item.category != FileCategory.VIDEOS && item.category != FileCategory.SCREEN_RECORDINGS && item.category != FileCategory.WHATSAPP_MEDIA) {
        return@filter false
      }
      if (wantImage && item.category != FileCategory.IMAGES && item.category != FileCategory.SCREENSHOTS && item.category != FileCategory.WHATSAPP_MEDIA) {
        return@filter false
      }
      if (wantScreenshot && item.category != FileCategory.SCREENSHOTS) return@filter false
      if (wantWhatsApp && item.category != FileCategory.WHATSAPP_MEDIA && !item.parentPath.lowercase(Locale.ROOT).contains("whatsapp")) {
        return@filter false
      }
      if (wantApk && item.category != FileCategory.APK_INSTALLERS) return@filter false
      if (wantPdfDoc && item.category != FileCategory.DOCUMENTS) return@filter false
      if (wantDownload && !item.parentPath.lowercase(Locale.ROOT).contains("download")) return@filter false
      if (wantTemp && item.category != FileCategory.TEMP_CACHE && item.category != FileCategory.BLANK_CORRUPTED && item.category != FileCategory.EMPTY_DIRS) {
        return@filter false
      }
      if (wantDuplicate && item.sha256Hash.isNullOrBlank()) return@filter false

      if (keywords.isNotEmpty() &&
        !wantVideo && !wantImage && !wantScreenshot && !wantWhatsApp &&
        !wantApk && !wantPdfDoc && !wantDownload && !wantTemp && !wantDuplicate
      ) {
        val hay = "${item.name} ${item.parentPath} ${item.extension}".lowercase(Locale.ROOT)
        keywords.any { it in hay }
      } else {
        true
      }
    }.sortedByDescending { it.sizeBytes }.take(50)
  }

  private fun openExif(item: IndexedFileItem): ExifInterface? {
    val file = File(item.fullPathOrUri)
    if (file.exists() && file.canRead() && file.isFile) {
      return ExifInterface(file.absolutePath)
    }
    val uriStr = item.contentUri ?: return null
    val pfd = context.contentResolver.openFileDescriptor(Uri.parse(uriStr), "r") ?: return null
    return pfd.use { ExifInterface(it.fileDescriptor) }
  }

  private fun decodeSmallBitmap(item: IndexedFileItem, targetMaxSide: Int): Bitmap? {
    return runCatching {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      openBitmapStream(item)?.use { BitmapFactory.decodeStream(it, null, bounds) }
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
      var sample = 1
      val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
      while (maxDim / sample > targetMaxSide * 2) {
        sample *= 2
      }
      val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      openBitmapStream(item)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }.getOrNull()
  }

  private fun openBitmapStream(item: IndexedFileItem) = runCatching {
    val file = File(item.fullPathOrUri)
    if (file.exists() && file.canRead() && file.isFile) file.inputStream()
    else item.contentUri?.let { context.contentResolver.openInputStream(Uri.parse(it)) }
  }.getOrNull()

  companion object {
    fun computeDHash64(bitmap: Bitmap): Long {
      val scaled = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
      val pixels = IntArray(9 * 8)
      scaled.getPixels(pixels, 0, 9, 0, 0, 9, 8)
      if (scaled !== bitmap) scaled.recycle()

      var hash = 0L
      var bit = 0
      for (y in 0 until 8) {
        val rowOffset = y * 9
        for (x in 0 until 8) {
          val left = luma(pixels[rowOffset + x])
          val right = luma(pixels[rowOffset + x + 1])
          if (left > right) {
            hash = hash or (1L shl bit)
          }
          bit++
        }
      }
      return hash
    }

    fun computeLaplacianVariance(bitmap: Bitmap): Double {
      val scaled = Bitmap.createScaledBitmap(bitmap, 64, 64, true)
      val w = scaled.width
      val h = scaled.height
      val pixels = IntArray(w * h)
      scaled.getPixels(pixels, 0, w, 0, 0, w, h)
      if (scaled !== bitmap) scaled.recycle()

      val lum = DoubleArray(w * h)
      for (i in pixels.indices) {
        lum[i] = luma(pixels[i]).toDouble()
      }

      var sum = 0.0
      var sumSq = 0.0
      var count = 0
      for (y in 1 until (h - 1)) {
        val row = y * w
        for (x in 1 until (w - 1)) {
          val idx = row + x
          val lap = (
            lum[idx - w] +
              lum[idx + w] +
              lum[idx - 1] +
              lum[idx + 1] -
              4.0 * lum[idx]
            )
          val v = abs(lap)
          sum += v
          sumSq += v * v
          count++
        }
      }
      if (count == 0) return 0.0
      val mean = sum / count
      return (sumSq / count) - (mean * mean)
    }

    private fun luma(pixel: Int): Int {
      val r = (pixel ushr 16) and 0xFF
      val g = (pixel ushr 8) and 0xFF
      val b = pixel and 0xFF
      return (r * 30 + g * 59 + b * 11) / 100
    }
  }
}
