@file:OptIn(ExperimentalMaterial3Api::class)

package com.a36hdr.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.a36hdr.Config
import kotlinx.coroutines.launch

private enum class Tab(private val ar: String, private val en: String, val icon: ImageVector) {
    HOME("الرئيسية", "Home", Icons.Filled.Home),
    APPS("التطبيقات", "Apps", Icons.Filled.Menu),
    CHECK("الفحص", "Check", Icons.Filled.CheckCircle),
    LOGS("السجلات", "Logs", Icons.AutoMirrored.Filled.List),
    SETTINGS("الإعدادات", "Settings", Icons.Filled.Settings);

    val title get() = tr(ar, en)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            var ui by remember { mutableStateOf(UiSettings.load(context)) }

            A36Theme(ui) {
                val (prefs, shared) = remember { openPrefs(context) }
                var state by remember { mutableStateOf(Config.State.from(prefs)) }
                val update: (Config.State) -> Unit = { next ->
                    state = next
                    prefs.edit().also { next.writeTo(it) }.apply()
                }
                var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
                val snackbar = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                val notify: (String) -> Unit = { message -> scope.launch { snackbar.showSnackbar(message) } }

                Scaffold(
                    topBar = { TopAppBar(title = { Text(if (tab == Tab.HOME) "A36 HDR" else tab.title) }) },
                    snackbarHost = { SnackbarHost(snackbar) },
                    bottomBar = {
                        NavigationBar {
                            Tab.entries.forEach {
                                NavigationBarItem(
                                    selected = tab == it,
                                    onClick = { tab = it },
                                    icon = { Icon(it.icon, contentDescription = null) },
                                    label = { Text(it.title, maxLines = 1) },
                                )
                            }
                        }
                    },
                ) { padding ->
                    Box(Modifier.padding(padding)) {
                        when (tab) {
                            Tab.HOME -> HomeScreen(state, shared, update) { tab = Tab.APPS }
                            Tab.APPS -> AppsScreen(state, update, notify)
                            Tab.CHECK -> CheckScreen()
                            Tab.LOGS -> LogsScreen()
                            Tab.SETTINGS -> SettingsScreen(state, update, ui, { ui = it; Lang.english = it.english; it.save(context) }, notify)
                        }
                    }
                }
            }
        }
    }
}
