package com.a36hdr.ui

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

@Composable
private fun StatusLine(ok: Boolean, text: String) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = if (ok) "يعمل" else "لا يعمل",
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
    LaunchedEffect(Unit) {
        while (true) {
            system = systemHooksActive(context)
            info = displayInfo(context)
            delay(3_000)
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
                                !state.enabled -> "متوقف"
                                !ready -> "مفعّل، لكن الموديول غير جاهز"
                                state.apps.isEmpty() -> "مفعّل، لم تختر تطبيقات بعد"
                                else -> "مفعّل لـ ${state.apps.size} من التطبيقات"
                            },
                        )
                    }
                    Switch(checked = state.enabled, onCheckedChange = null)
                }
            }
        }
        item {
            Section("حالة الموديول") {
                StatusLine(module, "مفعّل في LSPosed على هذا التطبيق")
                StatusLine(shared, "الإعدادات مقروءة للـ hooks")
                StatusLine(system, "hooks النظام تعمل (بعد الإقلاع بنحو 30 ثانية)")
                if (!ready) {
                    Text(
                        "فعّل الموديول في LSPosed، وحدّد «إطار النظام» و A36 HDR، ثم أعد التشغيل.",
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
        item {
            Section("الشاشة الآن") {
                info.forEach { (name, value) -> InfoRow(name, value) }
            }
        }
        item {
            FilledTonalButton(onClick = openApps, modifier = Modifier.fillMaxWidth()) {
                Text("اختيار التطبيقات")
            }
        }
    }
}
