package com.tubefit.app

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.tubefit.app.databinding.ItemCategoryHeaderBinding
import com.tubefit.app.databinding.ItemChannelBinding

class ChannelAdapter(
    private val onClick: (Channel) -> Unit,
    private val onDelete: (Channel) -> Unit,
    private val onEditCategory: (Channel) -> Unit
) : ListAdapter<ChannelListItem, RecyclerView.ViewHolder>(DIFF) {

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_CHANNEL = 1

        private val DIFF = object : DiffUtil.ItemCallback<ChannelListItem>() {
            override fun areItemsTheSame(oldItem: ChannelListItem, newItem: ChannelListItem): Boolean {
                return when {
                    oldItem is ChannelListItem.Header && newItem is ChannelListItem.Header ->
                        oldItem.name == newItem.name
                    oldItem is ChannelListItem.Entry && newItem is ChannelListItem.Entry ->
                        oldItem.channel.channelId == newItem.channel.channelId
                    else -> false
                }
            }

            override fun areContentsTheSame(oldItem: ChannelListItem, newItem: ChannelListItem): Boolean =
                oldItem == newItem
        }

        fun buildItems(channels: List<Channel>): List<ChannelListItem> {
            val items = mutableListOf<ChannelListItem>()
            var lastCategory: String? = null
            for (ch in channels) {
                val cat = ch.category.ifBlank { Channel.DEFAULT_CATEGORY }
                if (cat != lastCategory) {
                    items += ChannelListItem.Header(cat)
                    lastCategory = cat
                }
                items += ChannelListItem.Entry(ch)
            }
            return items
        }
    }

    class HeaderVH(val binding: ItemCategoryHeaderBinding) : RecyclerView.ViewHolder(binding.root)
    class ChannelVH(val binding: ItemChannelBinding) : RecyclerView.ViewHolder(binding.root)

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is ChannelListItem.Header -> TYPE_HEADER
        is ChannelListItem.Entry -> TYPE_CHANNEL
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderVH(ItemCategoryHeaderBinding.inflate(inflater, parent, false))
        } else {
            ChannelVH(ItemChannelBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is ChannelListItem.Header -> {
                (holder as HeaderVH).binding.categoryTitle.text = item.name
            }
            is ChannelListItem.Entry -> {
                val h = holder as ChannelVH
                val ch = item.channel
                h.binding.channelName.text = ch.name
                h.binding.channelId.text = ch.channelId
                h.binding.root.setOnClickListener { onClick(ch) }
                h.binding.root.setOnLongClickListener {
                    onEditCategory(ch)
                    true
                }
                h.binding.deleteButton.setOnClickListener { onDelete(ch) }
            }
        }
    }
}
