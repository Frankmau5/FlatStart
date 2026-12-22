package com.knrf.flatstart.ui.settings

import android.app.Activity
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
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

/** Opens Android's App Info screen for FlatStart (fallback when a permission is permanently denied). */
fun openAppSettings(ctx: Context) {
    runCatching {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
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

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Requests a runtime permission; if Android auto-denies it immediately without showing a dialog
 * (permanently denied), opens FlatStart's App Info screen so the user can grant it there.
 */
@Composable
fun rememberSmartPermissionLauncher(permission: String, onResult: (Boolean) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val activity = remember(ctx) { ctx.findActivity() }
    val state = remember { LongArray(2) } // [0] = startedAtMs, [1] = hadRationaleBefore (0/1)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onResult(granted)
        if (!granted) {
            val elapsed = SystemClock.elapsedRealtime() - state[0]
            val hadRationale = state[1] == 1L
            val hasRationaleNow = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, permission)
            } == true
            if (!hadRationale && !hasRationaleNow && elapsed < 400L) {
                openAppSettings(ctx)
            }
        }
    }
    return {
        state[0] = SystemClock.elapsedRealtime()
        state[1] = if (activity?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, permission) } == true) 1L else 0L
        launcher.launch(permission)
    }
}
