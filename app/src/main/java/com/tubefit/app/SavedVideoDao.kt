package com.tubefit.app

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedVideoDao {
    @Query("SELECT * FROM saved_videos ORDER BY category COLLATE NOCASE ASC, addedAt DESC")
    fun observeAll(): Flow<List<SavedVideo>>

    @Query(
        """
        SELECT name FROM categories
        UNION
        SELECT category AS name FROM saved_videos
        ORDER BY name COLLATE NOCASE ASC
        """
    )
    fun observeCategories(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(video: SavedVideo): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategory(category: Category)

    @Update
    suspend fun update(video: SavedVideo)

    @Query("UPDATE saved_videos SET category = :category WHERE videoId = :videoId")
    suspend fun updateCategory(videoId: String, category: String)

    @Query("UPDATE saved_videos SET title = :title WHERE videoId = :videoId")
    suspend fun updateTitle(videoId: String, title: String)

    @Delete
    suspend fun delete(video: SavedVideo)

    @Query("SELECT * FROM saved_videos WHERE videoId = :videoId LIMIT 1")
    suspend fun getById(videoId: String): SavedVideo?
}
