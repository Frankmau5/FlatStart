package com.knrf.flatstart.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Immutable
data class AppInfo(
    /** Stable id: "pkg/.Activity#userSerial". */
    val key: String,
    val label: String,
    val packageName: String,
    val component: ComponentName,
    val user: UserHandle,
    val isSystem: Boolean,
    val isWork: Boolean,
)

/** Installed launchable apps, kept live through [LauncherApps.Callback]. */
class AppRepository(context: Context, private val scope: CoroutineScope) {
    private val ctx = context.applicationContext
    private val launcherApps = ctx.getSystemService(LauncherApps::class.java)
    private val userManager = ctx.getSystemService(UserManager::class.java)

    private val lock = Any()
    private val infos = HashMap<String, LauncherActivityInfo>()
    private val iconCache = LruCache<String, ImageBitmap>(250)

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    /** Emits (packageName, userSerial) when an app is uninstalled. */
    private val _removed = MutableSharedFlow<Pair<String, Long>>(extraBufferCapacity = 16)
    val removedApps: SharedFlow<Pair<String, Long>> = _removed.asSharedFlow()

    /** Bumped when icons may have changed (app update), so composables reload them. */
    private val _iconVersion = MutableStateFlow(0)
    val iconVersion: StateFlow<Int> = _iconVersion.asStateFlow()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            invalidateIcons(packageName)
            _removed.tryEmit(packageName to userManager.getSerialNumberForUser(user))
            refresh()
        }
        override fun onPackageAdded(packageName: String, user: UserHandle) = refresh()
        override fun onPackageChanged(packageName: String, user: UserHandle) {
            invalidateIcons(packageName); refresh()
        }
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = refresh()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = refresh()
    }

    private var refreshJob: Job? = null

    init {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        refresh()
    }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = scope.launch(Dispatchers.Default) {
            val me = Process.myUserHandle()
            val list = ArrayList<AppInfo>()
            val map = HashMap<String, LauncherActivityInfo>()
            for (user in userManager.userProfiles) {
                val acts = runCatching { launcherApps.getActivityList(null, user) }.getOrDefault(emptyList())
                val serial = userManager.getSerialNumberForUser(user)
                for (a in acts) {
                    val cn = a.componentName
                    if (cn.packageName == ctx.packageName) continue
                    val key = "${cn.flattenToString()}#$serial"
                    map[key] = a
                    list += AppInfo(
                        key = key,
                        label = a.label?.toString()?.trim().orEmpty().ifEmpty { cn.packageName },
                        packageName = cn.packageName,
                        component = cn,
                        user = user,
                        isSystem = (a.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                        isWork = user != me,
                    )
                }
            }
            synchronized(lock) { infos.clear(); infos.putAll(map) }
            _apps.value = list
            _loaded.value = true
        }
    }

    fun clearIconCache() {
        iconCache.evictAll()
    }

    private fun invalidateIcons(packageName: String) {
        iconCache.snapshot().keys.filter { it.startsWith("$packageName/") }.forEach { iconCache.remove(it) }
        _iconVersion.value++
    }

    private fun cacheKey(key: String, sizePx: Int, mono: Boolean) = "$key|$sizePx|$mono"

    fun cachedIcon(key: String, sizePx: Int, monochrome: Boolean): ImageBitmap? =
        iconCache.get(cacheKey(key, sizePx, monochrome))

    /** Renders the app icon to a bitmap. Call off the main thread. */
    fun loadIcon(key: String, sizePx: Int, monochrome: Boolean): ImageBitmap? {
        if (sizePx <= 0) return null
        val ck = cacheKey(key, sizePx, monochrome)
        iconCache.get(ck)?.let { return it }
        val info = synchronized(lock) { infos[key] } ?: return null
        val d = runCatching { info.getIcon(ctx.resources.displayMetrics.densityDpi) }.getOrNull() ?: return null
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val mono = if (monochrome && Build.VERSION.SDK_INT >= 33 && d is AdaptiveIconDrawable) d.monochrome else null
        if (mono != null) {
            // Adaptive layers are 108 units with a 72 unit visible area.
            val m = mono.mutate()
            m.setTint(Color.WHITE)
            val inset = sizePx / 4
            m.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
            m.draw(canvas)
        } else {
            d.setBounds(0, 0, sizePx, sizePx)
            d.draw(canvas)
        }
        return bmp.asImageBitmap().also { iconCache.put(ck, it) }
    }

    fun launch(app: AppInfo): Boolean =
        runCatching { launcherApps.startMainActivity(app.component, app.user, null, null) }.isSuccess

    fun openAppInfo(app: AppInfo): Boolean =
        runCatching { launcherApps.startAppDetailsActivity(app.component, app.user, null, null) }.isSuccess
}
