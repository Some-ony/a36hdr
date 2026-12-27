package com.a36hdr.ui

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.util.Calendar

object Eggs {
    const val TOTAL = 13
    var message by mutableStateOf<String?>(null)
    private val counts = mutableMapOf<String, Int>()

    fun found(context: Context): Int =
        context.getSharedPreferences("eggs", 0).getStringSet("found", emptySet())!!.size

    fun hit(context: Context, id: String, need: Int, ar: String, en: String) {
        val n = (counts[id] ?: 0) + 1
        counts[id] = n % need
        if (n < need) return
        val prefs = context.getSharedPreferences("eggs", 0)
        val all = prefs.getStringSet("found", emptySet())!! + id
        prefs.edit().putStringSet("found", all).apply()
        message = tr(ar, en) + "\n\n🥚 " + all.size + "/" + TOTAL
    }
}

@Composable
fun EggDialog() {
    val text = Eggs.message ?: return
    AlertDialog(
        onDismissRequest = { Eggs.message = null },
        confirmButton = { TextButton(onClick = { Eggs.message = null }) { Text(tr("هههه", "Hehe")) } },
        title = { Text(tr("مفاجأة!", "Secret found!")) },
        text = { Text(text) },
    )
}

private val ink = Color(0xFF2B2B33)
private val grey = Color(0xFF9A9AA8)

private fun DrawScope.blob(fill: Color, x: Float, y: Float, w: Float, h: Float) {
    drawOval(fill, Offset(x, y), Size(w, h))
    drawOval(ink, Offset(x, y), Size(w, h), style = Stroke(2.2f))
}

private fun DrawScope.shape(fill: Color, vararg p: Float) {
    val path = Path().apply {
        moveTo(p[0], p[1])
        for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
        close()
    }
    drawPath(path, fill)
    drawPath(path, ink, style = Stroke(2.2f))
}

private fun DrawScope.eye(x: Float, y: Float) {
    drawCircle(Color.White, 4.5f, Offset(x, y))
    drawCircle(ink, 2.4f, Offset(x + 0.6f, y + 0.4f))
}

private fun DrawScope.raccoon() {
    for (i in 0..3) blob(if (i % 2 == 0) grey else ink, 70f + i * 6f, 74f - i * 9f, 20f, 14f)
    blob(grey, 26f, 60f, 48f, 36f)
    shape(grey, 14f, 34f, 20f, 8f, 40f, 24f)
    shape(grey, 86f, 34f, 80f, 8f, 60f, 24f)
    blob(grey, 12f, 18f, 76f, 54f)
    blob(ink, 19f, 34f, 30f, 20f)
    blob(ink, 51f, 34f, 30f, 20f)
    eye(36f, 43f); eye(64f, 43f)
    blob(Color.White, 36f, 49f, 28f, 19f)
    blob(ink, 45f, 52f, 10f, 7f)
    for (d in listOf(-1f, 1f)) {
        drawLine(ink, Offset(50f + d * 15f, 60f), Offset(50f + d * 34f, 57f), 1.6f)
        drawLine(ink, Offset(50f + d * 15f, 64f), Offset(50f + d * 33f, 67f), 1.6f)
    }
}

private fun DrawScope.penguin() {
    val orange = Color(0xFFFFA63D)
    blob(orange, 28f, 88f, 20f, 9f)
    blob(orange, 52f, 88f, 20f, 9f)
    blob(ink, 20f, 16f, 60f, 78f)
    blob(Color.White, 29f, 36f, 42f, 56f)
    eye(40f, 38f); eye(60f, 38f)
    shape(orange, 43f, 46f, 57f, 46f, 50f, 55f)
    drawCircle(Color(0x66FF6B8A), 4.5f, Offset(33f, 49f))
    drawCircle(Color(0x66FF6B8A), 4.5f, Offset(67f, 49f))
    for ((x, y) in listOf(68f to 12f, 77f to 18f, 74f to 28f, 63f to 28f, 59f to 18f))
        blob(Color(0xFFFF8FB1), x - 6f, y - 6f, 12f, 12f)
    blob(Color(0xFFFFD84D), 63f, 16f, 10f, 10f)
}

@Composable
private fun Doodle(modifier: Modifier, draw: DrawScope.() -> Unit) =
    Canvas(modifier.size(104.dp)) { scale(size.width / 100f, pivot = Offset.Zero) { draw() } }

/** The two friends on the home screen; they bob, and hide most of the secrets. */
@Composable
fun DoodleScene() {
    val context = LocalContext.current
    val tap = rememberTap()
    var order by remember { mutableStateOf("") }
    val bob by rememberInfiniteTransition(label = "bob").animateFloat(
        0f, 8f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "y",
    )
    fun meet(who: String) {
        order = (order + who).takeLast(4)
        if (order == "rprp") Eggs.hit(context, "meet", 1, "الراكون والبطريقة صاروا أصحاب 💞", "Raccoon and penguin are friends now 💞")
    }
    LaunchedEffect(Unit) {
        val now = Calendar.getInstance()
        if (now.get(Calendar.HOUR_OF_DAY) < 5) Eggs.hit(context, "night", 1, "لسا سهران؟ الراكونات بس بتسهر 🌙", "Still up? Only raccoons are 🌙")
        else if (now.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) Eggs.hit(context, "friday", 1, "جمعة مباركة، حتى البطريقة معطلة 🌼", "Happy Friday, the penguin is off too 🌼")
    }
    Row(
        Modifier.fillMaxWidth().pointerInput(Unit) {
            detectTapGestures(onDoubleTap = { tap(); Eggs.hit(context, "sky", 1, "✨🌠 تمنى أمنية 🌠✨", "✨🌠 Make a wish 🌠✨") })
        },
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom,
    ) {
        Doodle(Modifier.offset(y = bob.dp).pointerInput(Unit) {
            detectTapGestures(
                onTap = { tap(); meet("r"); Eggs.hit(context, "wave", 5, "الراكون: بطّل تنكزني! 🦝", "Raccoon: stop poking me! 🦝") },
                onLongPress = { tap(); Eggs.hit(context, "sleep", 1, "الراكون نام... Zzz 😴", "Raccoon fell asleep... Zzz 😴") },
            )
        }) { raccoon() }
        Doodle(Modifier.offset(y = (8f - bob).dp).pointerInput(Unit) {
            detectTapGestures(
                onTap = { tap(); meet("p"); Eggs.hit(context, "flower", 3, "البطريقة أهدتك وردتها 🌸", "The penguin gave you her flower 🌸") },
                onLongPress = { tap(); Eggs.hit(context, "chill", 1, "البطريقة: الجو عندك حر كتير 🧊", "Penguin: it is way too hot here 🧊") },
            )
        }) { penguin() }
    }
}
