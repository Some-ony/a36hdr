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

private val ROOT_HINT get() = tr("امنح Galaxy Control صلاحية root من KernelSU.", "Grant Galaxy Control root access in KernelSU.")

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
            RootResult(false, tr("انتهت المهلة. $ROOT_HINT", "Timed out. $ROOT_HINT"))
        } else if (process.exitValue() != 0) {
            RootResult(false, tr("فشل الأمر (${process.exitValue()}). $ROOT_HINT\n", "Command failed (${process.exitValue()}). $ROOT_HINT\n") + out.readText())
        } else {
            RootResult(true, out.readText())
        }
    } finally {
        out.delete()
    }
} catch (e: Exception) {
    RootResult(false, tr("لا يمكن تشغيل su: ${e.message}", "Cannot run su: ${e.message}"))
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
        tr("الجهاز", "Device") to "${Build.MODEL} / ${Build.DEVICE} / Android ${Build.VERSION.RELEASE}",
        tr("أنواع HDR", "HDR types") to (caps?.supportedHdrTypes?.joinToString { hdrName(it) }?.ifEmpty { tr("لا شيء", "None") } ?: tr("غير معروف", "Unknown")),
        tr("أقصى إضاءة معلنة", "Reported peak luminance") to "${caps?.desiredMaxLuminance ?: "?"} nits",
        tr("ألوان واسعة", "Wide colour") to if (display.isWideColorGamut) tr("نعم", "Yes") else tr("لا", "No"),
        tr("توفير الطاقة", "Power saving") to if (power.isPowerSaveMode) tr("مفعّل (يمنع رفع سطوع HDR)", "On (blocks HDR boost)") else tr("متوقف", "Off"),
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
            val kind = if (codec.isHardwareAccelerated) "HW" else "SW"
            "\u200E${codec.name} [$kind] ${found.joinToString()}\u200E"
        }
        mime to lines.joinToString("\n").ifEmpty { tr("لا يوجد", "None") }
    }
}
