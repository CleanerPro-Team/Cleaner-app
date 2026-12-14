package com.nishant.cleanerpro.engine

import android.content.Context
import android.net.Uri
import com.nishant.cleanerpro.domain.model.DuplicateGroup
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

class DuplicateAnalyzer(private val context: Context?) {

  @OptIn(ExperimentalCoroutinesApi::class)
  private val hashDispatcher = Dispatchers.IO.limitedParallelism(3)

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

    if (sizeGroups.isEmpty()) {
      onProgress(0)
      return@withContext emptyList()
    }

    // Step 2: Fast head+tail partial pre-filter for files >= 32 KB before full SHA-256
    val candidatesToHash = ArrayList<IndexedFileItem>()
    for ((size, candidates) in sizeGroups) {
      coroutineContext.ensureActive()
      if (size >= 32L * 1024L) {
        val partialBuckets = coroutineScope {
          candidates.map { item ->
            async(hashDispatcher) {
              val sig = computePartialSignature(item) ?: "unreadable_${item.uniqueKey}"
              sig to item
            }
          }.awaitAll().groupBy({ it.first }, { it.second })
        }
        partialBuckets.values.filter { it.size >= 2 }.forEach { candidatesToHash.addAll(it) }
      } else {
        candidatesToHash.addAll(candidates)
      }
    }

    // Step 3: Concurrent bounded full SHA-256 hashing
    val counter = AtomicInteger(0)
    val hashedPairs = coroutineScope {
      candidatesToHash.map { item ->
        async(hashDispatcher) {
          coroutineContext.ensureActive()
          val fullHash = item.sha256Hash ?: computeSha256(item)
          if (fullHash != null) {
            val done = counter.incrementAndGet()
            if (done % 10 == 0) {
              onProgress(done)
            }
            item.copy(sha256Hash = fullHash)
          } else {
            null
          }
        }
      }.awaitAll().filterNotNull()
    }

    onProgress(counter.get())

    val hashBuckets = LinkedHashMap<Pair<Long, String>, MutableList<IndexedFileItem>>()
    for (item in hashedPairs) {
      val hash = item.sha256Hash ?: continue
      hashBuckets.getOrPut(item.sizeBytes to hash) { mutableListOf() }.add(item)
    }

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
      val file = File(item.fullPathOrUri)
      if (file.exists() && file.canRead() && file.isFile) {
        val len = file.length()
        val buf = ByteArray(4096)
        RandomAccessFile(file, "r").use { raf ->
          val headRead = raf.read(buf)
          if (headRead > 0) digest.update(buf, 0, headRead)
          if (len > 8192L) {
            raf.seek(len - 4096L)
            val tailRead = raf.read(buf)
            if (tailRead > 0) digest.update(buf, 0, tailRead)
          }
        }
      } else {
        openStream(item)?.use { stream ->
          val head = ByteArray(4096)
          val read = stream.read(head)
          if (read > 0) {
            digest.update(head, 0, read)
          }
        } ?: return null
      }
      digest.digest().joinToString("") { "%02x".format(it) }
    } catch (_: Exception) {
      null
    }
  }

  suspend fun computeSha256(item: IndexedFileItem): String? = withContext(Dispatchers.IO) {
    try {
      val digest = MessageDigest.getInstance("SHA-256")
      val buffer = ByteArray(16384)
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
