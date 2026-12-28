package com.a36hdr.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class Flake(val x: Float, val y: Float, val size: Float, val phase: Float)

/** Time-of-day greeting with falling snow in winter and twinkling stars the rest of the year. */
@Composable
fun GreetingHeader() {
    val now = Calendar.getInstance()
    val greeting = when (now.get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> tr("صباح الخير", "Good morning")
        in 12..16 -> tr("طاب نهارك", "Good afternoon")
        in 17..21 -> tr("مساء الخير", "Good evening")
        else -> tr("ليلة سعيدة", "Good night")
    }
    val snow = now.get(Calendar.MONTH) in listOf(Calendar.DECEMBER, Calendar.JANUARY, Calendar.FEBRUARY)
    val flakes = remember {
        val random = Random(7)
        List(28) { Flake(random.nextFloat(), random.nextFloat(), 0.5f + random.nextFloat(), random.nextFloat()) }
    }
    val time by rememberInfiniteTransition(label = "sky").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9_000, easing = LinearEasing), RepeatMode.Restart),
        label = "time",
    )
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = colors.primaryContainer,
        border = if (LocalGlass.current) glassBorder() else null,
        modifier = Modifier.fillMaxWidth().liquidSheen(RoundedCornerShape(28.dp)),
    ) {
        Box(Modifier.height(132.dp)) {
            Canvas(Modifier.matchParentSize()) {
                val ink = colors.onPrimaryContainer
                flakes.forEach { flake ->
                    val radius = flake.size * 3.dp.toPx()
                    if (snow) {
                        val y = ((flake.y + time) % 1f) * size.height
                        val x = flake.x * size.width + sin((time + flake.phase) * 2 * PI).toFloat() * 8.dp.toPx()
                        repeat(3) { arm ->
                            val angle = (arm * PI / 3 + time * 2 * PI).toFloat()
                            val d = Offset(cos(angle) * radius, sin(angle) * radius)
                            drawLine(ink.copy(alpha = 0.35f), Offset(x, y) - d, Offset(x, y) + d, strokeWidth = 1.dp.toPx())
                        }
                    } else {
                        val twinkle = abs(sin((time * 3 + flake.phase) * PI)).toFloat()
                        drawCircle(
                            ink.copy(alpha = 0.15f + 0.45f * twinkle),
                            radius * 0.6f,
                            Offset(flake.x * size.width, flake.y * size.height),
                        )
                    }
                }
            }
            Column(Modifier.align(Alignment.CenterStart).padding(horizontal = 24.dp)) {
                Text(greeting, style = MaterialTheme.typography.headlineMedium, color = colors.onPrimaryContainer)
                Text(
                    if (snow) "Galaxy Control  ❄" else "Galaxy Control  ✦",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onPrimaryContainer,
                )
            }
        }
    }
}
