package com.a36hdr.ui

import android.content.Context

/**
 * Phone-wide refresh rate through root, the way Galaxy Max Hz does it: Samsung's
 * refresh_rate_mode (0 = standard, 2 = always high) plus the min/peak settings that
 * DisplayModeDirector observes. Needs no LSPosed hooks.
 */
object RefreshRate {
    private const val STORE = "refresh_rate"
    private const val ORIGINAL = "original"

    /** Where version 7 of the module kept the user's own values. */
    private const val OLD_KEY = "a36hdr_saved_rate"

    /** Blocking. [rate] is 120, 60, or 0 to put the user's own values back. */
    fun apply(context: Context, rate: Int): RootResult =
        change(context, rate).also { AppLog.result(context, "refresh rate $rate", it) }

    private fun change(context: Context, rate: Int): RootResult {
        val store = context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        val original = store.getString(ORIGINAL, null)
        if (rate == 0) {
            if (original == null) return RootResult(true, "")
            val (min, peak, mode) = original.split("|")
            fun restore(table: String, key: String, value: String) =
                if (value.isEmpty()) "settings delete $table $key" else "settings put $table $key $value"
            val result = root(
                listOf(
                    restore("system", "min_refresh_rate", min),
                    restore("system", "peak_refresh_rate", peak),
                    restore("secure", "refresh_rate_mode", mode),
                ).joinToString(" && "),
            )
            if (result.ok) store.edit().remove(ORIGINAL).apply()
            return result
        }
        if (original == null) {
            val read = root(
                "settings get global $OLD_KEY; settings get system min_refresh_rate; " +
                    "settings get system peak_refresh_rate; settings get secure refresh_rate_mode",
            )
            if (!read.ok) return read
            val lines = read.output.trim().lines().map { it.trim() }
            if (lines.size != 4) return RootResult(false, read.output)
            val old = lines[0].takeIf { it != "null" && it.count { c -> c == '|' } == 2 }
            val current = lines.drop(1).joinToString("|") { if (it == "null") "" else it }
            store.edit().putString(ORIGINAL, old ?: current).commit()
        }
        val mode = if (rate == 120) 2 else 0
        return root(
            "settings put secure refresh_rate_mode $mode && " +
                "settings put system peak_refresh_rate $rate.0 && " +
                "settings put system min_refresh_rate $rate.0 && " +
                "settings delete global $OLD_KEY",
        )
    }
}
