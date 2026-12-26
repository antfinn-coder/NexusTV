package com.lite.tvlauncher.ui.home

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import androidx.recyclerview.widget.RecyclerView
import com.lite.tvlauncher.data.model.AppItem
import com.lite.tvlauncher.databinding.ItemAppCardBinding

class AppAdapter(
    private val onAppClick: (AppItem) -> Unit,
    private val onAppFocused: (AppItem) -> Unit
) : RecyclerView.Adapter<AppAdapter.Holder>() {

    private val data = mutableListOf<AppItem>()
    private val bounce = OvershootInterpolator(1.1f)
    var animationsEnabled: Boolean = true

    fun submitList(list: List<AppItem>) {
        data.clear()
        data.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        return Holder(ItemAppCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    }

    override fun getItemCount(): Int = data.size

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(data[position])

    inner class Holder(
        private val binding: ItemAppCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: AppItem) {
            binding.ivAppBanner.setImageDrawable(item.banner ?: item.icon)
            binding.cardRoot.setOnClickListener { onAppClick(item) }
            binding.cardRoot.onFocusChangeListener = View.OnFocusChangeListener { view, focused ->
                val scale = if (focused) 1.12f else 1.0f
                val elevation = if (focused) 20f else 0f
                if (animationsEnabled) {
                    view.animate().scaleX(scale).scaleY(scale).translationZ(elevation)
                        .setDuration(150L).setInterpolator(bounce).start()
                } else {
                    view.scaleX = scale
                    view.scaleY = scale
                    view.translationZ = elevation
                }
                if (focused) onAppFocused(item)
            }
        }
    }
}
