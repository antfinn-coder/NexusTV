package com.lite.tvlauncher.server

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.lite.tvlauncher.LauncherApp
import com.lite.tvlauncher.util.NetworkUtils
import kotlinx.coroutines.runBlocking

class WebServerService : Service() {

    companion object {
        const val ACTION_REFRESH_APPS = "com.lite.tvlauncher.ACTION_REFRESH_APPS"
        private const val CHANNEL_ID = "lite_tv_server_channel"
        private const val NOTIF_ID = 1001
    }

    private var server: TvHttpServer? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val settings = (application as LauncherApp).settings
        val port = runBlocking { settings.getWebPort() }
        val ip = NetworkUtils.getLocalIpAddress() ?: "Offline"

        startForeground(NOTIF_ID, buildNotification("Aktif di http://$ip:$port"))

        if (server == null) {
            server = TvHttpServer(
                context = this,
                settings = settings,
                port = port,
                onDataChanged = {
                    sendBroadcast(Intent(ACTION_REFRESH_APPS).setPackage(packageName))
                }
            )
            runCatching { server?.start(5000, false) }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { server?.stop() }
        server = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Kontrol WiFi Lite TV",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Lite TV Web Server")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setOngoing(true)
            .build()
    }
}
