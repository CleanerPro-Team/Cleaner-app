package com.nishant.cleanerpro.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.nishant.cleanerpro.data.local.CleanerRepository
import com.nishant.cleanerpro.data.local.RecycleBinEntity
import com.nishant.cleanerpro.domain.model.FileBrowserEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ArchiveInspectResult(
  val formatLabel: String,
  val entryCount: Int,
  val entriesPreview: List<String>,
  val note: String
)

class FileManagerEngine(
  private val context: Context,
  private val repository: CleanerRepository
) {
  private val recycleDir: File
    get() = File(context.filesDir, "recycle_bin").apply { mkdirs() }

  fun defaultInternalRoot(): String {
    @Suppress("DEPRECATION")
    return Environment.getExternalStorageDirectory().absolutePath
  }

  suspend fun listDirectory(path: String): Pair<List<FileBrowserEntry>, String?> =
    withContext(Dispatchers.IO) {
      val dir = File(path)
      val lower = dir.absolutePath.lowercase(Locale.ROOT)
      if (lower.endsWith("/android/data") || lower.endsWith("/android/obb")) {
        return@withContext emptyList<FileBrowserEntry>() to
          "Android 11–16 protects Android/data and Android/obb for other apps' privacy."
      }
      if (!dir.exists()) {
        return@withContext emptyList<FileBrowserEntry>() to "Folder does not exist."
      }
      if (!dir.canRead()) {
        return@withContext emptyList<FileBrowserEntry>() to
          "Read access denied. Enable Deep Storage Access in Settings."
      }
      val raw = runCatching { dir.listFiles() }.getOrNull()
        ?: return@withContext emptyList<FileBrowserEntry>() to "Could not read folder contents."

      val entries = raw.map { f ->
        val ext = f.extension.lowercase(Locale.ROOT)
        val mime = if (f.isDirectory) null else MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        val children = if (f.isDirectory && f.canRead()) runCatching { f.list()?.size }.getOrNull() else null
        FileBrowserEntry(
          key = f.absolutePath,
          name = f.name,
          fullPathOrUri = f.absolutePath,
          contentUri = null,
          isDirectory = f.isDirectory,
          sizeBytes = if (f.isFile) f.length().coerceAtLeast(0L) else 0L,
          modifiedAtMillis = f.lastModified(),
          mimeType = mime,
          childCount = children,
          isSafEntry = false,
          isWritable = f.canWrite()
        )
      }.sortedWith(
        compareByDescending<FileBrowserEntry> { it.isDirectory }
          .thenBy { it.name.lowercase(Locale.ROOT) }
      )
      entries to null
    }

  suspend fun listSafTreeRoot(treeUriStr: String): Pair<List<FileBrowserEntry>, String?> =
    withContext(Dispatchers.IO) {
      val treeUri = Uri.parse(treeUriStr)
      val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        ?: return@withContext emptyList<FileBrowserEntry>() to "Folder access expired."
      val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
      val projection = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
        DocumentsContract.Document.COLUMN_SIZE,
        DocumentsContract.Document.COLUMN_LAST_MODIFIED
      )
      val out = mutableListOf<FileBrowserEntry>()
      runCatching {
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
          val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
          val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
          val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
          val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
          val modIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
          while (c.moveToNext()) {
            val childId = if (idIdx >= 0) c.getString(idIdx) else continue
            val name = if (nameIdx >= 0) c.getString(nameIdx) ?: "Item" else "Item"
            val mime = if (mimeIdx >= 0) c.getString(mimeIdx) else null
            val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
            val size = if (sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx) else 0L
            val mod = if (modIdx >= 0 && !c.isNull(modIdx)) c.getLong(modIdx) else 0L
            val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId).toString()
            out.add(
              FileBrowserEntry(
                key = childUri,
                name = name,
                fullPathOrUri = childUri,
                contentUri = childUri,
                isDirectory = isDir,
                sizeBytes = size,
                modifiedAtMillis = mod,
                mimeType = mime,
                childCount = null,
                isSafEntry = true,
                isWritable = true
              )
            )
          }
        }
      }.onFailure {
        return@withContext emptyList<FileBrowserEntry>() to "Could not read selected folder."
      }
      out.sortedWith(
        compareByDescending<FileBrowserEntry> { it.isDirectory }
          .thenBy { it.name.lowercase(Locale.ROOT) }
      ) to null
    }

  suspend fun createFolder(parentPath: String, folderName: String): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        val clean = sanitizeFileName(folderName)
        require(clean.isNotBlank()) { "Folder name cannot be empty." }
        val target = File(parentPath, clean)
        require(!target.exists()) { "A file or folder with that name already exists." }
        check(target.mkdirs()) { "Could not create folder (check storage permissions)." }
        target
      }
    }

  suspend fun renameEntry(entry: FileBrowserEntry, newName: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val clean = sanitizeFileName(newName)
        require(clean.isNotBlank()) { "Name cannot be empty." }
        if (entry.isSafEntry && entry.contentUri != null) {
          val renamed = DocumentsContract.renameDocument(
            context.contentResolver,
            Uri.parse(entry.contentUri),
            clean
          )
          check(renamed != null) { "Folder provider refused rename." }
        } else {
          val src = File(entry.fullPathOrUri)
          val dst = File(src.parentFile, clean)
          require(!dst.exists()) { "Target name already exists." }
          check(src.renameTo(dst)) { "Rename failed (permission or volume lock)." }
        }
      }
    }

  suspend fun batchRename(entries: List<FileBrowserEntry>, prefix: String): Result<Int> =
    withContext(Dispatchers.IO) {
      runCatching {
        val cleanPrefix = sanitizeFileName(prefix).ifBlank { "File" }
        var renamedCount = 0
        entries.filter { !it.isDirectory && !it.isSafEntry }.forEachIndexed { idx, entry ->
          val src = File(entry.fullPathOrUri)
          val ext = src.extension
          val numbered = "${cleanPrefix}_${idx + 1}" + if (ext.isNotBlank()) ".$ext" else ""
          val dst = File(src.parentFile, numbered)
          if (!dst.exists() && src.renameTo(dst)) {
            renamedCount++
          }
        }
        renamedCount
      }
    }

  suspend fun copyOrMoveFiles(
    entries: List<FileBrowserEntry>,
    targetDirPath: String,
    move: Boolean
  ): Result<Int> = withContext(Dispatchers.IO) {
    runCatching {
      val destDir = File(targetDirPath)
      require(destDir.exists() && destDir.isDirectory && destDir.canWrite()) {
        "Destination folder is not writable."
      }
      var completed = 0
      for (entry in entries) {
        if (entry.isSafEntry) continue
        val src = File(entry.fullPathOrUri)
        if (!src.exists()) continue
        if (src.canonicalPath == destDir.canonicalPath ||
          (src.isDirectory && destDir.canonicalPath.startsWith(src.canonicalPath + File.separator))
        ) {
          continue
        }
        val dest = uniqueTargetFile(destDir, src.name)
        if (move && src.renameTo(dest)) {
          completed++
        } else {
          copyRecursivelyCompat(src, dest)
          if (move) src.deleteRecursively()
          completed++
        }
      }
      completed
    }
  }

  suspend fun moveToRecycleBin(entries: List<FileBrowserEntry>): Result<Int> =
    withContext(Dispatchers.IO) {
      runCatching {
        val now = System.currentTimeMillis()
        val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
        var moved = 0
        for (entry in entries) {
          if (entry.isSafEntry && entry.contentUri != null) {
            if (DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(entry.contentUri))) {
              moved++
            }
            continue
          }
          val src = File(entry.fullPathOrUri)
          if (!src.exists()) continue
          if (src.isDirectory) {
            if (src.listFiles()?.isEmpty() == true && src.delete()) {
              moved++
            }
            continue
          }
          val trashName = "${UUID.randomUUID()}_${sanitizeFileName(src.name)}"
          val trashFile = File(recycleDir, trashName)
          val copied = runCatching {
            src.inputStream().use { input ->
              trashFile.outputStream().use { output -> input.copyTo(output) }
            }
            trashFile.length() == src.length()
          }.getOrDefault(false)

          if (copied && src.delete()) {
            repository.insertRecycleBinEntry(
              RecycleBinEntity(
                originalName = src.name,
                originalPath = src.absolutePath,
                trashFilePath = trashFile.absolutePath,
                sizeBytes = trashFile.length(),
                deletedAtMillis = now,
                expiresAtMillis = now + thirtyDaysMs,
                mimeType = entry.mimeType
              )
            )
            moved++
          } else {
            trashFile.delete()
          }
        }
        moved
      }
    }

  suspend fun restoreFromRecycleBin(item: RecycleBinEntity): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val trashFile = File(item.trashFilePath)
        require(trashFile.exists()) { "Trash copy no longer exists on disk." }
        val target = File(item.originalPath)
        target.parentFile?.mkdirs()
        val finalTarget = if (target.exists()) {
          uniqueTargetFile(target.parentFile ?: File(defaultInternalRoot()), target.name)
        } else {
          target
        }
        trashFile.inputStream().use { input ->
          finalTarget.outputStream().use { output -> input.copyTo(output) }
        }
        check(finalTarget.exists() && finalTarget.length() == trashFile.length()) {
          "Could not verify restored file."
        }
        trashFile.delete()
        repository.deleteRecycleBinById(item.id)
        finalTarget.absolutePath
      }
    }

  suspend fun permanentlyDeleteFromRecycleBin(item: RecycleBinEntity) =
    withContext(Dispatchers.IO) {
      runCatching { File(item.trashFilePath).delete() }
      repository.deleteRecycleBinById(item.id)
    }

  suspend fun deletePermanently(entries: List<FileBrowserEntry>): Result<Int> =
    withContext(Dispatchers.IO) {
      runCatching {
        var count = 0
        for (entry in entries) {
          val deleted = if (entry.isSafEntry && entry.contentUri != null) {
            runCatching {
              DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(entry.contentUri))
            }.getOrDefault(false)
          } else {
            val file = File(entry.fullPathOrUri)
            if (file.isDirectory) file.deleteRecursively() else file.delete()
          }
          if (deleted) count++
        }
        if (count == 0 && entries.isNotEmpty()) {
          error("Could not permanently delete selected items (read-only or protected)")
        }
        count
      }
    }

  suspend fun emptyRecycleBin(): Int = withContext(Dispatchers.IO) {
    val all = repository.getRecycleBinSnapshot()
    var count = 0
    for (item in all) {
      runCatching { File(item.trashFilePath).delete() }
      repository.deleteRecycleBinById(item.id)
      count++
    }
    count
  }

  suspend fun inspectArchive(entry: FileBrowserEntry): ArchiveInspectResult =
    withContext(Dispatchers.IO) {
      val file = File(entry.fullPathOrUri)
      val lower = entry.name.lowercase(Locale.ROOT)
      if (lower.endsWith(".zip") && file.exists() && file.canRead()) {
        return@withContext runCatching {
          ZipFile(file).use { zf ->
            val names = mutableListOf<String>()
            var total = 0
            val enumEntries = zf.entries()
            while (enumEntries.hasMoreElements()) {
              val ze = enumEntries.nextElement()
              total++
              if (names.size < 25) names.add("${ze.name} (${FormatUtils.formatBytes(ze.size.coerceAtLeast(0L))})")
            }
            ArchiveInspectResult(
              formatLabel = "ZIP Archive",
              entryCount = total,
              entriesPreview = names,
              note = "Ready to extract directly inside this folder."
            )
          }
        }.getOrElse {
          ArchiveInspectResult("ZIP Archive", 0, emptyList(), "Archive appears encrypted or corrupted.")
        }
      }

      if (lower.endsWith(".rar") && file.exists() && file.canRead()) {
        val header = ByteArray(8)
        val read = runCatching { FileInputStream(file).use { it.read(header) } }.getOrDefault(0)
        val isRar5 = read >= 8 && header[0] == 0x52.toByte() && header[1] == 0x61.toByte() &&
          header[2] == 0x72.toByte() && header[6] == 0x01.toByte()
        val isRar4 = read >= 7 && header[0] == 0x52.toByte() && header[1] == 0x61.toByte() &&
          header[2] == 0x72.toByte()
        val fmt = when {
          isRar5 -> "RAR5 Archive"
          isRar4 -> "RAR4 Archive"
          else -> "RAR Archive"
        }
        return@withContext ArchiveInspectResult(
          formatLabel = fmt,
          entryCount = 0,
          entriesPreview = emptyList(),
          note = "$fmt verified (${FormatUtils.formatBytes(file.length())}). Tap Open External to unpack RAR using an installed archive handler."
        )
      }

      ArchiveInspectResult("Archive", 0, emptyList(), "Unsupported archive format.")
    }

  suspend fun extractZipArchive(zipPath: String, destinationDirPath: String): Result<Int> =
    withContext(Dispatchers.IO) {
      runCatching {
        val zipFile = File(zipPath)
        val destDir = File(destinationDirPath, zipFile.nameWithoutExtension).apply { mkdirs() }
        val canonicalBase = destDir.canonicalFile
        val canonicalPrefix = canonicalBase.path + File.separator
        var extracted = 0

        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
          var entry: ZipEntry? = zis.nextEntry
          while (entry != null) {
            val outFile = File(canonicalBase, entry.name).canonicalFile
            // Strict Zip-Slip confinement check
            if (!outFile.path.startsWith(canonicalPrefix) && outFile.path != canonicalBase.path) {
              throw SecurityException("Blocked unsafe zip entry path: ${entry.name}")
            }
            if (entry.isDirectory) {
              outFile.mkdirs()
            } else {
              outFile.parentFile?.mkdirs()
              BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
                zis.copyTo(bos)
              }
              extracted++
            }
            zis.closeEntry()
            entry = zis.nextEntry
          }
        }
        extracted
      }
    }

  suspend fun compressEntriesToZip(entries: List<FileBrowserEntry>, outputZipPath: String): Result<File> =
    withContext(Dispatchers.IO) {
      runCatching {
        val outZip = File(outputZipPath)
        ZipOutputStream(BufferedOutputStream(FileOutputStream(outZip))).use { zos ->
          for (entry in entries) {
            if (entry.isSafEntry) continue
            val src = File(entry.fullPathOrUri)
            if (src.exists()) {
              addFileOrDirToZip(zos, src, src.name)
            }
          }
        }
        outZip
      }
    }

  fun buildShareIntent(entry: FileBrowserEntry): Intent? {
    return runCatching {
      val uri = if (!entry.contentUri.isNullOrBlank()) {
        Uri.parse(entry.contentUri)
      } else {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(entry.fullPathOrUri))
      }
      Intent(Intent.ACTION_SEND).apply {
        type = entry.mimeType ?: "*/*"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    }.getOrNull()
  }

  fun buildShareMultipleIntent(entries: List<FileBrowserEntry>): Intent? {
    val fileEntries = entries.filter { !it.isDirectory }
    if (fileEntries.isEmpty()) return null
    if (fileEntries.size == 1) return buildShareIntent(fileEntries.first())
    return runCatching {
      val uris = ArrayList<Uri>(fileEntries.size)
      for (entry in fileEntries) {
        val uri = if (!entry.contentUri.isNullOrBlank()) {
          Uri.parse(entry.contentUri)
        } else {
          FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(entry.fullPathOrUri))
        }
        uris.add(uri)
      }
      Intent(Intent.ACTION_SEND_MULTIPLE).apply {
        type = "*/*"
        putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    }.getOrNull()
  }

  fun buildOpenIntent(entry: FileBrowserEntry): Intent? {
    return runCatching {
      val uri = if (!entry.contentUri.isNullOrBlank()) {
        Uri.parse(entry.contentUri)
      } else {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(entry.fullPathOrUri))
      }
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, entry.mimeType ?: "*/*")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    }.getOrNull()
  }

  private fun addFileOrDirToZip(zos: ZipOutputStream, file: File, entryName: String) {
    if (file.isDirectory) {
      val children = file.listFiles().orEmpty()
      if (children.isEmpty()) {
        zos.putNextEntry(ZipEntry("$entryName/"))
        zos.closeEntry()
      } else {
        for (child in children) {
          addFileOrDirToZip(zos, child, "$entryName/${child.name}")
        }
      }
    } else if (file.canRead()) {
      zos.putNextEntry(ZipEntry(entryName))
      FileInputStream(file).use { it.copyTo(zos) }
      zos.closeEntry()
    }
  }

  private fun copyRecursivelyCompat(src: File, dst: File) {
    if (src.isDirectory) {
      dst.mkdirs()
      src.listFiles().orEmpty().forEach { child ->
        copyRecursivelyCompat(child, File(dst, child.name))
      }
    } else {
      dst.parentFile?.mkdirs()
      FileInputStream(src).use { input ->
        FileOutputStream(dst).use { output -> input.copyTo(output) }
      }
    }
  }

  private fun uniqueTargetFile(dir: File, name: String): File {
    var candidate = File(dir, name)
    if (!candidate.exists()) return candidate
    val base = name.substringBeforeLast('.', name)
    val ext = name.substringAfterLast('.', "")
    var index = 1
    while (candidate.exists()) {
      val nextName = if (ext.isNotEmpty() && base != name) "${base}_$index.$ext" else "${name}_$index"
      candidate = File(dir, nextName)
      index++
    }
    return candidate
  }

  private fun sanitizeFileName(raw: String): String =
    raw.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
}
