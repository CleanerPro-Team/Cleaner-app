package com.nishant.cleanerpro.engine

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.FileProvider
import com.nishant.cleanerpro.data.local.CleanerRepository
import com.nishant.cleanerpro.data.local.VaultItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class PrivacyVaultEngine(
  private val context: Context,
  private val repository: CleanerRepository
) {
  companion object {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "cleaner_pro_private_vault_aes"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
  }

  private val vaultDir: File
    get() = File(context.filesDir, "private_vault").apply { mkdirs() }

  private val previewCacheDir: File
    get() = File(context.cacheDir, "vault_preview").apply { mkdirs() }

  private fun getOrCreateKey(): SecretKey {
    val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
    (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

    val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
    val spec = KeyGenParameterSpec.Builder(
      KEY_ALIAS,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .setRandomizedEncryptionRequired(true)
      .build()
    keyGen.init(spec)
    return keyGen.generateKey()
  }

  suspend fun lockFileIntoVault(
    sourcePathOrUri: String,
    displayName: String,
    mimeType: String?
  ): Result<VaultItemEntity> = withContext(Dispatchers.IO) {
    runCatching {
      val secretKey = getOrCreateKey()
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, secretKey)
      val iv = cipher.iv
      val ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)

      val encFile = File(vaultDir, "${UUID.randomUUID()}.vault")
      val localFile = File(sourcePathOrUri)
      var totalBytes = 0L

      val input = if (localFile.exists() && localFile.isFile && localFile.canRead()) {
        totalBytes = localFile.length()
        FileInputStream(localFile)
      } else {
        context.contentResolver.openInputStream(Uri.parse(sourcePathOrUri))
          ?: throw IllegalStateException("Cannot read source file.")
      }

      input.use { src ->
        CipherOutputStream(FileOutputStream(encFile), cipher).use { cos ->
          val buf = ByteArray(16 * 1024)
          var read = src.read(buf)
          var count = 0L
          while (read >= 0) {
            if (read > 0) {
              cos.write(buf, 0, read)
              count += read
            }
            read = src.read(buf)
          }
          if (totalBytes <= 0L) totalBytes = count
        }
      }

      if (localFile.exists() && localFile.canWrite()) {
        localFile.delete()
      }

      val entity = VaultItemEntity(
        originalName = displayName,
        vaultFilePath = encFile.absolutePath,
        originalPath = sourcePathOrUri,
        mimeType = mimeType,
        sizeBytes = totalBytes,
        addedAtMillis = System.currentTimeMillis(),
        ivBase64 = ivBase64
      )
      val id = repository.insertVaultItem(entity)
      entity.copy(id = id)
    }
  }

  suspend fun restoreVaultItemToStorage(item: VaultItemEntity): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        @Suppress("DEPRECATION")
        val fallbackDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "CleanerPro_Restored")
        val orig = File(item.originalPath)
        val outFile = if (orig.parentFile?.canWrite() == true && !orig.exists()) {
          orig
        } else {
          fallbackDir.mkdirs()
          File(fallbackDir, item.originalName)
        }
        decryptToFile(item, outFile)
        File(item.vaultFilePath).delete()
        repository.deleteVaultItemById(item.id)
        outFile.absolutePath
      }
    }

  suspend fun decryptToPreviewIntent(item: VaultItemEntity): Result<Intent> =
    withContext(Dispatchers.IO) {
      runCatching {
        previewCacheDir.listFiles().orEmpty().forEach { it.delete() }
        val tmp = File(previewCacheDir, item.originalName)
        decryptToFile(item, tmp)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tmp)
        Intent(Intent.ACTION_VIEW).apply {
          setDataAndType(uri, item.mimeType ?: "*/*")
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      }
    }

  suspend fun deleteVaultItemPermanently(item: VaultItemEntity) =
    withContext(Dispatchers.IO) {
      runCatching { File(item.vaultFilePath).delete() }
      repository.deleteVaultItemById(item.id)
    }

  private fun decryptToFile(item: VaultItemEntity, outFile: File) {
    val encFile = File(item.vaultFilePath)
    require(encFile.exists()) { "Encrypted vault file not found." }
    val iv = Base64.decode(item.ivBase64, Base64.NO_WRAP)
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))

    outFile.parentFile?.mkdirs()
    CipherInputStream(FileInputStream(encFile), cipher).use { cis ->
      FileOutputStream(outFile).use { fos ->
        cis.copyTo(fos)
      }
    }
  }

  fun hasClipboardContent(): Boolean {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
    return cm.hasPrimaryClip()
  }

  fun clearClipboardSafely(): Boolean {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
    return runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        cm.clearPrimaryClip()
      } else {
        cm.setPrimaryClip(ClipData.newPlainText("", ""))
      }
      true
    }.getOrDefault(false)
  }
}
