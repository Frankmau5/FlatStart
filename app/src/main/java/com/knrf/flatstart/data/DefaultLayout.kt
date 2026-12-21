package com.knrf.flatstart.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import android.provider.MediaStore
import android.provider.Settings
import java.util.UUID

/** First-run Start screen, resolved through standard intents so it works on any phone. */
object DefaultLayout {
    fun newId(): String = UUID.randomUUID().toString()

    fun build(context: Context, apps: List<AppInfo>): List<TileSpec> {
        val pm = context.packageManager
        val me = Process.myUserHandle()
        val mine = apps.filter { it.user == me }

        fun pkgFor(intent: Intent): String? {
            val ri = runCatching { pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) }.getOrNull()
            val ai = ri?.activityInfo ?: return null
            // "android" = the chooser (no default set)
            return if (ai.packageName == "android" || ai.name.contains("Resolver")) null else ai.packageName
        }

        fun category(c: String) = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, c)

        fun find(intent: Intent, vararg fallbacks: String): AppInfo? {
            val candidates = listOfNotNull(pkgFor(intent)) + fallbacks
            for (p in candidates) mine.firstOrNull { it.packageName == p }?.let { return it }
            return null
        }

        val used = HashSet<String>()
        val out = ArrayList<TileSpec>()
        fun add(app: AppInfo?, size: TileSize) {
            if (app != null && used.add(app.key)) out += TileSpec(newId(), TileKind.App(app.key), size)
        }

        add(find(Intent(Intent.ACTION_DIAL), "com.google.android.dialer", "com.android.dialer"), TileSize.MEDIUM)
        add(find(category(Intent.CATEGORY_APP_MESSAGING), "com.google.android.apps.messaging", "com.android.mms"), TileSize.MEDIUM)
        out += TileSpec(newId(), TileKind.Clock, TileSize.WIDE)
        out += TileSpec(newId(), TileKind.Photos, TileSize.MEDIUM)
        add(find(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), "com.android.camera2", "com.google.android.GoogleCamera"), TileSize.SMALL)
        add(find(category(Intent.CATEGORY_APP_BROWSER), "com.android.chrome"), TileSize.SMALL)
        add(find(Intent(Settings.ACTION_SETTINGS), "com.android.settings"), TileSize.SMALL)
        add(find(category(Intent.CATEGORY_APP_MARKET), "com.android.vending"), TileSize.SMALL)
        out += TileSpec(newId(), TileKind.Calendar, TileSize.WIDE)
        add(find(category(Intent.CATEGORY_APP_EMAIL), "com.google.android.gm"), TileSize.MEDIUM)
        add(find(category(Intent.CATEGORY_APP_MAPS), "com.google.android.apps.maps"), TileSize.MEDIUM)
        add(find(category(Intent.CATEGORY_APP_CONTACTS), "com.google.android.contacts", "com.android.contacts"), TileSize.MEDIUM)
        add(find(category(Intent.CATEGORY_APP_MUSIC), "com.google.android.apps.youtube.music"), TileSize.MEDIUM)
        return out
    }
}
