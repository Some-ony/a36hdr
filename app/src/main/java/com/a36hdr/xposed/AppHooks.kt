package com.a36hdr.xposed

import android.app.Activity
import android.content.pm.ActivityInfo
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/** Hooks inside the selected apps. Changes apply after the app is restarted. */
object AppHooks {
    private const val HDR10_PLUS = 4

    fun install(lpparam: XC_LoadPackage.LoadPackageParam) {
        val state = HookPrefs.read()
        if (!state.enabled || lpparam.packageName !in state.apps) return
        logI("app hooks for ${lpparam.packageName}")

        if (state.hdr10Plus) {
            val addHdr10Plus = object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    guarded("add HDR10+") {
                        val types = param.result as? IntArray ?: return
                        // Never invent HDR support on a display that reports none.
                        if (types.isNotEmpty() && HDR10_PLUS !in types) {
                            param.result = (types + HDR10_PLUS).sortedArray()
                        }
                    }
                }
            }
            listOf("android.view.Display\$HdrCapabilities", "android.view.Display\$Mode").forEach { cls ->
                safeHook("$cls.getSupportedHdrTypes") {
                    XposedHelpers.findAndHookMethod(cls, lpparam.classLoader, "getSupportedHdrTypes", addHdr10Plus)
                }
            }
        }

        if (state.windowHdr) {
            safeHook("Activity.onResume") {
                XposedHelpers.findAndHookMethod(Activity::class.java, "onResume", object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        guarded("window color mode") {
                            val activity = param.thisObject as Activity
                            activity.window.colorMode = ActivityInfo.COLOR_MODE_HDR
                        }
                    }
                })
            }
        }
    }
}
