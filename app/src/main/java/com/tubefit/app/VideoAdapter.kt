package com.tubefit.app

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.tubefit.app.databinding.ItemVideoBinding

class VideoAdapter(
    private val onClick: (Video) -> Unit
) : ListAdapter<Video, VideoAdapter.VH>(DIFF) {

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Video>() {
            override fun areItemsTheSame(oldItem: Video, newItem: Video) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: Video, newItem: Video) = oldItem == newItem
        }
    }

    inner class VH(val binding: ItemVideoBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemVideoBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        holder.binding.videoTitle.text = item.title
        holder.binding.videoMeta.text = listOf(item.channelName, item.published)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
        holder.binding.thumbnail.load(item.thumbnailUrl) {
            crossfade(true)
        }
        holder.binding.root.setOnClickListener { onClick(item) }
    }
}
