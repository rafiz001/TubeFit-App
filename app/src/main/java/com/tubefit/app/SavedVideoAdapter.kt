package com.tubefit.app

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.tubefit.app.databinding.ItemSavedVideoBinding

class SavedVideoAdapter(
    private val onClick: (SavedVideo) -> Unit
) : ListAdapter<SavedVideo, SavedVideoAdapter.VH>(DIFF) {

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<SavedVideo>() {
            override fun areItemsTheSame(oldItem: SavedVideo, newItem: SavedVideo): Boolean =
                oldItem.videoId == newItem.videoId

            override fun areContentsTheSame(oldItem: SavedVideo, newItem: SavedVideo): Boolean =
                oldItem == newItem
        }
    }

    class VH(val binding: ItemSavedVideoBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val inflater = LayoutInflater.from(parent.context)
        return VH(ItemSavedVideoBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val v = getItem(position)
        holder.binding.videoTitle.text = v.title
        holder.binding.videoMeta.text = v.url
        holder.binding.thumbnail.load("https://i.ytimg.com/vi/${v.videoId}/hqdefault.jpg") {
            crossfade(true)
        }
        holder.binding.root.setOnClickListener { onClick(v) }
    }
}
