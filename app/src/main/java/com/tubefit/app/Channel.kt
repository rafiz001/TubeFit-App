package com.tubefit.app

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "channels")
data class Channel(
    @PrimaryKey val channelId: String,
    val name: String,
    val url: String,
    val category: String = DEFAULT_CATEGORY,
    val addedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val DEFAULT_CATEGORY = "Uncategorized"
    }
}
