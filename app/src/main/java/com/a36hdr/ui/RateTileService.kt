package com.a36hdr.ui

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import android.widget.Toast
import com.a36hdr.Config
import kotlin.concurrent.thread

/** Quick Settings button cycling the phone-wide refresh rate: 120, 60, system. */
class RateTileService : TileService() {
    private var busy = false

    override fun onStartListening() {
        Lang.english = UiSettings.load(this).english
        show(Config.State.from(openPrefs(this).first).rate)
    }

    override fun onClick() {
        if (busy) return
        busy = true
        Lang.english = UiSettings.load(this).english
        val prefs = openPrefs(this).first
        val next = when (Config.State.from(prefs).rate) {
            120 -> 60
            60 -> 0
            else -> 120
        }
        val app = applicationContext
        thread {
            val result = try {
                RefreshRate.apply(app, next)
            } catch (e: Exception) {
                Log.e(Config.TAG, "rate tile", e)
                RootResult(false, e.toString())
            }
            app.mainExecutor.execute {
                busy = false
                if (result.ok) {
                    // Read again so a change made in the app meanwhile is not overwritten.
                    prefs.edit().also { Config.State.from(prefs).copy(rate = next).writeTo(it) }.apply()
                    show(next)
                } else {
                    Log.e(Config.TAG, "rate tile: ${result.output}")
                    Toast.makeText(app, result.output, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun show(rate: Int) {
        val tile = qsTile ?: return
        tile.state = if (rate == 0) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.label = tr("معدل التحديث", "Refresh rate")
        tile.subtitle = if (rate == 0) tr("النظام", "System") else "\u200E$rate Hz"
        tile.updateTile()
    }
}
