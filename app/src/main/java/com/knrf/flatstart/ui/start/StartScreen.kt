package com.knrf.flatstart.ui.start

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.zIndex
import com.knrf.flatstart.LauncherViewModel
import com.knrf.flatstart.badges.AppLiveData
import com.knrf.flatstart.badges.BadgeRepository
import com.knrf.flatstart.data.AppInfo
import com.knrf.flatstart.data.LauncherSettings
import com.knrf.flatstart.data.PlacedTile
import com.knrf.flatstart.data.TileKind
import com.knrf.flatstart.data.TilePacker
import com.knrf.flatstart.data.TileSize
import com.knrf.flatstart.data.TileSpec
import com.knrf.flatstart.data.nextSize
import com.knrf.flatstart.ui.CircleIconButton
import com.knrf.flatstart.ui.EditButton
import com.knrf.flatstart.ui.anim.TurnstileState
import com.knrf.flatstart.ui.anim.turnstile
import com.knrf.flatstart.ui.start.tiles.TileContent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.roundToInt

class StartEditState {
    var editingId by mutableStateOf<String?>(null)
    val isEditing: Boolean get() = editingId != null
}

fun tileTag(spec: TileSpec): String = when (val k = spec.kind) {
    is TileKind.App -> "tile_app_${k.key.substringBefore('/')}"
    TileKind.Clock -> "tile_clock"
    TileKind.Calendar -> "tile_calendar"
    TileKind.Photos -> "tile_photos"
}

@Composable
fun StartScreen(
    vm: LauncherViewModel,
    tiles: List<TileSpec>,
    appMap: Map<String, AppInfo>,
    liveData: Map<String, AppLiveData>,
    settings: LauncherSettings,
    scroll: ScrollState,
    edit: StartEditState,
    turnstile: TurnstileState,
    resumed: Boolean,
    resumeTick: Int,
    onOpenTile: (TileSpec) -> Unit,
    onOpenList: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val columns = if (settings.moreTiles) 12 else 8
    val visible = remember(tiles, appMap) {
        tiles.filter { val k = it.kind; k !is TileKind.App || appMap.containsKey(k.key) }
    }
    // Exit edit mode if the currently selected tile was uninstalled remotely.
    LaunchedEffect(visible) {
        if (edit.editingId != null && visible.none { it.id == edit.editingId }) {
            edit.editingId = null
        }
    }
    val packing = remember(visible, columns) { TilePacker.pack(visible, columns) }
    val packingNow by rememberUpdatedState(packing)
    val onOpenSettingsNow by rememberUpdatedState(onOpenSettings)
    val density = LocalDensity.current
    val insets = WindowInsets.systemBars.asPaddingValues()

    BoxWithConstraints(Modifier.fillMaxSize().testTag("start")) {
        val side = 10.dp
        val gutter = if (columns == 8) 6.dp else 4.dp
        val gridWidth = maxWidth - side * 2 + gutter
        val cell = gridWidth / columns
        val cellPx = with(density) { cell.toPx() }
        val gutterPx = with(density) { gutter.toPx() }
        val sidePx = with(density) { side.toPx() }
        val viewportH = with(density) { maxHeight.toPx() }
        val topPad = insets.calculateTopPadding() + 30.dp
        val topPadPx = with(density) { topPad.toPx() }
        val hover = remember { arrayOfNulls<String>(1) }

        fun tileAtPoint(p: Offset): PlacedTile? {
            val x = p.x - sidePx; val y = p.y - topPadPx
            if (x < 0 || y < 0) return null
            return packingNow.tileAt(floor(x / cellPx).toInt(), floor(y / cellPx).toInt())
        }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .pointerInput(cellPx, sidePx, topPadPx) {
                    detectTapGestures(
                        onTap = { if (tileAtPoint(it) == null) edit.editingId = null },
                        onLongPress = { if (!edit.isEditing && tileAtPoint(it) == null) onOpenSettingsNow() },
                    )
                },
        ) {
            Spacer(Modifier.height(topPad))
            Box(Modifier.padding(start = side).size(gridWidth, cell * packing.rows)) {
                for (placed in packing.tiles) {
                    key(placed.spec.id) {
                        val spec = placed.spec
                        val app = (spec.kind as? TileKind.App)?.let { appMap[it.key] }
                        TileHost(
                            placed = placed,
                            cellPx = cellPx,
                            gutterPx = gutterPx,
                            edit = edit,
                            turnstile = turnstile,
                            scroll = scroll,
                            viewportH = viewportH,
                            topPadPx = topPadPx,
                            onClick = {
                                if (edit.isEditing) edit.editingId = spec.id else onOpenTile(spec)
                            },
                            onDragMove = { id, center ->
                                val target = packingNow.tileAt(floor(center.x / cellPx).toInt(), floor(center.y / cellPx).toInt())
                                if (target != null && target.spec.id != id && target.spec.id != hover[0]) {
                                    hover[0] = target.spec.id
                                    vm.moveTile(id, target.spec.id)
                                } else if (target == null || target.spec.id == id) {
                                    hover[0] = null
                                }
                            },
                            onDragEnd = { hover[0] = null; vm.commitTiles() },
                            onUnpin = { vm.unpin(spec.id); edit.editingId = null },
                            onResize = { vm.resize(spec.id) },
                        ) {
                            TileContent(
                                spec = spec,
                                app = app,
                                liveData = app?.let { liveData[BadgeRepository.appKey(it)] },
                                showPreviews = settings.livePreviews,
                                monochrome = settings.monochrome,
                                live = resumed && !edit.isEditing,
                                resumed = resumed,
                                resumeTick = resumeTick,
                            )
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 18.dp, end = 18.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
                CircleIconButton(
                    Icons.AutoMirrored.Filled.ArrowForward, "all apps",
                    Modifier.turnstile(turnstile).testTag("allAppsArrow"),
                ) { onOpenList() }
            }
            Spacer(Modifier.height(insets.calculateBottomPadding() + 32.dp))
        }
    }
}

@Composable
private fun TileHost(
    placed: PlacedTile,
    cellPx: Float,
    gutterPx: Float,
    edit: StartEditState,
    turnstile: TurnstileState,
    scroll: ScrollState,
    viewportH: Float,
    topPadPx: Float,
    onClick: () -> Unit,
    onDragMove: (String, Offset) -> Unit,
    onDragEnd: () -> Unit,
    onUnpin: () -> Unit,
    onResize: () -> Unit,
    content: @Composable () -> Unit,
) {
    val spec = placed.spec
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val target = IntOffset((placed.col * cellPx).roundToInt(), (placed.row * cellPx).roundToInt())
    val anim = remember { Animatable(target, IntOffset.VectorConverter) }
    var dragging by remember { mutableStateOf(false) }
    var dragPos by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(target, dragging) {
        if (!dragging) anim.animateTo(target, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
    }

    val w by animateFloatAsState(spec.size.w * cellPx - gutterPx, label = "w")
    val h by animateFloatAsState(spec.size.h * cellPx - gutterPx, label = "h")
    val editing = edit.isEditing
    val selected = edit.editingId == spec.id
    val scale by animateFloatAsState(
        when { dragging -> 1.06f; editing && !selected -> 0.9f; else -> 1f }, label = "scale",
    )
    val dim by animateFloatAsState(if (editing && !selected) 0.55f else 1f, label = "dim")
    // Keep the outer margin constant while selected (even during drag) so starting a drag doesn't jump 16dp.
    val margin: Dp = if (selected) 16.dp else 0.dp
    val marginPx = with(density) { margin.toPx() }

    val onClickNow by rememberUpdatedState(onClick)
    val onDragMoveNow by rememberUpdatedState(onDragMove)
    val onDragEndNow by rememberUpdatedState(onDragEnd)
    val center = { dragPos + Offset(w / 2f, h / 2f) }

    // Auto-scroll when dragging near the top/bottom edge.
    LaunchedEffect(dragging) {
        while (dragging) {
            val y = topPadPx + dragPos.y + h / 2f - scroll.value
            val edgePx = viewportH * 0.12f
            val d = when { y > viewportH - edgePx -> 16f; y < edgePx -> -16f; else -> 0f }
            if (d != 0f) {
                val used = scroll.scrollBy(d)
                if (used != 0f) { dragPos += Offset(0f, used); onDragMoveNow(spec.id, center()) }
            }
            delay(16)
        }
    }

    Box(
        Modifier
            .offset {
                val base = if (dragging) dragPos.round() else anim.value
                IntOffset(base.x - marginPx.roundToInt(), base.y - marginPx.roundToInt())
            }
            .zIndex(if (selected) 2f else 0f)
            .size(with(density) { (w + 2 * marginPx).toDp() }, with(density) { (h + 2 * marginPx).toDp() })
            .turnstile(turnstile, spec.id)
            .testTag(tileTag(spec))
            .pointerInput(spec.id) { detectTapGestures(onTap = { onClickNow() }) }
            .pointerInput(spec.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        edit.editingId = spec.id
                        dragPos = anim.value.toOffset()
                        dragging = true
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        dragPos += amount
                        onDragMoveNow(spec.id, center())
                    },
                    onDragEnd = {
                        scope.launch { anim.snapTo(dragPos.round()); dragging = false; onDragEndNow() }
                    },
                    onDragCancel = {
                        scope.launch { anim.snapTo(dragPos.round()); dragging = false; onDragEndNow() }
                    },
                )
            },
    ) {
        Box(
            Modifier
                .padding(margin)
                .fillMaxSize()
                .graphicsLayer { scaleX = scale; scaleY = scale; alpha = dim },
        ) { content() }
        if (selected && !dragging) {
            val btn = if (spec.size == TileSize.SMALL) 24.dp else 32.dp
            EditButton(Icons.Default.Close, "unpin", Modifier.align(Alignment.TopEnd).testTag("unpin"), size = btn) { onUnpin() }
            val arrow = when (spec.nextSize()) {
                TileSize.SMALL -> -135f
                TileSize.WIDE -> 0f
                TileSize.MEDIUM -> 180f
            }
            EditButton(
                Icons.AutoMirrored.Filled.ArrowForward, "resize",
                Modifier.align(Alignment.BottomEnd).testTag("resize"), rotation = arrow, size = btn,
            ) { onResize() }
        }
    }
}
