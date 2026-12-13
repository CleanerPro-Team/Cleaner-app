package com.nishant.cleanerpro.engine

import android.content.Context
import android.net.Uri
import com.nishant.cleanerpro.domain.model.DuplicateGroup
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

class DuplicateAnalyzer(private val context: Context?) {

  suspend fun findDuplicates(
    items: List<IndexedFileItem>,
    onProgress: (hashedCount: Int) -> Unit = {}
  ): List<DuplicateGroup> = withContext(Dispatchers.IO) {
    // Step 1: Group non-empty files by exact byte size
    val sizeGroups = items
      .asSequence()
      .filter { !it.isDirectory && it.sizeBytes > 0L }
      .groupBy { it.sizeBytes }
      .filterValues { it.size >= 2 }

    val hashBuckets = LinkedHashMap<Pair<Long, String>, MutableList<IndexedFileItem>>()
    var hashedCount = 0

    for ((size, candidates) in sizeGroups) {
      coroutineContext.ensureActive()

      // Step 2: Optional fast partial signature for files >= 32 KB before full SHA-256
      val subGroups = if (size >= 32L * 1024L) {
        candidates.groupBy { computePartialSignature(it) ?: "unreadable_${it.uniqueKey}" }
          .filterValues { it.size >= 2 }
      } else {
        mapOf("small" to candidates)
      }

      for ((_, refinedCandidates) in subGroups) {
        for (item in refinedCandidates) {
          coroutineContext.ensureActive()
          val fullHash = item.sha256Hash ?: computeSha256(item)
          if (fullHash != null) {
            hashedCount++
            if (hashedCount % 10 == 0) {
              onProgress(hashedCount)
            }
            val updated = item.copy(sha256Hash = fullHash)
            hashBuckets.getOrPut(size to fullHash) { mutableListOf() }.add(updated)
          }
        }
      }
    }

    onProgress(hashedCount)

    hashBuckets.entries
      .filter { it.value.size >= 2 }
      .map { (key, groupItems) ->
        DuplicateGroup(
          sha256 = key.second,
          fileSizeBytes = key.first,
          items = groupItems.sortedWith(
            compareBy<IndexedFileItem> { it.modifiedAtMillis }.thenBy { it.fullPathOrUri }
          )
        )
      }
      .sortedByDescending { it.wastedBytes }
  }

  private fun computePartialSignature(item: IndexedFileItem): String? {
    return try {
      val digest = MessageDigest.getInstance("SHA-256")
      openStream(item)?.use { stream ->
        val head = ByteArray(4096)
        val read = stream.read(head)
        if (read > 0) {
          digest.update(head, 0, read)
        }
      } ?: return null
      digest.digest().joinToString("") { "%02x".format(it) }
    } catch (_: Exception) {
      null
    }
  }

  suspend fun computeSha256(item: IndexedFileItem): String? = withContext(Dispatchers.IO) {
    try {
      val digest = MessageDigest.getInstance("SHA-256")
      val buffer = ByteArray(8192)
      openStream(item)?.use { stream ->
        var bytesRead = stream.read(buffer)
        while (bytesRead >= 0) {
          coroutineContext.ensureActive()
          if (bytesRead > 0) {
            digest.update(buffer, 0, bytesRead)
          }
          bytesRead = stream.read(buffer)
        }
      } ?: return@withContext null
      digest.digest().joinToString("") { "%02x".format(it) }
    } catch (_: Exception) {
      null
    }
  }

  private fun openStream(item: IndexedFileItem): InputStream? {
    val file = File(item.fullPathOrUri)
    if (file.exists() && file.canRead() && file.isFile) {
      return FileInputStream(file)
    }
    val uriStr = item.contentUri ?: return null
    val resolver = context?.contentResolver ?: return null
    return try {
      resolver.openInputStream(Uri.parse(uriStr))
    } catch (_: Exception) {
      null
    }
  }
}
