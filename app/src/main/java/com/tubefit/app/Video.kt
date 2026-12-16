package com.tubefit.app

data class Video(
    val id: String,
    val title: String,
    val published: String,
    val thumbnailUrl: String,
    val channelName: String
) {
    val watchUrl: String get() = "https://m.youtube.com/watch?v=$id"
}
