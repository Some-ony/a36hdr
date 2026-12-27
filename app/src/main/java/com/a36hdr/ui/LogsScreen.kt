@file:OptIn(ExperimentalMaterial3Api::class)

package com.a36hdr.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.a36hdr.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LogsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var log by remember { mutableStateOf("") }
    var errorsOnly by remember { mutableStateOf(false) }
    LaunchedEffect(refresh) {
        log = withContext(Dispatchers.IO) {
            // No -t here: it would count lines before the tag filter and usually leave nothing.
            val device = root(
                "logcat -d -v time -s ${Config.TAG}:V | tail -n 400; " +
                    "grep -h ${Config.TAG} /data/adb/lspd/log/modules_*.log 2>/dev/null | tail -n 200; " +
                    "tail -n 50 /data/adb/asaadkhy_camera/events.log 2>/dev/null; true",
            )
            AppLog.read(context) + "\n" + device.output
        }
    }
    val lines = log.lines().filter { line ->
        line.isNotBlank() && (!errorsOnly || line.contains(" E/") || line.contains("FAILED"))
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(selected = errorsOnly, onClick = { errorsOnly = !errorsOnly }, label = { Text(tr("الأخطاء فقط", "Errors only")) })
            IconButton(onClick = { refresh++ }) { Icon(Icons.Filled.Refresh, tr("تحديث", "Refresh")) }
            IconButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, lines.joinToString("\n"))
                context.startActivity(Intent.createChooser(send, tr("مشاركة السجلات", "Share logs")))
            }) { Icon(Icons.Filled.Share, tr("مشاركة", "Share")) }
            IconButton(onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) {
                        AppLog.clear(context)
                        root("logcat -c")
                    }
                    refresh++
                }
            }) { Icon(Icons.Filled.Delete, tr("مسح سجل الجهاز", "Clear device log")) }
            TextButton(onClick = {
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText(Config.TAG, lines.joinToString("\n")))
            }) { Text(tr("نسخ", "Copy")) }
        }
        if (lines.isEmpty()) Text(tr("لا توجد سجلات", "No logs"), Modifier.padding(16.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 12.dp + LocalBottomSpace.current)) {
                items(lines) { line ->
                    Text(
                        line,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (line.contains(" E/")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
