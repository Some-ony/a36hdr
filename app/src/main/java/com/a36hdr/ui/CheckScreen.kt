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
    check.layers == null -> "تعذرت قراءة SurfaceFlinger."
    check.layers == 0 -> "لا توجد طبقة HDR على الشاشة. تأكد أن الفيديو نفسه HDR."
    check.mode == "NO_HDR" && check.lowPower == true -> "هناك طبقة HDR، لكن توفير الطاقة يمنع رفع السطوع."
    check.mode == "NO_HDR" -> "هناك طبقة HDR، لكن السطوع غير مرفوع (فيديو صغير؟)."
    check.mode == null -> "هناك طبقة HDR، ووضع السطوع غير معروف."
    else -> "HDR يعمل ورفع السطوع مفعّل."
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
            displayInfo(context) + ("حالة mDNIe" to mdnie) + decoderInfo()
        }
    }

    Page {
        item {
            Section("هل HDR يعمل الآن؟") {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text("اضغط الزر، ثم انتقل خلال 10 ثوان إلى فيديو HDR وشغّله، وبعدها ارجع إلى هنا.")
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
                    ) { Text(if (running) "جارٍ الفحص..." else "ابدأ الفحص") }
                    if (running) LinearProgressIndicator(Modifier.fillMaxWidth())
                    check?.let {
                        Text(verdict(it), style = MaterialTheme.typography.titleMedium)
                        Text("طبقات HDR: ${it.layers ?: "?"}  |  وضع السطوع: ${it.mode ?: "?"}")
                    }
                }
            }
        }
        item {
            Section("قدرات العتاد") {
                if (caps.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
                caps.forEach { (name, value) -> InfoRow(name, value) }
            }
        }
    }
}
