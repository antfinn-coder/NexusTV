package com.lite.tvlauncher.data.repository

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.serialization.Serializable

@Serializable
data class WifiInfoItem(
    val ssid: String,
    val levelDbm: Int,
    val signalPercent: Int,
    val frequencyLabel: String,
    val security: String
)

class WifiRepository(context: Context) {

    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun scanNearby(): List<WifiInfoItem> {
        runCatching { wifiManager.startScan() }
        val results = runCatching { wifiManager.scanResults }.getOrDefault(emptyList())
        return results
            .mapNotNull { it.toWifiInfoOrNull() }
            .distinctBy { it.ssid }
            .sortedByDescending { it.levelDbm }
    }

    @Suppress("DEPRECATION")
    private fun ScanResult.toWifiInfoOrNull(): WifiInfoItem? {
        val rawSsid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            wifiSsid?.toString()?.trim('"').orEmpty()
        } else {
            SSID.orEmpty()
        }
        if (rawSsid.isBlank()) return null

        val band = when {
            frequency >= 5925 -> "6 GHz"
            frequency >= 4900 -> "5 GHz"
            else -> "2.4 GHz"
        }
        val sec = when {
            capabilities.contains("WPA3") -> "WPA3"
            capabilities.contains("WPA2") -> "WPA2"
            capabilities.contains("WPA") -> "WPA"
            capabilities.contains("WEP") -> "WEP"
            else -> "Open"
        }
        val percent = WifiManager.calculateSignalLevel(level, 101).coerceIn(0, 100)

        return WifiInfoItem(
            ssid = rawSsid,
            levelDbm = level,
            signalPercent = percent,
            frequencyLabel = band,
            security = sec
        )
    }
}
