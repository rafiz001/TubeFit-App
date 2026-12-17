package com.tubefit.app

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_videos")
data class SavedVideo(
    @PrimaryKey val videoId: String,
    val title: String,
    val url: String,
    val category: String = DEFAULT_CATEGORY,
    val addedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val DEFAULT_CATEGORY = "Uncategorized"
    }
}
