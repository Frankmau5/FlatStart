package com.knrf.flatstart

import android.app.Application
import com.knrf.flatstart.data.AppRepository
import com.knrf.flatstart.data.LauncherStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class FlatStartApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val apps by lazy { AppRepository(this, appScope) }
    val store by lazy { LauncherStore(this) }
}
