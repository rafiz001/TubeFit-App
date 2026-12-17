package com.tubefit.app

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChannelDao {
    @Query("SELECT * FROM channels ORDER BY category COLLATE NOCASE ASC, addedAt DESC")
    fun observeAll(): Flow<List<Channel>>

    @Query(
        """
        SELECT name FROM channel_categories
        UNION
        SELECT category AS name FROM channels
        ORDER BY name COLLATE NOCASE ASC
        """
    )
    fun observeCategories(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(channel: Channel): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategory(category: ChannelCategory)

    @Update
    suspend fun update(channel: Channel)

    @Query("UPDATE channels SET category = :category WHERE channelId = :channelId")
    suspend fun updateCategory(channelId: String, category: String)

    @Delete
    suspend fun delete(channel: Channel)

    @Query("SELECT * FROM channels WHERE channelId = :id LIMIT 1")
    suspend fun getById(id: String): Channel?
}
