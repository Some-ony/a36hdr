package com.a36hdr.ui

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaCodecList
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.Display
import androidx.core.graphics.drawable.toBitmap
import com.a36hdr.Config
import java.io.File
import java.util.concurrent.TimeUnit

/** World-readable prefs only work when LSPosed has the module enabled. */
@Suppress("DEPRECATION")
fun openPrefs(context: Context): Pair<SharedPreferences, Boolean> = try {
    context.getSharedPreferences(Config.PREFS, Context.MODE_WORLD_READABLE) to true
} catch (e: SecurityException) {
    context.getSharedPreferences(Config.PREFS, Context.MODE_PRIVATE) to false
}

fun systemHooksActive(context: Context): Boolean {
    val resolver = context.contentResolver
    val boot = Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, -1)
    return Settings.Global.getString(resolver, Config.HEARTBEAT_KEY) == boot.toString()
}

data class RootResult(val ok: Boolean, val output: String)

private const val ROOT_HINT = "امنح A36 HDR صلاحية root من KernelSU."

/** Blocking; call from Dispatchers.IO. */
fun root(command: String, timeoutSeconds: Long = 20): RootResult = try {
    val out = File.createTempFile("root", ".txt")
    try {
        val process = ProcessBuilder("su", "-c", command)
            .redirectErrorStream(true)
            .redirectOutput(out)
            .start()
        if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            RootResult(false, "انتهت المهلة. $ROOT_HINT")
        } else if (process.exitValue() != 0) {
            RootResult(false, "فشل الأمر (${process.exitValue()}). $ROOT_HINT\n" + out.readText())
        } else {
            RootResult(true, out.readText())
        }
    } finally {
        out.delete()
    }
} catch (e: Exception) {
    RootResult(false, "لا يمكن تشغيل su: ${e.message}")
}

data class HdrCheck(val layers: Int?, val mode: String?, val lowPower: Boolean?, val error: String?)

/** Waits in the root shell, so the user can switch to the video before the snapshot. */
fun checkHdr(delaySeconds: Int): HdrCheck {
    val result = root(
        "sleep $delaySeconds; " +
            "dumpsys SurfaceFlinger | grep 'numHdrLayers' | tail -n 1; " +
            "dumpsys display | grep -A14 '^HdrBrightnessModifier:'",
        delaySeconds + 30L,
    )
    if (!result.ok) return HdrCheck(null, null, null, result.output)
    val text = result.output
    return HdrCheck(
        layers = Regex("""numHdrLayers\((\d+)\)""").find(text)?.groupValues?.get(1)?.toInt(),
        mode = Regex("""\bmMode=(\w+)""").find(text)?.groupValues?.get(1),
        lowPower = Regex("""mLowPowerMode=(\w+)""").find(text)?.groupValues?.get(1)?.toBooleanStrictOrNull(),
        error = null,
    )
}

data class AppEntry(val pkg: String, val label: String, val icon: Bitmap, val system: Boolean)

fun loadApps(context: Context): List<AppEntry> {
    val pm = context.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(launcher, 0)
        .distinctBy { it.activityInfo.packageName }
        .filter { it.activityInfo.packageName != Config.PKG }
        .map {
            AppEntry(
                pkg = it.activityInfo.packageName,
                label = it.loadLabel(pm).toString(),
                icon = it.loadIcon(pm).toBitmap(96, 96),
                system = it.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0,
            )
        }
        .sortedBy { it.label.lowercase() }
}

private fun hdrName(type: Int) = when (type) {
    Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
    Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
    Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
    Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "HDR10+"
    else -> "type $type"
}

@Suppress("DEPRECATION")
fun displayInfo(context: Context): List<Pair<String, String>> {
    val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
    val caps = display.hdrCapabilities
    val power = context.getSystemService(PowerManager::class.java)
    return listOf(
        "الجهاز" to "${Build.MODEL} / ${Build.DEVICE} / Android ${Build.VERSION.RELEASE}",
        "أنواع HDR" to (caps?.supportedHdrTypes?.joinToString { hdrName(it) }?.ifEmpty { "لا شيء" } ?: "غير معروف"),
        "أقصى إضاءة معلنة" to "${caps?.desiredMaxLuminance ?: "?"} nits",
        "ألوان واسعة" to if (display.isWideColorGamut) "نعم" else "لا",
        "توفير الطاقة" to if (power.isPowerSaveMode) "مفعّل (يمنع رفع سطوع HDR)" else "متوقف",
    )
}

fun decoderInfo(): List<Pair<String, String>> {
    val wanted = mapOf(
        "video/hevc" to mapOf(
            CodecProfileLevel.HEVCProfileMain10HDR10 to "HDR10",
            CodecProfileLevel.HEVCProfileMain10HDR10Plus to "HDR10+",
        ),
        "video/x-vnd.on2.vp9" to mapOf(
            CodecProfileLevel.VP9Profile2HDR to "HDR",
            CodecProfileLevel.VP9Profile2HDR10Plus to "HDR10+",
        ),
        "video/av01" to mapOf(
            CodecProfileLevel.AV1ProfileMain10HDR10 to "HDR10",
            CodecProfileLevel.AV1ProfileMain10HDR10Plus to "HDR10+",
        ),
        "video/dolby-vision" to emptyMap(),
    )
    val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { !it.isEncoder }
    return wanted.map { (mime, profiles) ->
        val lines = codecs.mapNotNull { codec ->
            val type = codec.supportedTypes.firstOrNull { it.equals(mime, true) } ?: return@mapNotNull null
            val found = codec.getCapabilitiesForType(type).profileLevels
                .mapNotNull { profiles[it.profile] }.distinct()
            if (found.isEmpty() && mime != "video/dolby-vision") return@mapNotNull null
            val kind = if (codec.isHardwareAccelerated) "عتاد" else "برمجي"
            "${codec.name} ($kind) ${found.joinToString()}"
        }
        mime to lines.joinToString("\n").ifEmpty { "لا يوجد" }
    }
}
