package com.a36hdr.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Surface
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.Role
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
private fun RateTile(
    rate: Int,
    caption: String,
    selected: Int,
    busy: Boolean,
    modifier: Modifier,
    onChoose: (Int) -> Unit,
) {
    val active = rate == selected
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(if (active) 28.dp else 16.dp),
        color = if (active) colors.primary else colors.surfaceContainerHighest,
        contentColor = if (active) colors.onPrimary else colors.onSurface,
        modifier = modifier.selectable(selected = active, enabled = !busy, role = Role.RadioButton) { onChoose(rate) },
    ) {
        Column(Modifier.padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (rate == 0) "A" else "\u200E$rate", style = MaterialTheme.typography.headlineSmall)
            Text(caption, style = MaterialTheme.typography.labelMedium)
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
    openApps: () -> Unit,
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

    Page {
        item {
            val colors = MaterialTheme.colorScheme
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (state.enabled && ready) colors.primaryContainer else colors.surfaceVariant,
                ),
                modifier = Modifier.fillMaxWidth()
                    .toggleable(value = state.enabled) { update(state.copy(enabled = it)) },
            ) {
                Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("HDR", style = MaterialTheme.typography.displaySmall)
                        Text(
                            when {
                                !state.enabled -> tr("متوقف", "Off")
                                !ready -> tr("مفعّل، لكن الموديول غير جاهز", "On, but the module is not ready")
                                state.apps.isEmpty() -> tr("مفعّل، لم تختر تطبيقات بعد", "On, no apps selected yet")
                                else -> tr("مفعّل لـ ${state.apps.size} من التطبيقات", "On for ${state.apps.size} apps")
                            },
                        )
                    }
                    Switch(checked = state.enabled, onCheckedChange = null)
                }
            }
        }
        item {
            Section(tr("معدل التحديث", "Refresh rate"), Icons.Filled.Refresh) {
                Text(
                    "\u200E$hz Hz",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Text(
                    tr("معدل الشاشة الآن", "Screen rate right now"),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Row(
                    Modifier.fillMaxWidth().padding(16.dp).selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RateTile(120, tr("سلاسة", "Smooth"), state.rate, busy, Modifier.weight(1f), choose)
                    RateTile(60, tr("توفير", "Saver"), state.rate, busy, Modifier.weight(1f), choose)
                    RateTile(0, tr("النظام", "System"), state.rate, busy, Modifier.weight(1f), choose)
                }
                Text(
                    error ?: tr("يطبَّق على كل الهاتف عبر الروت. 120 ثابتة تستهلك بطارية أكثر.", "Applies to the whole phone through root. Fixed 120 uses more battery."),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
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
        item {
            FilledTonalButton(onClick = openApps, modifier = Modifier.fillMaxWidth()) {
                Text(tr("اختيار التطبيقات", "Choose apps"))
            }
        }
    }
}
