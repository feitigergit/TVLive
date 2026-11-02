package com.example.tvlive.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.tvlive.databinding.ItemChannelBinding
import com.example.tvlive.model.Channel

class ChannelAdapter(
    private val onClick: (Channel) -> Unit
) : ListAdapter<Channel, ChannelAdapter.VH>(DIFF) {

    private var selectedUrl: String? = null

    fun setSelected(channel: Channel) {
        selectedUrl = channel.url
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemChannelBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    inner class VH(private val binding: ItemChannelBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(channel: Channel) {
            binding.name.text = channel.name
            binding.root.isSelected = channel.url == selectedUrl
            binding.root.setOnClickListener { onClick(channel) }
            binding.root.setOnFocusChangeListener { _, hasFocus ->
                binding.root.isSelected = hasFocus || channel.url == selectedUrl
                val s = if (hasFocus) 1.08f else 1.0f
                binding.root.scaleX = s
                binding.root.scaleY = s
            }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Channel>() {
            override fun areItemsTheSame(a: Channel, b: Channel) = a.url == b.url
            override fun areContentsTheSame(a: Channel, b: Channel) = a == b
        }
    }
}
