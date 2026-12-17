package com.tubefit.app

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "channel_categories")
data class ChannelCategory(
    @PrimaryKey val name: String
)
