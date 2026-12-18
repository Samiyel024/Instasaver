package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.ExtractedMediaBundle
import com.example.model.MediaItem
import com.example.model.ProfileLookupResult
import com.example.network.ExtractionResult
import com.example.network.InstagramMediaExtractor
import com.example.network.MediaDownloadManager
import com.example.network.SavedFileResult
import kotlinx.coroutines.flow.Flow

class DownloadRepository(
  private val context: Context,
  private val dao: DownloadedMediaDao,
  private val extractor: InstagramMediaExtractor,
  private val downloadManager: MediaDownloadManager,
  private val prefsRepo: UserPreferencesRepository,
) {

  val allDownloads: Flow<List<DownloadedMediaEntity>> = dao.getAllDownloads()
  val appPreferences: Flow<AppPreferences> = prefsRepo.preferencesFlow

  fun needsLegacyWritePermission(): Boolean = downloadManager.needsLegacyWritePermission()

  suspend fun extractMedia(rawInput: String): ExtractionResult {
    return extractor.extractFromInput(rawInput)
  }

  suspend fun lookupProfile(username: String): Result<ProfileLookupResult> {
    return extractor.lookupProfile(username)
  }

  suspend fun downloadAndSave(
    bundle: ExtractedMediaBundle,
    item: MediaItem,
    onProgress: (Float, Long, Long) -> Unit,
  ): Result<SavedFileResult> {
    val result = downloadManager.downloadToDeviceGallery(
      mediaUrl = item.mediaUrl,
      username = bundle.username,
      identifier = bundle.identifier,
      isVideo = item.isVideo,
      onProgress = onProgress,
    )

    result.onSuccess { saved ->
      dao.insertDownload(
        DownloadedMediaEntity(
          id = "${item.id}_${System.currentTimeMillis()}",
          sourceUrl = bundle.sourceUrl,
          category = bundle.category.name,
          username = bundle.username,
          caption = bundle.caption,
          contentUri = saved.contentUri,
          thumbnailUrl = item.thumbnailUrl,
          isVideo = item.isVideo,
          qualityLabel = item.qualityLabel,
          fileSizeBytes = saved.fileSizeBytes,
          displayName = saved.displayName,
        )
      )
    }

    return result
  }

  suspend fun deleteRecord(item: DownloadedMediaEntity) {
    runCatching {
      val uri = Uri.parse(item.contentUri)
      if (uri.scheme == "content" && !uri.authority.orEmpty().endsWith(".fileprovider")) {
        context.contentResolver.delete(uri, null, null)
      }
    }
    dao.deleteById(item.id)
  }

  suspend fun clearHistory() {
    dao.clearAll()
  }

  suspend fun setAutoDetectClipboard(enabled: Boolean) {
    prefsRepo.setAutoDetectClipboard(enabled)
  }

  suspend fun setPreferOriginalHd(enabled: Boolean) {
    prefsRepo.setPreferOriginalHd(enabled)
  }

  companion object {
    fun create(context: Context): DownloadRepository {
      val appCtx = context.applicationContext
      val db = AppDatabase.getInstance(appCtx)
      val extractor = InstagramMediaExtractor()
      val downloadManager = MediaDownloadManager(appCtx, extractor.client)
      val prefsRepo = UserPreferencesRepository(appCtx)
      return DownloadRepository(
        context = appCtx,
        dao = db.downloadedMediaDao(),
        extractor = extractor,
        downloadManager = downloadManager,
        prefsRepo = prefsRepo,
      )
    }
  }
}
