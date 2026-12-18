package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadedMediaDao {
  @Query("SELECT * FROM downloaded_media ORDER BY downloadedAt DESC")
  fun getAllDownloads(): Flow<List<DownloadedMediaEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertDownload(item: DownloadedMediaEntity)

  @Query("DELETE FROM downloaded_media WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("DELETE FROM downloaded_media")
  suspend fun clearAll()
}
