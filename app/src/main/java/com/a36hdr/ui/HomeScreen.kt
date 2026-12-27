package com.a36hdr.ui

import androidx.compose.ui.graphics.Color

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Surface
import androidx.compose.runtime.rememberCoroutineScope
import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.a36hdr.Config
import com.a36hdr.ModuleStatus
import kotlinx.coroutines.delay

private fun currentHz(context: Context): Int =
    context.getSystemService(DisplayManager::class.java)
        .getDisplay(Display.DEFAULT_DISPLAY).refreshRate.roundToInt()

@Composable
private fun RowScope.HomeTile(title: String, value: String, caption: String, active: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    Surface(
        shape = shape,
        color = if (LocalGlass.current && shaderGlass) Color.Transparent else if (active) colors.primary else colors.surfaceContainer,
        contentColor = if (active) colors.onPrimary else colors.onSurface,
        border = if (LocalGlass.current) glassBorder() else null,
        modifier = Modifier.weight(1f).aspectRatio(0.75f).then(modifier).liquidGlass(28.dp, if (active) colors.primary.copy(alpha = 0.7f) else colors.surface.copy(alpha = 0.4f)),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2)
            Text(value, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
            Text(caption, style = MaterialTheme.typography.bodySmall, maxLines = 2)
        }
    }
}

@Composable
private fun StatusLine(ok: Boolean, text: String) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = if (ok) tr("يعمل", "OK") else tr("لا يعمل", "Not working"),
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(text)
    }
}

@Composable
fun HomeScreen(
    state: Config.State,
    shared: Boolean,
    update: (Config.State) -> Unit,
    openCamera: () -> Unit,
) {
    val context = LocalContext.current
    var system by remember { mutableStateOf(systemHooksActive(context)) }
    var info by remember { mutableStateOf(displayInfo(context)) }
    var hz by remember { mutableStateOf(currentHz(context)) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val choose: (Int) -> Unit = { rate ->
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { RefreshRate.apply(context, rate) }
            error = if (result.ok) null else result.output
            if (result.ok) update(state.copy(rate = rate))
            delay(500)
            hz = currentHz(context)
            busy = false
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            system = systemHooksActive(context)
            info = displayInfo(context)
            hz = currentHz(context)
            delay(1_000)
        }
    }
    val module = ModuleStatus.isActive()
    val ready = module && shared && system

    val tap = rememberTap()
    val hdrTouch = remember { MutableInteractionSource() }
    val hzTouch = remember { MutableInteractionSource() }
    val camTouch = remember { MutableInteractionSource() }
    Page {
        item { GreetingHeader() }
        item { DoodleScene() }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeTile(
                    title = "HDR",
                    value = if (state.enabled) tr("يعمل", "On") else tr("متوقف", "Off"),
                    caption = when {
                        !state.enabled -> tr("اضغط للتشغيل", "Tap to turn on")
                        !ready -> tr("الموديول غير جاهز", "Module not ready")
                        state.apps.isEmpty() -> tr("اختر تطبيقات", "Choose apps")
                        else -> tr("${state.apps.size} تطبيقات", "${state.apps.size} apps")
                    },
                    active = state.enabled,
                    modifier = Modifier.liquidPress(hdrTouch).clip(RoundedCornerShape(28.dp))
                        .toggleable(state.enabled, hdrTouch, LocalIndication.current) { tap(); Eggs.hit(context, "disco", 8, "حفلة HDR! 🪩", "HDR disco! 🪩"); update(state.copy(enabled = it)) },
                )
                HomeTile(
                    title = tr("معدل التحديث", "Refresh rate"),
                    value = "\u200E$hz Hz",
                    caption = if (state.rate == 0) {
                        tr("النظام · اضغط للتبديل", "System · tap to change")
                    } else {
                        tr("مثبت \u200E${state.rate} · اضغط للتبديل", "Fixed ${state.rate} · tap to change")
                    },
                    active = state.rate != 0,
                    modifier = Modifier.liquidPress(hzTouch).clip(RoundedCornerShape(28.dp)).clickable(hzTouch, LocalIndication.current, enabled = !busy) {
                        tap()
                        Eggs.hit(context, "turbo", 6, "وضع التوربو! (مزحة، الشاشة آخرها 120) 🚀", "Turbo mode! (kidding, 120 is the limit) 🚀")
                        choose(when (state.rate) { 120 -> 60; 60 -> 0; else -> 120 })
                    },
                )
                HomeTile(
                    title = tr("الكاميرا", "Camera"),
                    value = "Beta",
                    caption = tr("اضغط للفتح", "Tap to open"),
                    active = false,
                    modifier = Modifier.liquidPress(camTouch).clip(RoundedCornerShape(28.dp))
                        .clickable(camTouch, LocalIndication.current) { tap(); openCamera() },
                )
            }
        }
        error?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
        item {
            Section(tr("حالة الموديول", "Module status"), Icons.Filled.CheckCircle) {
                StatusLine(module, tr("مفعّل في LSPosed على هذا التطبيق", "Enabled in LSPosed for this app"))
                StatusLine(shared, tr("الإعدادات مقروءة للـ hooks", "Settings readable by hooks"))
                StatusLine(system, tr("hooks النظام تعمل (بعد الإقلاع بنحو 30 ثانية)", "System hooks running (about 30 s after boot)"))
                if (!ready) {
                    Text(
                        tr("فعّل الموديول في LSPosed، وحدّد «إطار النظام» و Galaxy Control، ثم أعد التشغيل.", "Enable the module in LSPosed, tick System Framework and Galaxy Control, then reboot."),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
        item {
            Section(tr("الشاشة الآن", "Display now"), Icons.Filled.Info) {
                info.forEach { (name, value) -> InfoRow(name, value) }
            }
        }
    }
}
