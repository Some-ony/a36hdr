@file:OptIn(ExperimentalMaterial3Api::class)

package com.a36hdr.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.a36hdr.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    state: Config.State,
    update: (Config.State) -> Unit,
    ui: UiSettings,
    updateUi: (UiSettings) -> Unit,
    notify: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var killed by remember { mutableStateOf(false) }
    var rooted by remember { mutableStateOf(false) }
    var askReboot by remember { mutableStateOf(false) }
    var askReset by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.IO) { root("getprop ${Config.DISABLE_PROP}") }
        rooted = result.ok
        killed = result.output.trim() == "1"
    }

    Page {
        item {
            Section("خيارات HDR") {
                SwitchRow("سطوع HDR للفيديو الصغير", "فيديو أقل من نصف الشاشة يأخذ رفع السطوع", state.smallLayerBoost) {
                    update(state.copy(smallLayerBoost = it))
                }
                SwitchRow("HDR مع توفير الطاقة", "يستهلك بطارية أكثر", state.lowPowerBoost) {
                    update(state.copy(lowPowerBoost = it))
                }
                SwitchRow("تأثير mDNIe HDR", "تحسين ألوان من سامسونج، ليس HDR حقيقياً", state.mdnie) {
                    update(state.copy(mdnie = it))
                }
                SwitchRow("وضع HDR للنافذة", "يسري بعد إعادة فتح التطبيق", state.windowHdr) {
                    update(state.copy(windowHdr = it))
                }
                SwitchRow("الإعلان عن HDR10+", "تجريبي: الشاشة لا تدعمه أصلاً", state.hdr10Plus) {
                    update(state.copy(hdr10Plus = it))
                }
            }
        }
        item {
            Section("المظهر") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = ui.theme == mode,
                            onClick = { updateUi(ui.copy(theme = mode)) },
                            shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                        ) { Text(mode.label) }
                    }
                }
                SwitchRow("ألوان ديناميكية", "من خلفية الشاشة", ui.dynamicColor) { updateUi(ui.copy(dynamicColor = it)) }
            }
        }
        item {
            Section("الأمان") {
                SwitchRow(
                    "إيقاف الطوارئ",
                    if (rooted) "يمنع كل الـ hooks بعد إعادة التشغيل" else "يحتاج صلاحية root",
                    killed,
                    enabled = rooted,
                ) { on ->
                    scope.launch {
                        val value = if (on) "1" else "0"
                        val result = withContext(Dispatchers.IO) { root("setprop ${Config.DISABLE_PROP} $value") }
                        if (result.ok) killed = on else notify(result.output)
                    }
                }
                OutlinedButton(onClick = { askReboot = true }, Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Text("إعادة تشغيل الهاتف")
                }
                OutlinedButton(onClick = { askReset = true }, Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Text("استعادة الإعدادات الافتراضية")
                }
            }
        }
        item {
            Section("دليل سريع") {
                InfoRow("1. LSPosed", "فعّل الموديول وحدّد «إطار النظام» و A36 HDR وتطبيقاتك، ثم أعد التشغيل.")
                InfoRow("2. التطبيقات", "حدّدها هنا أيضاً. شغّل المفتاح الرئيسي.")
                InfoRow("3. الفحص", "أطفئ توفير الطاقة، ثم استخدم شاشة الفحص مع فيديو HDR.")
                InfoRow("حدود الموديول", "لا يحوّل SDR إلى HDR حقيقي، ولا يضيف Dolby Vision.")
            }
        }
    }

    if (askReboot) {
        ConfirmDialog("إعادة التشغيل", "سيعاد تشغيل الهاتف الآن.", { askReboot = false }) {
            scope.launch {
                val result = withContext(Dispatchers.IO) { root("svc power reboot") }
                if (!result.ok) notify(result.output)
            }
        }
    }
    if (askReset) {
        ConfirmDialog("استعادة الافتراضي", "تُعاد خيارات HDR وتبقى التطبيقات المحددة.", { askReset = false }) {
            update(Config.State(enabled = state.enabled, apps = state.apps))
        }
    }
}
