package com.a36hdr.ui

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

enum class ThemeMode(val label: String) { SYSTEM("النظام"), LIGHT("فاتح"), DARK("داكن") }

/** Look-and-feel only; kept apart from the settings that the hooks read. */
data class UiSettings(val theme: ThemeMode = ThemeMode.SYSTEM, val dynamicColor: Boolean = true) {
    fun save(context: Context) {
        context.getSharedPreferences("ui", Context.MODE_PRIVATE).edit()
            .putString("theme", theme.name)
            .putBoolean("dynamic", dynamicColor)
            .apply()
    }

    companion object {
        fun load(context: Context): UiSettings {
            val prefs = context.getSharedPreferences("ui", Context.MODE_PRIVATE)
            val theme = ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) }
            return UiSettings(theme ?: ThemeMode.SYSTEM, prefs.getBoolean("dynamic", true))
        }
    }
}

@Composable
fun A36Theme(ui: UiSettings, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = when (ui.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = when {
        ui.dynamicColor && dark -> dynamicDarkColorScheme(context)
        ui.dynamicColor -> dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, content = content)
    }
}
