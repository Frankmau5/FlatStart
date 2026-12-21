package com.knrf.flatstart.ui.settings

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.result.ActivityResultLauncher
import com.knrf.flatstart.badges.BadgeNotificationListener

/** Opens the system page where the user can let FlatStart read notifications. */
fun openNotificationAccess(ctx: Context) {
    val intent = if (Build.VERSION.SDK_INT >= 30) {
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
            ComponentName(ctx, BadgeNotificationListener::class.java).flattenToString(),
        )
    } else Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    runCatching { ctx.startActivity(intent) }
        .onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } }
}

/** Asks Android to make FlatStart the home app, or opens the home-app picker. */
fun requestDefaultHome(ctx: Context, roleRequest: ActivityResultLauncher<Intent>) {
    val rm = if (Build.VERSION.SDK_INT >= 29) ctx.getSystemService(RoleManager::class.java) else null
    if (rm != null && Build.VERSION.SDK_INT >= 29 && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
        roleRequest.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
    } else {
        runCatching { ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
    }
}

fun appVersion(ctx: Context): String =
    runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty()
