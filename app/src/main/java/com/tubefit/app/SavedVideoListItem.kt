package com.tubefit.app

sealed class SavedVideoListItem {
    data class Header(val name: String) : SavedVideoListItem()
    data class Entry(val video: SavedVideo) : SavedVideoListItem()
}
