package com.a36hdr.ui

import android.content.Context
import android.net.Uri
import com.a36hdr.Config
import org.json.JSONArray
import org.json.JSONObject

/** All of the app's settings as one JSON file the user keeps wherever they like. */
object Backup {
    private const val ID = "galaxy-control"

    data class Data(val state: Config.State, val ui: UiSettings, val camera: Map<String, String>, val ring: DownloadRing.Prefs)

    /** Blocking: reading the camera switches needs root. */
    fun write(context: Context, uri: Uri, state: Config.State, ui: UiSettings) {
        val camera = CameraModule.status()
        val ring = DownloadRing.load(context)
        val json = JSONObject()
            .put("app", ID)
            .put(
                "config",
                JSONObject()
                    .put("enabled", state.enabled).put("apps", JSONArray(state.apps))
                    .put("smallLayerBoost", state.smallLayerBoost).put("lowPowerBoost", state.lowPowerBoost)
                    .put("mdnie", state.mdnie).put("windowHdr", state.windowHdr)
                    .put("hdr10Plus", state.hdr10Plus).put("cinema", state.cinema)
                    .put("headroom", state.headroom).put("rate", state.rate)
                    .put("rate120", JSONArray(state.rate120)).put("rate60", JSONArray(state.rate60)),
            )
            .put(
                "ui",
                JSONObject()
                    .put("theme", ui.theme.name).put("dynamicColor", ui.dynamicColor).put("english", ui.english)
                    .put("style", ui.style.name).put("haptics", ui.haptics).put("pitchBlack", ui.pitchBlack),
            )
            .put("ring", JSONObject().put("color", ring.color).put("size", ring.size.toDouble()).put("offset", ring.offset.toDouble()))
        if (camera.rooted) json.put("camera", JSONObject().also { j -> camera.config.forEach { (k, v) -> j.put(k, v) } })
        val output = context.contentResolver.openOutputStream(uri, "wt") ?: error("cannot open the file")
        output.use { it.write(json.toString(2).toByteArray()) }
    }

    fun read(context: Context, uri: Uri): Data {
        val input = context.contentResolver.openInputStream(uri) ?: error("cannot open the file")
        val json = JSONObject(input.use { it.readBytes().decodeToString() })
        require(json.optString("app") == ID) { "not a Galaxy Control backup" }
        val c = json.getJSONObject("config")
        val u = json.getJSONObject("ui")
        val r = json.optJSONObject("ring") ?: JSONObject()
        fun set(key: String): Set<String> {
            val array = c.optJSONArray(key) ?: return emptySet()
            return (0 until array.length()).map { array.getString(it) }.toSet()
        }
        val state = Config.State(
            enabled = c.optBoolean("enabled"), apps = set("apps"),
            smallLayerBoost = c.optBoolean("smallLayerBoost", true), lowPowerBoost = c.optBoolean("lowPowerBoost"),
            mdnie = c.optBoolean("mdnie"), windowHdr = c.optBoolean("windowHdr", true),
            hdr10Plus = c.optBoolean("hdr10Plus"), cinema = c.optBoolean("cinema"),
            headroom = c.optInt("headroom").takeIf { it in setOf(0, 125, 150, 200) } ?: 0,
            rate = c.optInt("rate").takeIf { it == 60 || it == 120 } ?: 0,
            rate120 = set("rate120"), rate60 = set("rate60"),
        )
        val ui = UiSettings(
            ThemeMode.entries.firstOrNull { it.name == u.optString("theme") } ?: ThemeMode.SYSTEM,
            u.optBoolean("dynamicColor", true), u.optBoolean("english"),
            CardStyle.entries.firstOrNull { it.name == u.optString("style") } ?: CardStyle.FLAT,
            u.optBoolean("haptics", true), u.optBoolean("pitchBlack"),
        )
        val camera = json.optJSONObject("camera")
        val values = camera?.keys()?.asSequence()?.associateWith { camera.getString(it) } ?: emptyMap()
        val ring = DownloadRing.Prefs(
            r.optInt("color"), r.optDouble("size", 3.0).toFloat(), r.optDouble("offset", 0.0).toFloat(),
        )
        return Data(state, ui, values, ring)
    }
}
