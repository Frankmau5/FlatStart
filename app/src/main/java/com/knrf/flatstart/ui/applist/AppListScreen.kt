package com.knrf.flatstart.ui.applist

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.knrf.flatstart.LauncherViewModel
import com.knrf.flatstart.data.AlphaIndex
import com.knrf.flatstart.data.AppInfo
import com.knrf.flatstart.data.TileKind
import com.knrf.flatstart.data.TileSpec
import com.knrf.flatstart.ui.AppIconImage
import com.knrf.flatstart.ui.CircleIconButton
import com.knrf.flatstart.ui.anim.TurnstileState
import com.knrf.flatstart.ui.anim.turnstile
import com.knrf.flatstart.ui.flatClickable
import com.knrf.flatstart.ui.rememberAppIcon
import com.knrf.flatstart.ui.theme.Flat
import com.knrf.flatstart.ui.theme.Selawik
import com.knrf.flatstart.ui.theme.SemiLight
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class MenuTarget(val app: AppInfo, val y: Float)

@Composable
fun AppListScreen(
    vm: LauncherViewModel,
    apps: List<AppInfo>,
    tiles: List<TileSpec>?,
    monochrome: Boolean,
    turnstile: TurnstileState,
    resetTick: Int,
    isVisible: Boolean,
    onLaunch: (AppInfo) -> Unit,
    onOpenSettings: () -> Unit,
    onPinned: () -> Unit,
) {
    val ctx = LocalContext.current
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var jumpOpen by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf<MenuTarget?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(isVisible) {
        if (!isVisible) { jumpOpen = false; menu = null }
    }
    LaunchedEffect(resetTick) {
        if (resetTick > 0) {
            query = ""; jumpOpen = false; menu = null
            keyboard?.hide(); focus.clearFocus()
            listState.scrollToItem(0)
        }
    }
    BackHandler(enabled = isVisible && (jumpOpen || menu != null || query.isNotEmpty())) {
        when {
            menu != null -> menu = null
            jumpOpen -> jumpOpen = false
            else -> { query = ""; keyboard?.hide(); focus.clearFocus() }
        }
    }

    val sections = remember(apps) { AlphaIndex.group(apps) { it.label } }
    val headerIndex = remember(sections) {
        var i = 0
        sections.associate { s -> (s.letter to i).also { i += 1 + s.items.size } }
    }
    val results = remember(sections, query) {
        if (query.isBlank()) emptyList() else sections.flatMap { it.items }.filter { AlphaIndex.matches(it.label, query) }
    }
    val pinned = remember(tiles) { tiles.orEmpty().mapNotNull { (it.kind as? TileKind.App)?.key }.toSet() }
    val navPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
            Spacer(Modifier.height(14.dp))
            SearchRow(
                query = query,
                onQuery = { query = it },
                onSearch = { results.firstOrNull()?.let { focus.clearFocus(); onLaunch(it) } },
                onSettings = onOpenSettings,
                turnstile = turnstile,
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().testTag("appList"),
                contentPadding = PaddingValues(top = 8.dp, bottom = navPad + 24.dp),
            ) {
                if (query.isBlank()) {
                    sections.forEach { s ->
                        item(key = "h_${s.letter}") {
                            LetterHeader(s.letter, turnstile) { focus.clearFocus(); jumpOpen = true }
                        }
                        items(s.items, key = { it.key }) { app ->
                            AppRow(
                                app, monochrome, turnstile,
                                onClick = { onLaunch(app) },
                                onLongClick = { y -> keyboard?.hide(); focus.clearFocus(); menu = MenuTarget(app, y) },
                            )
                        }
                    }
                } else {
                    items(results, key = { it.key }) { app ->
                        AppRow(
                            app, monochrome, turnstile,
                            onClick = { keyboard?.hide(); focus.clearFocus(); onLaunch(app) },
                            onLongClick = { y -> keyboard?.hide(); focus.clearFocus(); menu = MenuTarget(app, y) },
                        )
                    }
                    if (results.isEmpty()) item {
                        Text(
                            "no apps match \"$query\"", color = Flat.colors.subtle, fontSize = 18.sp,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        }

        if (jumpOpen) {
            JumpGrid(
                available = headerIndex.keys,
                onPick = { l ->
                    jumpOpen = false
                    headerIndex[l]?.let { scope.launch { listState.scrollToItem(it) } }
                },
                onDismiss = { jumpOpen = false },
            )
        }

        menu?.let { m ->
            val isPinned = m.app.key in pinned
            AppContextMenu(
                anchorY = m.y,
                items = buildList {
                    if (isPinned) add("unpin from start" to { vm.unpinApp(m.app.key) })
                    else add("pin to start" to { vm.pin(m.app); onPinned() })
                    add("app info" to { vm.repo.openAppInfo(m.app); Unit })
                    if (!m.app.isSystem && !m.app.isWork) add("uninstall" to {
                        runCatching {
                            ctx.startActivity(
                                Intent(Intent.ACTION_DELETE, Uri.fromParts("package", m.app.packageName, null))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                        Unit
                    })
                },
                onDismiss = { menu = null },
            )
        }
    }
}

@Composable
private fun SearchRow(query: String, onQuery: (String) -> Unit, onSearch: () -> Unit, onSettings: () -> Unit, turnstile: TurnstileState) {
    val c = Flat.colors
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).turnstile(turnstile),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            textStyle = TextStyle(fontFamily = Selawik, fontSize = 18.sp, color = if (focused) Color.Black else c.fg),
            cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused }.testTag("search"),
            decorationBox = { inner ->
                val contentColor = if (focused) Color.Black else c.subtle
                Row(
                    Modifier
                        .height(42.dp)
                        .background(if (focused) Color.White else Color.Transparent)
                        .border(2.dp, if (focused) (if (c.dark) Color.White else Color.Black) else c.subtle)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Search, null, tint = contentColor, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text("search", color = contentColor, fontSize = 18.sp)
                        inner()
                    }
                    if (query.isNotEmpty()) Icon(
                        Icons.Default.Close, "clear", tint = contentColor,
                        modifier = Modifier.size(20.dp).clickable { onQuery("") },
                    )
                }
            },
        )
        Spacer(Modifier.width(12.dp))
        CircleIconButton(Icons.Default.Settings, "launcher settings", Modifier.testTag("openSettings")) { onSettings() }
    }
}

@Composable
private fun LetterHeader(letter: String, turnstile: TurnstileState, onClick: () -> Unit) {
    val c = Flat.colors
    Box(
        Modifier
            .padding(start = 20.dp, top = 12.dp, bottom = 6.dp)
            .turnstile(turnstile)
            .size(50.dp)
            .border(2.dp, c.accent)
            .flatClickable(onClick = onClick)
            .testTag("header_$letter"),
    ) {
        Text(
            letter, fontSize = 28.sp, fontWeight = FontWeight.Light,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 6.dp, bottom = 2.dp),
        )
    }
}

@Composable
private fun AppRow(app: AppInfo, monochrome: Boolean, turnstile: TurnstileState, onClick: () -> Unit, onLongClick: (Float) -> Unit) {
    val c = Flat.colors
    val bottomY = remember { FloatArray(1) }
    val iconPx = with(LocalDensity.current) { 36.dp.roundToPx() }
    val icon = rememberAppIcon(app.key, iconPx, monochrome)
    Row(
        Modifier
            .fillMaxWidth()
            .turnstile(turnstile, app.key)
            .onGloballyPositioned { bottomY[0] = it.positionInRoot().y + it.size.height }
            .flatClickable(onLongClick = { onLongClick(bottomY[0]) }, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 5.dp)
            .testTag("app_${app.packageName}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(50.dp).background(c.accent), contentAlignment = Alignment.Center) {
            AppIconImage(icon, 36.dp)
        }
        Spacer(Modifier.width(14.dp))
        Text(
            app.label, fontSize = 21.sp, fontWeight = SemiLight, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (app.isWork) {
            Spacer(Modifier.width(8.dp))
            Text(
                "work", fontSize = 12.sp, color = c.subtle,
                modifier = Modifier.border(1.dp, c.subtle).padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun JumpGrid(available: Set<String>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val c = Flat.colors
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(220, easing = LinearOutSlowInEasing)) }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = appear.value }
            .background(c.bg.copy(alpha = 0.94f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(16.dp)
            .testTag("jumpGrid"),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints {
            val gap = 8.dp
            val rows = AlphaIndex.ALL.chunked(4)
            val cell = min((maxWidth - gap * 3) / 4, (maxHeight - gap * (rows.size - 1)) / rows.size)
            Column(
                verticalArrangement = Arrangement.spacedBy(gap),
                modifier = Modifier.graphicsLayer {
                    val s = 1.15f - 0.15f * appear.value
                    scaleX = s; scaleY = s
                },
            ) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        row.forEach { l ->
                            val on = l in available
                            Box(
                                Modifier
                                    .size(cell)
                                    .background(if (on) c.accent else c.panel)
                                    .then(if (on) Modifier.flatClickable { onPick(l) } else Modifier)
                                    .testTag("jump_$l"),
                            ) {
                                Text(
                                    l, fontSize = 32.sp, fontWeight = FontWeight.Light,
                                    color = if (on) Color.White else c.subtle,
                                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppContextMenu(anchorY: Float, items: List<Pair<String, () -> Unit>>, onDismiss: () -> Unit) {
    val c = Flat.colors
    var menuH by remember { mutableIntStateOf(0) }
    val navPx = with(LocalDensity.current) { WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().toPx() }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(c.bg.copy(alpha = 0.6f))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
    ) {
        val maxH = constraints.maxHeight
        Column(
            Modifier
                .offset { IntOffset(0, anchorY.roundToInt().coerceAtMost((maxH - menuH - navPx).roundToInt()).coerceAtLeast(0)) }
                .fillMaxWidth()
                .background(c.panel)
                .onSizeChanged { menuH = it.height }
                .padding(vertical = 10.dp)
                .testTag("contextMenu"),
        ) {
            items.forEach { (label, action) ->
                Text(
                    label, fontSize = 21.sp, fontWeight = SemiLight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .flatClickable { action(); onDismiss() }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
    }
}
