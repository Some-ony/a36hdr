package com.a36hdr.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class Option(val key: String, val ar: String, val en: String, val noteAr: String, val noteEn: String)

private val PHOTO = listOf(
    Option("MOREPHOTO", "مزايا تصوير إضافية", "More photo features", "زوم سلس، تصوير ليلي، صور متحركة", "Seamless zoom, night shot, motion photo"),
    Option("RAWUI", "تصوير RAW / DNG", "RAW / DNG capture", "في الوضع التلقائي و Pro", "In Auto and Pro modes"),
    Option("FF", "دقة 50MP بالذكاء الاصطناعي", "AI 50MP and bokeh", "تعديلات floating_feature", "floating_feature tweaks"),
)
private val VIDEO = listOf(
    Option("MOREVIDEO", "مزايا فيديو إضافية", "More video features", "تسجيل مزدوج وخيارات متقدمة", "Dual recording and advanced options"),
    Option("LOGVIDEO", "تصوير LOG", "LOG video", "في وضع Pro Video", "In Pro Video"),
    Option("HLOCK", "تثبيت الأفق", "Horizon lock", "مع Super Steady", "With Super Steady"),
    Option("FRONTSTEADY", "Super Steady أمامي", "Front Super Steady", "غالباً لا يعمل: مكتبة التثبيت غير موجودة", "Likely fails: the stabilisation library is missing"),
    Option("REPAIR", "إخفاء الأوضاع غير المدعومة", "Hide unbacked modes", "يزيل 4K60 و 1080p120", "Removes 4K60 and 1080p120"),
)

private val BETA = listOf(
    Option("PORTRAITX", "تأثيرات البورتريه", "Portrait effects", "بوكيه بعدسة واحدة ووضع فيديو بورتريه", "Single-lens bokeh and portrait video mode"),
    Option("ZOOMX", "زوم إضافي 20×", "Extra zoom 20×", "رقمي، فالجودة تقل", "Digital, so quality drops"),
    Option("ASSISTX", "مزايا Camera Assistant", "Camera Assistant features", "تظهر داخل تطبيق Camera Assistant من Galaxy Store", "Shown in the Camera Assistant app from Galaxy Store"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraScreen(notify: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<CameraModule.Status?>(null) }
    var chosen by remember { mutableStateOf(CameraModule.DEFAULTS) }
    var busy by remember { mutableStateOf(false) }
    var log by remember { mutableStateOf("") }
    var askPatch by remember { mutableStateOf(false) }
    var askRestore by remember { mutableStateOf(false) }
    var allOptions by rememberSaveable { mutableStateOf(false) }
    if (allOptions) {
        CameraFlagsScreen(notify) { allOptions = false }
        return
    }

    suspend fun reload() {
        val next = withContext(Dispatchers.IO) { CameraModule.status() }
        status = next
        chosen = next.config
    }
    fun runAction(action: () -> RootResult) {
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { action() }
            log = result.output.trim()
            notify(if (result.ok) tr("تم", "Done") else tr("فشل، راجع النتيجة", "Failed, see the output"))
            reload()
            busy = false
        }
    }
    LaunchedEffect(Unit) { reload() }

    val current = status
    if (current == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val changes = chosen.count { (key, value) -> current.config[key] != value }

    @Composable
    fun toggle(option: Option) {
        SwitchRow(tr(option.ar, option.en), tr(option.noteAr, option.noteEn), chosen[option.key] == "1") {
            chosen = chosen + (option.key to if (it) "1" else "0")
        }
    }

    Box(Modifier.fillMaxSize()) {
        Page {
            item {
                Section(tr("موديول الكاميرا", "Camera module"), Icons.Filled.Info) {
                    InfoRow(
                        "Asaadkhy Camera",
                        when {
                            !current.rooted -> current.error
                            current.pendingReboot -> tr("تم التثبيت، أعد تشغيل الهاتف", "Installed, reboot the phone")
                            !current.installed -> tr("غير مثبت", "Not installed")
                            current.outdated -> tr("نسخة قديمة تسبب تعطّل الكاميرا، حدّثها", "Old version that crashes the camera, update it")
                            current.disabled -> tr("معطّل. الباتش يعيد تفعيله", "Disabled. Patching turns it back on")
                            else -> tr("مثبت وجاهز", "Installed and ready")
                        },
                    )
                    if (current.rooted && (!current.installed || current.outdated) && !current.pendingReboot) {
                        Button(
                            onClick = { runAction { CameraModule.install(context).also { AppLog.result(context, "camera install", it) } } },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        ) { Text(if (current.installed) tr("تحديث الموديول", "Update module") else tr("تثبيت الموديول", "Install module")) }
                    }
                }
            }
            if (current.installed && !current.outdated && !current.pendingReboot) {
                item {
                    Section(tr("متقدم", "Advanced"), Icons.Filled.Build) {
                        OutlinedButton(onClick = { allOptions = true }, Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            Text(tr("كل خيارات ملف الكاميرا", "All options in the camera file"))
                        }
                    }
                }
            }
            item {
                Section(tr("الأساسي", "Base"), Icons.Filled.Star) {
                    toggle(Option("CORE", "الحزمة الأساسية", "Core pack", "50MP، فيديو Pro، HDR10+، هايبرلابس، وإظهار 4K60 (قد لا يكون حقيقياً)", "50MP, Pro video, HDR10+, hyperlapse, and a 4K60 entry (may not be real)"))
                }
            }
            item { Section(tr("الصور", "Photo"), Icons.Filled.Build) { PHOTO.forEach { toggle(it) } } }
            item {
                Section(tr("الفيديو", "Video"), Icons.Filled.PlayArrow) {
                    InfoRow("Super Steady 60fps", tr("«الاثنين» سبّب انهيار الكاميرا سابقاً", "\"Both\" has crashed the camera before"))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        val choices = listOf("off" to tr("إيقاف", "Off"), "main" to tr("الرئيسية", "Main"), "both" to tr("الاثنين", "Both"))
                        choices.forEachIndexed { index, (value, name) ->
                            SegmentedButton(
                                selected = chosen["STEADY60"] == value,
                                onClick = { chosen = chosen + ("STEADY60" to value) },
                                shape = SegmentedButtonDefaults.itemShape(index, choices.size),
                            ) { Text(name) }
                        }
                    }
                    VIDEO.forEach { toggle(it) }
                }
            }
            item {
                Section(tr("تجريبي (Beta)", "Beta"), Icons.Filled.Star) {
                    InfoRow(tr("قد تعطّل الكاميرا", "May crash the camera"), tr("فعّل واحداً كل مرة، ثم Patch وجرّب. للرجوع أطفئه و Patch.", "Turn on one at a time, then Patch and test. To undo, turn it off and Patch."))
                    BETA.forEach { toggle(it) }
                }
            }
            if (current.installed) {
                item {
                    OutlinedButton(onClick = { askRestore = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("استعادة الكاميرا الأصلية", "Restore stock camera"))
                    }
                }
            }
            if (log.isNotEmpty()) {
                item {
                    Section(tr("النتيجة", "Output"), Icons.Filled.Info) {
                        Text("\u200E$log", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
            // Keeps the last row clear of the corner button.
            item { Column(Modifier.padding(top = 48.dp), verticalArrangement = Arrangement.Center) {} }
        }
        if (current.installed && !current.outdated && !current.pendingReboot) {
            SmallFloatingActionButton(
                onClick = { if (!busy) askPatch = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = LocalBottomSpace.current + 4.dp),
            ) {
                if (busy) {
                    CircularProgressIndicator(Modifier.padding(8.dp))
                } else {
                    Text(if (changes == 0) "Patch" else "Patch ($changes)", Modifier.padding(horizontal = 12.dp))
                }
            }
        }
    }

    if (askPatch) {
        ConfirmDialog("Patch", tr("ستغلق الكاميرا وقد تُمسح إعداداتها.", "The camera app will close and its settings may be cleared."), { askPatch = false }) {
            runAction { CameraModule.patch(context, chosen) }
        }
    }
    if (askRestore) {
        ConfirmDialog(tr("استعادة الأصلي", "Restore stock"), tr("يعطّل الموديول ويمسح إعدادات تطبيق الكاميرا.", "Disables the module and clears the camera app's settings."), { askRestore = false }) {
            runAction { CameraModule.restore(context) }
        }
    }
}
