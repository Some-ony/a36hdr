package com.a36hdr.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.random.Random

private class Raccoon {
    var x = -1f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var spin = 0f
    var happy = 0f
    var squash = 0f
    var rest = 0.4f

    /** [r] is the head radius in pixels; speeds are in radii so every screen plays the same. */
    fun step(dt: Float, width: Float, ground: Float, r: Float, score: Int) {
        if (x < 0) {
            x = width / 2
            y = ground
        }
        happy = (happy - dt).coerceAtLeast(0f)
        squash = (squash - dt * 4).coerceAtLeast(0f)
        if (spin > 0) spin = (spin - 720f * dt).coerceAtLeast(0f)
        val airborne = y < ground || vy < 0
        if (airborne) {
            vy += 28f * r * dt
            x += vx * dt
            y += vy * dt
            if (x < r || x > width - r) {
                x = x.coerceIn(r, width - r)
                vx = -vx
            }
            if (y >= ground) {
                y = ground
                vy = 0f
                squash = 1f
                rest = (0.5f - score * 0.02f).coerceAtLeast(0.08f)
            }
        } else {
            rest -= dt
            if (rest <= 0) {
                val speed = 1f + score.coerceAtMost(30) * 0.02f
                vx = (Random.nextFloat() - 0.5f) * 14f * r * speed
                vy = -(11f + Random.nextFloat() * 7f) * r * speed
            }
        }
    }

    fun poke(r: Float) {
        vy = -16f * r
        vx = (Random.nextFloat() - 0.5f) * 16f * r
        y -= 1f
        spin = 360f
        happy = 0.8f
    }

    /** Body centre, used for touch. */
    fun centre(r: Float) = Offset(x, y - r * 1.5f)
}

private val Fur = Color(0xFF8D8F99)
private val Dark = Color(0xFF2F3038)
private val Light = Color(0xFFE9E7E2)

private fun DrawScope.raccoon(r: Float, happy: Boolean) {
    // Drawn around the feet at (0, 0), growing upwards.
    val tail = Path().apply {
        moveTo(r * 0.5f, -r * 0.6f)
        quadraticBezierTo(r * 2.0f, -r * 0.3f, r * 1.7f, -r * 1.9f)
    }
    drawPath(tail, Fur, style = Stroke(r * 0.55f, cap = StrokeCap.Round))
    listOf(Offset(1.38f, -0.66f), Offset(1.7f, -1.1f), Offset(1.72f, -1.75f)).forEach {
        drawCircle(Dark, r * 0.27f, Offset(it.x * r, it.y * r))
    }
    drawOval(Fur, Offset(-r * 0.75f, -r * 1.35f), Size(r * 1.5f, r * 1.3f))
    drawOval(Light, Offset(-r * 0.42f, -r * 1.05f), Size(r * 0.84f, r * 0.85f))
    listOf(-1f, 1f).forEach { side ->
        drawOval(Dark, Offset(side * r * 0.5f - r * 0.25f, -r * 0.22f), Size(r * 0.5f, r * 0.28f))
        val ear = Path().apply {
            moveTo(side * r * 0.95f, -r * 2.15f)
            lineTo(side * r * 0.85f, -r * 3.15f)
            lineTo(side * r * 0.2f, -r * 2.7f)
            close()
        }
        drawPath(ear, Fur)
        drawCircle(Dark, r * 0.14f, Offset(side * r * 0.68f, -r * 2.68f))
    }
    drawOval(Fur, Offset(-r, -r * 2.85f), Size(r * 2f, r * 1.75f))
    listOf(-1f, 1f).forEach { side ->
        // Mask patch, brow and eye.
        rotate(side * 18f, Offset(side * r * 0.45f, -r * 2.05f)) {
            drawOval(Light, Offset(side * r * 0.45f - r * 0.42f, -r * 2.52f), Size(r * 0.84f, r * 0.36f))
            drawOval(Dark, Offset(side * r * 0.45f - r * 0.45f, -r * 2.3f), Size(r * 0.9f, r * 0.58f))
        }
        val eye = Offset(side * r * 0.4f, -r * 2.05f)
        if (happy) {
            drawArc(Color.White, 200f, 140f, false, eye - Offset(r * 0.17f, r * 0.08f), Size(r * 0.34f, r * 0.3f), style = Stroke(r * 0.09f, cap = StrokeCap.Round))
        } else {
            drawCircle(Color.White, r * 0.16f, eye)
            drawCircle(Color.Black, r * 0.09f, eye)
        }
    }
    drawOval(Light, Offset(-r * 0.48f, -r * 1.85f), Size(r * 0.96f, r * 0.66f))
    drawOval(Dark, Offset(-r * 0.18f, -r * 1.82f), Size(r * 0.36f, r * 0.24f))
    if (happy) {
        drawArc(Color(0xFFE0607A), 0f, 180f, true, Offset(-r * 0.2f, -r * 1.62f), Size(r * 0.4f, r * 0.36f))
    } else {
        drawArc(Dark, 20f, 140f, false, Offset(-r * 0.2f, -r * 1.62f), Size(r * 0.4f, r * 0.24f), style = Stroke(r * 0.07f, cap = StrokeCap.Round))
    }
}

/** Easter egg: a raccoon that hops about and reacts when touched. */
@Composable
fun RaccoonGame(onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val buzz = LocalBuzz.current
        val pet = remember { Raccoon() }
        var score by remember { mutableIntStateOf(0) }
        // Read while drawing so each frame repaints.
        var time by remember { mutableFloatStateOf(0f) }
        var box by remember { mutableFloatStateOf(0f) }
        var floor by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(Unit) {
            var last = 0L
            while (true) {
                withFrameNanos { now ->
                    val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                    last = now
                    if (box > 0) pet.step(dt, box, floor, box / 9f, score)
                    time += dt
                }
            }
        }
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            Canvas(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTapGestures(onPress = { touch ->
                        val r = size.width / 9f
                        if ((touch - pet.centre(r)).getDistance() < r * 2f) {
                            score++
                            pet.poke(r)
                            buzz()
                        }
                    })
                },
            ) {
                box = size.width
                floor = size.height * 0.82f
                val r = size.width / 9f
                time.let { drawRect(Color(0xFF4E8A57).copy(alpha = 0.45f), Offset(0f, floor), Size(size.width, size.height - floor)) }
                if (pet.x < 0) return@Canvas
                val height = ((floor - pet.y) / (r * 8)).coerceIn(0f, 1f)
                drawOval(Color.Black.copy(alpha = 0.25f * (1 - height)), Offset(pet.x - r, floor - r * 0.15f), Size(r * 2, r * 0.3f))
                translate(pet.x, pet.y) {
                    rotate(pet.spin, Offset(0f, -r * 1.5f)) {
                        scale(1f + 0.18f * pet.squash, 1f - 0.18f * pet.squash, Offset.Zero) {
                            raccoon(r, pet.happy > 0)
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("You are now a developer", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(tr("المس الراكون: $score", "Tap the raccoon: $score"), style = MaterialTheme.typography.titleLarge)
                Text(
                    when {
                        score == 0 -> tr("امسكني إذا بتقدر", "Catch me if you can")
                        score < 5 -> tr("هيه! دغدغتني", "Hey, that tickles!")
                        score < 15 -> tr("إنت سريع", "You're quick")
                        else -> tr("خلص استسلمت", "OK, I give up")
                    },
                )
                TextButton(onClick = onClose) { Text(tr("إغلاق", "Close")) }
            }
        }
    }
}
