package com.a36hdr.xposed

import com.a36hdr.Config
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class HookEntry : IXposedHookLoadPackage {
    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        guarded("handleLoadPackage ${lpparam.packageName}") {
            if (lpparam.packageName == Config.PKG) {
                safeHook("module status") {
                    XposedHelpers.findAndHookMethod(
                        "com.a36hdr.ModuleStatus", lpparam.classLoader, "isActive",
                        XC_MethodReplacement.returnConstant(true),
                    )
                }
                return
            }
            if (killSwitchOn()) {
                logI("disabled by ${Config.DISABLE_PROP}")
                return
            }
            if (lpparam.packageName == "android") {
                if (lpparam.processName == "android") SystemHooks.install(lpparam.classLoader)
            } else {
                AppHooks.install(lpparam)
            }
        }
    }
}
