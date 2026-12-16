package com.tubefit.app

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.tubefit.app.databinding.ItemSavedVideoBinding

class SavedVideoAdapter(
    private val onClick: (SavedVideo) -> Unit,
    private val onDelete: (SavedVideo) -> Unit
) : ListAdapter<SavedVideo, SavedVideoAdapter.VH>(DIFF) {

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<SavedVideo>() {
            override fun areItemsTheSame(oldItem: SavedVideo, newItem: SavedVideo) =
                oldItem.videoId == newItem.videoId

            override fun areContentsTheSame(oldItem: SavedVideo, newItem: SavedVideo) =
                oldItem == newItem
        }
    }

    inner class VH(val binding: ItemSavedVideoBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemSavedVideoBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        holder.binding.videoTitle.text = item.title
        holder.binding.videoMeta.text = item.url
        holder.binding.thumbnail.load("https://i.ytimg.com/vi/${item.videoId}/hqdefault.jpg") {
            crossfade(true)
        }
        holder.binding.root.setOnClickListener { onClick(item) }
        holder.binding.deleteButton.setOnClickListener { onDelete(item) }
    }
}
