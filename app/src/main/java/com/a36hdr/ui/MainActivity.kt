@file:OptIn(ExperimentalMaterial3Api::class)

package com.a36hdr.ui

import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.background
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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

/** The core icon set has no camera. */
private val CameraIcon: ImageVector = ImageVector.Builder("camera", 24.dp, 24.dp, 24f, 24f)
    .addPath(
        addPathNodes("M9,3L7.2,5H4C2.9,5 2,5.9 2,7v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V7c0,-1.1 -0.9,-2 -2,-2h-3.2L15,3H9zM12,18c-2.8,0 -5,-2.2 -5,-5s2.2,-5 5,-5 5,2.2 5,5 -2.2,5 -5,5zM12,10a3,3 0 1,0 0,6a3,3 0 1,0 0,-6z"),
        fill = SolidColor(Color.Black),
    )
    .build()

private enum class Tab(private val ar: String, private val en: String, val icon: ImageVector) {
    HOME("الرئيسية", "Home", Icons.Filled.Home),
    CAMERA("الكاميرا", "Camera", CameraIcon),
    CHECK("الفحص", "Check", Icons.Filled.CheckCircle),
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
                // The Quick Settings tile writes the same prefs while the app is in the background.
                DisposableEffect(prefs) {
                    val listener = SharedPreferences.OnSharedPreferenceChangeListener { p, _ -> state = Config.State.from(p) }
                    prefs.registerOnSharedPreferenceChangeListener(listener)
                    state = Config.State.from(prefs)
                    onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
                }
                var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
                val snackbar = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                val notify: (String) -> Unit = { message -> scope.launch { snackbar.showSnackbar(message) } }

                var logs by rememberSaveable { mutableStateOf(false) }
                // The app picker opened from Settings: "" closed, "hdr" or "rate".
                var picking by rememberSaveable { mutableStateOf("") }
                BackHandler(enabled = picking.isNotEmpty() || logs) { if (logs) logs = false else picking = "" }
                val colors = MaterialTheme.colorScheme
                val backdrop = if (ui.style != CardStyle.FLAT) {
                    Brush.linearGradient(
                        listOf(colors.primaryContainer, colors.background, colors.tertiaryContainer, colors.background),
                    )
                } else {
                    SolidColor(colors.background)
                }

                Box(Modifier.background(backdrop)) {
                LiquidBackdrop()
                Scaffold(
                    containerColor = Color.Transparent,
                    contentColor = colors.onBackground,
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    when {
                                        logs -> tr("السجلات", "Logs")
                                        picking == "hdr" -> tr("تطبيقات HDR", "HDR apps")
                                        picking == "rate" -> tr("معدل كل تطبيق", "Refresh rate per app")
                                        tab == Tab.HOME -> "Galaxy Control"
                                        else -> tab.title
                                    },
                                )
                            },
                            actions = {
                                if (picking.isNotEmpty() && !logs) {
                                    IconButton(onClick = { picking = "" }) { Icon(Icons.Filled.Check, tr("تم", "Done")) }
                                }
                                IconButton(onClick = { logs = !logs }) {
                                    Icon(
                                        if (logs) Icons.Filled.Close else Icons.AutoMirrored.Filled.List,
                                        if (logs) tr("إغلاق", "Close") else tr("السجلات", "Logs"),
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                        )
                    },
                    snackbarHost = { SnackbarHost(snackbar) },
                    bottomBar = {
                        FloatingNav(Tab.entries.map { NavItem(it.title, it.icon) }, tab.ordinal) { tab = Tab.entries[it]; logs = false; picking = "" }
                    },
                ) { padding ->
                    // Content scrolls behind the floating bar instead of stopping above it.
                    CompositionLocalProvider(LocalBottomSpace provides padding.calculateBottomPadding()) {
                    Box(Modifier.padding(top = padding.calculateTopPadding())) {
                        if (logs) LogsScreen() else if (picking.isNotEmpty()) {
                            AppsScreen(state, update, notify, rates = picking == "rate")
                        } else when (tab) {
                            Tab.HOME -> HomeScreen(state, shared, update) { tab = Tab.CAMERA }
                            Tab.CAMERA -> CameraScreen(notify)
                            Tab.CHECK -> CheckScreen()
                            Tab.SETTINGS -> SettingsScreen(state, update, ui, { ui = it; Lang.english = it.english; it.save(context) }, notify) {
                                picking = it
                            }
                        }
                    }
                    }
                }
                }
            }
        }
    }
}
