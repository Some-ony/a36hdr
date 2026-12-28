package com.a36hdr.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 0..1 loop while the liquid style is on, null otherwise. */
val LocalSheen = staticCompositionLocalOf<State<Float>?> { null }

val LocalBuzz = staticCompositionLocalOf<() -> Unit> { {} }

/** A highlight travelling around the edge of a card. */
fun Modifier.liquidSheen(shape: Shape): Modifier = composed {
    val phase = LocalSheen.current ?: return@composed this@liquidSheen
    val tint = MaterialTheme.colorScheme.primary
    this@liquidSheen.drawWithContent {
        drawContent()
        val angle = phase.value * 2 * PI
        val centre = Offset(size.width / 2, size.height / 2)
        val reach = Offset(cos(angle).toFloat() * size.width / 2, sin(angle).toFloat() * size.height / 2)
        drawOutline(
            shape.createOutline(size, layoutDirection, this),
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.55f), Color.Transparent, tint.copy(alpha = 0.5f)),
                start = centre - reach,
                end = centre + reach,
            ),
            style = Stroke(1.5.dp.toPx()),
        )
    }
}

/** Soft colour blobs drifting behind the translucent cards. */
@Composable
fun LiquidBackdrop() {
    val phase = LocalSheen.current ?: return
    val colors = MaterialTheme.colorScheme
    val blobs = listOf(colors.primary, colors.tertiary, colors.secondary, colors.primaryContainer)
    Canvas(Modifier.fillMaxSize()) {
        val turn = phase.value * 2 * PI
        blobs.forEachIndexed { index, color ->
            val offset = index * PI / 2
            val centre = Offset(
                size.width * (0.5f + 0.42f * cos(turn + offset * 1.7).toFloat()),
                size.height * (0.18f + 0.22f * index + 0.1f * sin(turn + offset).toFloat()),
            )
            val radius = size.width * (0.55f + 0.12f * sin(turn * 2 + offset).toFloat())
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.38f), Color.Transparent), centre, radius), radius, centre)
        }
    }
}

/** Springy shrink while pressed. */
fun Modifier.bounce(source: InteractionSource): Modifier = composed {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.93f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "bounce",
    )
    this@bounce.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
