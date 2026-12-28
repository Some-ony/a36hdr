@file:OptIn(ExperimentalMaterial3Api::class)

package com.a36hdr.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Build
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
    openApps: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var killed by remember { mutableStateOf(false) }
    var rooted by remember { mutableStateOf(false) }
    var askReboot by remember { mutableStateOf(false) }
    var askReset by remember { mutableStateOf(false) }
    var animation by remember {
        mutableStateOf(Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f))
    }
    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.IO) { root("getprop ${Config.DISABLE_PROP}") }
        rooted = result.ok
        killed = result.output.trim() == "1"
    }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { Backup.write(context, uri, state, ui) } }
            notify(result.fold({ tr("تم حفظ الإعدادات", "Settings saved") }, { it.message ?: it.toString() }))
        }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val data = Backup.read(context, uri)
                    DownloadRing.save(context, data.ring)
                    // These need root; the rest is restored without it.
                    val rate = RefreshRate.apply(context, data.state.rate)
                    val camera = if (data.camera.isEmpty()) null else CameraModule.save(context, data.camera)
                    data to (rate.ok && camera?.ok != false)
                }
            }
            result.onSuccess { (data, complete) ->
                update(data.state)
                updateUi(data.ui)
                notify(
                    if (complete) tr("تمت الاستعادة. للكاميرا اضغط باتش", "Restored. Press Patch in Camera to apply it")
                    else tr("تمت الاستعادة، وبعض الأجزاء تحتاج روت", "Restored; some parts need root"),
                )
            }.onFailure { notify(it.message ?: it.toString()) }
        }
    }

    Page {
        item {
            Section(tr("التطبيقات", "Apps"), Icons.AutoMirrored.Filled.List) {
                LinkRow("HDR", tr("المحددة: ${state.apps.size}", "Selected: ${state.apps.size}")) { openApps("hdr") }
                LinkRow(
                    tr("معدل التحديث لكل تطبيق", "Refresh rate per app"),
                    "\u200E120 Hz: ${state.rate120.size}  ·  60 Hz: ${state.rate60.size}",
                ) { openApps("rate") }
                InfoRow(
                    tr("ملاحظة", "Note"),
                    tr("يحتاج LSPosed مع تحديد «إطار النظام»", "Needs LSPosed with System Framework ticked"),
                )
            }
        }
        item {
            Section("Language / اللغة", Icons.Filled.Build) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    listOf(false to "العربية", true to "English").forEachIndexed { index, (english, name) ->
                        SegmentedButton(
                            selected = ui.english == english,
                            onClick = { updateUi(ui.copy(english = english)) },
                            shape = SegmentedButtonDefaults.itemShape(index, 2),
                        ) { Text(name) }
                    }
                }
            }
        }
        item {
            Section(tr("خيارات HDR", "HDR options"), Icons.Filled.Star) {
                InfoRow(
                    tr("مساحة HDR عند أعلى سطوع", "HDR headroom at max brightness"),
                    tr("يخفّض سطوع SDR أثناء عرض HDR حتى تبقى الإضاءات أسطع منه. لا يرفع ذروة الشاشة.", "Dims SDR while HDR is on screen so highlights stay brighter than it. The screen's peak is not raised."),
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    val choices = listOf(0, 125, 150, 200)
                    choices.forEachIndexed { index, value ->
                        SegmentedButton(
                            selected = state.headroom == value,
                            onClick = { update(state.copy(headroom = value)) },
                            shape = SegmentedButtonDefaults.itemShape(index, choices.size),
                        ) { Text(if (value == 0) tr("إيقاف", "Off") else "\u200E${value / 100.0}×") }
                    }
                }
                SwitchRow(tr("وضع سينما", "Cinema mode"), tr("محسّن الفيديو من سامسونج للتطبيقات المختارة", "Samsung video enhancer for selected apps"), state.cinema) {
                    update(state.copy(cinema = it))
                }
                SwitchRow(tr("سطوع HDR للفيديو الصغير", "HDR boost for small video"), tr("فيديو أقل من نصف الشاشة يأخذ رفع السطوع", "Video under half the screen still gets the boost"), state.smallLayerBoost) {
                    update(state.copy(smallLayerBoost = it))
                }
                SwitchRow(tr("HDR مع توفير الطاقة", "HDR during power saving"), tr("يستهلك بطارية أكثر", "Uses more battery"), state.lowPowerBoost) {
                    update(state.copy(lowPowerBoost = it))
                }
                SwitchRow(tr("تأثير mDNIe HDR", "mDNIe HDR effect"), tr("تحسين ألوان من سامسونج، ليس HDR حقيقياً", "Samsung colour enhancement, not real HDR"), state.mdnie) {
                    update(state.copy(mdnie = it))
                }
                SwitchRow(tr("وضع HDR للنافذة", "HDR window mode"), tr("يسري بعد إعادة فتح التطبيق", "Applies after reopening the app"), state.windowHdr) {
                    update(state.copy(windowHdr = it))
                }
                SwitchRow(tr("الإعلان عن HDR10+", "Report HDR10+"), tr("تجريبي: الشاشة لا تدعمه أصلاً", "Experimental: the display does not support it"), state.hdr10Plus) {
                    update(state.copy(hdr10Plus = it))
                }
            }
        }
        item {
            Section(tr("سرعة الحركات", "Animation speed"), Icons.Filled.PlayArrow) {
                InfoRow(
                    tr("انتقالات النظام", "System transitions"),
                    if (rooted) tr("الأسرع يجعل الهاتف يبدو أخف", "Faster makes the phone feel snappier") else tr("يحتاج صلاحية root", "Needs root"),
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    val choices = listOf(1f to "1×", 0.5f to "0.5×", 0f to tr("بدون", "Off"))
                    choices.forEachIndexed { index, (scale, name) ->
                        SegmentedButton(
                            selected = animation == scale,
                            enabled = rooted,
                            onClick = {
                                scope.launch {
                                    val command = listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")
                                        .joinToString(" && ") { "settings put global $it $scale" }
                                    val result = withContext(Dispatchers.IO) { root(command) }
                                    if (result.ok) animation = scale else notify(result.output)
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, choices.size),
                        ) { Text("\u200E$name") }
                    }
                }
            }
        }
        item {
            Section(tr("المظهر", "Appearance"), Icons.Filled.Face) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = ui.theme == mode,
                            onClick = { updateUi(ui.copy(theme = mode)) },
                            shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                        ) { Text(mode.label) }
                    }
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    CardStyle.entries.forEachIndexed { index, style ->
                        SegmentedButton(
                            selected = ui.style == style,
                            onClick = { updateUi(ui.copy(style = style)) },
                            shape = SegmentedButtonDefaults.itemShape(index, CardStyle.entries.size),
                        ) { Text(style.label) }
                    }
                }
                SwitchRow(tr("اهتزاز عند اللمس", "Vibration feedback"), tr("يتبع إعداد اهتزاز اللمس في الهاتف", "Follows the phone's touch vibration setting"), ui.haptics) { updateUi(ui.copy(haptics = it)) }
                SwitchRow(tr("أسود حالك", "Pitch black"), tr("خلفية سوداء تماماً لشاشة AMOLED", "True black background for AMOLED"), ui.pitchBlack) { updateUi(ui.copy(pitchBlack = it)) }
                SwitchRow(tr("ألوان ديناميكية", "Dynamic colour"), tr("من خلفية الشاشة", "From your wallpaper"), ui.dynamicColor) { updateUi(ui.copy(dynamicColor = it)) }
            }
        }
        item { RingSection(notify) }
        item {
            Section(tr("النسخ الاحتياطي", "Backup"), Icons.Filled.Refresh) {
                OutlinedButton(onClick = { save.launch("galaxy-control-settings.json") }, Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Text(tr("حفظ الإعدادات", "Save settings"))
                }
                OutlinedButton(
                    onClick = { load.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Text(tr("استعادة من ملف", "Restore from a file"))
                }
            }
        }
        item {
            Section(tr("الأمان", "Safety"), Icons.Filled.Lock) {
                SwitchRow(
                    tr("إيقاف الطوارئ", "Kill switch"),
                    if (rooted) tr("يمنع كل الـ hooks بعد إعادة التشغيل", "Blocks all hooks after a reboot") else tr("يحتاج صلاحية root", "Needs root"),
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
                    Text(tr("إعادة تشغيل الهاتف", "Reboot phone"))
                }
                OutlinedButton(onClick = { askReset = true }, Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Text(tr("استعادة الإعدادات الافتراضية", "Restore default settings"))
                }
            }
        }
        item {
            Section(tr("دليل سريع", "Quick guide"), Icons.Filled.Info) {
                InfoRow("1. LSPosed", tr("فعّل الموديول وحدّد «إطار النظام» و Galaxy Control وتطبيقاتك، ثم أعد التشغيل.", "Enable the module, tick System Framework, Galaxy Control and your apps, then reboot."))
                InfoRow(tr("2. التطبيقات", "2. Apps"), tr("حدّدها أعلى هذه الصفحة أيضاً، ثم شغّل HDR من الرئيسية.", "Select them at the top of this page too, then turn HDR on from Home."))
                InfoRow(tr("3. الفحص", "3. Check"), tr("أطفئ توفير الطاقة، ثم استخدم شاشة الفحص مع فيديو HDR.", "Turn off power saving, then use the Check screen with an HDR video."))
                InfoRow(tr("معدل التحديث", "Refresh rate"), tr("تختاره من الرئيسية ويشمل كل الهاتف، ويحتاج روت فقط. توفير الطاقة قد يحدّه عند 60.", "Set it on Home; it covers the whole phone and only needs root. Power saving can cap it at 60."))
                InfoRow(tr("زر القائمة السريعة", "Quick Settings button"), tr("اسحب القائمة، اضغط القلم أو +، ثم أضف «معدل التحديث».", "Open Quick Settings, tap edit or +, then add the refresh rate button."))
                InfoRow(tr("حدود الموديول", "Limits"), tr("لا يحوّل SDR إلى HDR حقيقي، ولا يضيف Dolby Vision.", "It cannot turn SDR into real HDR or add Dolby Vision."))
            }
        }
        item {
            Section(tr("حول", "About"), Icons.Filled.Person) {
                InfoRow("Galaxy Control", tr("الإصدار 13.0", "Version 13.0"))
                LinkRow("hxreborn", tr("فكرة حلقة التنزيل: punch-hole-download-progress (GPL-3.0)", "Download ring idea: punch-hole-download-progress (GPL-3.0)")) {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/hxreborn/punch-hole-download-progress"))
                    runCatching { context.startActivity(intent) }
                        .onFailure { notify(tr("لا يوجد تطبيق يفتح الرابط", "No app can open the link")) }
                }
                ListItem(
                    headlineContent = { Text("Telegram") },
                    supportingContent = { Text("\u200E@asaadkhy") },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/asaadkhy"))
                        runCatching { context.startActivity(intent) }
                            .onFailure { notify(tr("لا يوجد تطبيق يفتح الرابط", "No app can open the link")) }
                    },
                )
            }
        }
    }

    if (askReboot) {
        ConfirmDialog(tr("إعادة التشغيل", "Reboot"), tr("سيعاد تشغيل الهاتف الآن.", "The phone will reboot now."), { askReboot = false }) {
            scope.launch {
                val result = withContext(Dispatchers.IO) { root("svc power reboot") }
                if (!result.ok) notify(result.output)
            }
        }
    }
    if (askReset) {
        ConfirmDialog(tr("استعادة الافتراضي", "Restore defaults"), tr("تُعاد خيارات HDR وتبقى التطبيقات المحددة.", "HDR options are reset; selected apps are kept."), { askReset = false }) {
            update(Config.State(enabled = state.enabled, apps = state.apps, rate = state.rate, rate120 = state.rate120, rate60 = state.rate60))
        }
    }
}

@Composable
private fun LinkRow(title: String, subtitle: String, onClick: () -> Unit) {
    val buzz = LocalBuzz.current
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable { buzz(); onClick() },
    )
}
