package com.knrf.flatstart.ui

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.knrf.flatstart.LauncherViewModel
import com.knrf.flatstart.data.TileKind
import com.knrf.flatstart.data.TileSpec
import com.knrf.flatstart.photos.PhotoRepository
import com.knrf.flatstart.ui.anim.TurnstileState
import com.knrf.flatstart.ui.applist.AppListScreen
import com.knrf.flatstart.ui.onboarding.WelcomeScreen
import com.knrf.flatstart.ui.settings.SettingsScreen
import com.knrf.flatstart.ui.start.StartEditState
import com.knrf.flatstart.ui.start.StartScreen
import com.knrf.flatstart.ui.theme.Flat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun Context.startSafely(intent: Intent): Boolean =
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

@Composable
fun LauncherRoot(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val c = Flat.colors
    val settings by vm.settings.collectAsStateWithLifecycle()
    val tiles by vm.tiles.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val appMap by vm.appMap.collectAsStateWithLifecycle()
    val badges by vm.badges.collectAsStateWithLifecycle()
    val liveData by vm.liveData.collectAsStateWithLifecycle()

    val pager = rememberPagerState { 2 }
    val startScroll = rememberScrollState()
    val edit = remember { StartEditState() }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var listResetTick by remember { mutableIntStateOf(0) }
    val turnstile = remember { TurnstileState() }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val paused = remember { BooleanArray(1) }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { paused[0] = true }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        paused[0] = false
        if (turnstile.isOut) scope.launch { turnstile.into() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { edit.editingId = null }

    val photoPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    fun launchWithTurnstile(key: Any, action: () -> Boolean) {
        if (turnstile.isAnimating) return
        scope.launch {
            keyboard?.hide()
            turnstile.out(key)
            if (!action()) {
                Toast.makeText(ctx, "Couldn't open that", Toast.LENGTH_SHORT).show()
                turnstile.into()
                return@launch
            }
            // Safety net: if nothing took over the screen, bring the tiles back.
            delay(1500)
            if (!paused[0] && turnstile.isOut) turnstile.into()
        }
    }

    fun openTile(spec: TileSpec) {
        when (val k = spec.kind) {
            is TileKind.App -> appMap[k.key]?.let { app -> launchWithTurnstile(spec.id) { vm.repo.launch(app) } }
            TileKind.Clock -> launchWithTurnstile(spec.id) { ctx.startSafely(Intent(AlarmClock.ACTION_SHOW_ALARMS)) }
            TileKind.Calendar -> launchWithTurnstile(spec.id) {
                val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
                    .appendPath(System.currentTimeMillis().toString()).build()
                ctx.startSafely(Intent(Intent.ACTION_VIEW, uri)) ||
                    ctx.startSafely(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))
            }
            TileKind.Photos -> if (!PhotoRepository.hasPermission(ctx)) {
                photoPerm.launch(PhotoRepository.permission)
            } else launchWithTurnstile(spec.id) {
                ctx.startSafely(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY)) ||
                    ctx.startSafely(Intent(Intent.ACTION_VIEW).setType("image/*"))
            }
        }
    }

    LaunchedEffect(Unit) {
        vm.homeEvents.collect {
            keyboard?.hide(); focus.clearFocus()
            when {
                showSettings -> showSettings = false
                edit.isEditing -> edit.editingId = null
                pager.currentPage != 0 -> { listResetTick++; pager.animateScrollToPage(0) }
                else -> startScroll.animateScrollTo(0)
            }
        }
    }
    LaunchedEffect(pager.currentPage) {
        if (pager.currentPage == 0) { keyboard?.hide(); focus.clearFocus() }
    }

    BackHandler {
        when {
            edit.isEditing -> edit.editingId = null
            pager.currentPage != 0 -> scope.launch { pager.animateScrollToPage(0) }
            else -> Unit // a launcher never closes on back
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .onSizeChanged { turnstile.screenW = it.width.toFloat(); turnstile.screenH = it.height.toFloat() },
    ) {
        HorizontalPager(
            state = pager,
            userScrollEnabled = !edit.isEditing,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize().testTag("pager"),
        ) { page ->
            if (page == 0) {
                tiles?.let { t ->
                    StartScreen(
                        vm = vm, tiles = t, appMap = appMap, badges = badges, liveData = liveData, settings = settings,
                        scroll = startScroll, edit = edit, turnstile = turnstile,
                        onOpenTile = ::openTile,
                        onOpenList = { scope.launch { pager.animateScrollToPage(1) } },
                        onOpenSettings = { showSettings = true },
                    )
                }
            } else {
                AppListScreen(
                    vm = vm, apps = apps, tiles = tiles, monochrome = settings.monochrome,
                    turnstile = turnstile, resetTick = listResetTick,
                    onLaunch = { app -> launchWithTurnstile(app.key) { vm.repo.launch(app) } },
                    onOpenSettings = { showSettings = true },
                    onPinned = {
                        scope.launch {
                            pager.animateScrollToPage(0)
                            delay(120)
                            startScroll.animateScrollTo(startScroll.maxValue)
                        }
                    },
                )
            }
        }

        AnimatedVisibility(
            visible = showSettings,
            enter = fadeIn(tween(200)) + slideInVertically(tween(260)) { it / 6 },
            exit = fadeOut(tween(150)),
        ) {
            SettingsScreen(vm, settings, onClose = { showSettings = false })
        }

        AnimatedVisibility(
            visible = !settings.onboarded,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(250)),
        ) {
            WelcomeScreen(onDone = { vm.updateSettings { it.copy(onboarded = true) } })
        }
    }
}
