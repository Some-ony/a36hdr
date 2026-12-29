package com.a36hdr.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun verdict(check: HdrCheck): String = when {
    check.error != null -> check.error
    check.layers == null -> tr("تعذرت قراءة SurfaceFlinger.", "Could not read SurfaceFlinger.")
    check.layers == 0 -> tr("لا توجد طبقة HDR على الشاشة. تأكد أن الفيديو نفسه HDR.", "No HDR layer on screen. Make sure the video itself is HDR.")
    check.mode == "NO_HDR" && check.lowPower == true -> tr("هناك طبقة HDR، لكن توفير الطاقة يمنع رفع السطوع.", "HDR layer found, but power saving blocks the brightness boost.")
    check.mode == "NO_HDR" -> tr("هناك طبقة HDR، لكن السطوع غير مرفوع (فيديو صغير؟).", "HDR layer found, but brightness is not boosted (small video?).")
    check.mode == null -> tr("هناك طبقة HDR، ووضع السطوع غير معروف.", "HDR layer found, brightness mode unknown.")
    else -> tr("HDR يعمل ورفع السطوع مفعّل.", "HDR is working and the brightness boost is on.")
}

@Composable
fun CheckScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var check by remember { mutableStateOf<HdrCheck?>(null) }
    var caps by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    LaunchedEffect(Unit) {
        caps = withContext(Dispatchers.IO) {
            val mdnie = root("cat /sys/class/mdnie/mdnie/hdr").output.trim()
            displayInfo(context) + (tr("حالة mDNIe", "mDNIe state") to mdnie) + decoderInfo()
        }
    }

    Page {
        item {
            Section(tr("هل HDR يعمل الآن؟", "Is HDR working now?")) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text(tr("اضغط الزر، ثم انتقل خلال 10 ثوان إلى فيديو HDR وشغّله، وبعدها ارجع إلى هنا.", "Press the button, switch to an HDR video within 10 seconds and play it, then come back."))
                    Button(
                        enabled = !running,
                        onClick = {
                            running = true
                            check = null
                            scope.launch {
                                check = withContext(Dispatchers.IO) { checkHdr(10) }
                                running = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    ) { Text(if (running) tr("جارٍ الفحص...", "Checking...") else tr("ابدأ الفحص", "Start check")) }
                    if (running) LinearProgressIndicator(Modifier.fillMaxWidth())
                    check?.let {
                        Text(verdict(it), style = MaterialTheme.typography.titleMedium)
                        val layers = it.layers ?: "?"
                        val mode = it.mode ?: "?"
                        Text(tr("طبقات HDR: $layers  |  وضع السطوع: $mode", "HDR layers: $layers  |  Brightness mode: $mode"))
                    }
                }
            }
        }
        item { Camera2Section() }
        item {
            Section(tr("قدرات العتاد", "Hardware capabilities")) {
                if (caps.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
                caps.forEach { (name, value) -> InfoRow(name, value) }
            }
        }
    }
}
