package com.example.tvlive.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.tvlive.databinding.ItemCategoryBinding
import com.example.tvlive.model.QualityCategory

class CategoryAdapter(
    private val onClick: (QualityCategory) -> Unit
) : ListAdapter<QualityCategory, CategoryAdapter.VH>(DIFF) {

    private var selectedId: String? = null

    fun setSelected(id: String?) {
        selectedId = id
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemCategoryBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    inner class VH(private val binding: ItemCategoryBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(category: QualityCategory) {
            binding.title.text = category.title
            binding.subtitle.text = category.subtitle
            binding.count.text = "${category.channels.size} 个"
            binding.root.isSelected = category.id == selectedId
            binding.root.setOnClickListener { onClick(category) }
            binding.root.setOnFocusChangeListener { _, hasFocus ->
                binding.root.isSelected = hasFocus || category.id == selectedId
                val s = if (hasFocus) 1.06f else 1.0f
                binding.root.scaleX = s
                binding.root.scaleY = s
            }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<QualityCategory>() {
            override fun areItemsTheSame(a: QualityCategory, b: QualityCategory) = a.id == b.id
            override fun areContentsTheSame(a: QualityCategory, b: QualityCategory) = a == b
        }
    }
}
