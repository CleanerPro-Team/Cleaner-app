package com.nishant.cleanerpro.engine

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.nishant.cleanerpro.data.local.CleanerSettings
import com.nishant.cleanerpro.domain.model.AccessSource
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.domain.model.PermissionSnapshot
import com.nishant.cleanerpro.domain.model.RiskClassification
import com.nishant.cleanerpro.domain.model.ScanProgress
import com.nishant.cleanerpro.domain.model.StorageVolumeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.coroutines.coroutineContext

data class StorageScanOutput(
  val items: List<IndexedFileItem>,
  val coverageSummary: String,
  val wasCancelled: Boolean,
  val restrictedDirsSkipped: Int = 0
)

class StorageScannerEngine(
  private val context: Context
) {

  suspend fun runDeepScan(
    volumes: List<StorageVolumeInfo>,
    permissions: PermissionSnapshot,
    settings: CleanerSettings,
    onProgress: (ScanProgress) -> Unit
  ): StorageScanOutput = withContext(Dispatchers.IO) {
    val indexed = ArrayList<IndexedFileItem>(2048)
    val seenKeys = HashSet<String>(4096)
    var totalBytes = 0L
    var clutterBytes = 0L
    var restrictedDirsSkipped = 0
    val coverageParts = mutableListOf<String>()

    var lastProgressAtMs = 0L

    fun recordItem(item: IndexedFileItem, dedupeKey: String) {
      if (seenKeys.add(dedupeKey)) {
        indexed.add(item)
        if (!item.isDirectory) {
          totalBytes += item.sizeBytes
          if (item.riskClassification != RiskClassification.PROTECTED) {
            clutterBytes += item.sizeBytes
          }
        }
      }
    }

    fun emitThrottledProgress(progressPercent: Int, phase: String, location: String) {
      val now = SystemClock.uptimeMillis()
      if (now - lastProgressAtMs >= 85L) {
        lastProgressAtMs = now
        onProgress(
          ScanProgress(
            isScanning = true,
            progressPercent = progressPercent,
            phase = phase,
            currentLocation = location,
            scannedCount = indexed.size,
            indexedBytes = totalBytes,
            clutterBytesFound = clutterBytes
          )
        )
      }
    }

    try {
      // Phase 1: Shared-storage deep filesystem first when All Files or Legacy Storage is granted.
      // Respects Android 11-16 protected Android/data and Android/obb without bypassing OS boundaries.
      if (permissions.isAllFilesAccessGranted || permissions.isLegacyStorageGranted) {
        val roots = discoverReadableRoots(volumes)
        onProgress(
          ScanProgress(
            isScanning = true,
            progressPercent = 10,
            phase = "Deep scanning internal & SD storage…",
            currentLocation = "Shared storage & caches",
            scannedCount = indexed.size,
            indexedBytes = totalBytes,
            clutterBytesFound = clutterBytes
          )
        )
        for (root in roots) {
          coroutineContext.ensureActive()
          val res = scanDirectoryIterative(
            rootDir = root,
            settings = settings,
            seenKeys = seenKeys
          ) { item, dedupeKey ->
            recordItem(item, dedupeKey)
            emitThrottledProgress(
              progressPercent = (12 + (indexed.size / 120).coerceAtMost(36)),
              phase = "Deep scanning internal & SD storage…",
              location = item.parentPath.substringAfterLast('/', item.parentPath)
            )
          }
          restrictedDirsSkipped += res.second
        }
        coverageParts.add("Shared storage (${roots.size} volume(s))")
      }

      // Phase 2: Explicit MediaStore collections (Images, Video, Audio, Downloads, Files)
      onProgress(
        ScanProgress(
          isScanning = true,
          progressPercent = 50,
          phase = "Indexing photos, videos, audio & downloads…",
          currentLocation = "MediaStore",
          scannedCount = indexed.size,
          indexedBytes = totalBytes,
          clutterBytesFound = clutterBytes
        )
      )

      val mediaCollections = buildMediaCollections()
      var mediaCount = 0
      for ((label, collectionUri) in mediaCollections) {
        coroutineContext.ensureActive()
        mediaCount += scanMediaCollectionPaginated(collectionUri, settings, seenKeys) { item, dedupeKey ->
          recordItem(item, dedupeKey)
          emitThrottledProgress(
            progressPercent = (52 + (indexed.size / 200).coerceAtMost(24)),
            phase = "Checking $label…",
            location = item.parentPath.substringAfterLast('/', item.parentPath)
          )
        }
      }
      if (mediaCount > 0) {
        coverageParts.add("MediaStore ($mediaCount entries)")
      }

      // Phase 3: Persisted SAF Document Trees (e.g., SD card or user-picked folders)
      if (permissions.grantedSafTrees.isNotEmpty()) {
        for (grant in permissions.grantedSafTrees) {
          coroutineContext.ensureActive()
          onProgress(
            ScanProgress(
              isScanning = true,
              progressPercent = 78,
              phase = "Scanning selected folders…",
              currentLocation = grant.displayName,
              scannedCount = indexed.size,
              indexedBytes = totalBytes,
              clutterBytesFound = clutterBytes
            )
          )
          scanSafTree(
            treeUri = Uri.parse(grant.treeUri),
            rootName = grant.displayName,
            settings = settings,
            seenKeys = seenKeys
          ) { item, dedupeKey ->
            recordItem(item, dedupeKey)
            emitThrottledProgress(
              progressPercent = 82,
              phase = "Scanning selected folders…",
              location = item.parentPath
            )
          }
        }
        coverageParts.add("${permissions.grantedSafTrees.size} SAF folder(s)")
      }

      if (restrictedDirsSkipped > 0) {
        coverageParts.add("$restrictedDirsSkipped protected OS dir(s) skipped")
      }
      if (!permissions.isAllFilesAccessGranted && !permissions.isLegacyStorageGranted) {
        coverageParts.add("Enable Deep Storage Access in Settings for full non-media & hidden cache scan")
      }

      val coverageSummary = if (coverageParts.isEmpty()) {
        "Limited scan — grant Deep Storage Access or Media permissions"
      } else {
        coverageParts.joinToString(" • ")
      }

      StorageScanOutput(
        items = indexed,
        coverageSummary = coverageSummary,
        wasCancelled = false,
        restrictedDirsSkipped = restrictedDirsSkipped
      )
    } catch (ce: kotlinx.coroutines.CancellationException) {
      throw ce
    } catch (e: Exception) {
      onProgress(
        ScanProgress(
          isScanning = false,
          phase = "Interrupted",
          scannedCount = indexed.size,
          indexedBytes = totalBytes,
          clutterBytesFound = clutterBytes,
          errorMessage = e.message ?: "Scan could not complete"
        )
      )
      StorageScanOutput(
        items = indexed,
        coverageSummary = coverageParts.joinToString(" • "),
        wasCancelled = true,
        restrictedDirsSkipped = restrictedDirsSkipped
      )
    }
  }

  private fun buildMediaCollections(): List<Pair<String, Uri>> {
    val list = mutableListOf<Pair<String, Uri>>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      list.add("Images" to MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL))
      list.add("Videos" to MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL))
      list.add("Audio" to MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL))
      list.add("Downloads" to MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL))
      list.add("Files" to MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL))
    } else {
      list.add("Images" to MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
      list.add("Videos" to MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
      list.add("Audio" to MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
      list.add("Files" to MediaStore.Files.getContentUri("external"))
    }
    return list
  }

  private suspend fun scanMediaCollectionPaginated(
    collection: Uri,
    settings: CleanerSettings,
    seenKeys: Set<String>,
    onItem: (IndexedFileItem, String) -> Unit
  ): Int {
    val resolver = context.contentResolver

    @Suppress("DEPRECATION")
    val dataColumn = MediaStore.MediaColumns.DATA
    val relativePathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      MediaStore.MediaColumns.RELATIVE_PATH
    } else {
      null
    }

    val projection = buildList {
      add(MediaStore.MediaColumns._ID)
      add(MediaStore.MediaColumns.DISPLAY_NAME)
      add(MediaStore.MediaColumns.SIZE)
      add(MediaStore.MediaColumns.DATE_MODIFIED)
      add(MediaStore.MediaColumns.MIME_TYPE)
      add(dataColumn)
      if (relativePathColumn != null) add(relativePathColumn)
    }.toTypedArray()

    val pageSize = 400
    var offset = 0
    var totalFound = 0

    while (true) {
      coroutineContext.ensureActive()
      val cursor = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          val args = Bundle().apply {
            putInt(ContentResolver.QUERY_ARG_LIMIT, pageSize)
            putInt(ContentResolver.QUERY_ARG_OFFSET, offset)
            putStringArray(
              ContentResolver.QUERY_ARG_SORT_COLUMNS,
              arrayOf(MediaStore.MediaColumns._ID)
            )
            putInt(
              ContentResolver.QUERY_ARG_SORT_DIRECTION,
              ContentResolver.QUERY_SORT_DIRECTION_ASCENDING
            )
          }
          resolver.query(collection, projection, args, null)
        } else {
          resolver.query(
            collection,
            projection,
            null,
            null,
            "${MediaStore.MediaColumns._ID} ASC LIMIT $pageSize OFFSET $offset"
          )
        }
      } catch (_: SecurityException) {
        null
      } catch (_: Exception) {
        null
      } ?: break

      var batchCount = 0
      cursor.use { c ->
        val idIdx = c.getColumnIndex(MediaStore.MediaColumns._ID)
        val nameIdx = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
        val sizeIdx = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
        val modIdx = c.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
        val mimeIdx = c.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
        val dataIdx = c.getColumnIndex(dataColumn)
        val relIdx = relativePathColumn?.let { c.getColumnIndex(it) } ?: -1

        while (c.moveToNext()) {
          coroutineContext.ensureActive()
          batchCount++
          if (idIdx < 0) continue

          val id = c.getLong(idIdx)
          val rawPath = if (dataIdx >= 0) c.getString(dataIdx) else null
          val relPath = if (relIdx >= 0) c.getString(relIdx) else null
          val fileObj = rawPath?.let { File(it) }

          if (fileObj != null && fileObj.isDirectory) continue

          val name = (if (nameIdx >= 0) c.getString(nameIdx) else null)
            ?: fileObj?.name
            ?: "item_$id"
          val size = if (sizeIdx >= 0) c.getLong(sizeIdx).coerceAtLeast(0L) else (fileObj?.length() ?: 0L)
          val modifiedSec = if (modIdx >= 0) c.getLong(modIdx) else 0L
          val modifiedMillis = if (modifiedSec > 0L) modifiedSec * 1000L else (fileObj?.lastModified() ?: 0L)
          val mime = if (mimeIdx >= 0) c.getString(mimeIdx) else null

          val parentPath = fileObj?.parent
            ?: relPath?.trimEnd('/')
            ?: "Shared Storage"
          val fullPath = rawPath ?: "$parentPath/$name"
          val ext = name.substringAfterLast('.', "")
          val uri = ContentUris.withAppendedId(collection, id).toString()

          val dedupeKey = normalizeDedupeKey(rawPath ?: uri)
          if (seenKeys.contains(dedupeKey)) continue

          val decision = JunkClassifier.classify(
            name = name,
            extension = ext,
            parentPath = parentPath,
            sizeBytes = size,
            modifiedAtMillis = modifiedMillis,
            mimeType = mime,
            isDirectory = false,
            largeFileThresholdBytes = settings.largeFileThresholdBytes,
            oldDownloadThresholdDays = settings.oldDownloadThresholdDays,
            screenshotAgeDays = settings.screenshotAgeDays
          )

          val item = IndexedFileItem(
            uniqueKey = "ms:$id",
            name = name,
            extension = ext,
            sizeBytes = size,
            parentPath = parentPath,
            fullPathOrUri = fullPath,
            contentUri = uri,
            modifiedAtMillis = modifiedMillis,
            mimeType = mime,
            category = decision.category,
            accessSource = AccessSource.MEDIA_STORE,
            isDirectory = false,
            riskClassification = decision.risk,
            riskReason = decision.reason,
            cleanupScore = decision.cleanupScore,
            confidencePercent = decision.confidencePercent,
            confidenceLabel = decision.confidenceLabel,
            detectionSource = decision.detectionSource
          )
          onItem(item, dedupeKey)
          totalFound++
        }
      }

      if (batchCount < pageSize) break
      offset += pageSize
    }
    return totalFound
  }

  private suspend fun scanSafTree(
    treeUri: Uri,
    rootName: String,
    settings: CleanerSettings,
    seenKeys: Set<String>,
    onItem: (IndexedFileItem, String) -> Unit
  ): Int {
    val resolver = context.contentResolver
    val rootDocId = try {
      DocumentsContract.getTreeDocumentId(treeUri)
    } catch (_: Exception) {
      return 0
    }

    val queue = ArrayDeque<Pair<String, String>>()
    queue.add(rootDocId to rootName)
    var count = 0

    val projection = arrayOf(
      DocumentsContract.Document.COLUMN_DOCUMENT_ID,
      DocumentsContract.Document.COLUMN_DISPLAY_NAME,
      DocumentsContract.Document.COLUMN_MIME_TYPE,
      DocumentsContract.Document.COLUMN_SIZE,
      DocumentsContract.Document.COLUMN_LAST_MODIFIED
    )

    while (queue.isNotEmpty()) {
      coroutineContext.ensureActive()
      val (docId, currentPath) = queue.removeFirst()
      val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)

      val cursor = try {
        resolver.query(childrenUri, projection, null, null, null)
      } catch (_: Exception) {
        null
      } ?: continue

      var childrenCount = 0
      cursor.use { c ->
        val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
        val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
        val modIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

        while (c.moveToNext()) {
          coroutineContext.ensureActive()
          childrenCount++
          if (idIdx < 0) continue

          val childId = c.getString(idIdx) ?: continue
          val name = (if (nameIdx >= 0) c.getString(nameIdx) else null) ?: "unknown"
          val mime = if (mimeIdx >= 0) c.getString(mimeIdx) else null
          val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
          val size = if (sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx).coerceAtLeast(0L) else 0L
          val modMillis = if (modIdx >= 0 && !c.isNull(modIdx)) c.getLong(modIdx) else 0L
          val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId).toString()

          if (isDir) {
            queue.addLast(childId to "$currentPath/$name")
          } else {
            val ext = name.substringAfterLast('.', "")
            val dedupeKey = normalizeDedupeKey(childUri)
            if (seenKeys.contains(dedupeKey)) continue

            val decision = JunkClassifier.classify(
              name = name,
              extension = ext,
              parentPath = currentPath,
              sizeBytes = size,
              modifiedAtMillis = modMillis,
              mimeType = mime,
              isDirectory = false,
              largeFileThresholdBytes = settings.largeFileThresholdBytes,
              oldDownloadThresholdDays = settings.oldDownloadThresholdDays,
              screenshotAgeDays = settings.screenshotAgeDays
            )
            onItem(
              IndexedFileItem(
                uniqueKey = "saf:$childId",
                name = name,
                extension = ext,
                sizeBytes = size,
                parentPath = currentPath,
                fullPathOrUri = "$currentPath/$name",
                contentUri = childUri,
                modifiedAtMillis = modMillis,
                mimeType = mime,
                category = decision.category,
                accessSource = AccessSource.SAF_TREE,
                isDirectory = false,
                riskClassification = decision.risk,
                riskReason = decision.reason,
                cleanupScore = decision.cleanupScore,
                confidencePercent = decision.confidencePercent,
                confidenceLabel = decision.confidenceLabel,
                detectionSource = decision.detectionSource
              ),
              dedupeKey
            )
            count++
          }
        }
      }

      if (settings.includeEmptyDirs && childrenCount == 0 && docId != rootDocId) {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString()
        val dedupeKey = normalizeDedupeKey(docUri)
        if (!seenKeys.contains(dedupeKey)) {
          val dirName = currentPath.substringAfterLast('/')
          val parent = currentPath.substringBeforeLast('/', rootName)
          val decision = JunkClassifier.classify(
            name = dirName,
            extension = "",
            parentPath = parent,
            sizeBytes = 0L,
            modifiedAtMillis = 0L,
            mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
            isDirectory = true,
            largeFileThresholdBytes = settings.largeFileThresholdBytes,
            oldDownloadThresholdDays = settings.oldDownloadThresholdDays,
            screenshotAgeDays = settings.screenshotAgeDays
          )
          onItem(
            IndexedFileItem(
              uniqueKey = "safdir:$docId",
              name = dirName,
              extension = "",
              sizeBytes = 0L,
              parentPath = parent,
              fullPathOrUri = currentPath,
              contentUri = docUri,
              modifiedAtMillis = 0L,
              mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
              category = decision.category,
              accessSource = AccessSource.SAF_TREE,
              isDirectory = true,
              riskClassification = decision.risk,
              riskReason = decision.reason,
              cleanupScore = decision.cleanupScore,
              confidencePercent = decision.confidencePercent,
              confidenceLabel = decision.confidenceLabel,
              detectionSource = decision.detectionSource
            ),
            dedupeKey
          )
          count++
        }
      }
    }

    return count
  }

  private suspend fun scanDirectoryIterative(
    rootDir: File,
    settings: CleanerSettings,
    seenKeys: Set<String>,
    onItem: (IndexedFileItem, String) -> Unit
  ): Pair<Int, Int> {
    if (!rootDir.exists() || !rootDir.canRead()) return 0 to 1
    val queue = ArrayDeque<File>()
    queue.add(rootDir)
    var count = 0
    var skippedRestricted = 0

    while (queue.isNotEmpty()) {
      coroutineContext.ensureActive()
      val dir = queue.removeFirst()
      val dirPathLower = dir.absolutePath.lowercase(Locale.ROOT)
      // Strictly respect Android 11-16 protected Android/data and Android/obb directories
      if (dirPathLower.endsWith("/android/data") || dirPathLower.endsWith("/android/obb")) {
        skippedRestricted++
        continue
      }
      if (!dir.canRead()) {
        skippedRestricted++
        continue
      }

      val children = try {
        dir.listFiles()
      } catch (_: SecurityException) {
        skippedRestricted++
        null
      } ?: continue

      if (children.isEmpty() && settings.includeEmptyDirs && dir != rootDir) {
        val dedupeKey = normalizeDedupeKey(dir.absolutePath)
        if (!seenKeys.contains(dedupeKey)) {
          val decision = JunkClassifier.classify(
            name = dir.name,
            extension = "",
            parentPath = dir.parent ?: rootDir.absolutePath,
            sizeBytes = 0L,
            modifiedAtMillis = dir.lastModified(),
            mimeType = null,
            isDirectory = true,
            largeFileThresholdBytes = settings.largeFileThresholdBytes,
            oldDownloadThresholdDays = settings.oldDownloadThresholdDays,
            screenshotAgeDays = settings.screenshotAgeDays
          )
          onItem(
            IndexedFileItem(
              uniqueKey = "fs:${dir.absolutePath}",
              name = dir.name,
              extension = "",
              sizeBytes = 0L,
              parentPath = dir.parent ?: rootDir.absolutePath,
              fullPathOrUri = dir.absolutePath,
              contentUri = null,
              modifiedAtMillis = dir.lastModified(),
              mimeType = null,
              category = decision.category,
              accessSource = AccessSource.DIRECT_FILESYSTEM,
              isDirectory = true,
              riskClassification = decision.risk,
              riskReason = decision.reason,
              cleanupScore = decision.cleanupScore,
              confidencePercent = decision.confidencePercent,
              confidenceLabel = decision.confidenceLabel,
              detectionSource = decision.detectionSource
            ),
            dedupeKey
          )
          count++
        }
        continue
      }

      for (child in children) {
        coroutineContext.ensureActive()
        if (child.isDirectory) {
          queue.addLast(child)
        } else if (child.isFile) {
          val dedupeKey = normalizeDedupeKey(child.absolutePath)
          if (seenKeys.contains(dedupeKey)) continue

          val ext = child.extension
          val size = child.length().coerceAtLeast(0L)
          val modMillis = child.lastModified()
          val lowerExt = ext.lowercase(Locale.ROOT)
          val shouldSniffHeader = size > 0L && (
            lowerExt.isEmpty() ||
              lowerExt in JunkClassifier.strictAllowlistExtensions ||
              lowerExt == "bak" ||
              lowerExt == "bin" ||
              lowerExt == "dat" ||
              lowerExt == "apk"
            )
          val headerSig = if (shouldSniffHeader) {
            FileSignatureInspector.inspectFileHeader(child)
          } else {
            DetectedSignature.NONE
          }
          val parentStr = child.parent ?: dir.absolutePath
          val decision = JunkClassifier.classify(
            name = child.name,
            extension = ext,
            parentPath = parentStr,
            sizeBytes = size,
            modifiedAtMillis = modMillis,
            mimeType = null,
            isDirectory = false,
            largeFileThresholdBytes = settings.largeFileThresholdBytes,
            oldDownloadThresholdDays = settings.oldDownloadThresholdDays,
            screenshotAgeDays = settings.screenshotAgeDays,
            headerSignature = headerSig
          )
          onItem(
            IndexedFileItem(
              uniqueKey = "fs:${child.absolutePath}",
              name = child.name,
              extension = ext,
              sizeBytes = size,
              parentPath = parentStr,
              fullPathOrUri = child.absolutePath,
              contentUri = null,
              modifiedAtMillis = modMillis,
              mimeType = null,
              category = decision.category,
              accessSource = AccessSource.DIRECT_FILESYSTEM,
              isDirectory = false,
              riskClassification = decision.risk,
              riskReason = decision.reason,
              cleanupScore = decision.cleanupScore,
              confidencePercent = decision.confidencePercent,
              confidenceLabel = decision.confidenceLabel,
              detectionSource = decision.detectionSource
            ),
            dedupeKey
          )
          count++
        }
      }
    }
    return count to skippedRestricted
  }

  private fun discoverReadableRoots(volumes: List<StorageVolumeInfo>): List<File> {
    val roots = LinkedHashSet<File>()
    val seenCanonical = HashSet<String>()
    @Suppress("DEPRECATION")
    val primaryExt = Environment.getExternalStorageDirectory()
    if (primaryExt.exists() && primaryExt.canRead()) {
      val canon = runCatching { primaryExt.canonicalPath }.getOrDefault(primaryExt.absolutePath)
      if (seenCanonical.add(canon)) roots.add(primaryExt)
    }
    for (vol in volumes) {
      val path = vol.path ?: continue
      val f = File(path)
      if (f.exists() && f.canRead()) {
        val canon = runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
        if (seenCanonical.add(canon)) roots.add(f)
      }
    }
    return roots.toList()
  }

  private fun normalizeDedupeKey(pathOrUri: String): String {
    val lower = pathOrUri.trim().lowercase(Locale.ROOT)
    return when {
      lower.startsWith("/sdcard/") -> "/storage/emulated/0/" + lower.removePrefix("/sdcard/")
      lower == "/sdcard" -> "/storage/emulated/0"
      lower.startsWith("/storage/self/primary/") -> "/storage/emulated/0/" + lower.removePrefix("/storage/self/primary/")
      lower == "/storage/self/primary" -> "/storage/emulated/0"
      else -> lower
    }
  }
}
