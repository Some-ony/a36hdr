package com.a36hdr.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import kotlin.math.cos
import kotlin.math.sin

val LocalHaptics = staticCompositionLocalOf { true }

@Composable
fun rememberTap(): () -> Unit {
    val view = LocalView.current
    val on = LocalHaptics.current
    return { if (on) view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK) }
}

/** Springy squash while pressed. */
@Composable
fun Modifier.liquidPress(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(dampingRatio = 0.3f, stiffness = 350f), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Slowly drifting colour blobs behind the translucent surfaces; flat colour when glass is off. */
@Composable
fun Modifier.liquidBackdrop(glass: Boolean): Modifier {
    val colors = MaterialTheme.colorScheme
    if (!glass) return drawBehind { drawRect(colors.background) }
    val phase = rememberInfiniteTransition(label = "backdrop").animateFloat(
        0f, 6.2832f, infiniteRepeatable(tween(16000, easing = LinearEasing)), label = "phase",
    )
    return drawBehind {
        drawRect(colors.background)
        listOf(colors.primary, colors.tertiary, colors.secondary).forEachIndexed { i, color ->
            val a = phase.value + i * 2.094f
            val center = Offset(size.width * (0.5f + 0.4f * cos(a)), size.height * (0.5f + 0.35f * sin(a)))
            val radius = size.width * 0.75f
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.5f), Color.Transparent), center, radius), radius, center)
        }
    }
}
