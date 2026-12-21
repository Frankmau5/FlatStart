package com.knrf.flatstart.ui.anim

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot

/**
 * Windows Phone "turnstile" page transition. Every element using [turnstile] swings around the
 * left edge of the screen, staggered top-to-bottom; the tapped element goes last.
 */
class TurnstileState {
    enum class Mode { OUT, IN }

    val phase = Animatable(1f)
    @Volatile var mode = Mode.IN
        private set
    @Volatile var tapped: Any? = null
        private set
    var screenW = 1f
    var screenH = 1f

    val isOut: Boolean get() = mode == Mode.OUT
    val isAnimating: Boolean get() = phase.isRunning

    suspend fun out(tappedKey: Any?) {
        tapped = tappedKey
        mode = Mode.OUT
        phase.snapTo(0f)
        phase.animateTo(1f, tween(DURATION, easing = LinearEasing))
    }

    suspend fun into() {
        if (mode == Mode.IN && phase.value == 1f) return
        mode = Mode.IN
        phase.snapTo(0f)
        phase.animateTo(1f, tween(DURATION, easing = LinearEasing))
        tapped = null
    }

    suspend fun reset() {
        mode = Mode.IN
        phase.snapTo(1f)
        tapped = null
    }

    companion object {
        const val DURATION = 420
        private const val SPREAD = 0.5f // fraction of the timeline used for staggering
    }

    /** Returns (rotationY degrees, visible) for an element. */
    internal fun transform(x: Float, y: Float, key: Any?): Pair<Float, Boolean> {
        val p = phase.value
        if (mode == Mode.IN && p >= 1f) return 0f to true
        val order = if (key != null && key == tapped && mode == Mode.OUT) 1f
        else (y / screenH).coerceIn(0f, 1f) * 0.85f + (x / screenW).coerceIn(0f, 1f) * 0.15f
        val start = order * SPREAD
        val t = ((p - start) / (1f - SPREAD)).coerceIn(0f, 1f)
        return if (mode == Mode.OUT) {
            (75f * t * t) to (t < 1f) // accelerate out
        } else {
            val r = 1f - t
            (-75f * r * r) to (t > 0f) // decelerate in
        }
    }
}

fun Modifier.turnstile(state: TurnstileState, key: Any? = null): Modifier = composed {
    val pos = remember { FloatArray(3) }
    this
        .onGloballyPositioned { c ->
            val p = c.positionInRoot()
            pos[0] = p.x; pos[1] = p.y; pos[2] = c.size.width.toFloat()
        }
        .graphicsLayer {
            val (rot, visible) = state.transform(pos[0], pos[1], key)
            rotationY = rot
            alpha = if (visible) 1f else 0f
            cameraDistance = 10f * density
            transformOrigin = TransformOrigin(if (pos[2] > 0f) -pos[0] / pos[2] else 0f, 0.5f)
        }
}
