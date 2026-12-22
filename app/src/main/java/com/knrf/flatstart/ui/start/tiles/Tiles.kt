package com.knrf.flatstart.ui.start.tiles

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.knrf.flatstart.badges.AppLiveData
import com.knrf.flatstart.badges.LiveEntry
import com.knrf.flatstart.badges.MediaTrack
import com.knrf.flatstart.calendar.CalendarEvent
import com.knrf.flatstart.calendar.CalendarRepository
import com.knrf.flatstart.data.AppInfo
import com.knrf.flatstart.data.TileKind
import com.knrf.flatstart.data.TileSize
import com.knrf.flatstart.data.TileSpec
import com.knrf.flatstart.photos.PhotoRepository
import com.knrf.flatstart.ui.AppIconImage
import com.knrf.flatstart.ui.rememberAppIcon
import com.knrf.flatstart.ui.theme.Flat
import com.knrf.flatstart.ui.theme.SemiLight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

@Composable
fun TileContent(
    spec: TileSpec,
    app: AppInfo?,
    liveData: AppLiveData?,
    showPreviews: Boolean,
    monochrome: Boolean,
    live: Boolean,
    resumed: Boolean,
    resumeTick: Int,
) {
    when (spec.kind) {
        is TileKind.App -> if (app != null) {
            AppTile(app, spec.size, liveData?.count ?: 0, liveData, showPreviews, monochrome, live)
        } else TileFace {}
        TileKind.Clock -> ClockTile(spec.size, live, resumed, resumeTick)
        TileKind.Calendar -> CalendarTile(spec.size, live, resumed, resumeTick)
        TileKind.Photos -> PhotosTile(spec.size, live, resumeTick)
    }
}

// ---------------------------------------------------------------- building blocks

@Composable
fun TileFace(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Flat.colors.accent), content = content)
}

@Composable
private fun BoxScope.TileLabel(text: String) {
    Text(
        text,
        color = Color.White,
        fontSize = 12.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.align(Alignment.BottomStart).padding(start = 7.dp, end = 7.dp, bottom = 5.dp),
    )
}

/** Live tile flip around the X axis (front <-> back), like WP "flip" tile templates. */
@Composable
fun FlipTile(flipped: Boolean, front: @Composable () -> Unit, back: @Composable () -> Unit) {
    val rotation by animateFloatAsState(
        if (flipped) 180f else 0f, tween(750, easing = FastOutSlowInEasing), label = "flip",
    )
    Box(Modifier.fillMaxSize().graphicsLayer { rotationX = rotation; cameraDistance = 14f * density }) {
        if (rotation <= 90f) front()
        else Box(Modifier.fillMaxSize().graphicsLayer { rotationX = 180f }) { back() }
    }
}

/** Randomised flip loop; stops completely when paused or editing so tiles don't wake the CPU in the background. */
@Composable
private fun rememberAutoFlip(enabled: Boolean): Boolean {
    var flipped by remember { mutableStateOf(false) }
    LaunchedEffect(enabled) {
        if (!enabled) { flipped = false; return@LaunchedEffect }
        while (true) {
            delay(Random.nextLong(4_000, 9_000))
            flipped = !flipped
        }
    }
    return flipped
}

@Composable
private fun Dp.asSp(): TextUnit = with(LocalDensity.current) { this@asSp.toSp() }

/**
 * Emits the current wall-clock time on every minute tick, time/timezone change, and resume.
 * Unregisters its broadcast receiver while paused so it never wakes the app in the background.
 */
@Composable
fun rememberMinuteTicker(resumed: Boolean, resumeTick: Int): State<Long> {
    val ctx = LocalContext.current
    val state = remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(resumed, resumeTick) {
        if (resumed) state.longValue = System.currentTimeMillis()
    }

    DisposableEffect(ctx, resumed) {
        if (!resumed) return@DisposableEffect onDispose {}
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                state.longValue = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(ctx, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { runCatching { ctx.unregisterReceiver(receiver) } }
    }
    return state
}

// ---------------------------------------------------------------- app tile

@Composable
private fun AppTile(
    app: AppInfo,
    size: TileSize,
    badge: Int,
    liveData: AppLiveData?,
    showPreviews: Boolean,
    monochrome: Boolean,
    live: Boolean,
) {
    val entries = if (showPreviews) liveData?.entries.orEmpty() else emptyList()
    val media = if (showPreviews) liveData?.media else null
    val canFlip = live && size != TileSize.SMALL && (badge > 0 || media != null || entries.isNotEmpty())
    val flipped = rememberAutoFlip(canFlip)

    var entryIdx by remember { mutableIntStateOf(0) }
    var wasFlipped by remember { mutableStateOf(false) }
    val newestTime = entries.firstOrNull()?.postTime ?: 0L
    LaunchedEffect(newestTime, entries.size) {
        entryIdx = 0
    }
    LaunchedEffect(flipped) {
        if (wasFlipped && !flipped && entries.size > 1) {
            entryIdx = (entryIdx + 1) % entries.size
        }
        wasFlipped = flipped
    }

    FlipTile(
        flipped,
        front = { AppTileFront(app, size, badge, monochrome) },
        back = {
            when {
                media != null -> MediaTileBack(app, media)
                entries.isNotEmpty() -> NotificationTileBack(app, badge, entries[entryIdx % entries.size], size)
                else -> CountTileBack(app, badge)
            }
        },
    )
}

@Composable
private fun CountTileBack(app: AppInfo, badge: Int) {
    TileFace {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 80.dp
            Text(
                badge.toString(),
                color = Color.White,
                fontWeight = FontWeight.Light,
                fontSize = (maxHeight * 0.42f).asSp(),
                modifier = Modifier.align(Alignment.TopStart).padding(start = if (compact) 7.dp else 10.dp, top = 4.dp),
            )
            TileLabel(if (compact) app.label else if (badge == 1) "1 new · ${app.label}" else "$badge new · ${app.label}")
        }
    }
}

@Composable
private fun MediaTileBack(app: AppInfo, media: MediaTrack) {
    TileFace {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 80.dp
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compact) 6.dp else 9.dp, vertical = if (compact) 4.dp else 5.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                if (!compact) {
                    Text(
                        "now playing",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    Text(
                        media.title,
                        color = Color.White,
                        fontSize = if (compact) 12.sp else 15.sp,
                        lineHeight = if (compact) 14.sp else 18.sp,
                        fontWeight = SemiLight,
                        maxLines = if (compact) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (media.artist.isNotEmpty()) {
                        Text(
                            media.artist,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = if (compact) 10.sp else 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    app.label,
                    color = Color.White,
                    fontSize = if (compact) 10.sp else 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun NotificationTileBack(app: AppInfo, badge: Int, entry: LiveEntry, size: TileSize) {
    TileFace {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 80.dp
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compact) 6.dp else 9.dp, vertical = if (compact) 4.dp else 5.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (entry.title.isNotEmpty()) {
                            Text(
                                entry.title,
                                color = Color.White,
                                fontSize = when {
                                    compact -> 11.sp
                                    size == TileSize.WIDE -> 15.sp
                                    else -> 13.sp
                                },
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        if (badge > 0) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                badge.coerceAtMost(99).toString(),
                                color = Color.White,
                                fontSize = if (compact) 10.sp else 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (entry.text.isNotEmpty()) {
                        Text(
                            entry.text,
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = when {
                                compact -> 10.sp
                                size == TileSize.WIDE -> 13.sp
                                else -> 12.sp
                            },
                            lineHeight = when {
                                compact -> 12.sp
                                size == TileSize.WIDE -> 16.sp
                                else -> 15.sp
                            },
                            maxLines = when {
                                compact -> if (entry.title.isEmpty()) 2 else 1
                                entry.title.isEmpty() -> 3
                                else -> 2
                            },
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    app.label,
                    color = Color.White,
                    fontSize = if (compact) 10.sp else 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AppTileFront(app: AppInfo, size: TileSize, badge: Int, monochrome: Boolean) {
    TileFace {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val minSide = min(maxWidth, maxHeight)
            val compact = minSide < 80.dp
            val iconSize = if (size == TileSize.SMALL) minSide * 0.6f else minSide * 0.42f
            val iconPx = with(LocalDensity.current) { iconSize.roundToPx() }
            val icon = rememberAppIcon(app.key, iconPx, monochrome)
            val shown = badge.coerceAtMost(99).toString()
            if (size == TileSize.SMALL) {
                AppIconImage(icon, iconSize, Modifier.align(Alignment.Center))
                if (badge > 0) Text(
                    shown, color = Color.White, fontSize = if (compact) 9.sp else 11.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 3.dp, bottom = 1.dp),
                )
            } else {
                Row(
                    Modifier.align(Alignment.Center).offset(y = if (compact) (-4).dp else (-6).dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIconImage(icon, iconSize)
                    if (badge > 0) {
                        Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
                        Text(shown, color = Color.White, fontWeight = FontWeight.Light, fontSize = (iconSize * 0.62f).asSp())
                    }
                }
                Text(
                    app.label,
                    color = Color.White,
                    fontSize = if (compact) 10.sp else 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = if (compact) 5.dp else 7.dp, end = 5.dp, bottom = if (compact) 3.dp else 5.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- clock tile

@Composable
private fun ClockTile(size: TileSize, live: Boolean, resumed: Boolean, resumeTick: Int) {
    val ctx = LocalContext.current
    val now by rememberMinuteTicker(resumed, resumeTick)
    val is24 = remember(now, resumeTick) { DateFormat.is24HourFormat(ctx) }
    val locale = Locale.getDefault()
    val time = remember(now, is24, locale) { SimpleDateFormat(if (is24) "H:mm" else "h:mm", locale).format(Date(now)) }
    val day = remember(now, locale) { SimpleDateFormat("EEEE", locale).format(Date(now)).lowercase(locale) }
    val date = remember(now, locale) { SimpleDateFormat("MMMM d", locale).format(Date(now)).lowercase(locale) }
    val alarm = remember(now, is24, resumeTick, locale) {
        ctx.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime?.let {
            SimpleDateFormat(if (is24) "EEE H:mm" else "EEE h:mm a", locale).format(Date(it)).lowercase(locale)
        }
    }
    val flipped = rememberAutoFlip(live && alarm != null)
    FlipTile(
        flipped,
        front = {
            TileFace {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val h = maxHeight
                    val compact = h < 80.dp
                    when (size) {
                        TileSize.SMALL -> Text(time, color = Color.White, fontSize = (h * 0.3f).asSp(), maxLines = 1, modifier = Modifier.align(Alignment.Center))
                        TileSize.MEDIUM -> Column(
                            Modifier.align(Alignment.BottomStart).padding(start = if (compact) 6.dp else 9.dp, end = 6.dp, bottom = if (compact) 4.dp else 6.dp),
                        ) {
                            Text(time, color = Color.White, fontWeight = FontWeight.Light, fontSize = (h * 0.32f).asSp(), lineHeight = (h * 0.34f).asSp(), maxLines = 1)
                            Text(day, color = Color.White, fontSize = if (compact) 10.sp else 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(date, color = Color.White, fontSize = if (compact) 10.sp else 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TileSize.WIDE -> Row(
                            Modifier.align(Alignment.BottomStart).padding(start = if (compact) 7.dp else 10.dp, end = 7.dp, bottom = if (compact) 4.dp else 6.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Text(time, color = Color.White, fontWeight = FontWeight.Light, fontSize = (h * 0.46f).asSp(), lineHeight = (h * 0.48f).asSp(), maxLines = 1)
                            Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
                            Column(Modifier.padding(bottom = (h * 0.06f))) {
                                Text(day, color = Color.White, fontSize = if (compact) 12.sp else 16.sp, fontWeight = SemiLight, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(date, color = Color.White, fontSize = if (compact) 12.sp else 16.sp, fontWeight = SemiLight, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        back = {
            TileFace {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val compact = maxHeight < 80.dp
                    Column(Modifier.align(Alignment.BottomStart).padding(start = if (compact) 6.dp else 9.dp, end = 6.dp, bottom = if (compact) 4.dp else 6.dp)) {
                        Text("next alarm", color = Color.White, fontSize = if (compact) 10.sp else 13.sp, maxLines = 1)
                        Text(alarm.orEmpty(), color = Color.White, fontSize = if (compact) 14.sp else 20.sp, fontWeight = SemiLight, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
    )
}

// ---------------------------------------------------------------- calendar tile

@Composable
private fun CalendarTile(size: TileSize, live: Boolean, resumed: Boolean, resumeTick: Int) {
    val ctx = LocalContext.current
    val now by rememberMinuteTicker(resumed, resumeTick)
    val locale = Locale.getDefault()
    val is24 = remember(now, resumeTick) { DateFormat.is24HourFormat(ctx) }
    val dayNum = remember(now, locale) { SimpleDateFormat("d", locale).format(Date(now)) }
    val weekday = remember(now, locale) { SimpleDateFormat("EEEE", locale).format(Date(now)).lowercase(locale) }
    val month = remember(now, locale) { SimpleDateFormat("MMMM", locale).format(Date(now)).lowercase(locale) }

    val granted = remember(resumeTick) { CalendarRepository.hasPermission(ctx) }
    var nextEvent by remember { mutableStateOf<CalendarEvent?>(null) }
    LaunchedEffect(granted, now / 60_000L, resumeTick) {
        nextEvent = if (granted) withContext(Dispatchers.IO) { CalendarRepository.nextEvent(ctx, now) } else null
    }

    val flipped = rememberAutoFlip(live && size != TileSize.SMALL && nextEvent != null)
    FlipTile(
        flipped,
        front = {
            TileFace {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val h = maxHeight
                    val compact = h < 80.dp
                    when (size) {
                        TileSize.SMALL -> Text(dayNum, color = Color.White, fontWeight = FontWeight.Light, fontSize = (h * 0.5f).asSp(), maxLines = 1, modifier = Modifier.align(Alignment.Center))
                        TileSize.MEDIUM -> Column(
                            Modifier.align(Alignment.BottomStart).padding(start = if (compact) 6.dp else 9.dp, end = 6.dp, bottom = if (compact) 4.dp else 6.dp),
                        ) {
                            Text(dayNum, color = Color.White, fontWeight = FontWeight.Light, fontSize = (h * 0.4f).asSp(), lineHeight = (h * 0.42f).asSp(), maxLines = 1)
                            Text(weekday, color = Color.White, fontSize = if (compact) 10.sp else 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TileSize.WIDE -> Row(
                            Modifier.align(Alignment.BottomStart).padding(start = if (compact) 7.dp else 10.dp, end = 7.dp, bottom = if (compact) 4.dp else 6.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Text(dayNum, color = Color.White, fontWeight = FontWeight.Light, fontSize = (h * 0.5f).asSp(), lineHeight = (h * 0.52f).asSp(), maxLines = 1)
                            Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
                            Column(Modifier.padding(bottom = (h * 0.06f))) {
                                Text(weekday, color = Color.White, fontSize = if (compact) 12.sp else 16.sp, fontWeight = SemiLight, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(month, color = Color.White, fontSize = if (compact) 12.sp else 16.sp, fontWeight = SemiLight, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (size != TileSize.SMALL && !compact) Text(
                        "calendar", color = Color.White, fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.TopEnd).padding(end = 7.dp, top = 5.dp),
                    )
                }
            }
        },
        back = {
            val ev = nextEvent
            val whenText = remember(ev, now, is24, locale) {
                ev?.let { CalendarRepository.formatWhen(it, now, is24, locale) }.orEmpty()
            }
            TileFace {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val compact = maxHeight < 80.dp
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = if (compact) 6.dp else 9.dp, vertical = if (compact) 4.dp else 5.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (!compact) {
                            Text("next", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, maxLines = 1)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            Text(
                                ev?.title.orEmpty(),
                                color = Color.White,
                                fontSize = when {
                                    compact -> 11.sp
                                    size == TileSize.WIDE -> 16.sp
                                    else -> 14.sp
                                },
                                lineHeight = if (compact) 13.sp else 18.sp,
                                fontWeight = SemiLight,
                                maxLines = if (compact) 1 else 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                whenText,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = if (compact) 10.sp else 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            "calendar",
                            color = Color.White,
                            fontSize = if (compact) 10.sp else 12.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        },
    )
}

// ---------------------------------------------------------------- photos tile

@Composable
private fun PhotosTile(size: TileSize, live: Boolean, resumeTick: Int) {
    val ctx = LocalContext.current
    val granted = remember(resumeTick) { PhotoRepository.hasPermission(ctx) }
    var photos by remember { mutableStateOf(emptyList<android.net.Uri>()) }
    LaunchedEffect(granted, resumeTick) {
        photos = if (granted) withContext(Dispatchers.IO) { PhotoRepository.recent(ctx) } else emptyList()
    }
    TileFace {
        if (photos.isEmpty()) {
            PhotoGlyph(Modifier.align(Alignment.Center).offset(y = (-6).dp).size(if (size == TileSize.SMALL) 30.dp else 44.dp))
            if (size != TileSize.SMALL) TileLabel("photos")
        } else {
            var index by remember { mutableIntStateOf(0) }
            LaunchedEffect(photos, live) {
                while (live) {
                    delay(Random.nextLong(5_000, 9_000))
                    index = (index + 1) % photos.size
                }
            }
            val zoom = if (live) {
                val pan = rememberInfiniteTransition(label = "pan")
                pan.animateFloat(1.05f, 1.2f, infiniteRepeatable(tween(9_000, easing = LinearEasing), RepeatMode.Reverse), label = "zoom").value
            } else 1.05f
            Crossfade(photos[index % photos.size], animationSpec = tween(900), label = "photo") { uri ->
                AsyncImage(
                    model = ImageRequest.Builder(ctx).data(uri).size(600).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom },
                )
            }
            if (size != TileSize.SMALL) TileLabel("photos")
        }
    }
}

@Composable
private fun PhotoGlyph(modifier: Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val stroke = s * 0.07f
        drawRect(Color.White, topLeft = Offset(0f, s * 0.12f), size = androidx.compose.ui.geometry.Size(s, s * 0.76f), style = Stroke(stroke))
        val mountain = Path().apply {
            moveTo(s * 0.1f, s * 0.8f); lineTo(s * 0.4f, s * 0.45f); lineTo(s * 0.6f, s * 0.65f)
            lineTo(s * 0.72f, s * 0.55f); lineTo(s * 0.9f, s * 0.8f); close()
        }
        drawPath(mountain, Color.White)
        drawCircle(Color.White, radius = s * 0.08f, center = Offset(s * 0.72f, s * 0.32f))
    }
}
