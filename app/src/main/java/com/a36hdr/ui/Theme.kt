package com.a36hdr.ui


import androidx.compose.animation.core.*

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale

enum class ThemeMode(private val ar: String, private val en: String) {
    SYSTEM("النظام", "System"), LIGHT("فاتح", "Light"), DARK("داكن", "Dark");

    val label get() = tr(ar, en)
}

/** Look-and-feel only; kept apart from the settings that the hooks read. */
data class UiSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val english: Boolean = false,
    val glass: Boolean = false,
    val pitchBlack: Boolean = false,
    val haptics: Boolean = true,
) {
    fun save(context: Context) {
        context.getSharedPreferences("ui", Context.MODE_PRIVATE).edit()
            .putString("theme", theme.name)
            .putBoolean("dynamic", dynamicColor)
            .putBoolean("english", english)
            .putBoolean("glass", glass)
            .putBoolean("black", pitchBlack)
            .putBoolean("haptics", haptics)
            .apply()
    }

    companion object {
        fun load(context: Context): UiSettings {
            val prefs = context.getSharedPreferences("ui", Context.MODE_PRIVATE)
            val theme = ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) }
            val english = prefs.getBoolean("english", Locale.getDefault().language != "ar")
            Lang.english = english
            return UiSettings(
                theme ?: ThemeMode.SYSTEM, prefs.getBoolean("dynamic", true), english,
                prefs.getBoolean("glass", true), prefs.getBoolean("black", false), prefs.getBoolean("haptics", true),
            )
        }
    }
}

val LocalGlass = staticCompositionLocalOf { false }

@Composable
fun A36Theme(ui: UiSettings, content: @Composable () -> Unit) {
    val context = LocalContext.current
    // Pitch black is a dark theme whatever the light/dark choice says.
    val dark = ui.pitchBlack || when (ui.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    var colors = when {
        ui.dynamicColor && dark -> dynamicDarkColorScheme(context)
        ui.dynamicColor -> dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    if (ui.pitchBlack) {
        colors = colors.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF070707),
            surfaceContainer = Color(0xFF0B0B0B),
            surfaceContainerHigh = Color(0xFF121212),
            surfaceContainerHighest = Color(0xFF1A1A1A),
        )
    }
    if (ui.glass) {
        // Translucent containers over the gradient; dialogs and menus stay nearly solid to remain readable.
        colors = colors.copy(
            surfaceContainer = colors.surfaceContainer.copy(alpha = 0.55f),
            surfaceContainerHigh = colors.surfaceContainerHigh.copy(alpha = 0.88f),
            surfaceContainerHighest = colors.surfaceContainerHighest.copy(alpha = 0.6f),
        )
    }
    MaterialTheme(colorScheme = colors) {
        val direction = if (Lang.english) LayoutDirection.Ltr else LayoutDirection.Rtl
        CompositionLocalProvider(
            LocalLayoutDirection provides direction,
            LocalGlass provides ui.glass,
            LocalHaptics provides ui.haptics,
            LocalPhase provides rememberInfiniteTransition(label = "sky").animateFloat(
                0f, 6.2832f, infiniteRepeatable(tween(16000, easing = LinearEasing)), label = "phase",
            ),
            content = content,
        )
    }
}
