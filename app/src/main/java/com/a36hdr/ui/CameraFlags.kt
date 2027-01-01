@file:OptIn(ExperimentalMaterial3Api::class)

package com.a36hdr.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One line of camera-feature.xml: a `value` entry, or a shooting mode with an `enable` switch. */
data class Flag(val name: String, val stock: String?, val current: String, val mode: Boolean) {
    /** The key used in the module's custom file. */
    val key get() = if (mode) "$name@enable" else name
}

object CameraFlags {
    private const val STOCK = "/data/adb/asaadkhy_camera/stock/camera-feature.xml"
    private const val LIVE = "/system/cameradata/camera-feature.xml"
    private const val CUSTOM = "/sdcard/Asaadkhy_custom.flags"
    private val NAME = Regex("""<local name="([A-Z0-9_]+)"""")
    private val VALUE = Regex("""\svalue="([^"]*)"""")
    private val ENABLE = Regex("""\senable="(true|false)"""")

    /** Only these characters are accepted by the module, and they are safe inside shell quotes. */
    private val SAFE = Regex("[A-Za-z0-9._,x-]+")
    private val KEY = Regex("[A-Z0-9_]+(@enable)?")

    fun editable(value: String) = SAFE.matches(value)

    /** Known to crash this phone, or to need hardware it does not have. */
    val RISKY = setOf(
        "SUPPORT_SEAMLESS_ZOOM", "SUPPORT_BACK_TELE_PRO", "SUPPORT_BACK_TELE_PRO_VIDEO",
        "SUPPORT_NORMAL_TELE_ZOOM_UX", "SUPPORT_DUAL_BOKEH_EFFECT", "SUPPORT_DUAL_BOKEH_VIDEO",
    )

    private fun parse(xml: String): Map<String, Pair<String, Boolean>> = xml.lineSequence().mapNotNull { line ->
        val name = NAME.find(line)?.groupValues?.get(1) ?: return@mapNotNull null
        VALUE.find(line)?.let { return@mapNotNull name to (it.groupValues[1] to false) }
        ENABLE.find(line)?.let { name to (it.groupValues[1] to true) }
    }.toMap()

    /** Blocking. Null when root or the module's stock copy is missing. */
    fun load(): Pair<List<Flag>, Map<String, String>>? {
        val stockRead = root("cat $STOCK")
        if (!stockRead.ok) return null
        val stock = parse(stockRead.output)
        if (stock.isEmpty()) return null
        val live = parse(root("nsenter -t 1 -m -- cat $LIVE 2>/dev/null || cat $LIVE").output)
        val flags = (stock.keys + live.keys).sorted().map { name ->
            val (value, mode) = live[name] ?: stock.getValue(name)
            Flag(name, stock[name]?.first, value, mode)
        }
        val custom = root("cat $CUSTOM 2>/dev/null; true").output.lineSequence()
            .map { it.trim() }.filter { '=' in it && !it.startsWith("#") }
            .associate { it.substringBefore('=') to it.substringAfter('=') }
        return flags to custom
    }

    /** Blocking. Writes the custom file and runs the module's patcher. */
    fun apply(context: Context, custom: Map<String, String>): RootResult {
        val lines = custom.filter { (k, v) -> KEY.matches(k) && SAFE.matches(v) }.map { (k, v) -> "$k=$v" }
        val write = if (lines.isEmpty()) "rm -f $CUSTOM" else "printf '%s\\n' ${lines.joinToString(" ") { "'$it'" }} > $CUSTOM"
        val dir = CameraModule.DIR
        return root("$write && rm -f $dir/disable $dir/skip_mount && sh $dir/apply.sh 2>&1", 120)
            .also { AppLog.result(context, "camera custom flags (${lines.size})", it) }
    }
}

/** Every option in the phone's own camera feature file, for the user to try. */
@Composable
fun CameraFlagsScreen(notify: (String) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var flags by remember { mutableStateOf<List<Flag>?>(null) }
    var saved by remember { mutableStateOf(emptyMap<String, String>()) }
    var custom by remember { mutableStateOf(emptyMap<String, String>()) }
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Flag?>(null) }
    var busy by remember { mutableStateOf(false) }

    suspend fun reload() {
        val result = withContext(Dispatchers.IO) { CameraFlags.load() }
        flags = result?.first
        saved = result?.second ?: emptyMap()
        custom = saved
        loading = false
    }
    fun apply(next: Map<String, String>) {
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { CameraFlags.apply(context, next) }
            notify(if (result.ok) tr("تم. افتح الكاميرا وجرّب", "Done. Open the camera and try") else result.output.takeLast(200))
            reload()
            busy = false
        }
    }
    LaunchedEffect(Unit) { reload() }
    BackHandler(onBack = onClose)

    val shown = flags.orEmpty().filter { it.name.contains(query.trim().replace(' ', '_'), ignoreCase = true) }

    Page {
        item {
            Section(tr("كل خيارات الكاميرا", "All camera options")) {
                InfoRow(
                    tr("انتبه", "Careful"),
                    tr(
                        "غيّر خياراً أو اثنين ثم اضغط تطبيق وجرّب. إذا تعطّلت الكاميرا اضغط «إلغاء كل تعديلاتي».",
                        "Change one or two, press Apply and try. If the camera breaks, press \"Remove all my changes\".",
                    ),
                )
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), label = { Text(tr("بحث", "Search")) }, singleLine = true)
                Button(
                    enabled = !busy && flags != null && custom != saved,
                    onClick = { apply(custom) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) { Text(if (busy) "…" else tr("تطبيق", "Apply") + " (${custom.size})") }
                OutlinedButton(
                    enabled = !busy && (saved.isNotEmpty() || custom.isNotEmpty()),
                    onClick = { apply(emptyMap()) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) { Text(tr("إلغاء كل تعديلاتي", "Remove all my changes")) }
                TextButton(onClick = onClose, Modifier.padding(horizontal = 8.dp)) { Text(tr("رجوع", "Back")) }
            }
        }
        if (flags == null) {
            item {
                Text(
                    if (loading) "…" else tr("تعذرت القراءة. ثبّت موديول الكاميرا، أعد التشغيل، وامنح الروت.", "Could not read. Install the camera module, reboot and grant root."),
                    Modifier.padding(16.dp),
                )
            }
        }
        items(shown, key = { it.name }) { flag ->
            val value = custom[flag.key] ?: flag.current
            val boolean = value == "true" || value == "false"
            Card(Modifier.fillMaxWidth()) {
                ListItem(
                    headlineContent = { Text("\u200E${flag.name}", style = MaterialTheme.typography.bodyMedium) },
                    supportingContent = {
                        Column {
                            Text("\u200E$value  ·  " + tr("الأصلي: ", "stock: ") + (flag.stock ?: tr("غير موجود", "none")))
                            if (flag.name in CameraFlags.RISKY) {
                                Text(tr("خطر: قد يعطّل الكاميرا", "Risky: may crash the camera"), color = MaterialTheme.colorScheme.error)
                            }
                            if (flag.key in custom) {
                                TextButton(onClick = { custom = custom - flag.key }) { Text(tr("تراجع", "Undo")) }
                            }
                        }
                    },
                    trailingContent = {
                        if (boolean) Switch(value == "true", { custom = custom + (flag.key to it.toString()) }, enabled = !busy)
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = if (!boolean && CameraFlags.editable(value) && !busy) Modifier.clickable { editing = flag } else Modifier,
                )
            }
        }
    }

    editing?.let { flag ->
        var text by remember(flag) { mutableStateOf(custom[flag.key] ?: flag.current) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("\u200E${flag.name}") },
            text = { OutlinedTextField(text, { text = it }, singleLine = true, isError = !CameraFlags.editable(text)) },
            confirmButton = {
                TextButton(
                    enabled = CameraFlags.editable(text),
                    onClick = {
                        custom = custom + (flag.key to text)
                        editing = null
                    },
                ) { Text(tr("موافق", "OK")) }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text(tr("إلغاء", "Cancel")) } },
        )
    }
}
