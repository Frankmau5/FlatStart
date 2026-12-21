package com.knrf.flatstart.ui.start.tiles

import android.app.AlarmManager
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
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
    badge: Int,
    liveData: AppLiveData?,
    showPreviews: Boolean,
    monochrome: Boolean,
    live: Boolean,
) {
    when (spec.kind) {
        is TileKind.App -> if (app != null) AppTile(app, spec.size, badge, liveData, showPreviews, monochrome, live) else TileFace {}
        TileKind.Clock -> ClockTile(spec.size, live)
        TileKind.Calendar -> CalendarTile(spec.size, live)
        TileKind.Photos -> PhotosTile(spec.size, live)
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

/** Randomised flip loop; WP tiles never flip in sync. */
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

@Composable
fun rememberMinuteTicker(): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        val now = System.currentTimeMillis()
        value = now
        delay(60_000L - now % 60_000L + 25)
    }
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
    LaunchedEffect(flipped, entries.size) {
        if (!flipped && entries.size > 1) {
            entryIdx = (entryIdx + 1) % entries.size
        }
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
            Text(
                badge.toString(),
                color = Color.White,
                fontWeight = FontWeight.Light,
                fontSize = (maxHeight * 0.42f).asSp(),
                modifier = Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = 4.dp),
            )
            TileLabel(if (badge == 1) "1 new · ${app.label}" else "$badge new · ${app.label}")
        }
    }
}

@Composable
private fun MediaTileBack(app: AppInfo, media: MediaTrack) {
    TileFace {
        Box(Modifier.fillMaxSize()) {
            Text(
                "now playing",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 11.sp,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 9.dp, top = 6.dp),
            )
            Column(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(horizontal = 9.dp),
            ) {
                Text(
                    media.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = SemiLight,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (media.artist.isNotEmpty()) {
                    Text(
                        media.artist,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            TileLabel(app.label)
        }
    }
}

@Composable
private fun NotificationTileBack(app: AppInfo, badge: Int, entry: LiveEntry, size: TileSize) {
    TileFace {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 9.dp, end = if (badge > 0) 26.dp else 9.dp, top = 7.dp, bottom = 22.dp),
            ) {
                if (entry.title.isNotEmpty()) {
                    Text(
                        entry.title,
                        color = Color.White,
                        fontSize = if (size == TileSize.WIDE) 15.sp else 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (entry.text.isNotEmpty()) {
                    Text(
                        entry.text,
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = if (size == TileSize.WIDE) 13.sp else 12.sp,
                        lineHeight = if (size == TileSize.WIDE) 16.sp else 15.sp,
                        maxLines = if (entry.title.isEmpty()) 3 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (badge > 0) {
                Text(
                    badge.coerceAtMost(99).toString(),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.TopEnd).padding(end = 8.dp, top = 6.dp),
                )
            }
            TileLabel(app.label)
        }
    }
}

@Composable
private fun AppTileFront(app: AppInfo, size: TileSize, badge: Int, monochrome: Boolean) {
    TileFace {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val minSide = min(maxWidth, maxHeight)
            val iconSize = if (size == TileSize.SMALL) minSide * 0.6f else minSide * 0.42f
            val iconPx = with(LocalDensity.current) { iconSize.roundToPx() }
            val icon = rememberAppIcon(app.key, iconPx, monochrome)
            val shown = badge.coerceAtMost(99).toString()
            if (size == TileSize.SMALL) {
                AppIconImage(icon, iconSize, Modifier.align(Alignment.Center))
                if (badge > 0) Text(
                    shown, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 3.dp, bottom = 1.dp),
                )
            } else {
                Row(Modifier.align(Alignment.Center).offset(y = (-6).dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIconImage(icon, iconSize)
                    if (badge > 0) {
                        Spacer(Modifier.width(6.dp))
                        Text(shown, color = Color.White, fontWeight = FontWeight.Light, fontSize = (iconSize * 0.62f).asSp())
                    }
                }
                TileLabel(app.label)
            }
        }
    }
}

// ---------------------------------------------------------------- clock tile

@Composable
private fun ClockTile(size: TileSize, live: Boolean) {
    val ctx = LocalContext.current
    val now by rememberMinuteTicker()
    val is24 = DateFormat.is24HourFormat(ctx)
    val locale = Locale.getDefault()
    val time = remember(now, is24) { SimpleDateFormat(if (is24) "H:mm" else "h:mm", locale).format(Date(now)) }
    val day = remember(now) { SimpleDateFormat("EEEE", locale).format(Date(now)).lowercase(locale) }
    val date = remember(now) { SimpleDateFormat("MMMM d", locale).format(Date(now)).lowercase(locale) }
    val alarm = remember(now) {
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
                    when (size) {
                        TileSize.SMALL -> Text(time, color = Color.White, fontSize = (h * 0.3f).asSp(), modifier = Modifier.align(Alignment.Center))
                        TileSize.MEDIUM -> Column(Modifier.align(Alignment.BottomStart).padding(start = 9.dp, bottom = 6.dp)) {
                            Text(time, color = Color.White, fontWeight = FontWeight.Light, fontSize = (h * 0.32f).asSp(), lineHeight = (h * 0.34f).asSp())
                            Text(day, color = Color.White, fontSize = 13.sp)
                            Text(date, color = Color.White, fontSize = 13.sp)
                        }
                        TileSize.WIDE -> Row(Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
                            Text(time, color = Color.White, fontWeight = FontWeight.Light, fontSize = (h * 0.46f).asSp(), lineHeight = (h * 0.48f).asSp())
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.padding(bottom = (h * 0.06f))) {
                                Text(day, color = Color.White, fontSize = 16.sp, fontWeight = SemiLight)
                                Text(date, color = Color.White, fontSize = 16.sp, fontWeight = SemiLight)
                            }
                        }
                    }
                }
            }
        },
        back = {
            TileFace {
                Column(Modifier.align(Alignment.BottomStart).padding(start = 9.dp, bottom = 6.dp)) {
                    Text("next alarm", color = Color.White, fontSize = 13.sp)
                    Text(alarm.orEmpty(), color = Color.White, fontSize = 20.sp, fontWeight = SemiLight)
                }
            }
        },
    )
}

// ---------------------------------------------------------------- calendar tile

@Composable
private fun CalendarTile(size: TileSize, live: Boolean) {
    val ctx = LocalContext.current
    val now by rememberMinuteTicker()
    val locale = Locale.getDefault()
    val is24 = DateFormat.is24HourFormat(ctx)
    val dayNum = remember(now) { SimpleDateFormat("d", locale).format(Date(now)) }
    val weekday = remember(now) { SimpleDateFormat("EEEE", locale).format(Date(now)).lowercase(locale) }
    val month = remember(now) { SimpleDateFormat("MMMM", locale).format(Date(now)).lowercase(locale) }

    var granted by remember { mutableStateOf(CalendarRepository.hasPermission(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = CalendarRepository.hasPermission(ctx) }
    var nextEvent by remember { mutableStateOf<CalendarEvent?>(null) }
    LaunchedEffect(granted, now / 60_000L) {
        nextEvent = if (granted) withContext(Dispatchers.IO) { CalendarRepository.nextEvent(ctx, now) } else null
    }

    val flipped = rememberAutoFlip(live && size != TileSize.SMALL && nextEvent != null)
    FlipTile(
        flipped,
        front = {
            TileFace {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val h = maxHeight
                    when (size) {
                        TileSize.SMALL -> Text(dayNum, color = Color.White, fontWeight = FontWeight.Light, fontSize = (h * 0.5f).asSp(), modifier = Modifier.align(Alignment.Center))
                        TileSize.MEDIUM -> Column(Modifier.align(Alignment.BottomStart).padding(start = 9.dp, bottom = 6.dp)) {
                            Text(dayNum, color = Color.White, fontWeight = FontWeight.Light, fontSize = (h * 0.4f).asSp(), lineHeight = (h * 0.42f).asSp())
                            Text(weekday, color = Color.White, fontSize = 13.sp)
                        }
                        TileSize.WIDE -> Row(Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
                            Text(dayNum, color = Color.White, fontWeight = FontWeight.Light, fontSize = (h * 0.5f).asSp(), lineHeight = (h * 0.52f).asSp())
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.padding(bottom = (h * 0.06f))) {
                                Text(weekday, color = Color.White, fontSize = 16.sp, fontWeight = SemiLight)
                                Text(month, color = Color.White, fontSize = 16.sp, fontWeight = SemiLight)
                            }
                        }
                    }
                    if (size != TileSize.SMALL) Text(
                        "calendar", color = Color.White, fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.TopEnd).padding(end = 7.dp, top = 5.dp),
                    )
                }
            }
        },
        back = {
            val ev = nextEvent
            val whenText = remember(ev, now, is24) {
                if (ev == null) ""
                else {
                    val timeFmt = SimpleDateFormat(if (is24) "H:mm" else "h:mm a", locale)
                    val dayFmt = SimpleDateFormat("EEE", locale)
                    val evDate = Date(ev.startMillis)
                    val todayKey = SimpleDateFormat("yyyyMMdd", locale).format(Date(now))
                    val tomorrowKey = SimpleDateFormat("yyyyMMdd", locale).format(Date(now + 86_400_000L))
                    val evKey = SimpleDateFormat("yyyyMMdd", locale).format(evDate)
                    val prefix = when (evKey) {
                        todayKey -> "today"
                        tomorrowKey -> "tomorrow"
                        else -> dayFmt.format(evDate).lowercase(locale)
                    }
                    if (ev.allDay) "$prefix · all day" else "$prefix · ${timeFmt.format(evDate).lowercase(locale)}"
                }
            }
            TileFace {
                Box(Modifier.fillMaxSize()) {
                    Text(
                        "next",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        modifier = Modifier.align(Alignment.TopStart).padding(start = 9.dp, top = 6.dp),
                    )
                    Column(
                        Modifier
                            .align(Alignment.CenterStart)
                            .padding(horizontal = 9.dp),
                    ) {
                        Text(
                            ev?.title.orEmpty(),
                            color = Color.White,
                            fontSize = if (size == TileSize.WIDE) 16.sp else 14.sp,
                            fontWeight = SemiLight,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            whenText,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                    }
                    TileLabel("calendar")
                }
            }
        },
    )
}

// ---------------------------------------------------------------- photos tile

@Composable
private fun PhotosTile(size: TileSize, live: Boolean) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(PhotoRepository.hasPermission(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = PhotoRepository.hasPermission(ctx) }
    var photos by remember { mutableStateOf(emptyList<android.net.Uri>()) }
    LaunchedEffect(granted) {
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
            // slow Ken Burns pan, like the WP photos live tile
            val pan = rememberInfiniteTransition(label = "pan")
            val zoom by pan.animateFloat(1.05f, 1.2f, infiniteRepeatable(tween(9_000, easing = LinearEasing), RepeatMode.Reverse), label = "zoom")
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
