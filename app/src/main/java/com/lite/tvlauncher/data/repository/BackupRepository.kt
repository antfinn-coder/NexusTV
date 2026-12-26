package com.lite.tvlauncher.data.repository

import android.content.Context
import com.lite.tvlauncher.data.local.SettingsStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class LauncherBackup(
    val version: Int = 1,
    val favorites: List<String> = emptyList(),
    val hiddenPackages: List<String> = emptyList(),
    val animationsEnabled: Boolean = true,
    val webPort: Int = 8080
)

class BackupRepository(
    private val context: Context,
    private val settings: SettingsStore
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun getBackupFile(): File {
        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        return File(dir, "launcher_backup.json")
    }

    suspend fun exportCurrentConfig(): File {
        val payload = LauncherBackup(
            favorites = settings.getFavorites().toList().sorted(),
            hiddenPackages = settings.getHidden().toList().sorted(),
            animationsEnabled = settings.isAnimationsEnabled(),
            webPort = settings.getWebPort()
        )
        return getBackupFile().apply {
            writeText(json.encodeToString(payload))
        }
    }

    suspend fun buildJsonString(): String = exportCurrentConfig().readText()

    suspend fun importAndApply(rawJson: String): Result<LauncherBackup> = runCatching {
        val parsed = json.decodeFromString<LauncherBackup>(rawJson)
        require(parsed.webPort in 1024..65535) { "Port web server tidak valid" }

        settings.setFavorites(parsed.favorites.toSet())
        settings.setHidden(parsed.hiddenPackages.toSet())
        settings.setAnimations(parsed.animationsEnabled)
        settings.setWebPort(parsed.webPort)

        getBackupFile().writeText(json.encodeToString(parsed))
        parsed
    }

    suspend fun resetAllDefaults() {
        settings.clearAll()
        getBackupFile().delete()
    }
}
