package com.example.network

import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

data class SavedFileResult(
  val contentUri: String,
  val fileSizeBytes: Long,
  val displayName: String,
)

class MediaDownloadManager(
  private val context: Context,
  private val client: OkHttpClient,
) {

  fun needsLegacyWritePermission(): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return false
    return ContextCompat.checkSelfPermission(
      context,
      android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
    ) != PackageManager.PERMISSION_GRANTED
  }

  suspend fun downloadToDeviceGallery(
    mediaUrl: String,
    username: String,
    identifier: String,
    isVideo: Boolean,
    onProgress: (progress: Float, bytesRead: Long, totalBytes: Long) -> Unit,
  ): Result<SavedFileResult> = withContext(Dispatchers.IO) {
    runCatching {
      val safeUser = username.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "ig" }
      val safeId = identifier.replace(Regex("[^A-Za-z0-9._-]"), "_").take(24)
      val ext = if (isVideo) "mp4" else "jpg"
      val mimeType = if (isVideo) "video/mp4" else "image/jpeg"
      val fileName = "InstaSave_${safeUser}_${safeId}_${System.currentTimeMillis() % 100000}.$ext"

      val request = Request.Builder()
        .url(mediaUrl)
        .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
        .build()

      client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
          error("Download failed (HTTP ${response.code}). Link may have expired — fetch again.")
        }
        val body = response.body ?: error("Empty media response from server.")
        val totalBytes = body.contentLength()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          saveViaMediaStoreApi29Plus(
            fileName = fileName,
            mimeType = mimeType,
            isVideo = isVideo,
            totalBytes = totalBytes,
            streamWriter = { out ->
              streamWithProgress(body.byteStream(), out, totalBytes, onProgress)
            },
          )
        } else {
          saveLegacyStorage(
            fileName = fileName,
            mimeType = mimeType,
            isVideo = isVideo,
            totalBytes = totalBytes,
            streamWriter = { out ->
              streamWithProgress(body.byteStream(), out, totalBytes, onProgress)
            },
          )
        }
      }
    }
  }

  private fun streamWithProgress(
    input: java.io.InputStream,
    output: OutputStream,
    totalBytes: Long,
    onProgress: (Float, Long, Long) -> Unit,
  ): Long {
    val buffer = ByteArray(16 * 1024)
    var downloaded = 0L
    var lastEmit = 0L
    input.use { inStream ->
      output.use { outStream ->
        while (true) {
          val read = inStream.read(buffer)
          if (read == -1) break
          outStream.write(buffer, 0, read)
          downloaded += read
          val now = System.currentTimeMillis()
          if (now - lastEmit > 80L || (totalBytes > 0 && downloaded == totalBytes)) {
            lastEmit = now
            val progress = if (totalBytes > 0) (downloaded.toFloat() / totalBytes).coerceIn(0f, 1f) else 0.5f
            onProgress(progress, downloaded, totalBytes)
          }
        }
        outStream.flush()
      }
    }
    onProgress(1f, downloaded, if (totalBytes > 0) totalBytes else downloaded)
    return downloaded
  }

  private fun saveViaMediaStoreApi29Plus(
    fileName: String,
    mimeType: String,
    isVideo: Boolean,
    totalBytes: Long,
    streamWriter: (OutputStream) -> Long,
  ): SavedFileResult {
    val resolver = context.contentResolver
    val collection = if (isVideo) {
      MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    } else {
      MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    }

    val relativeDir = if (isVideo) {
      "${Environment.DIRECTORY_MOVIES}/InstaSaveHD"
    } else {
      "${Environment.DIRECTORY_PICTURES}/InstaSaveHD"
    }

    val values = ContentValues().apply {
      put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
      put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
      put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
      put(MediaStore.MediaColumns.IS_PENDING, 1)
    }

    val uri = resolver.insert(collection, values)
      ?: error("Unable to create MediaStore entry in Gallery.")

    val bytesWritten = try {
      val out = resolver.openOutputStream(uri) ?: error("Unable to open output stream for Gallery.")
      streamWriter(out)
    } catch (t: Throwable) {
      resolver.delete(uri, null, null)
      throw t
    }

    val publishValues = ContentValues().apply {
      put(MediaStore.MediaColumns.IS_PENDING, 0)
    }
    resolver.update(uri, publishValues, null, null)

    return SavedFileResult(
      contentUri = uri.toString(),
      fileSizeBytes = bytesWritten.takeIf { it > 0 } ?: totalBytes.coerceAtLeast(0L),
      displayName = fileName,
    )
  }

  @Suppress("DEPRECATION")
  private fun saveLegacyStorage(
    fileName: String,
    mimeType: String,
    isVideo: Boolean,
    totalBytes: Long,
    streamWriter: (OutputStream) -> Long,
  ): SavedFileResult {
    val hasPermission = ContextCompat.checkSelfPermission(
      context,
      android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
    ) == PackageManager.PERMISSION_GRANTED

    val targetDir = if (hasPermission) {
      val publicType = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
      File(Environment.getExternalStoragePublicDirectory(publicType), "InstaSaveHD")
    } else {
      val appType = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
      File(context.getExternalFilesDir(appType) ?: context.filesDir, "InstaSaveHD")
    }

    if (!targetDir.exists()) targetDir.mkdirs()
    val destFile = File(targetDir, fileName)
    val bytesWritten = FileOutputStream(destFile).use { fos -> streamWriter(fos) }

    if (hasPermission) {
      MediaScannerConnection.scanFile(
        context,
        arrayOf(destFile.absolutePath),
        arrayOf(mimeType),
        null,
      )
    }

    val contentUri = runCatching {
      androidx.core.content.FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        destFile,
      ).toString()
    }.getOrElse { Uri.fromFile(destFile).toString() }

    return SavedFileResult(
      contentUri = contentUri,
      fileSizeBytes = bytesWritten.takeIf { it > 0 } ?: totalBytes.coerceAtLeast(0L),
      displayName = fileName,
    )
  }
}
