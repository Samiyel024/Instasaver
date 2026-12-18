package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppPreferences
import com.example.data.DownloadRepository
import com.example.data.DownloadedMediaEntity
import com.example.model.ActiveDownloadTask
import com.example.model.DownloadStatus
import com.example.model.ExtractedMediaBundle
import com.example.model.MediaItem
import com.example.model.ProfileLookupResult
import com.example.network.ExtractionResult
import com.example.network.InstagramUrlParser
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed class FetchUiState {
  data object Idle : FetchUiState()
  data class Loading(val label: String) : FetchUiState()
  data class Success(val bundle: ExtractedMediaBundle) : FetchUiState()
  data class Error(val message: String) : FetchUiState()
}

sealed class ProfileUiState {
  data object Idle : ProfileUiState()
  data object Loading : ProfileUiState()
  data class Success(val profile: ProfileLookupResult) : ProfileUiState()
  data class Error(val message: String) : ProfileUiState()
}

class InstaSaveViewModel(application: Application) : AndroidViewModel(application) {

  private val repository = DownloadRepository.create(application)

  val savedDownloads: StateFlow<List<DownloadedMediaEntity>> =
    repository.allDownloads.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val preferences: StateFlow<AppPreferences> =
    repository.appPreferences.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = AppPreferences(),
    )

  private val _inputUrl = MutableStateFlow("")
  val inputUrl: StateFlow<String> = _inputUrl.asStateFlow()

  private val _fetchState = MutableStateFlow<FetchUiState>(FetchUiState.Idle)
  val fetchState: StateFlow<FetchUiState> = _fetchState.asStateFlow()

  private val _profileQuery = MutableStateFlow("")
  val profileQuery: StateFlow<String> = _profileQuery.asStateFlow()

  private val _profileState = MutableStateFlow<ProfileUiState>(ProfileUiState.Idle)
  val profileState: StateFlow<ProfileUiState> = _profileState.asStateFlow()

  private val _activeDownloads = MutableStateFlow<List<ActiveDownloadTask>>(emptyList())
  val activeDownloads: StateFlow<List<ActiveDownloadTask>> = _activeDownloads.asStateFlow()

  private val _clipboardUrl = MutableStateFlow<String?>(null)
  val clipboardUrl: StateFlow<String?> = _clipboardUrl.asStateFlow()

  private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val events: SharedFlow<String> = _events.asSharedFlow()

  private var lastDismissedClipboard: String? = null

  fun updateInputUrl(value: String) {
    _inputUrl.value = value
    if (value.isBlank() && _fetchState.value is FetchUiState.Error) {
      _fetchState.value = FetchUiState.Idle
    }
  }

  fun updateProfileQuery(value: String) {
    _profileQuery.value = value
  }

  fun checkClipboardText(rawClipboard: String?) {
    if (!preferences.value.autoDetectClipboard) {
      _clipboardUrl.value = null
      return
    }
    val detected = InstagramUrlParser.extractFirstUrl(rawClipboard)
    if (detected != null && detected != lastDismissedClipboard && detected != _inputUrl.value.trim()) {
      _clipboardUrl.value = detected
    } else if (detected == null) {
      _clipboardUrl.value = null
    }
  }

  fun dismissClipboardSuggestion() {
    lastDismissedClipboard = _clipboardUrl.value
    _clipboardUrl.value = null
  }

  fun acceptClipboardSuggestion() {
    val url = _clipboardUrl.value ?: return
    _clipboardUrl.value = null
    lastDismissedClipboard = url
    _inputUrl.value = url
    fetchMedia(url)
  }

  fun handleSharedIntentText(sharedText: String) {
    val extracted = InstagramUrlParser.extractFirstUrl(sharedText) ?: sharedText.trim()
    if (extracted.isNotBlank()) {
      _inputUrl.value = extracted
      fetchMedia(extracted)
    }
  }

  fun fetchMedia(overrideInput: String? = null) {
    val query = (overrideInput ?: _inputUrl.value).trim()
    if (query.isBlank()) {
      _fetchState.value = FetchUiState.Error("Paste an Instagram Reel, Post, Story, or Profile link first.")
      return
    }
    _inputUrl.value = query
    viewModelScope.launch {
      _fetchState.value = FetchUiState.Loading("Resolving HD media without login…")
      when (val result = repository.extractMedia(query)) {
        is ExtractionResult.MediaSuccess -> {
          _fetchState.value = FetchUiState.Success(result.bundle)
        }
        is ExtractionResult.ProfileSuccess -> {
          _fetchState.value = FetchUiState.Success(result.bundle)
          _profileState.value = ProfileUiState.Success(result.profile)
        }
        is ExtractionResult.Error -> {
          _fetchState.value = FetchUiState.Error(result.message)
        }
      }
    }
  }

  fun needsLegacyWritePermission(): Boolean = repository.needsLegacyWritePermission()

  fun downloadItem(bundle: ExtractedMediaBundle, item: MediaItem) {
    val taskId = "${item.id}_${System.currentTimeMillis()}"
    val task = ActiveDownloadTask(
      id = taskId,
      title = "@${bundle.username} • ${bundle.category.label}",
      username = bundle.username,
      category = bundle.category,
      isVideo = item.isVideo,
      thumbnailUrl = item.thumbnailUrl,
      status = DownloadStatus.DOWNLOADING,
    )
    _activeDownloads.update { current -> listOf(task) + current.take(5) }

    viewModelScope.launch {
      val result = repository.downloadAndSave(
        bundle = bundle,
        item = item,
        onProgress = { progress, read, total ->
          _activeDownloads.update { list ->
            list.map {
              if (it.id == taskId) {
                it.copy(progress = progress, bytesDownloaded = read, totalBytes = total)
              } else {
                it
              }
            }
          }
        },
      )

      result.fold(
        onSuccess = { saved ->
          _activeDownloads.update { list ->
            list.map {
              if (it.id == taskId) {
                it.copy(
                  progress = 1f,
                  status = DownloadStatus.COMPLETED,
                  savedUri = saved.contentUri,
                )
              } else {
                it
              }
            }
          }
          _events.tryEmit("Saved ${if (item.isVideo) "HD Video" else "HD Photo"} to Gallery")
        },
        onFailure = { err ->
          _activeDownloads.update { list ->
            list.map {
              if (it.id == taskId) {
                it.copy(
                  status = DownloadStatus.FAILED,
                  errorMessage = err.message ?: "Download failed",
                )
              } else {
                it
              }
            }
          }
          _events.tryEmit(err.message ?: "Download failed")
        },
      )
    }
  }

  fun downloadAll(bundle: ExtractedMediaBundle) {
    if (bundle.items.isEmpty()) return
    bundle.items.forEach { item ->
      downloadItem(bundle, item)
    }
  }

  fun dismissActiveTask(taskId: String) {
    _activeDownloads.update { list -> list.filterNot { it.id == taskId } }
  }

  fun lookupProfile(usernameOverride: String? = null) {
    val query = (usernameOverride ?: _profileQuery.value).trim()
    if (query.isBlank()) {
      _profileState.value = ProfileUiState.Error("Enter an Instagram @username or profile link.")
      return
    }
    _profileQuery.value = query
    viewModelScope.launch {
      _profileState.value = ProfileUiState.Loading
      repository.lookupProfile(query).fold(
        onSuccess = { profile ->
          _profileState.value = ProfileUiState.Success(profile)
        },
        onFailure = { err ->
          _profileState.value = ProfileUiState.Error(err.message ?: "Could not load profile.")
        },
      )
    }
  }

  fun deleteSavedItem(item: DownloadedMediaEntity) {
    viewModelScope.launch {
      repository.deleteRecord(item)
      _events.tryEmit("Removed from Vault & Gallery")
    }
  }

  fun clearHistory() {
    viewModelScope.launch {
      repository.clearHistory()
      _events.tryEmit("Download history cleared")
    }
  }

  fun setAutoDetectClipboard(enabled: Boolean) {
    viewModelScope.launch { repository.setAutoDetectClipboard(enabled) }
  }

  fun setPreferOriginalHd(enabled: Boolean) {
    viewModelScope.launch { repository.setPreferOriginalHd(enabled) }
  }

  fun notifyMessage(message: String) {
    _events.tryEmit(message)
  }
}
