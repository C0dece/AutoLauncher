package com.autolauncher.core.util

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat

object SystemUtils {

    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun canWriteSettings(context: Context): Boolean = Settings.System.canWrite(context)

    fun hasWriteSecureSettings(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.WRITE_SECURE_SETTINGS,
        ) == PackageManager.PERMISSION_GRANTED

    fun hasReadLogs(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_LOGS,
        ) == PackageManager.PERMISSION_GRANTED

    fun hasDumpPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.DUMP,
        ) == PackageManager.PERMISSION_GRANTED

    fun isNotificationListenerEnabled(context: Context, serviceClassName: String): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?: return false
        val target = ComponentName(context.packageName, serviceClassName).flattenToString()
        val shortTarget = ComponentName(context.packageName, serviceClassName).flattenToShortString()
        return enabled.split(":").any { it == target || it == shortTarget || it.endsWith(serviceClassName) }
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun getForegroundPackage(context: Context): String? {
        if (!hasUsageStatsPermission(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        // Используем UsageEvents (MOVE_TO_FOREGROUND / ACTIVITY_RESUMED), чтобы мгновенно
        // и точно видеть переключение между приложениями (в т.ч. возврат в лаунчер и камеру).
        val events = usm.queryEvents(end - 60_000L, end)
        if (events != null) {
            val event = android.app.usage.UsageEvents.Event()
            var latestPkg: String? = null
            var latestTime = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val type = event.eventType
                @Suppress("DEPRECATION")
                val isForeground = type == android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                        type == android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED)
                if (isForeground && event.timeStamp >= latestTime && !event.packageName.isNullOrBlank()) {
                    latestTime = event.timeStamp
                    latestPkg = event.packageName
                }
            }
            if (latestPkg != null) return latestPkg
        }
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, end - 10_000L, end)
            ?: return null
        return stats.maxByOrNull { it.lastTimeUsed }?.packageName
    }

    fun setPolicyControl(context: Context, value: String?): Boolean {
        if (!hasWriteSecureSettings(context)) return false
        return runCatching {
            if (value == null) {
                Settings.Global.putString(context.contentResolver, "policy_control", null)
            } else {
                Settings.Global.putString(context.contentResolver, "policy_control", value)
            }
            true
        }.getOrDefault(false)
    }

    fun clearBackgroundRam(context: Context): Int {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val packages = am.runningAppProcesses
            ?.flatMap { it.pkgList?.toList().orEmpty() }
            ?.filter { it != context.packageName && it !in RecentAppsTracker.PROTECTED_PACKAGES }
            ?.distinct()
            .orEmpty()
        packages.forEach { pkg ->
            runCatching { am.killBackgroundProcesses(pkg) }
        }
        return packages.size
    }

    /**
     * Выгружает конкретное приложение: killBackgroundProcesses + best-effort am force-stop (если есть root/shell).
     */
    fun forceStopApp(context: Context, packageName: String) {
        if (packageName.isBlank() || packageName == context.packageName || packageName in RecentAppsTracker.PROTECTED_PACKAGES) {
            return
        }
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        runCatching { am?.killBackgroundProcesses(packageName) }
        runCatching {
            val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", "am force-stop $packageName"))
            proc.waitFor()
        }
    }

    /**
     * Возвращает набор пакетов, чьи процессы реально загружены прямо сейчас (без защищённых системных).
     */
    fun getLoadedPackages(context: Context): Set<String> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return emptySet()
        return am.runningAppProcesses
            ?.flatMap { it.pkgList?.toList().orEmpty() }
            ?.filter { it != context.packageName && it !in RecentAppsTracker.PROTECTED_PACKAGES }
            ?.toSet()
            .orEmpty()
    }

    /**
     * Ищет резервный системный лаунчер (Teyes CC3 launcher8 / FYT / AOSP), кроме нашего.
     */
    fun findFallbackHomePackage(context: Context, preferredPackage: String = ""): String? {
        val pm = context.packageManager
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val candidates = pm.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo.packageName }
            .filter { it != context.packageName && it != "android" }
            .distinct()
        if (candidates.isEmpty()) return null
        if (preferredPackage.isNotBlank() && preferredPackage in candidates) return preferredPackage
        return TeyesSystemApps.HOME_LAUNCHERS.firstOrNull { it in candidates } ?: candidates.first()
    }

    /**
     * Безопасный выход в родной лаунчер (используется кнопкой в шторке и crash-watchdog).
     */
    fun launchFallbackHome(context: Context, preferredPackage: String = ""): Boolean {
        val pm = context.packageManager
        val targetPkg = findFallbackHomePackage(context, preferredPackage) ?: return false
        val homeIntent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .setPackage(targetPkg)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        val resolved = pm.resolveActivity(homeIntent, 0) ?: return false
        homeIntent.setClassName(resolved.activityInfo.packageName, resolved.activityInfo.name)
        return runCatching {
            context.startActivity(homeIntent)
            true
        }.getOrDefault(false)
    }

    /**
     * Запускает приложение на основном экране (display 0) в полноэкранном режиме.
     * Если приложение сейчас живёт внутри VirtualDisplay (виджет на главном экране)
     * или в Freeform-окне, оно корректно переносится на display 0.
     * Вызывать с фонового потока (Dispatchers.IO).
     */
    fun launchOnMainDisplay(context: Context, packageName: String): Boolean {
        if (packageName.isBlank()) return false
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        val comp = launchIntent.component
        RecentAppsTracker.record(context, packageName)

        val stacks = runCatching {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "am stack list"))
            val out = p.inputStream.bufferedReader().readText()
            p.waitFor()
            out
        }.getOrDefault("")

        val onSecondaryOrFreeform = if (stacks.isNotBlank()) {
            stacks.split(Regex("""(?=Stack id=\d+)""")).any { block ->
                block.contains("ComponentInfo{$packageName/") &&
                    (Regex("""displayId=[1-9]\d*""").containsMatchIn(block) ||
                        block.contains("mWindowingMode=freeform"))
            }
        } else {
            false
        }

        if (onSecondaryOrFreeform && comp != null) {
            val cmd = "am force-stop '$packageName' && am start --display 0 --windowingMode 1 -n '${comp.packageName}/${comp.className}'"
            val ok = runCatching {
                val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
                p.waitFor() == 0
            }.getOrDefault(false)
            if (ok) return true
        }

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        val options = android.app.ActivityOptions.makeBasic().toBundle().apply {
            putInt("android.activity.windowingMode", 1) // WINDOWING_MODE_FULLSCREEN
        }
        return runCatching {
            context.startActivity(launchIntent, options)
            true
        }.getOrDefault(false)
    }
}
