package com.a36hdr.xposed

import android.util.Log
import com.a36hdr.Config
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

fun logI(message: String) {
    Log.i(Config.TAG, message)
    XposedBridge.log("${Config.TAG}: $message")
}

fun logE(message: String, t: Throwable) {
    Log.e(Config.TAG, message, t)
    XposedBridge.log("${Config.TAG}: $message: $t")
}

/** Installs one hook; a failure is logged and never reaches the host process. */
inline fun safeHook(name: String, block: () -> Unit) {
    try {
        block()
        logI("hook installed: $name")
    } catch (t: Throwable) {
        logE("hook FAILED: $name", t)
    }
}

/** Runs the body of a hook callback without ever throwing into the host. */
inline fun guarded(name: String, block: () -> Unit) {
    try {
        block()
    } catch (t: Throwable) {
        logE("error in $name", t)
    }
}

object HookPrefs {
    private val prefs by lazy { XSharedPreferences(Config.PKG, Config.PREFS) }

    @Synchronized
    fun read(): Config.State = try {
        prefs.reload()
        Config.State.from(prefs)
    } catch (t: Throwable) {
        logE("cannot read settings", t)
        Config.State()
    }
}

fun killSwitchOn(): Boolean = try {
    val cls = XposedHelpers.findClass("android.os.SystemProperties", null)
    XposedHelpers.callStaticMethod(cls, "get", Config.DISABLE_PROP) == "1"
} catch (t: Throwable) {
    logE("cannot read kill switch", t)
    false
}
