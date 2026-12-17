package com.tubefit.app

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_video_categories")
data class SavedVideoCategory(
    @PrimaryKey val name: String
)
