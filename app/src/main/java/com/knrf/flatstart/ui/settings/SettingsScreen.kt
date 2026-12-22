package com.knrf.flatstart.ui.settings

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.knrf.flatstart.LauncherViewModel
import com.knrf.flatstart.badges.BadgeRepository
import com.knrf.flatstart.calendar.CalendarRepository
import com.knrf.flatstart.data.LauncherSettings
import com.knrf.flatstart.photos.PhotoRepository
import com.knrf.flatstart.ui.FlatButton
import com.knrf.flatstart.ui.FlatToggle
import com.knrf.flatstart.ui.flatClickable
import com.knrf.flatstart.ui.theme.Flat
import com.knrf.flatstart.ui.theme.FlatAccents
import com.knrf.flatstart.ui.theme.SemiLight
import com.knrf.flatstart.ui.theme.accentName

fun isDefaultHome(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= 29) {
        val rm = context.getSystemService(RoleManager::class.java)
        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) return rm.isRoleHeld(RoleManager.ROLE_HOME)
    }
    val home = context.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
    return home?.activityInfo?.packageName == context.packageName
}

@Composable
fun SettingsScreen(vm: LauncherViewModel, settings: LauncherSettings, onClose: () -> Unit) {
    val c = Flat.colors
    val ctx = LocalContext.current
    var notifGranted by remember { mutableStateOf(BadgeRepository.isAccessGranted(ctx)) }
    var photosGranted by remember { mutableStateOf(PhotoRepository.hasPermission(ctx)) }
    var calendarGranted by remember { mutableStateOf(CalendarRepository.hasPermission(ctx)) }
    var isHome by remember { mutableStateOf(isDefaultHome(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notifGranted = BadgeRepository.isAccessGranted(ctx)
        photosGranted = PhotoRepository.hasPermission(ctx)
        calendarGranted = CalendarRepository.hasPermission(ctx)
        isHome = isDefaultHome(ctx)
    }
    val requestPhotos = rememberSmartPermissionLauncher(PhotoRepository.permission) { photosGranted = it }
    val requestCalendar = rememberSmartPermissionLauncher(CalendarRepository.permission) { calendarGranted = it }
    val roleRequest = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { isHome = isDefaultHome(ctx) }
    var confirmReset by remember { mutableStateOf(false) }
    LaunchedEffect(confirmReset) {
        if (confirmReset) {
            delay(4_000)
            confirmReset = false
        }
    }

    BackHandler(onBack = onClose)

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .pointerInput(Unit) { detectTapGestures { } } // swallow touches
            .windowInsetsPadding(WindowInsets.systemBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .testTag("settings"),
    ) {
        Spacer(Modifier.height(18.dp))
        Text("FLATSTART", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text("start+theme", fontSize = 52.sp, fontWeight = FontWeight.Light, lineHeight = 58.sp)
        Spacer(Modifier.height(18.dp))

        Section("Background")
        Box(
            Modifier
                .fillMaxWidth()
                .border(2.dp, c.fg)
                .flatClickable { vm.updateSettings { it.copy(dark = !it.dark) } }
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("themeToggle"),
        ) { Text(if (settings.dark) "dark" else "light", fontSize = 18.sp) }

        Section("Accent color")
        Text(accentName(settings.accent), fontSize = 18.sp, color = c.accent, modifier = Modifier.padding(bottom = 8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlatAccents.chunked(5).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { a ->
                        val selected = a.argb == settings.accent
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .background(Color(a.argb))
                                .then(if (selected) Modifier.border(3.dp, c.fg) else Modifier)
                                .flatClickable { vm.updateSettings { it.copy(accent = a.argb) } }
                                .testTag("accent_${a.name}"),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        FlatToggle(
            "Show more tiles", "fit 6 medium tiles across instead of 4", settings.moreTiles,
            Modifier.testTag("moreTiles"),
        ) { v -> vm.updateSettings { it.copy(moreTiles = v) } }
        FlatToggle(
            "Monochrome app icons",
            if (Build.VERSION.SDK_INT >= 33) "use white themed icons when apps provide them" else "needs Android 13 or newer",
            settings.monochrome, enabled = Build.VERSION.SDK_INT >= 33,
        ) { v -> vm.updateSettings { it.copy(monochrome = v) } }
        FlatToggle(
            "Live notification previews",
            "show message & media details on flipping tiles; off shows counts only",
            settings.livePreviews,
            Modifier.testTag("livePreviews"),
        ) { v -> vm.updateSettings { it.copy(livePreviews = v) } }

        Section("Notification counts")
        Text(
            if (notifGranted) "on: tiles show how many notifications each app has"
            else "off: allow notification access to show counts on tiles",
            fontSize = 15.sp, color = c.subtle, modifier = Modifier.padding(bottom = 8.dp),
        )
        FlatButton(if (notifGranted) "manage access" else "allow access") { openNotificationAccess(ctx) }

        Section("Photos tile")
        Text(
            if (photosGranted) "on: the photos tile shows your latest pictures" else "off: allow photo access for a live photos tile",
            fontSize = 15.sp, color = c.subtle, modifier = Modifier.padding(bottom = 8.dp),
        )
        if (!photosGranted) FlatButton("allow photo access") { requestPhotos() }

        Section("Calendar tile")
        Text(
            if (calendarGranted) "on: the calendar tile flips to show your next event" else "off: allow calendar access to show upcoming events",
            fontSize = 15.sp, color = c.subtle, modifier = Modifier.padding(bottom = 8.dp),
        )
        if (!calendarGranted) FlatButton("allow calendar access") { requestCalendar() }

        Section("Home app")
        Text(
            if (isHome) "FlatStart is your home app" else "FlatStart is not your default home app yet",
            fontSize = 15.sp, color = c.subtle, modifier = Modifier.padding(bottom = 8.dp),
        )
        FlatButton(if (isHome) "change home app" else "set as default home app") { requestDefaultHome(ctx, roleRequest) }

        Section("Start screen")
        FlatButton(if (confirmReset) "tap again to reset" else "reset start screen") {
            if (confirmReset) {
                confirmReset = false
                vm.resetLayout()
                onClose()
            } else {
                confirmReset = true
            }
        }

        Spacer(Modifier.height(28.dp))
        Text("FlatStart ${appVersion(ctx)} · Selawik font (SIL OFL)", fontSize = 13.sp, color = c.subtle)
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun Section(title: String) {
    Text(title, fontSize = 18.sp, fontWeight = SemiLight, color = Flat.colors.subtle, modifier = Modifier.padding(top = 22.dp, bottom = 6.dp))
}
