package com.knrf.flatstart

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.knrf.flatstart.badges.AppLiveData
import com.knrf.flatstart.badges.BadgeRepository
import com.knrf.flatstart.data.AppInfo
import com.knrf.flatstart.data.AppRepository
import com.knrf.flatstart.data.DefaultLayout
import com.knrf.flatstart.data.LauncherSettings
import com.knrf.flatstart.data.TileKind
import com.knrf.flatstart.data.TileSize
import com.knrf.flatstart.data.TileSpec
import com.knrf.flatstart.data.nextSize
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val flatApp = app as FlatStartApp
    val repo: AppRepository = flatApp.apps
    private val store = flatApp.store

    // Read once synchronously so the first frame already has the right theme (tiny file).
    val settings: StateFlow<LauncherSettings> = store.settings.stateIn(
        viewModelScope, SharingStarted.Eagerly, runBlocking { store.settings.first() },
    )

    val apps: StateFlow<List<AppInfo>> = repo.apps
    val appMap: StateFlow<Map<String, AppInfo>> = repo.apps
        .map { list -> list.associateBy { it.key } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, repo.apps.value.associateBy { it.key })
    val badges: StateFlow<Map<String, Int>> = BadgeRepository.counts
    val liveData: StateFlow<Map<String, AppLiveData>> = BadgeRepository.liveData

    private val _tiles = MutableStateFlow<List<TileSpec>?>(null)
    val tiles: StateFlow<List<TileSpec>?> = _tiles.asStateFlow()

    private val _home = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val homeEvents: SharedFlow<Unit> = _home.asSharedFlow()

    init {
        viewModelScope.launch {
            val saved = store.loadTiles()
            if (saved != null) {
                _tiles.value = saved
            } else {
                repo.loaded.first { it }
                setTiles(DefaultLayout.build(getApplication(), repo.apps.value))
            }
        }
        viewModelScope.launch {
            repo.removedPackages.collect { pkg ->
                val cur = _tiles.value ?: return@collect
                val kept = cur.filterNot { (it.kind as? TileKind.App)?.key?.substringBefore('/') == pkg }
                if (kept.size != cur.size) setTiles(kept)
            }
        }
    }

    private fun setTiles(tiles: List<TileSpec>, persist: Boolean = true) {
        _tiles.value = tiles
        if (persist) viewModelScope.launch { store.saveTiles(tiles) }
    }

    private val current get() = _tiles.value.orEmpty()

    fun pin(app: AppInfo) {
        if (current.any { (it.kind as? TileKind.App)?.key == app.key }) return
        setTiles(current + TileSpec(DefaultLayout.newId(), TileKind.App(app.key), TileSize.MEDIUM))
    }

    fun unpin(id: String) = setTiles(current.filterNot { it.id == id })

    fun unpinApp(key: String) = setTiles(current.filterNot { (it.kind as? TileKind.App)?.key == key })

    fun resize(id: String) = setTiles(current.map { if (it.id == id) it.copy(size = it.nextSize()) else it })

    /** Live reorder while dragging (not persisted until [commitTiles]). */
    fun moveTile(id: String, targetId: String) {
        val list = current.toMutableList()
        val from = list.indexOfFirst { it.id == id }
        val to = list.indexOfFirst { it.id == targetId }
        if (from < 0 || to < 0 || from == to) return
        list.add(to, list.removeAt(from))
        setTiles(list, persist = false)
    }

    fun commitTiles() = setTiles(current)

    fun resetLayout() = setTiles(DefaultLayout.build(getApplication(), repo.apps.value))

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { store.updateSettings(transform) }
    }

    fun onHomePressed() { _home.tryEmit(Unit) }
}
