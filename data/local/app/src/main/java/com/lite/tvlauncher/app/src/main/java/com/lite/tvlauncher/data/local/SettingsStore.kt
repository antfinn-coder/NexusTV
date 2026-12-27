package com.lite.tvlauncher.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.random.Random

private val Context.dataStore by preferencesDataStore(name = "lite_tv_settings")

class SettingsStore(private val context: Context) {

    private object Keys {
        val FAVORITES = stringSetPreferencesKey("favorites")
        val HIDDEN = stringSetPreferencesKey("hidden")
        val ANIMATIONS = booleanPreferencesKey("animations")
        val WEB_PORT = intPreferencesKey("web_port")
        val WEB_PIN = stringPreferencesKey("web_pin")
    }

    val favoritesFlow: Flow<Set<String>> = context.dataStore.data.map { it[Keys.FAVORITES].orEmpty() }
    val hiddenFlow: Flow<Set<String>> = context.dataStore.data.map { it[Keys.HIDDEN].orEmpty() }
    val animationsFlow: Flow<Boolean> = context.dataStore.data.map { it[Keys.ANIMATIONS] ?: true }
    val webPortFlow: Flow<Int> = context.dataStore.data.map { it[Keys.WEB_PORT] ?: 8080 }

    suspend fun getFavorites(): Set<String> = favoritesFlow.first()
    suspend fun getHidden(): Set<String> = hiddenFlow.first()
    suspend fun isAnimationsEnabled(): Boolean = animationsFlow.first()
    suspend fun getWebPort(): Int = webPortFlow.first()

    suspend fun getOrCreatePin(): String {
        val current = context.dataStore.data.first()[Keys.WEB_PIN]
        if (!current.isNullOrBlank()) return current
        val pin = Random.nextInt(1000, 9999).toString()
        context.dataStore.edit { it[Keys.WEB_PIN] = pin }
        return pin
    }

    suspend fun setFavorites(packages: Set<String>) {
        context.dataStore.edit { it[Keys.FAVORITES] = packages }
    }

    suspend fun setHidden(packages: Set<String>) {
        context.dataStore.edit { it[Keys.HIDDEN] = packages }
    }

    suspend fun setAnimations(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ANIMATIONS] = enabled }
    }

    suspend fun setWebPort(port: Int) {
        context.dataStore.edit { it[Keys.WEB_PORT] = port }
    }

    suspend fun clearAll() {
        context.dataStore.edit { it.clear() }
    }
}
