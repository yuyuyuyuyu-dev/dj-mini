package dev.yuyuyuyuyu.djmini.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appearanceStore by preferencesDataStore(name = "appearance")

class WallpaperColorsSetting(
    context: Context,
) {
    private val store = context.applicationContext.appearanceStore

    val enabled: Flow<Boolean> = store.data.map { it[USE_WALLPAPER_COLORS] ?: false }

    suspend fun set(enabled: Boolean) {
        store.edit { it[USE_WALLPAPER_COLORS] = enabled }
    }

    private companion object {
        val USE_WALLPAPER_COLORS = booleanPreferencesKey("use_wallpaper_colors")
    }
}
