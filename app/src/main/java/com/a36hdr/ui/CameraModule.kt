package com.a36hdr.ui

import android.content.Context
import java.io.File

/**
 * Front end for the Asaadkhy Camera module bundled in assets. The patching itself is the
 * module's own apply.sh: it builds edited copies of the camera feature files and bind-mounts
 * them, so no partition is written.
 */
object CameraModule {
    const val DIR = "/data/adb/modules/asaadkhy_camera"
    private const val PENDING_DIR = "/data/adb/modules_update/asaadkhy_camera"
    private const val CONF = "/sdcard/Asaadkhy.conf"
    private const val ASSET = "Asaadkhy_Camera.zip"

    /** versionCode of the bundled module; an older installed one is offered an update. */
    private const val BUNDLED_VERSION = 16

    /** Keys and defaults as written by the module's common.sh. */
    val DEFAULTS = mapOf(
        "CORE" to "1", "FF" to "1", "STEADY60" to "off", "HLOCK" to "0", "FRONTSTEADY" to "0",
        "REPAIR" to "0", "RAWUI" to "0", "MOREVIDEO" to "0", "MOREPHOTO" to "0", "LOGVIDEO" to "0",
        "PORTRAITX" to "0", "ZOOMX" to "0", "ASSISTX" to "0",
    )

    data class Status(
        val rooted: Boolean,
        val installed: Boolean = false,
        val outdated: Boolean = false,
        val pendingReboot: Boolean = false,
        val disabled: Boolean = false,
        val config: Map<String, String> = DEFAULTS,
        val error: String = "",
    )

    fun status(): Status {
        val result = root(
            "[ -f $DIR/apply.sh ] && echo @installed; [ -d $PENDING_DIR ] && echo @pending; " +
                "[ -f $DIR/disable ] && echo @disabled; grep ^versionCode= $DIR/module.prop 2>/dev/null; " +
                "cat $CONF 2>/dev/null; true",
        )
        if (!result.ok) return Status(rooted = false, error = result.output)
        val lines = result.output.lines().map { it.trim() }
        val saved = lines.filter { '=' in it && !it.startsWith("#") }
            .associate { it.substringBefore('=') to it.substringAfter('=') }
        return Status(
            rooted = true,
            installed = "@installed" in lines,
            outdated = (saved["versionCode"]?.toIntOrNull() ?: BUNDLED_VERSION) < BUNDLED_VERSION,
            pendingReboot = "@pending" in lines,
            disabled = "@disabled" in lines,
            config = DEFAULTS.mapValues { (key, value) -> saved[key] ?: value },
        )
    }

    /** Installs the bundled zip with KernelSU, or Magisk when ksud is absent. */
    fun install(context: Context): RootResult {
        val zip = File(context.cacheDir, ASSET)
        return try {
            context.assets.open(ASSET).use { input -> zip.outputStream().use { input.copyTo(it) } }
            root(
                "if [ -x /data/adb/ksud ]; then /data/adb/ksud module install '${zip.absolutePath}'; " +
                    "else magisk --install-module '${zip.absolutePath}'; fi",
                180,
            )
        } catch (e: Exception) {
            RootResult(false, e.toString())
        } finally {
            zip.delete()
        }
    }

    /** Writes the chosen switches into the module's settings file and runs its patcher. */
    fun patch(context: Context, config: Map<String, String>): RootResult = run(context, config, apply = true)

    /** Stores the switches without patching, used when restoring a backup. */
    fun save(context: Context, config: Map<String, String>): RootResult = run(context, config, apply = false)

    private fun run(context: Context, config: Map<String, String>, apply: Boolean): RootResult {
        // Only known keys with plain values reach the shell.
        val pairs = config.filter { (k, v) -> k in DEFAULTS && v.matches(Regex("[a-z0-9]+")) }
            .map { (k, v) -> "$k=$v" }.joinToString(" ")
        val patcher = if (apply) "rm -f $DIR/disable $DIR/skip_mount; sh $DIR/apply.sh 2>&1" else "true"
        return root(
            "touch $CONF; " +
                "for kv in $pairs; do k=${'$'}{kv%%=*}; " +
                "if grep -q \"^${'$'}k=\" $CONF; then sed -i \"s/^${'$'}k=.*/${'$'}kv/\" $CONF; " +
                "else echo \"${'$'}kv\" >> $CONF; fi; done; " +
                patcher,
            120,
        ).also { AppLog.result(context, "camera ${if (apply) "patch" else "save"} [$pairs]", it) }
    }

    /** The module's own rollback: unmounts, disables the module and clears camera app prefs. */
    fun restore(context: Context): RootResult =
        root("rm -f /sdcard/Asaadkhy_custom.flags; sh $DIR/rollback.sh 2>&1", 60).also { AppLog.result(context, "camera restore", it) }
}
