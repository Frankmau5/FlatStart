package com.knrf.flatstart

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import com.knrf.flatstart.data.AppRepository
import com.knrf.flatstart.data.LauncherStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.Locale

class FlatStartApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val apps by lazy { AppRepository(this, appScope) }
    val store by lazy { LauncherStore(this) }

    private var lastLocale: Locale = Locale.getDefault()

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val current = newConfig.locales.get(0) ?: Locale.getDefault()
        if (current != lastLocale) {
            lastLocale = current
            apps.refresh()
        }
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            apps.clearIconCache()
        }
    }
}
