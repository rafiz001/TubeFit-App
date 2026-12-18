package com.tubefit.app

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.tubefit.app.databinding.ItemCategoryCardBinding

data class CategorySummary(
    val name: String,
    val count: Int
)

class CategoryGridAdapter(
    private val onClick: (CategorySummary) -> Unit
) : ListAdapter<CategorySummary, CategoryGridAdapter.VH>(DIFF) {

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<CategorySummary>() {
            override fun areItemsTheSame(oldItem: CategorySummary, newItem: CategorySummary): Boolean =
                oldItem.name == newItem.name

            override fun areContentsTheSame(oldItem: CategorySummary, newItem: CategorySummary): Boolean =
                oldItem == newItem
        }
    }

    class VH(val binding: ItemCategoryCardBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val inflater = LayoutInflater.from(parent.context)
        return VH(ItemCategoryCardBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        holder.binding.categoryName.text = item.name
        holder.binding.categoryCount.text = holder.binding.root.context.resources.getQuantityString(
            R.plurals.category_item_count, item.count, item.count
        )
        holder.binding.root.setOnClickListener { onClick(item) }
    }
}
