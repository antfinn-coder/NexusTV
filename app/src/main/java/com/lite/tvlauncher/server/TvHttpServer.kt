package com.lite.tvlauncher.server

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import androidx.core.content.FileProvider
import com.lite.tvlauncher.data.local.SettingsStore
import com.lite.tvlauncher.data.repository.AppRepository
import com.lite.tvlauncher.data.repository.BackupRepository
import com.lite.tvlauncher.data.repository.WifiRepository
import com.lite.tvlauncher.util.NetworkUtils
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
private data class ApiAppDto(
    val packageName: String,
    val label: String,
    val category: String,
    val isFavorite: Boolean,
    val isHidden: Boolean
)

@Serializable
private data class ApiStatusDto(
    val ip: String,
    val port: Int,
    val freeStorageGb: Double,
    val totalApps: Int
)

class TvHttpServer(
    private val context: Context,
    private val settings: SettingsStore,
    private val port: Int,
    private val onDataChanged: () -> Unit
) : NanoHTTPD(port) {

    private val appRepo = AppRepository(context)
    private val wifiRepo = WifiRepository(context)
    private val backupRepo = BackupRepository(context, settings)
    private val json = Json { prettyPrint = false }

    override fun serve(session: IHTTPSession): Response {
        val uri = session.uri ?: "/"
        val method = session.method

        // Halaman utama Web Companion UI (tanpa PIN agar form login tampil)
        if (method == Method.GET && (uri == "/" || uri == "/index.html")) {
            return serveIndexHtml()
        }

        // Validasi PIN untuk semua endpoint /api/*
        if (uri.startsWith("/api/")) {
            val expectedPin = runBlocking { settings.getOrCreatePin() }
            val providedPin = session.headers["x-pin"]
                ?: session.parameters["pin"]?.firstOrNull()
            if (providedPin != expectedPin) {
                return jsonResponse(Response.Status.UNAUTHORIZED, """{"error":"PIN salah"}""")
            }
        }

        return runCatching {
            when {
                method == Method.GET && uri == "/api/status" -> handleStatus()
                method == Method.GET && uri == "/api/apps" -> handleGetApps()
                method == Method.POST && uri == "/api/launch" -> handleLaunch(session)
                method == Method.POST && uri == "/api/toggle-fav" -> handleToggleFav(session)
                method == Method.POST && uri == "/api/toggle-hide" -> handleToggleHide(session)
                method == Method.GET && uri == "/api/wifi" -> handleWifiScan()
                method == Method.GET && uri == "/api/backup" -> handleExportBackup()
                method == Method.POST && uri == "/api/restore" -> handleImportBackup(session)
                method == Method.POST && uri == "/api/reset" -> handleReset()
                method == Method.POST && uri == "/api/upload-apk" -> handleUploadApk(session)
                else -> jsonResponse(Response.Status.NOT_FOUND, """{"error":"Endpoint tidak ditemukan"}""")
            }
        }.getOrElse { err ->
            jsonResponse(
                Response.Status.INTERNAL_ERROR,
                """{"error":"${err.message?.replace("\"", "'") ?: "Kesalahan server"}"}"""
            )
        }
    }

    private fun serveIndexHtml(): Response {
        val html = context.assets.open("web/index.html").bufferedReader().use { it.readText() }
        return newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", html)
    }

    private fun handleStatus(): Response = runBlocking {
        val stat = StatFs(Environment.getDataDirectory().path)
        val freeGb = (stat.availableBytes / (1024.0 * 1024.0 * 1024.0))
        val apps = appRepo.getAllApps(
            favoritePackages = settings.getFavorites(),
            hiddenPackages = settings.getHidden(),
            includeHidden = true
        )
        val dto = ApiStatusDto(
            ip = NetworkUtils.getLocalIpAddress() ?: "-",
            port = port,
            freeStorageGb = kotlin.math.round(freeGb * 10.0) / 10.0,
            totalApps = apps.size
        )
        jsonResponse(Response.Status.OK, json.encodeToString(dto))
    }

    private fun handleGetApps(): Response = runBlocking {
        val apps = appRepo.getAllApps(
            favoritePackages = settings.getFavorites(),
            hiddenPackages = settings.getHidden(),
            includeHidden = true
        ).map {
            ApiAppDto(
                packageName = it.packageName,
                label = it.label,
                category = it.category,
                isFavorite = it.isFavorite,
                isHidden = it.isHidden
            )
        }
        jsonResponse(Response.Status.OK, json.encodeToString(apps))
    }

    private fun handleLaunch(session: IHTTPSession): Response {
        val pkg = session.parameters["pkg"]?.firstOrNull().orEmpty()
        val intent = appRepo.getLaunchIntent(pkg)
            ?: return jsonResponse(Response.Status.BAD_REQUEST, """{"error":"Aplikasi tidak ditemukan"}""")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return jsonResponse(Response.Status.OK, """{"ok":true}""")
    }

    private fun handleToggleFav(session: IHTTPSession): Response = runBlocking {
        val pkg = session.parameters["pkg"]?.firstOrNull().orEmpty()
        if (pkg.isBlank()) return@runBlocking jsonResponse(Response.Status.BAD_REQUEST, """{"error":"pkg kosong"}""")
        val current = settings.getFavorites().toMutableSet()
        if (!current.add(pkg)) current.remove(pkg)
        settings.setFavorites(current)
        onDataChanged()
        jsonResponse(Response.Status.OK, """{"ok":true}""")
    }

    private fun handleToggleHide(session: IHTTPSession): Response = runBlocking {
        val pkg = session.parameters["pkg"]?.firstOrNull().orEmpty()
        if (pkg.isBlank()) return@runBlocking jsonResponse(Response.Status.BAD_REQUEST, """{"error":"pkg kosong"}""")
        val current = settings.getHidden().toMutableSet()
        if (!current.add(pkg)) current.remove(pkg)
        settings.setHidden(current)
        onDataChanged()
        jsonResponse(Response.Status.OK, """{"ok":true}""")
    }

    private fun handleWifiScan(): Response {
        val list = wifiRepo.scanNearby()
        return jsonResponse(Response.Status.OK, json.encodeToString(list))
    }

    private fun handleExportBackup(): Response = runBlocking {
        val content = backupRepo.buildJsonString()
        newFixedLengthResponse(Response.Status.OK, "application/json; charset=utf-8", content).apply {
            addHeader("Content-Disposition", """attachment; filename="launcher_backup.json"""")
        }
    }

    private fun handleImportBackup(session: IHTTPSession): Response = runBlocking {
        val bodyMap = HashMap<String, String>()
        session.parseBody(bodyMap)
        val raw = bodyMap["postData"].orEmpty()
        val result = backupRepo.importAndApply(raw)
        if (result.isSuccess) {
            onDataChanged()
            jsonResponse(Response.Status.OK, """{"ok":true}""")
        } else {
            jsonResponse(Response.Status.BAD_REQUEST, """{"error":"Format JSON tidak valid"}""")
        }
    }

    private fun handleReset(): Response = runBlocking {
        backupRepo.resetAllDefaults()
        onDataChanged()
        jsonResponse(Response.Status.OK, """{"ok":true}""")
    }

    private fun handleUploadApk(session: IHTTPSession): Response {
        val files = HashMap<String, String>()
        session.parseBody(files)
        val tempPath = files["file"]
            ?: return jsonResponse(Response.Status.BAD_REQUEST, """{"error":"File APK tidak ditemukan"}""")

        val apkDir = File(context.cacheDir, "apks").apply { mkdirs() }
        val targetApk = File(apkDir, "sideload_app.apk")
        File(tempPath).copyTo(targetApk, overwrite = true)

        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            targetApk
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return jsonResponse(Response.Status.OK, """{"ok":true}""")
    }

    private fun jsonResponse(status: Response.Status, body: String): Response {
        return newFixedLengthResponse(status, "application/json; charset=utf-8", body)
    }
                      }
