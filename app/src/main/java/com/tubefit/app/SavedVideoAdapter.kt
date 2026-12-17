package com.tubefit.app

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.tubefit.app.databinding.ItemCategoryHeaderBinding
import com.tubefit.app.databinding.ItemSavedVideoBinding

class SavedVideoAdapter(
    private val onClick: (SavedVideo) -> Unit,
    private val onDelete: (SavedVideo) -> Unit,
    private val onEditCategory: (SavedVideo) -> Unit
) : ListAdapter<SavedVideoListItem, RecyclerView.ViewHolder>(DIFF) {

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_VIDEO = 1

        private val DIFF = object : DiffUtil.ItemCallback<SavedVideoListItem>() {
            override fun areItemsTheSame(oldItem: SavedVideoListItem, newItem: SavedVideoListItem): Boolean {
                return when {
                    oldItem is SavedVideoListItem.Header && newItem is SavedVideoListItem.Header ->
                        oldItem.name == newItem.name
                    oldItem is SavedVideoListItem.Entry && newItem is SavedVideoListItem.Entry ->
                        oldItem.video.videoId == newItem.video.videoId
                    else -> false
                }
            }

            override fun areContentsTheSame(oldItem: SavedVideoListItem, newItem: SavedVideoListItem): Boolean =
                oldItem == newItem
        }

        fun buildItems(videos: List<SavedVideo>): List<SavedVideoListItem> {
            val items = mutableListOf<SavedVideoListItem>()
            var lastCategory: String? = null
            for (v in videos) {
                val cat = v.category.ifBlank { SavedVideo.DEFAULT_CATEGORY }
                if (cat != lastCategory) {
                    items += SavedVideoListItem.Header(cat)
                    lastCategory = cat
                }
                items += SavedVideoListItem.Entry(v)
            }
            return items
        }
    }

    class HeaderVH(val binding: ItemCategoryHeaderBinding) : RecyclerView.ViewHolder(binding.root)
    class VideoVH(val binding: ItemSavedVideoBinding) : RecyclerView.ViewHolder(binding.root)

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is SavedVideoListItem.Header -> TYPE_HEADER
        is SavedVideoListItem.Entry -> TYPE_VIDEO
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderVH(ItemCategoryHeaderBinding.inflate(inflater, parent, false))
        } else {
            VideoVH(ItemSavedVideoBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is SavedVideoListItem.Header -> {
                (holder as HeaderVH).binding.categoryTitle.text = item.name
            }
            is SavedVideoListItem.Entry -> {
                val h = holder as VideoVH
                val v = item.video
                h.binding.videoTitle.text = v.title
                h.binding.videoMeta.text = v.url
                h.binding.thumbnail.load("https://i.ytimg.com/vi/${v.videoId}/hqdefault.jpg") {
                    crossfade(true)
                }
                h.binding.root.setOnClickListener { onClick(v) }
                h.binding.root.setOnLongClickListener {
                    onEditCategory(v)
                    true
                }
                h.binding.deleteButton.setOnClickListener { onDelete(v) }
            }
        }
    }
}
