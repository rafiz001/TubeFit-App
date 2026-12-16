package com.tubefit.app

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "channels")
data class Channel(
    @PrimaryKey val channelId: String,
    val name: String,
    val url: String,
    val addedAt: Long = System.currentTimeMillis()
)
