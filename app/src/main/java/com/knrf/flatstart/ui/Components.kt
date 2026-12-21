package com.knrf.flatstart.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.knrf.flatstart.data.AppRepository
import com.knrf.flatstart.ui.theme.Flat
import com.knrf.flatstart.ui.theme.SemiLight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val LocalAppRepository = staticCompositionLocalOf<AppRepository> { error("no AppRepository") }

@Composable
fun rememberAppIcon(key: String, sizePx: Int, monochrome: Boolean): ImageBitmap? {
    val repo = LocalAppRepository.current
    val version by repo.iconVersion.collectAsState()
    val icon by produceState(repo.cachedIcon(key, sizePx, monochrome), key, sizePx, monochrome, version) {
        value = withContext(Dispatchers.IO) { repo.loadIcon(key, sizePx, monochrome) }
    }
    return icon
}

@Composable
fun AppIconImage(icon: ImageBitmap?, size: Dp, modifier: Modifier = Modifier) {
    if (icon != null) Image(icon, contentDescription = null, modifier = modifier.size(size))
    else Spacer(modifier.size(size))
}

/** Click with the Flat "tilt" press feedback instead of a ripple. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.flatClickable(
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.96f else 1f, label = "tilt")
    this
        .graphicsLayer { scaleX = s; scaleY = s }
        .combinedClickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onLongClick = onLongClick,
            onClick = onClick,
        )
}

@Composable
fun CircleIconButton(icon: ImageVector, contentDescription: String, modifier: Modifier = Modifier, size: Dp = 40.dp, onClick: () -> Unit) {
    val c = Flat.colors
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .border(2.dp, c.fg, CircleShape)
            .flatClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = c.fg, modifier = Modifier.size(size * 0.55f))
    }
}

/** Solid round button used in tile edit mode (unpin / resize). */
@Composable
fun EditButton(icon: ImageVector, contentDescription: String, modifier: Modifier = Modifier, rotation: Float = 0f, size: Dp = 32.dp, onClick: () -> Unit) {
    val c = Flat.colors
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(c.fg)
            .flatClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = c.bg, modifier = Modifier.size(size * 0.62f).graphicsLayer { rotationZ = rotation })
    }
}

@Composable
fun FlatButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Flat.colors
    Box(
        modifier
            .border(2.dp, c.fg)
            .flatClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(text, fontSize = 17.sp, fontWeight = SemiLight)
    }
}

/** WP 8.1 style toggle switch with label. */
@Composable
fun FlatToggle(label: String, sub: String?, checked: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val c = Flat.colors
    Column(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.4f)
            .flatClickable(enabled = enabled) { onChange(!checked) }
            .padding(vertical = 10.dp),
    ) {
        Text(label, fontSize = 18.sp, fontWeight = SemiLight)
        if (sub != null) Text(sub, fontSize = 14.sp, color = c.subtle)
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 52.dp, height = 24.dp).border(2.dp, c.fg)) {
                if (checked) Box(Modifier.matchParentSize().padding(4.dp).background(c.accent))
                Box(
                    Modifier
                        .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                        .size(width = 10.dp, height = 24.dp)
                        .background(c.fg),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(if (checked) "On" else "Off", fontSize = 18.sp)
        }
    }
}
