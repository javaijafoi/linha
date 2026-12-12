package dev.javaijafoi.linha.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class HapticKind {
    TICK,
    CONFIRM,
    LONG_PRESS
}

@Composable
fun rememberHaptic(enabled: Boolean): (HapticKind) -> Unit {
    val view = LocalView.current
    return remember(view, enabled) {
        { kind ->
            if (enabled) {
                val code = when (kind) {
                    HapticKind.TICK -> HapticFeedbackConstants.CLOCK_TICK
                    HapticKind.CONFIRM -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.CONFIRM
                    } else {
                        HapticFeedbackConstants.CONTEXT_CLICK
                    }
                    HapticKind.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
                }
                view.performHapticFeedback(code)
            }
        }
    }
}

fun Modifier.pressSpringGesture(
    enabled: Boolean = true,
    pressedScale: Float = 0.965f
): Modifier = composed {
    if (!enabled) return@composed this
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pressSpring"
    )

    this
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                pressed = true
                try {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Final)
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                    }
                } finally {
                    pressed = false
                }
            }
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
}

fun Modifier.verticalEdgeFade(
    enabled: Boolean,
    topFadeDp: Dp = 14.dp,
    bottomFadeDp: Dp = 18.dp
): Modifier {
    if (!enabled) return this
    return this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            val h = size.height
            if (h <= 1f) return@drawWithContent
            val topFrac = (topFadeDp.toPx() / h).coerceIn(0f, 0.15f)
            val botStart = (1f - (bottomFadeDp.toPx() / h)).coerceIn(0.85f, 1f)
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    topFrac to Color.Black,
                    botStart to Color.Black,
                    1f to Color.Transparent
                ),
                blendMode = BlendMode.DstIn
            )
        }
}
