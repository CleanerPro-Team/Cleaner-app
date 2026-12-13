package com.nishant.cleanerpro.engine

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import com.nishant.cleanerpro.domain.model.FileCategory
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

enum class ThumbnailKind {
  IMAGE,
  VIDEO,
  APK,
  PDF,
  NONE
}

object FileThumbnailResolver {
  private val imageExts = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp")
  private val videoExts = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v")
  private val textPreviewExts = setOf("txt", "log", "md", "csv", "json", "xml", "ini", "cfg")

  // Small bounded LRU bitmap cache (thumbnails up to 256px) for smooth 60fps scrolling
  private val bitmapCache = object : LruCache<String, Bitmap>(64) {}

  fun detectKind(item: IndexedFileItem): ThumbnailKind {
    if (item.isDirectory || item.sizeBytes <= 0L) return ThumbnailKind.NONE
    val ext = item.extension.lowercase(Locale.ROOT)
    val mime = item.mimeType?.lowercase(Locale.ROOT).orEmpty()
    return when {
      ext in imageExts || mime.startsWith("image/") -> ThumbnailKind.IMAGE
      ext in videoExts || mime.startsWith("video/") -> ThumbnailKind.VIDEO
      ext == "apk" || item.category == FileCategory.APK_INSTALLERS -> ThumbnailKind.APK
      ext == "pdf" || mime == "application/pdf" -> ThumbnailKind.PDF
      else -> ThumbnailKind.NONE
    }
  }

  fun isTextPreviewable(item: IndexedFileItem): Boolean {
    if (item.isDirectory || item.sizeBytes <= 0L) return false
    val ext = item.extension.lowercase(Locale.ROOT)
    val mime = item.mimeType?.lowercase(Locale.ROOT).orEmpty()
    return ext in textPreviewExts || mime.startsWith("text/")
  }

  suspend fun loadSpecialThumbnail(
    context: Context,
    item: IndexedFileItem,
    targetSizePx: Int = 256
  ): Bitmap? {
    val kind = detectKind(item)
    if (kind == ThumbnailKind.NONE || kind == ThumbnailKind.IMAGE) return null
    val cacheKey = "${item.uniqueKey}_$targetSizePx"
    bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return it }

    val loaded = withContext(Dispatchers.IO) {
      when (kind) {
        ThumbnailKind.VIDEO -> loadVideoThumb(context, item, targetSizePx)
        ThumbnailKind.APK -> loadApkIconBitmap(context, item)
        ThumbnailKind.PDF -> loadPdfFirstPage(context, item, targetSizePx)
        else -> null
      }
    }
    if (loaded != null && !loaded.isRecycled) {
      bitmapCache.put(cacheKey, loaded)
    }
    return loaded
  }

  suspend fun readTextPreviewSnippet(context: Context, item: IndexedFileItem, maxChars: Int = 1400): String? {
    if (!isTextPreviewable(item)) return null
    return withContext(Dispatchers.IO) {
      runCatching {
        val file = File(item.fullPathOrUri)
        val raw = if (file.exists() && file.canRead()) {
          file.inputStream().bufferedReader().use { reader ->
            val buf = CharArray(maxChars)
            val read = reader.read(buf)
            if (read > 0) String(buf, 0, read) else ""
          }
        } else if (!item.contentUri.isNullOrBlank()) {
          context.contentResolver.openInputStream(Uri.parse(item.contentUri))?.bufferedReader()?.use { reader ->
            val buf = CharArray(maxChars)
            val read = reader.read(buf)
            if (read > 0) String(buf, 0, read) else ""
          } ?: ""
        } else {
          ""
        }
        raw.trim().takeIf { it.isNotEmpty() }
      }.getOrNull()
    }
  }

  private fun loadVideoThumb(context: Context, item: IndexedFileItem, targetSizePx: Int): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !item.contentUri.isNullOrBlank()) {
      runCatching {
        return context.contentResolver.loadThumbnail(
          Uri.parse(item.contentUri),
          Size(targetSizePx, targetSizePx),
          null
        )
      }
    }

    val file = File(item.fullPathOrUri)
    if (file.exists() && file.canRead()) {
      val retriever = MediaMetadataRetriever()
      try {
        retriever.setDataSource(file.absolutePath)
        val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
          retriever.getScaledFrameAtTime(
            1_000_000L,
            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            targetSizePx,
            targetSizePx
          ) ?: retriever.getScaledFrameAtTime(
            0L,
            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            targetSizePx,
            targetSizePx
          )
        } else {
          retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.frameAtTime
        }
        if (frame != null) return frame
      } catch (_: Throwable) {
      } finally {
        runCatching { retriever.release() }
      }

      @Suppress("DEPRECATION")
      runCatching {
        val thumb = ThumbnailUtils.createVideoThumbnail(
          file.absolutePath,
          MediaStore.Images.Thumbnails.MINI_KIND
        )
        if (thumb != null) return thumb
      }
    }

    if (!item.contentUri.isNullOrBlank()) {
      val retriever = MediaMetadataRetriever()
      try {
        retriever.setDataSource(context, Uri.parse(item.contentUri))
        return retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
          ?: retriever.frameAtTime
      } catch (_: Throwable) {
      } finally {
        runCatching { retriever.release() }
      }
    }
    return null
  }

  private fun loadApkIconBitmap(context: Context, item: IndexedFileItem): Bitmap? {
    val file = File(item.fullPathOrUri)
    if (!file.exists() || !file.canRead()) return null
    return runCatching {
      val pm = context.packageManager
      val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(0))
      } else {
        @Suppress("DEPRECATION")
        pm.getPackageArchiveInfo(file.absolutePath, 0)
      } ?: return null
      val appInfo = pkgInfo.applicationInfo ?: return null
      appInfo.sourceDir = file.absolutePath
      appInfo.publicSourceDir = file.absolutePath
      val drawable = appInfo.loadIcon(pm) ?: return null
      drawableToBitmap(drawable)
    }.getOrNull()
  }

  private fun loadPdfFirstPage(context: Context, item: IndexedFileItem, targetSizePx: Int): Bitmap? {
    var pfd: ParcelFileDescriptor? = null
    var renderer: PdfRenderer? = null
    var page: PdfRenderer.Page? = null
    return try {
      val file = File(item.fullPathOrUri)
      pfd = if (file.exists() && file.canRead()) {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
      } else if (!item.contentUri.isNullOrBlank()) {
        context.contentResolver.openFileDescriptor(Uri.parse(item.contentUri), "r")
      } else {
        null
      } ?: return null

      renderer = PdfRenderer(pfd)
      if (renderer.pageCount <= 0) return null
      page = renderer.openPage(0)
      val aspect = page.width.toFloat() / page.height.coerceAtLeast(1).toFloat()
      val bmpWidth = if (aspect >= 1f) targetSizePx else (targetSizePx * aspect).toInt().coerceAtLeast(64)
      val bmpHeight = if (aspect >= 1f) (targetSizePx / aspect).toInt().coerceAtLeast(64) else targetSizePx
      val bitmap = Bitmap.createBitmap(bmpWidth, bmpHeight, Bitmap.Config.ARGB_8888)
      Canvas(bitmap).drawColor(Color.WHITE)
      page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
      bitmap
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { page?.close() }
      runCatching { renderer?.close() }
      runCatching { pfd?.close() }
    }
  }

  private fun drawableToBitmap(drawable: Drawable): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
      return drawable.bitmap
    }
    val w = drawable.intrinsicWidth.coerceIn(64, 256)
    val h = drawable.intrinsicHeight.coerceIn(64, 256)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
  }
}
