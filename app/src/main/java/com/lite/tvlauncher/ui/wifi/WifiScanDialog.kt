package com.lite.tvlauncher.ui.wifi

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.lite.tvlauncher.data.repository.WifiInfoItem
import com.lite.tvlauncher.data.repository.WifiRepository
import com.lite.tvlauncher.databinding.DialogWifiScanBinding
import com.lite.tvlauncher.databinding.ItemWifiBinding

object WifiScanDialog {

    fun show(context: Context) {
        val binding = DialogWifiScanBinding.inflate(LayoutInflater.from(context))
        val dialog = Dialog(context).apply {
            setContentView(binding.root)
            window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    attributes = attributes.apply { blurBehindRadius = 24 }
                } else {
                    setDimAmount(0.65f)
                }
            }
        }

        val repo = WifiRepository(context)
        val adapter = WifiAdapter()
        binding.rvWifiList.layoutManager = LinearLayoutManager(context)
        binding.rvWifiList.adapter = adapter

        fun refresh() {
            val list = repo.scanNearby()
            adapter.submit(list)
            binding.tvWifiEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            binding.rvWifiList.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
        }

        binding.btnRefreshWifi.setOnClickListener { refresh() }
        binding.btnOpenSystemWifi.setOnClickListener {
            context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
            dialog.dismiss()
        }
        binding.btnCloseWifi.setOnClickListener { dialog.dismiss() }

        refresh()
        dialog.show()
    }

    private class WifiAdapter : RecyclerView.Adapter<WifiAdapter.Holder>() {
        private val items = mutableListOf<WifiInfoItem>()

        fun submit(list: List<WifiInfoItem>) {
            items.clear()
            items.addAll(list)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            return Holder(ItemWifiBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val net = items[position]
            holder.binding.tvSsid.text = net.ssid
            holder.binding.tvWifiMeta.text =
                "${net.frequencyLabel} • ${net.levelDbm} dBm • ${net.security}"
            holder.binding.tvSignal.text = "${net.signalPercent}%"
        }

        class Holder(val binding: ItemWifiBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
