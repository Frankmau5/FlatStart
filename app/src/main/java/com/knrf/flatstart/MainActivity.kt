package com.knrf.flatstart

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knrf.flatstart.ui.LauncherRoot
import com.knrf.flatstart.ui.LocalAppRepository
import com.knrf.flatstart.ui.theme.FlatTheme

class MainActivity : ComponentActivity() {
    private val vm: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = (application as FlatStartApp).apps
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            LaunchedEffect(settings.dark) {
                val t = Color.TRANSPARENT
                enableEdgeToEdge(
                    statusBarStyle = if (settings.dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t),
                    navigationBarStyle = if (settings.dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t),
                )
                window.setBackgroundDrawable(ColorDrawable(if (settings.dark) Color.BLACK else Color.WHITE))
            }
            CompositionLocalProvider(LocalAppRepository provides repo) {
                FlatTheme(settings) { LauncherRoot(vm) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home pressed while we are already in front (same check Launcher3 uses).
        val alreadyHome = hasWindowFocus() &&
            (intent.flags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT) != Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT
        if (alreadyHome && intent.hasCategory(Intent.CATEGORY_HOME)) vm.onHomePressed()
    }
}
