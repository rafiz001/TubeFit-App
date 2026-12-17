package com.tubefit.app

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query(
        """
        SELECT name FROM categories
        UNION
        SELECT category AS name FROM channels
        UNION
        SELECT category AS name FROM saved_videos
        ORDER BY name COLLATE NOCASE ASC
        """
    )
    fun observeAll(): Flow<List<String>>

    @Query("SELECT name FROM categories ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAll(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(category: Category)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(categories: List<Category>)
}
