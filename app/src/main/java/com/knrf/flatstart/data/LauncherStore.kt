package com.knrf.flatstart.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

data class LauncherSettings(
    val accent: Long = 0xFF0050EF, // cobalt
    val dark: Boolean = true,
    val moreTiles: Boolean = false,
    val monochrome: Boolean = false,
    val livePreviews: Boolean = true,
    val onboarded: Boolean = false,
)

private val Context.flatStore by preferencesDataStore(
    name = "flatstart",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class LauncherStore(context: Context) {
    private val ds = context.applicationContext.flatStore

    private object K {
        val ACCENT = longPreferencesKey("accent")
        val DARK = booleanPreferencesKey("dark")
        val MORE = booleanPreferencesKey("more_tiles")
        val MONO = booleanPreferencesKey("monochrome")
        val PREVIEWS = booleanPreferencesKey("live_previews")
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val TILES = stringPreferencesKey("tiles")
    }

    private val safeData: Flow<Preferences> = ds.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    private fun read(p: Preferences) = LauncherSettings(
        accent = p[K.ACCENT] ?: LauncherSettings().accent,
        dark = p[K.DARK] ?: true,
        moreTiles = p[K.MORE] ?: false,
        monochrome = p[K.MONO] ?: false,
        livePreviews = p[K.PREVIEWS] ?: true,
        onboarded = p[K.ONBOARDED] ?: false,
    )

    val settings: Flow<LauncherSettings> = safeData.map(::read)

    suspend fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        runCatching {
            ds.edit { p ->
                val n = transform(read(p))
                p[K.ACCENT] = n.accent
                p[K.DARK] = n.dark
                p[K.MORE] = n.moreTiles
                p[K.MONO] = n.monochrome
                p[K.PREVIEWS] = n.livePreviews
                p[K.ONBOARDED] = n.onboarded
            }
        }
    }

    suspend fun loadTiles(): List<TileSpec>? =
        runCatching { safeData.first()[K.TILES]?.let(TileJson::decode) }.getOrNull()

    suspend fun saveTiles(tiles: List<TileSpec>) {
        runCatching { ds.edit { it[K.TILES] = TileJson.encode(tiles) } }
    }
}
