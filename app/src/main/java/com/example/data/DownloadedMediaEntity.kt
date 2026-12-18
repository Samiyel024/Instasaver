package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloaded_media")
data class DownloadedMediaEntity(
  @PrimaryKey val id: String,
  val sourceUrl: String,
  val category: String,
  val username: String,
  val caption: String,
  val contentUri: String,
  val thumbnailUrl: String,
  val isVideo: Boolean,
  val qualityLabel: String,
  val fileSizeBytes: Long,
  val displayName: String,
  val downloadedAt: Long = System.currentTimeMillis(),
)
