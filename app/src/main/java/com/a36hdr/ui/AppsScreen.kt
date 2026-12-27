@file:OptIn(ExperimentalMaterial3Api::class)

package com.a36hdr.ui

import androidx.compose.foundation.Image
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.a36hdr.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppFilter(private val ar: String, private val en: String) {
    ALL("الكل", "All"), SELECTED("المحددة", "Selected"), USER("المثبتة", "Installed"), SYSTEM("النظام", "System");

    val label get() = tr(ar, en)
}

/** Video apps that usually carry HDR content. Only installed ones get selected. */
private val SUGGESTED = setOf(
    "com.google.android.youtube",
    "com.netflix.mediaclient",
    "com.amazon.avod.thirdpartyclient",
    "com.sec.android.gallery3d",
    "com.samsung.android.video",
    "org.videolan.vlc",
)

private fun rateName(rate: Int) = if (rate == 0) tr("تلقائي", "Auto") else "\u200E$rate Hz"

private fun nextRate(rate: Int) = when (rate) {
    0 -> 120
    120 -> 60
    else -> 0
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppsScreen(state: Config.State, update: (Config.State) -> Unit, notify: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(AppFilter.ALL) }
    LaunchedEffect(Unit) { apps = withContext(Dispatchers.IO) { loadApps(context) } }

    val all = apps
    if (all == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    var rates by rememberSaveable { mutableStateOf(false) }
    val shown = all.filter { app ->
        (app.label.contains(query, true) || app.pkg.contains(query, true)) && when (filter) {
            AppFilter.ALL -> true
            AppFilter.SELECTED -> if (rates) app.pkg in state.rate120 || app.pkg in state.rate60 else app.pkg in state.apps
            AppFilter.USER -> !app.system
            AppFilter.SYSTEM -> app.system
        }
    }

    Column(Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            listOf(false to "HDR", true to tr("معدل التحديث", "Refresh rate")).forEachIndexed { index, (value, name) ->
                SegmentedButton(
                    selected = rates == value,
                    onClick = { rates = value },
                    shape = SegmentedButtonDefaults.itemShape(index, 2),
                ) { Text(name) }
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(tr("بحث", "Search")) },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, tr("مسح البحث", "Clear search")) }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        )
        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppFilter.entries.forEach {
                FilterChip(selected = filter == it, onClick = { filter = it }, label = { Text(it.label) })
            }
        }
        if (rates) {
            Text(
                tr("الافتراضي لكل التطبيقات", "Default for all apps"),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.labelLarge,
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                listOf(0, 60, 120).forEachIndexed { index, rate ->
                    SegmentedButton(
                        selected = state.rateAll == rate,
                        onClick = { update(state.copy(rateAll = rate)) },
                        shape = SegmentedButtonDefaults.itemShape(index, 3),
                    ) { Text(rateName(rate)) }
                }
            }
        }
        FlowRow(Modifier.padding(horizontal = 4.dp)) {
            val visible = shown.map { it.pkg }
            if (rates) {
                TextButton(onClick = { update(state.withRate(visible, 120)) }) { Text(tr("المعروضة 120", "Shown to 120")) }
                TextButton(onClick = { update(state.withRate(visible, 60)) }) { Text(tr("المعروضة 60", "Shown to 60")) }
                TextButton(onClick = { update(state.copy(rate120 = emptySet(), rate60 = emptySet())) }) { Text(tr("مسح القواعد", "Clear rules")) }
            } else {
                TextButton(onClick = { update(state.copy(apps = state.apps + visible)) }) { Text(tr("تحديد الكل", "Select all")) }
                TextButton(onClick = { update(state.copy(apps = state.apps - visible.toSet())) }) { Text(tr("إلغاء الكل", "Deselect all")) }
                TextButton(onClick = {
                    val found = all.map { it.pkg }.filter { it in SUGGESTED }
                    update(state.copy(apps = state.apps + found))
                    notify(tr("حُددت ${found.size} تطبيقات مقترحة. أضفها أيضاً في Scope.", "Selected ${found.size} suggested apps. Add them to the LSPosed scope too."))
                }) { Text(tr("المقترحة", "Suggested")) }
                Text(tr("المحدد: ${state.apps.size}", "Selected: ${state.apps.size}"), modifier = Modifier.padding(12.dp))
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomSpace.current)) {
            items(shown, key = { it.pkg }) { app ->
                val checked = app.pkg in state.apps
                var menu by remember { mutableStateOf(false) }
                ListItem(
                    leadingContent = { Image(app.icon.asImageBitmap(), null, Modifier.size(40.dp)) },
                    headlineContent = { Text(app.label) },
                    supportingContent = { Text(app.pkg) },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (rates) {
                                // Tapping cycles: default, 120, 60.
                                val own = when (app.pkg) { in state.rate60 -> 60; in state.rate120 -> 120; else -> 0 }
                                FilterChip(
                                    selected = own != 0,
                                    onClick = { update(state.withRate(listOf(app.pkg), nextRate(own))) },
                                    label = { Text(rateName(own)) },
                                )
                            } else {
                                Checkbox(checked = checked, onCheckedChange = null)
                            }
                            Box {
                                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, tr("خيارات", "Options")) }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(text = { Text(tr("فتح", "Open")) }, onClick = {
                                        menu = false
                                        val intent = context.packageManager.getLaunchIntentForPackage(app.pkg)
                                        if (intent != null) context.startActivity(intent) else notify(tr("لا يمكن فتحه", "Cannot open it"))
                                    })
                                    DropdownMenuItem(text = { Text(tr("إيقاف إجباري (لتطبيق الإعدادات)", "Force stop (to apply settings)")) }, onClick = {
                                        menu = false
                                        scope.launch {
                                            val result = withContext(Dispatchers.IO) { root("am force-stop ${app.pkg}") }
                                            notify(if (result.ok) tr("أُوقف ${app.label}", "Stopped ${app.label}") else result.output)
                                        }
                                    })
                                }
                            }
                        }
                    },
                    modifier = if (rates) Modifier else Modifier.toggleable(value = checked) { on ->
                        update(state.copy(apps = if (on) state.apps + app.pkg else state.apps - app.pkg))
                    },
                )
            }
        }
    }
}
