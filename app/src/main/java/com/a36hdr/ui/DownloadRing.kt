package com.a36hdr.ui

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import android.view.Display
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.a36hdr.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A progress ring around the camera hole while something downloads. The idea comes from
 * hxreborn's punch-hole-download-progress; this is separate, much smaller code that reads the
 * progress bar of download notifications instead of hooking System UI.
 */
object DownloadRing {
    private const val STORE = "ring"

    data class Prefs(val color: Int = 0, val size: Float = 3f, val offset: Float = 0f)

    fun load(context: Context): Prefs {
        val p = context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        return Prefs(p.getInt("color", 0), p.getFloat("size", 3f), p.getFloat("offset", 0f))
    }

    fun save(context: Context, prefs: Prefs) {
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit()
            .putInt("color", prefs.color).putFloat("size", prefs.size).putFloat("offset", prefs.offset).apply()
    }

    private fun component(context: Context) = ComponentName(context, DownloadRingService::class.java)

    fun enabled(context: Context): Boolean =
        Settings.canDrawOverlays(context) &&
            context.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(component(context))

    /** Blocking. Grants or revokes notification access and the overlay permission through root. */
    fun setEnabled(context: Context, on: Boolean): RootResult {
        val name = component(context).flattenToString()
        val command = if (on) {
            "appops set ${Config.PKG} SYSTEM_ALERT_WINDOW allow && cmd notification allow_listener $name"
        } else {
            "cmd notification disallow_listener $name"
        }
        return root(command).also { AppLog.result(context, "download ring ${if (on) "on" else "off"}", it) }
    }
}

private class RingView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val box = RectF()
    var progress = 0f
    var color = 0
    var stroke = 8f

    override fun onDraw(canvas: Canvas) {
        paint.strokeWidth = stroke
        box.set(stroke / 2, stroke / 2, width - stroke / 2, height - stroke / 2)
        paint.color = color
        paint.alpha = 60
        canvas.drawOval(box, paint)
        paint.alpha = 255
        canvas.drawArc(box, -90f, 360f * progress, false, paint)
    }
}

class DownloadRingService : NotificationListenerService() {
    private val running = LinkedHashMap<String, Float>()
    private val handler = Handler(Looper.getMainLooper())
    private var view: RingView? = null
    private var windows: WindowManager? = null
    private var testing = false

    override fun onListenerConnected() {
        instance = this
        runCatching { activeNotifications?.forEach(::track) }
        show()
    }

    override fun onListenerDisconnected() {
        instance = null
        running.clear()
        handler.removeCallbacksAndMessages(null)
        testing = false
        hide()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        track(sbn)
        if (!testing) show()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        running.remove(sbn.key)
        if (!testing) show()
    }

    private fun track(sbn: StatusBarNotification) {
        val extras = sbn.notification.extras
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val done = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        if (sbn.isOngoing && max > 0 && done < max && !extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE)) {
            running[sbn.key] = done.toFloat() / max
        } else {
            running.remove(sbn.key)
        }
    }

    private fun show() {
        val progress = running.values.lastOrNull()
        if (progress == null) hide() else draw(progress)
    }

    private fun test() {
        testing = true
        handler.removeCallbacksAndMessages(null)
        for (step in 0..50) handler.postDelayed({ draw(step / 50f) }, step * 80L)
        handler.postDelayed({ testing = false; hide(); show() }, 4_500L)
    }

    private fun draw(progress: Float) {
        try {
            if (!Settings.canDrawOverlays(this)) return
            val manager = windows ?: createDisplayContext(getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY))
                .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
                .getSystemService(WindowManager::class.java).also { windows = it }
            // No cutout at the top (landscape, or a full-screen app that hides it): show nothing.
            val hole = manager.currentWindowMetrics.windowInsets.displayCutout?.boundingRectTop
            if (hole == null || hole.isEmpty) {
                hide()
                return
            }
            val prefs = DownloadRing.load(this)
            val density = resources.displayMetrics.density
            val stroke = 2.5f * density
            val diameter = (minOf(hole.width(), hole.height()) + 2 * (prefs.size * density + stroke)).toInt()
            val params = WindowManager.LayoutParams(
                diameter, diameter,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            )
            params.gravity = android.view.Gravity.TOP or android.view.Gravity.LEFT
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            params.fitInsetsTypes = 0
            params.x = hole.centerX() - diameter / 2
            // The reported rectangle starts at the screen edge, so the hole sits at its bottom.
            params.y = hole.bottom - minOf(hole.width(), hole.height()) / 2 - diameter / 2 + (prefs.offset * density).toInt()
            // Android blocks touches under opaque overlays.
            params.alpha = 0.8f
            val ring = view ?: RingView(this).also {
                manager.addView(it, params)
                view = it
            }
            ring.progress = progress
            ring.stroke = stroke
            ring.color = getColor(
                when (prefs.color) {
                    1 -> android.R.color.holo_green_light
                    2 -> android.R.color.holo_blue_light
                    3 -> android.R.color.white
                    else -> android.R.color.system_accent1_200
                },
            )
            manager.updateViewLayout(ring, params)
            ring.invalidate()
        } catch (e: Exception) {
            Log.e(Config.TAG, "download ring", e)
        }
    }

    private fun hide() {
        view?.let { runCatching { windows?.removeView(it) } }
        view = null
    }

    companion object {
        private var instance: DownloadRingService? = null

        /** False when the service is not connected yet. */
        fun runTest(): Boolean = instance?.also { it.test() } != null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RingSection(notify: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(DownloadRing.enabled(context)) }
    var prefs by remember { mutableStateOf(DownloadRing.load(context)) }
    val change: (DownloadRing.Prefs) -> Unit = {
        prefs = it
        DownloadRing.save(context, it)
    }
    LaunchedEffect(Unit) {
        delay(500)
        on = DownloadRing.enabled(context)
    }
    Section(tr("حلقة التنزيل", "Download ring"), Icons.Filled.KeyboardArrowDown) {
        SwitchRow(
            tr("حلقة حول الكاميرا", "Ring around the camera"),
            tr("يقرأ شريط التقدم من الإشعارات. يحتاج روت", "Reads the progress bar in notifications. Needs root"),
            on,
        ) { wanted ->
            scope.launch {
                val result = withContext(Dispatchers.IO) { DownloadRing.setEnabled(context, wanted) }
                if (!result.ok) notify(result.output)
                delay(700)
                on = DownloadRing.enabled(context)
            }
        }
        val colors = listOf(tr("النظام", "Theme"), tr("أخضر", "Green"), tr("أزرق", "Blue"), tr("أبيض", "White"))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            colors.forEachIndexed { index, name ->
                SegmentedButton(
                    selected = prefs.color == index,
                    onClick = { change(prefs.copy(color = index)) },
                    shape = SegmentedButtonDefaults.itemShape(index, colors.size),
                ) { Text(name) }
            }
        }
        Text(tr("الحجم", "Size"), Modifier.padding(horizontal = 16.dp))
        Slider(prefs.size, { change(prefs.copy(size = it)) }, Modifier.padding(horizontal = 16.dp), valueRange = 0f..10f)
        Text(tr("الموضع العمودي", "Vertical position"), Modifier.padding(horizontal = 16.dp))
        Slider(prefs.offset, { change(prefs.copy(offset = it)) }, Modifier.padding(horizontal = 16.dp), valueRange = -10f..10f)
        OutlinedButton(
            onClick = { if (!DownloadRingService.runTest()) notify(tr("شغّل الحلقة أولاً", "Turn the ring on first")) },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) { Text(tr("تجربة", "Test")) }
    }
}
