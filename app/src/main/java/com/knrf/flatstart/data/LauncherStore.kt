package com.knrf.flatstart.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class LauncherSettings(
    val accent: Long = 0xFF0050EF, // cobalt
    val dark: Boolean = true,
    val moreTiles: Boolean = false,
    val monochrome: Boolean = false,
    val livePreviews: Boolean = true,
    val onboarded: Boolean = false,
)

private val Context.flatStore by preferencesDataStore(name = "flatstart")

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

    private fun read(p: Preferences) = LauncherSettings(
        accent = p[K.ACCENT] ?: LauncherSettings().accent,
        dark = p[K.DARK] ?: true,
        moreTiles = p[K.MORE] ?: false,
        monochrome = p[K.MONO] ?: false,
        livePreviews = p[K.PREVIEWS] ?: true,
        onboarded = p[K.ONBOARDED] ?: false,
    )

    val settings: Flow<LauncherSettings> = ds.data.map(::read)

    suspend fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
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

    suspend fun loadTiles(): List<TileSpec>? = ds.data.first()[K.TILES]?.let(TileJson::decode)

    suspend fun saveTiles(tiles: List<TileSpec>) {
        ds.edit { it[K.TILES] = TileJson.encode(tiles) }
    }
}
