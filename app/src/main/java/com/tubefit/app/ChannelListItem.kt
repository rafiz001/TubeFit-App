package com.tubefit.app

sealed class ChannelListItem {
    data class Header(val name: String) : ChannelListItem()
    data class Entry(val channel: Channel) : ChannelListItem()
}
