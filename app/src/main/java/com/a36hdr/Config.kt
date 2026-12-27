package com.a36hdr

import android.content.SharedPreferences

object Config {
    const val PKG = "com.a36hdr"
    const val PREFS = "config"
    const val TAG = "A36HDR"
    const val HEARTBEAT_KEY = "a36hdr_system_boot"
    const val DISABLE_PROP = "persist.a36hdr.disable"

    data class State(
        val enabled: Boolean = false,
        val apps: Set<String> = emptySet(),
        val smallLayerBoost: Boolean = true,
        val lowPowerBoost: Boolean = false,
        val mdnie: Boolean = false,
        val windowHdr: Boolean = true,
        val hdr10Plus: Boolean = false,
        val cinema: Boolean = false,
        /** HDR/SDR ratio kept free at high brightness, in percent. 0 = off. */
        val headroom: Int = 0,
        /** Refresh rate for the whole phone: 0 = leave the system alone, else 60 or 120. */
        val rate: Int = 0,
    ) {
        fun writeTo(editor: SharedPreferences.Editor) {
            editor.putBoolean("enabled", enabled)
                .putStringSet("apps", apps)
                .putBoolean("small_layer", smallLayerBoost)
                .putBoolean("low_power", lowPowerBoost)
                .putBoolean("mdnie", mdnie)
                .putBoolean("window_hdr", windowHdr)
                .putBoolean("hdr10plus", hdr10Plus)
                .putBoolean("cinema", cinema)
                .putInt("headroom", headroom)
                .putInt("rate_all", rate)
        }

        companion object {
            fun from(p: SharedPreferences) = State(
                enabled = p.getBoolean("enabled", false),
                apps = p.getStringSet("apps", null)?.toSet() ?: emptySet(),
                smallLayerBoost = p.getBoolean("small_layer", true),
                lowPowerBoost = p.getBoolean("low_power", false),
                mdnie = p.getBoolean("mdnie", false),
                windowHdr = p.getBoolean("window_hdr", true),
                hdr10Plus = p.getBoolean("hdr10plus", false),
                cinema = p.getBoolean("cinema", false),
                headroom = p.getInt("headroom", 0),
                rate = p.getInt("rate_all", 0),
            )
        }
    }
}
