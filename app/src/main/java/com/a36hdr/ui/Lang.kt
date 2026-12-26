package com.a36hdr.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Current UI language. Compose state, so screens redraw when it changes. */
object Lang {
    var english by mutableStateOf(false)
}

fun tr(ar: String, en: String): String = if (Lang.english) en else ar
