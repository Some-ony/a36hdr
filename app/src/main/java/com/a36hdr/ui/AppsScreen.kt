@file:OptIn(ExperimentalMaterial3Api::class)

package com.a36hdr.ui

import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.foundation.Image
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
import androidx.compose.ui.draw.clip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ListItemDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppsScreen(state: Config.State, update: (Config.State) -> Unit, notify: (String) -> Unit, rates: Boolean) {
    var rate by rememberSaveable { mutableStateOf(120) }
    val picked = if (!rates) state.apps else if (rate == 120) state.rate120 else state.rate60
    // One app has at most one rate, so picking it for one removes it from the other.
    val pick: (Set<String>, Boolean) -> Unit = { pkgs, on ->
        update(
            when {
                !rates -> state.copy(apps = if (on) state.apps + pkgs else state.apps - pkgs)
                rate == 120 -> state.copy(
                    rate120 = if (on) state.rate120 + pkgs else state.rate120 - pkgs,
                    rate60 = if (on) state.rate60 - pkgs else state.rate60,
                )
                else -> state.copy(
                    rate60 = if (on) state.rate60 + pkgs else state.rate60 - pkgs,
                    rate120 = if (on) state.rate120 - pkgs else state.rate120,
                )
            },
        )
    }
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
    val shown = all.filter { app ->
        (app.label.contains(query, true) || app.pkg.contains(query, true)) && when (filter) {
            AppFilter.ALL -> true
            AppFilter.SELECTED -> app.pkg in picked
            AppFilter.USER -> !app.system
            AppFilter.SYSTEM -> app.system
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (rates) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                listOf(120, 60).forEachIndexed { index, value ->
                    SegmentedButton(
                        selected = rate == value,
                        onClick = { rate = value },
                        shape = SegmentedButtonDefaults.itemShape(index, 2),
                    ) { Text("\u200E$value Hz") }
                }
            }
            Text(
                tr("يطبَّق أثناء فتح التطبيق المحدد، ويحتاج موديول LSPosed.", "Applies while a checked app is open. Needs the LSPosed module."),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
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
        FlowRow(Modifier.padding(horizontal = 4.dp)) {
            val visible = shown.map { it.pkg }
            TextButton(onClick = { pick(visible.toSet(), true) }) { Text(tr("تحديد الكل", "Select all")) }
            TextButton(onClick = { pick(visible.toSet(), false) }) { Text(tr("إلغاء الكل", "Deselect all")) }
            if (!rates) TextButton(onClick = {
                val found = all.map { it.pkg }.filter { it in SUGGESTED }
                update(state.copy(apps = state.apps + found))
                notify(tr("حُددت ${found.size} تطبيقات مقترحة. أضفها أيضاً في Scope.", "Selected ${found.size} suggested apps. Add them to the LSPosed scope too."))
            }) { Text(tr("المقترحة", "Suggested")) }
            Text(tr("المحدد: ${picked.size}", "Selected: ${picked.size}"), modifier = Modifier.padding(12.dp))
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = LocalBottomSpace.current),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(shown, key = { it.pkg }) { app ->
                val checked = app.pkg in picked
                var menu by remember { mutableStateOf(false) }
                ListItem(
                    leadingContent = { Image(app.icon.asImageBitmap(), null, Modifier.size(40.dp)) },
                    headlineContent = { Text(app.label) },
                    supportingContent = { Text(app.pkg) },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = null)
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
                    colors = ListItemDefaults.colors(
                        containerColor = if (checked) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).toggleable(value = checked) { on ->
                        pick(setOf(app.pkg), on)
                    },
                )
            }
        }
    }
}
