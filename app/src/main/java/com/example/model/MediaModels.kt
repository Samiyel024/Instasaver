package com.example.model

enum class MediaCategory(val label: String) {
  REEL("Reel"),
  POST("Post"),
  CAROUSEL("Carousel"),
  STORY("Story"),
  PROFILE_PHOTO("Profile HD"),
}

data class MediaItem(
  val id: String,
  val mediaUrl: String,
  val thumbnailUrl: String,
  val isVideo: Boolean,
  val width: Int = 0,
  val height: Int = 0,
  val qualityLabel: String = if (isVideo) "1080p HD" else "Original HD",
)

data class ExtractedMediaBundle(
  val sourceUrl: String,
  val identifier: String,
  val category: MediaCategory,
  val username: String,
  val fullName: String = "",
  val avatarUrl: String = "",
  val caption: String = "",
  val items: List<MediaItem>,
  val note: String? = null,
  val fetchedAt: Long = System.currentTimeMillis(),
)

data class ProfileLookupResult(
  val username: String,
  val fullName: String,
  val biography: String,
  val hdAvatarUrl: String,
  val followersCount: Long,
  val followingCount: Long,
  val postsCount: Long,
  val isVerified: Boolean,
  val isPrivate: Boolean,
  val recentMedia: List<ExtractedMediaBundle> = emptyList(),
)

enum class DownloadStatus {
  QUEUED,
  DOWNLOADING,
  COMPLETED,
  FAILED,
}

data class ActiveDownloadTask(
  val id: String,
  val title: String,
  val username: String,
  val category: MediaCategory,
  val isVideo: Boolean,
  val thumbnailUrl: String,
  val progress: Float = 0f,
  val bytesDownloaded: Long = 0L,
  val totalBytes: Long = -1L,
  val status: DownloadStatus = DownloadStatus.QUEUED,
  val errorMessage: String? = null,
  val savedUri: String? = null,
)
