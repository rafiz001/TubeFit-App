package com.tubefit.app

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedVideoDao {
    @Query("SELECT * FROM saved_videos ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<SavedVideo>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(video: SavedVideo): Long

    @Delete
    suspend fun delete(video: SavedVideo)

    @Query("SELECT * FROM saved_videos WHERE videoId = :videoId LIMIT 1")
    suspend fun getById(videoId: String): SavedVideo?
}
