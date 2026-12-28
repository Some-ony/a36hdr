package com.a36hdr.xposed

import android.app.ActivityManager
import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import com.a36hdr.Config
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * Hooks inside system_server. Every class and member named here was read from the
 * framework.jar / services.jar of build A366BXXSDDZK4.
 */
object SystemHooks {
    private const val MODIFIER = "com.android.server.display.brightness.clamper.HdrBrightnessModifier"
    private const val OVERRIDE = "com.android.server.display.plugin.types.HdrBoostOverride"
    private const val DATA = "com.android.server.display.config.HdrBrightnessData"

    // SemMdnieManager.CONTENT_MODE_VIDEO_ENHANCER and CONTENT_MODE_VIDEO.
    private const val VIDEO_ENHANCER = 14
    private const val VIDEO = 1

    private const val MIN_RATE = "min_refresh_rate"
    private const val PEAK_RATE = "peak_refresh_rate"
    private const val RATE_MODE = "refresh_rate_mode"
    private const val SAVED_RATE = "a36hdr_app_rate_saved"

    /** Written by the monitor thread, read by the brightness hooks. */
    @Volatile
    private var topPackage: String? = null

    fun install(classLoader: ClassLoader) {
        hookMonitorStart(classLoader)
        hookSmallLayer(classLoader)
        hookLowPower(classLoader)
        hookHeadroom(classLoader)
    }

    private fun selected(state: Config.State) = state.enabled && topPackage?.let { it in state.apps } == true

    private fun hookMonitorStart(cl: ClassLoader) = safeHook("ActivityManagerService.systemReady") {
        val ams = XposedHelpers.findClass("com.android.server.am.ActivityManagerService", cl)
        val hooked = XposedBridge.hookAllMethods(ams, "systemReady", object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                guarded("monitor start") {
                    Monitor(XposedHelpers.getObjectField(param.thisObject, "mContext") as Context).start()
                }
            }
        })
        check(hooked.isNotEmpty()) { "systemReady not found" }
    }

    /** HDR video smaller than half the screen gets the same brightness boost as fullscreen. */
    private fun hookSmallLayer(cl: ClassLoader) = safeHook("HdrBrightnessModifier.onHdrInfoChanged") {
        val int = Int::class.javaPrimitiveType!!
        XposedHelpers.findAndHookMethod(
            "$MODIFIER\$1", cl, "onHdrInfoChanged",
            IBinder::class.java, int, int, int, int, Float::class.javaPrimitiveType!!,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    guarded("onHdrInfoChanged") {
                        if (param.args[1] as Int <= 0) return
                        val state = HookPrefs.read()
                        if (!state.smallLayerBoost || !selected(state)) return
                        val modifier = XposedHelpers.getSurroundingThis(param.thisObject)
                        val width = XposedHelpers.getIntField(modifier, "mWidth")
                        val height = XposedHelpers.getIntField(modifier, "mHeight")
                        if (width > 0 && height > 0) {
                            logI("HDR layer ${param.args[2]}x${param.args[3]} -> ${width}x$height ($topPackage)")
                            param.args[2] = width
                            param.args[3] = height
                        }
                    }
                }
            },
        )
    }

    /** Lets the HDR boost run while power saving is on, for selected apps only. */
    private fun hookLowPower(cl: ClassLoader) = safeHook("HdrBrightnessModifier.recalculateMode") {
        XposedHelpers.findAndHookMethod(
            MODIFIER, cl, "recalculateMode", DATA, OVERRIDE,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    guarded("recalculateMode before") {
                        val state = HookPrefs.read()
                        if (!state.lowPowerBoost || !selected(state)) return
                        if (XposedHelpers.getBooleanField(param.thisObject, "mLowPowerMode")) {
                            XposedHelpers.setBooleanField(param.thisObject, "mLowPowerMode", false)
                            param.setObjectExtra("restore", true)
                            logI("ignoring power saving for $topPackage")
                        }
                    }
                }

                override fun afterHookedMethod(param: MethodHookParam) {
                    guarded("recalculateMode after") {
                        if (param.getObjectExtra("restore") == true) {
                            XposedHelpers.setBooleanField(param.thisObject, "mLowPowerMode", true)
                        }
                    }
                }
            },
        )
    }

    /**
     * HDR output is clamped to the maximum backlight, so at full brightness HDR equals SDR.
     * Lowering SDR white while an HDR layer is shown leaves room above it for highlights.
     */
    private fun hookHeadroom(cl: ClassLoader) = safeHook("HdrBrightnessModifier.apply") {
        XposedHelpers.findAndHookMethod(
            MODIFIER, cl, "apply",
            "android.hardware.display.DisplayManagerInternal\$DisplayPowerRequest",
            "com.android.server.display.DisplayBrightnessState\$Builder",
            object : XC_MethodHook() {
                private var lastCap = -1f

                override fun beforeHookedMethod(param: MethodHookParam) {
                    guarded("headroom") {
                        val state = HookPrefs.read()
                        if (state.headroom <= 100 || !selected(state)) return
                        val modifier = param.thisObject
                        val mode = XposedHelpers.getObjectField(modifier, "mMode")?.toString()
                        if (mode == null || mode == "NO_HDR") return
                        val config = XposedHelpers.getObjectField(modifier, "mDisplayDeviceConfig") ?: return
                        val maxNits = XposedHelpers.callMethod(config, "getNitsFromBacklight", 1f) as Float
                        if (!(maxNits > 0f)) return
                        val capNits = maxNits * 100f / state.headroom
                        val backlight = XposedHelpers.callMethod(config, "getBacklightFromNits", capNits) as Float
                        val cap = XposedHelpers.callMethod(config, "getBrightnessFromBacklight", backlight) as Float
                        val builder = param.args[1]
                        val brightness = XposedHelpers.getFloatField(builder, "mBrightness")
                        if (cap > 0f && brightness > cap) {
                            XposedHelpers.setFloatField(builder, "mBrightness", cap)
                            if (cap != lastCap) {
                                lastCap = cap
                                logI("headroom: SDR $brightness -> $cap (max $maxNits nits, $topPackage)")
                            }
                        }
                    }
                }
            },
        )
    }

    /** Tracks the foreground app once a second and drives Samsung's mDNIe HDR effect. */
    private class Monitor(private val context: Context) : Runnable {
        private val thread = HandlerThread("a36hdr-monitor")
        private lateinit var handler: Handler
        private var mdnieOn = false
        private var heartbeatDone = false

        /** Content mode to put back when the cinema mode ends; null while it is off. */
        private var previousMode: Int? = null
        private var cinemaMode = VIDEO_ENHANCER

        fun start() {
            thread.start()
            handler = Handler(thread.looper)
            handler.postDelayed(this, 20_000)
            logI("monitor scheduled")
        }

        override fun run() {
            try {
                tick()
            } catch (t: Throwable) {
                logE("monitor tick", t)
            } finally {
                handler.postDelayed(this, 1_000)
            }
        }

        private fun tick() {
            if (!heartbeatDone) {
                val resolver = context.contentResolver
                val boot = Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, 0)
                Settings.Global.putString(resolver, Config.HEARTBEAT_KEY, boot.toString())
                heartbeatDone = true
            }
            val state = HookPrefs.read()
            val interactive = context.getSystemService(PowerManager::class.java).isInteractive
            topPackage = if (interactive && !killSwitchOn()) foreground() else null

            val wanted = state.mdnie && selected(state)
            if (wanted != mdnieOn) setMdnie(wanted)

            guarded("app refresh rate") { applyRate(topPackage?.let(state::rateFor) ?: 0) }

            guarded("cinema mode") { updateCinema(state.cinema && selected(state)) }
        }

        /**
         * Per-app rate on top of the phone-wide one: the current settings are saved, overridden
         * while the app is in front, then put back. The app deletes the saved value when it
         * changes the phone-wide rate, so the new one is picked up.
         */
        private fun applyRate(rate: Int) {
            val resolver = context.contentResolver
            val saved = Settings.Global.getString(resolver, SAVED_RATE)
            if (rate == 0) {
                if (saved == null) return
                val values = saved.split("|")
                fun old(index: Int) = values.getOrNull(index)?.ifEmpty { null }
                Settings.System.putString(resolver, MIN_RATE, old(0))
                Settings.System.putString(resolver, PEAK_RATE, old(1))
                old(2)?.let { Settings.Secure.putString(resolver, RATE_MODE, it) }
                Settings.Global.putString(resolver, SAVED_RATE, null)
                return
            }
            val min = Settings.System.getString(resolver, MIN_RATE)
            val peak = Settings.System.getString(resolver, PEAK_RATE)
            val mode = Settings.Secure.getString(resolver, RATE_MODE)
            if (saved == null) {
                Settings.Global.putString(resolver, SAVED_RATE, "${min.orEmpty()}|${peak.orEmpty()}|${mode.orEmpty()}")
            }
            val target = rate.toFloat()
            val targetMode = if (rate == 120) "2" else "0"
            if (min?.toFloatOrNull() == target && peak?.toFloatOrNull() == target && mode == targetMode) return
            Settings.Secure.putString(resolver, RATE_MODE, targetMode)
            Settings.System.putString(resolver, PEAK_RATE, target.toString())
            Settings.System.putString(resolver, MIN_RATE, target.toString())
            logI("refresh rate $rate Hz for $topPackage")
        }

        @Suppress("WrongConstant")
        private fun updateCinema(wanted: Boolean) {
            val previous = previousMode
            if (!wanted && previous == null) return
            val mdnie: Any = context.getSystemService("mDNIe") ?: return
            val current = XposedHelpers.callMethod(mdnie, "getContentMode") as Int
            if (!wanted) {
                previousMode = null
                XposedHelpers.callMethod(mdnie, "setContentMode", previous)
                logI("cinema off, content mode $previous")
                return
            }
            if (previous == null) previousMode = current
            if (current == cinemaMode) return
            // Reapplied if something else changes the mode while the app is in front.
            var ok = XposedHelpers.callMethod(mdnie, "setContentMode", cinemaMode) as Boolean
            if (!ok && cinemaMode != VIDEO) {
                cinemaMode = VIDEO
                ok = XposedHelpers.callMethod(mdnie, "setContentMode", cinemaMode) as Boolean
            }
            if (previous == null) logI("cinema on, content mode $cinemaMode result=$ok app=$topPackage")
        }

        @Suppress("DEPRECATION")
        private fun foreground(): String? =
            context.getSystemService(ActivityManager::class.java)
                .getRunningTasks(1).firstOrNull()?.topActivity?.packageName

        @Suppress("WrongConstant")
        private fun setMdnie(on: Boolean) {
            mdnieOn = on // recorded first so a failing call is not retried every second
            val mdnie: Any? = context.getSystemService("mDNIe")
            if (mdnie == null) {
                logI("mDNIe service not available")
                return
            }
            val result = XposedHelpers.callMethod(mdnie, "setHighDynamicRangeMode", on)
            logI("mDNIe HDR=$on result=$result app=$topPackage")
        }
    }
}
