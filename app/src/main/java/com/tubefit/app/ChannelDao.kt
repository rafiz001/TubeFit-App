package com.tubefit.app

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChannelDao {
    @Query("SELECT * FROM channels ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<Channel>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(channel: Channel): Long

    @Delete
    suspend fun delete(channel: Channel)

    @Query("SELECT * FROM channels WHERE channelId = :id LIMIT 1")
    suspend fun getById(id: String): Channel?
}
