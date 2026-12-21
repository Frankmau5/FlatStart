package com.knrf.flatstart.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import com.knrf.flatstart.badges.BadgeRepository
import com.knrf.flatstart.calendar.CalendarRepository
import com.knrf.flatstart.photos.PhotoRepository
import com.knrf.flatstart.ui.FlatButton
import com.knrf.flatstart.ui.flatClickable
import com.knrf.flatstart.ui.settings.isDefaultHome
import com.knrf.flatstart.ui.settings.openNotificationAccess
import com.knrf.flatstart.ui.settings.requestDefaultHome
import com.knrf.flatstart.ui.theme.Flat
import com.knrf.flatstart.ui.theme.SemiLight

/** First-run setup. Every step is optional; "get started" closes it for good. */
@Composable
fun WelcomeScreen(onDone: () -> Unit) {
    val c = Flat.colors
    val ctx = LocalContext.current
    var isHome by remember { mutableStateOf(isDefaultHome(ctx)) }
    var notif by remember { mutableStateOf(BadgeRepository.isAccessGranted(ctx)) }
    var calendar by remember { mutableStateOf(CalendarRepository.hasPermission(ctx)) }
    var photos by remember { mutableStateOf(PhotoRepository.hasPermission(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isHome = isDefaultHome(ctx)
        notif = BadgeRepository.isAccessGranted(ctx)
        calendar = CalendarRepository.hasPermission(ctx)
        photos = PhotoRepository.hasPermission(ctx)
    }
    val roleRequest = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { isHome = isDefaultHome(ctx) }
    val calendarPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { calendar = it }
    val photoPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { photos = it }

    BackHandler(onBack = onDone)

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .pointerInput(Unit) { detectTapGestures { } }
            .windowInsetsPadding(WindowInsets.systemBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .testTag("welcome"),
    ) {
        Spacer(Modifier.height(18.dp))
        Text("FLATSTART", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text("welcome", fontSize = 60.sp, fontWeight = FontWeight.Light, lineHeight = 64.sp)
        Text(
            "A tile home screen for Android. Here's a quick setup. Every step is optional, and you can change them later in settings.",
            fontSize = 16.sp, color = c.subtle, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )

        Step(
            title = "Make FlatStart your home screen",
            body = "So the Home button brings you back to your tiles.",
            done = isHome, action = "set as home", tag = "stepHome",
        ) { requestDefaultHome(ctx, roleRequest) }
        Step(
            title = "Live tiles",
            body = "Let tiles show notification counts, message previews and what's playing. Everything stays on your phone.",
            done = notif, action = "allow notification access", tag = "stepNotif",
        ) { openNotificationAccess(ctx) }
        Step(
            title = "Calendar tile",
            body = "Show your next event on the calendar tile.",
            done = calendar, action = "allow calendar", tag = "stepCalendar",
        ) { calendarPerm.launch(CalendarRepository.permission) }
        Step(
            title = "Photos tile",
            body = "Show a slideshow of your latest pictures.",
            done = photos, action = "allow photos", tag = "stepPhotos",
        ) { photoPerm.launch(PhotoRepository.permission) }

        Spacer(Modifier.height(28.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .background(c.accent)
                .flatClickable(onClick = onDone)
                .padding(vertical = 14.dp)
                .testTag("getStarted"),
            contentAlignment = Alignment.Center,
        ) {
            Text("get started", color = Color.White, fontSize = 20.sp, fontWeight = SemiLight)
        }
        Text(
            "Tip: long-press a tile to move, resize or unpin it. Swipe left for all your apps.",
            fontSize = 14.sp, color = c.subtle, modifier = Modifier.padding(top = 14.dp, bottom = 28.dp),
        )
    }
}

@Composable
private fun Step(title: String, body: String, done: Boolean, action: String, tag: String, onAction: () -> Unit) {
    val c = Flat.colors
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).testTag(tag)) {
        Text(title, fontSize = 20.sp, fontWeight = SemiLight)
        Text(body, fontSize = 15.sp, color = c.subtle, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
        if (done) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Check, null, tint = c.accent, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(6.dp))
                Text("done", fontSize = 17.sp, color = c.accent)
            }
        } else {
            FlatButton(action, onClick = onAction)
        }
    }
}
