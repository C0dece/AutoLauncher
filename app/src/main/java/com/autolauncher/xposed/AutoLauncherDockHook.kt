package com.autolauncher.xposed

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.WindowManager
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Системный хук для Android 10 (Teyes CC3 / FYT7862 и emulator-5554).
 *
 * 1) DisplayPolicy: разрешает перемещаемый навбар и закрепляет его справа
 *    (NAV_BAR_RIGHT = 2) для любого ландшафтного экрана (width > height).
 *    Вместе с RRO navigation_bar_width = 58dp это нативно резервирует 58dp справа
 *    для ВСЕХ приложений (включая SurfaceView-движки Google Maps / Organic Maps / Яндекс)
 *    без wm overscan, белых полос, недорезерва и задержек.
 *
 * 2) PhoneWindowManager.checkAddPermission: разрешает только пакету com.autolauncher
 *    окно TYPE_NAVIGATION_BAR_PANEL (2024), чтобы панель задач отрисовывалась строго
 *    поверх пустого системного NavigationBar0 (layer 241000 > 231000).
 */
class AutoLauncherDockHook : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != "android") return

        hookDisplayPolicy(lpparam.classLoader)
        hookPhoneWindowManager(lpparam.classLoader)
        hookActivityTaskManagerService(lpparam.classLoader)
    }

    /**
     * Сохраняет ссылку на ActivityTaskManagerService (start()) и после AMS.systemReady
     * регистрирует системный receiver в system_server для мгновенного выхода из
     * Android 10 / Teyes Split Screen (`dismissSplitScreenMode(true)`), включая пустой
     * split-screen-primary стек.
     */
    private fun hookActivityTaskManagerService(classLoader: ClassLoader) {
        runCatching {
            val atmsClass = XposedHelpers.findClass(
                "com.android.server.wm.ActivityTaskManagerService",
                classLoader,
            )
            XposedHelpers.findAndHookMethod(
                atmsClass,
                "start",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        atmsInstance = param.thisObject
                        XposedBridge.log("$TAG: captured ActivityTaskManagerService")
                    }
                },
            )

            val amsClass = XposedHelpers.findClass(
                "com.android.server.am.ActivityManagerService",
                classLoader,
            )
            XposedBridge.hookAllMethods(
                amsClass,
                "systemReady",
                object : XC_MethodHook() {
                    @Volatile
                    private var registered = false

                    override fun afterHookedMethod(param: MethodHookParam) {
                        if (registered) return
                        registered = true
                        val ams = param.thisObject ?: return
                        val context = runCatching {
                            XposedHelpers.getObjectField(ams, "mContext") as? Context
                        }.getOrNull() ?: return
                        runCatching {
                            val filter = IntentFilter(ACTION_DISMISS_SPLIT)
                            context.registerReceiver(
                                object : BroadcastReceiver() {
                                    override fun onReceive(ctx: Context?, intent: Intent?) {
                                        if (intent?.action != ACTION_DISMISS_SPLIT) return
                                        val atms = atmsInstance ?: runCatching {
                                            XposedHelpers.getObjectField(ams, "mActivityTaskManager")
                                        }.getOrNull() ?: return
                                        runCatching {
                                            XposedHelpers.callMethod(atms, "dismissSplitScreenMode", true)
                                            XposedBridge.log("$TAG: dismissSplitScreenMode(true) executed")
                                        }.onFailure {
                                            XposedBridge.log("$TAG: dismissSplitScreenMode failed: ${it.message}")
                                        }
                                    }
                                },
                                filter,
                            )
                            XposedBridge.log("$TAG: registered $ACTION_DISMISS_SPLIT receiver in system_server")
                        }.onFailure {
                            XposedBridge.log("$TAG: failed to register $ACTION_DISMISS_SPLIT: ${it.message}")
                        }
                    }
                },
            )
        }.onFailure {
            XposedBridge.log("$TAG: failed to hook ATMS/AMS: ${it.message}")
        }
    }

    private fun hookDisplayPolicy(classLoader: ClassLoader) {
        runCatching {
            val dpClass = XposedHelpers.findClass(
                "com.android.server.wm.DisplayPolicy",
                classLoader,
            )

            XposedHelpers.findAndHookMethod(
                dpClass,
                "navigationBarCanMove",
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        param.result = true
                    }
                },
            )

            XposedHelpers.findAndHookMethod(
                dpClass,
                "navigationBarPosition",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val width = param.args[0] as Int
                        val height = param.args[1] as Int
                        if (width > height) {
                            param.result = NAV_BAR_RIGHT
                        }
                    }
                },
            )

            // Пропускаем проверку STATUS_BAR_SERVICE для нашего дока TYPE_NAVIGATION_BAR_PANEL (2024).
            val wsClass = XposedHelpers.findClass(
                "com.android.server.wm.WindowState",
                classLoader,
            )
            XposedHelpers.findAndHookMethod(
                dpClass,
                "prepareAddWindowLw",
                wsClass,
                WindowManager.LayoutParams::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val attrs = param.args[1] as? WindowManager.LayoutParams ?: return
                        if (attrs.type == TYPE_NAVIGATION_BAR_PANEL && attrs.packageName == AUTOLAUNCHER_PKG) {
                            param.result = 0 // WindowManagerGlobal.ADD_OKAY
                        }
                    }
                },
            )

            // Полностью блокируем выдвижение системного transient StatusBar при свайпе сверху,
            // пока активна наша шторка (policy_control = immersive.status=com.autolauncher).
            XposedBridge.hookAllMethods(
                dpClass,
                "requestTransientBars",
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val ctx = runCatching {
                            XposedHelpers.getObjectField(param.thisObject, "mContext") as? Context
                        }.getOrNull() ?: return
                        val policy = runCatching {
                            android.provider.Settings.Global.getString(ctx.contentResolver, "policy_control")
                        }.getOrNull()
                        if (policy?.contains("immersive.status=$AUTOLAUNCHER_PKG") == true) {
                            param.result = null
                        }
                    }
                },
            )

            XposedBridge.log("$TAG: hooked DisplayPolicy (NAV_BAR_RIGHT + prepareAddWindowLw + requestTransientBars)")
        }.onFailure {
            XposedBridge.log("$TAG: failed to hook DisplayPolicy: ${it.message}")
        }
    }

    private fun hookPhoneWindowManager(classLoader: ClassLoader) {
        runCatching {
            val pwmClass = XposedHelpers.findClass(
                "com.android.server.policy.PhoneWindowManager",
                classLoader,
            )

            XposedHelpers.findAndHookMethod(
                pwmClass,
                "checkAddPermission",
                WindowManager.LayoutParams::class.java,
                IntArray::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val attrs = param.args[0] as? WindowManager.LayoutParams ?: return
                        if (attrs.type == TYPE_NAVIGATION_BAR_PANEL && attrs.packageName == AUTOLAUNCHER_PKG) {
                            val outAppOp = param.args[1] as? IntArray
                            if (outAppOp != null && outAppOp.isNotEmpty()) {
                                outAppOp[0] = -1 // AppOpsManager.OP_NONE
                            }
                            param.result = 0 // WindowManagerGlobal.ADD_OKAY
                        }
                    }
                },
            )

            XposedBridge.log("$TAG: hooked PhoneWindowManager.checkAddPermission for $AUTOLAUNCHER_PKG")
        }.onFailure {
            XposedBridge.log("$TAG: failed to hook PhoneWindowManager: ${it.message}")
        }
    }

    companion object {
        private const val TAG = "AutoLauncherDockHook"
        private const val AUTOLAUNCHER_PKG = "com.autolauncher"
        private const val NAV_BAR_RIGHT = 2
        private const val TYPE_NAVIGATION_BAR_PANEL = 2024
        private const val ACTION_DISMISS_SPLIT = "com.autolauncher.action.DISMISS_SPLIT"

        @Volatile
        private var atmsInstance: Any? = null
    }
}
