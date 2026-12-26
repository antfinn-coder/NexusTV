package com.lite.tvlauncher.ui.home

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.lite.tvlauncher.LauncherApp
import com.lite.tvlauncher.data.model.AppItem
import com.lite.tvlauncher.data.repository.AppRepository
import com.lite.tvlauncher.databinding.ActivityMainBinding
import com.lite.tvlauncher.server.WebServerService
import com.lite.tvlauncher.ui.companion.CompanionDialog
import com.lite.tvlauncher.ui.wifi.WifiScanDialog
import com.lite.tvlauncher.util.NetworkUtils
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var appAdapter: AppAdapter
    private lateinit var appRepo: AppRepository
    private var onlyFavorites = false

    private val clockHandler = Handler(Looper.getMainLooper())
    private val clockFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val clockRunnable = object : Runnable {
        override fun run() {
            binding.tvClock.text = clockFormat.format(Date())
            val ip = NetworkUtils.getLocalIpAddress()
            binding.tvIpStatus.text = if (ip != null) "• $ip • QR" else "• Offline"
            clockHandler.postDelayed(this, 30_000L)
        }
    }

    private val refreshReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            loadApps()
        }
    }

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* izin diproses otomatis saat user membuka scan WiFi */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        appRepo = AppRepository(this)
        requestInitialPermissions()
        startWebServer()
        setupDock()
        setupActions()
        loadApps()
    }

    override fun onResume() {
        super.onResume()
        clockHandler.post(clockRunnable)
        val filter = IntentFilter(WebServerService.ACTION_REFRESH_APPS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(refreshReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(refreshReceiver, filter)
        }
        loadApps()
    }

    override fun onPause() {
        super.onPause()
        clockHandler.removeCallbacks(clockRunnable)
        runCatching { unregisterReceiver(refreshReceiver) }
    }

    private fun requestInitialPermissions() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) needed.add(Manifest.permission.ACCESS_FINE_LOCATION)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.NEARBY_WIFI_DEVICES)
                != PackageManager.PERMISSION_GRANTED
            ) needed.add(Manifest.permission.NEARBY_WIFI_DEVICES)
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isNotEmpty()) permLauncher.launch(needed.toTypedArray())
    }

    private fun startWebServer() {
        val serviceIntent = Intent(this, WebServerService::class.java)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
        }
    }

    private fun setupDock() {
        appAdapter = AppAdapter(
            onAppClick = { launchApp(it) },
            onAppFocused = { app ->
                binding.tvHeroTitle.text = app.label
                binding.tvHeroSubtitle.text = app.category
            }
        )
        binding.rvDockApps.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvDockApps.adapter = appAdapter
    }

    private fun setupActions() {
        binding.statusCapsule.setOnClickListener {
            CompanionDialog.show(this) { loadApps() }
        }
        binding.btnFilterToggle.setOnClickListener {
            onlyFavorites = !onlyFavorites
            binding.btnFilterToggle.text = if (onlyFavorites) "Favorit" else "Semua Aplikasi"
            loadApps()
        }
        binding.btnScanWifi.setOnClickListener { WifiScanDialog.show(this) }
        binding.btnWebControl.setOnClickListener {
            CompanionDialog.show(this) { loadApps() }
        }
        binding.btnSystemSettings.setOnClickListener {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun loadApps() {
        lifecycleScope.launch {
            val settings = (application as LauncherApp).settings
            appAdapter.animationsEnabled = settings.isAnimationsEnabled()
            val all = appRepo.getAllApps(
                favoritePackages = settings.getFavorites(),
                hiddenPackages = settings.getHidden(),
                includeHidden = false
            )
            val list = if (onlyFavorites) all.filter { it.isFavorite } else all
            appAdapter.submitList(list)
            list.firstOrNull()?.let { first ->
                binding.tvHeroTitle.text = first.label
                binding.tvHeroSubtitle.text = first.category
            }
        }
    }

    private fun launchApp(app: AppItem) {
        appRepo.getLaunchIntent(app.packageName)?.let { startActivity(it) }
    }
}
