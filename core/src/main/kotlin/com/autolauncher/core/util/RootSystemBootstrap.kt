package com.autolauncher.core.util

import android.content.Context
import android.os.Process
import com.autolauncher.core.log.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

data class RootBootstrapStatus(
    val checked: Boolean = false,
    val hasRoot: Boolean = false,
    val permissionsGranted: Boolean = false,
    val overlayInstalled: Boolean = false,
    val overlayActive: Boolean = false,
    val vectorCliFound: Boolean = false,
    val vectorEnabled: Boolean = false,
    val needsReboot: Boolean = false,
    val message: String = "",
)

/**
 * Встроенная самонастройка рутированных подсистем из ОДНОГО APK com.autolauncher:
 * 1. Автовыдача всех системных разрешений + защита от OOM.
 * 2. Установка встроенного Magisk-модуля RRO (34dp статус-бар / 58dp правый док / config_showNavigationBar=true).
 * 3. Автоматическое включение Xposed-модуля в Vector / LSPosed со scope `system/0`.
 */
object RootSystemBootstrap {
    private const val TAG = "RootBootstrap"
    private const val OVERLAY_PKG = "com.tiida.overlay.nostatusbar"
    private const val OVERLAY_PKG_ALT = "com.autolauncher.overlay.nostatusbar"
    private const val MODULE_DIR = "/data/adb/modules/autolauncher_no_statusbar"
    private const val VECTOR_CLI = "/data/adb/modules/zygisk_vector/cli"
    private const val BUNDLE_ASSET_DIR = "magisk_bundle"
    private const val BUNDLE_VERSION_CODE = 2

    private val _status = MutableStateFlow(RootBootstrapStatus())
    val status: StateFlow<RootBootstrapStatus> = _status.asStateFlow()

    suspend fun checkStatus(context: Context): RootBootstrapStatus = withContext(Dispatchers.IO) {
        val pkg = context.packageName
        val hasRoot = runSu("id")?.contains("uid=0") == true
        if (!hasRoot) {
            val st = RootBootstrapStatus(
                checked = true,
                hasRoot = false,
                message = "Root (su) недоступен",
            )
            _status.value = st
            return@withContext st
        }

        val overlayInstalled = runSu("test -f $MODULE_DIR/module.prop && echo YES")?.contains("YES") == true
        val overlayActive = isOverlayEnabled()
        val vectorCliFound = runSu("test -x $VECTOR_CLI && echo YES")?.contains("YES") == true
        val vectorEnabled = if (vectorCliFound) {
            val ls = runSu("$VECTOR_CLI modules ls 2>/dev/null") ?: ""
            ls.lineSequence().any { it.contains(pkg) && it.contains("enabled", ignoreCase = true) }
        } else {
            false
        }
        val permsOk = SystemUtils.hasWriteSecureSettings(context) &&
            SystemUtils.canDrawOverlays(context) &&
            SystemUtils.hasUsageStatsPermission(context)

        val st = RootBootstrapStatus(
            checked = true,
            hasRoot = true,
            permissionsGranted = permsOk,
            overlayInstalled = overlayInstalled,
            overlayActive = overlayActive,
            vectorCliFound = vectorCliFound,
            vectorEnabled = vectorEnabled,
            needsReboot = (overlayInstalled && !overlayActive) || (vectorCliFound && !vectorEnabled),
            message = buildSummary(overlayInstalled, overlayActive, vectorCliFound, vectorEnabled, permsOk),
        )
        _status.value = st
        st
    }

    suspend fun ensureInstalled(
        context: Context,
        force: Boolean = false,
    ): RootBootstrapStatus = withContext(Dispatchers.IO) {
        val pkg = context.packageName
        val hasRoot = runSu("id")?.contains("uid=0") == true
        if (!hasRoot) {
            val st = RootBootstrapStatus(
                checked = true,
                hasRoot = false,
                message = "Root (su) недоступен — работают только обычные права",
            )
            _status.value = st
            return@withContext st
        }

        val actions = mutableListOf<String>()
        var needsReboot = false

        // 1. Разрешения + OOM-защита (быстро, безопасно, всегда актуально).
        applyQuickRuntimeProtection(context)
        actions += "права и OOM"

        // 2. Встроенный RRO Magisk-модуль (34dp / 58dp / config_showNavigationBar=true).
        val installedVer = runSu("grep -m1 '^versionCode=' $MODULE_DIR/module.prop 2>/dev/null | cut -d= -f2")
            ?.trim()?.toIntOrNull() ?: 0
        val hasOverlayApk = runSu("test -f $MODULE_DIR/system/product/overlay/AutoLauncherNoStatusBarOverlay.apk && echo YES")
            ?.contains("YES") == true

        if (force || !hasOverlayApk || installedVer < BUNDLE_VERSION_CODE) {
            val err = installEmbeddedMagiskModule(context)
            if (err == null) {
                actions += "RRO 34/58dp"
                needsReboot = true
                AppLog.i(TAG, "Installed embedded Magisk RRO module v$BUNDLE_VERSION_CODE")
            } else {
                AppLog.w(TAG, "Failed to install embedded RRO module: $err")
                actions += "ошибка RRO: $err"
            }
        }
        // Если оверлей уже смонтирован — сразу включаем.
        runSu("cmd overlay enable $OVERLAY_PKG 2>/dev/null; cmd overlay enable $OVERLAY_PKG_ALT 2>/dev/null")
        val overlayActiveNow = isOverlayEnabled()

        // 3. Vector / LSPosed: включаем модуль и выставляем scope system/0.
        val vectorCliFound = runSu("test -x $VECTOR_CLI && echo YES")?.contains("YES") == true
        var vectorEnabled = false
        if (vectorCliFound) {
            val ls = runSu("$VECTOR_CLI modules ls 2>/dev/null") ?: ""
            val alreadyEnabled = ls.lineSequence().any { it.contains(pkg) && it.contains("enabled", ignoreCase = true) }
            if (force || !alreadyEnabled) {
                val scopeOut = runSu("$VECTOR_CLI modules enable $pkg 2>&1; $VECTOR_CLI scope set $pkg system/0 2>&1")
                AppLog.i(TAG, "Vector bootstrap: ${scopeOut?.take(200)}")
                actions += "Vector hook"
                if (!alreadyEnabled) needsReboot = true
            }
            val lsAfter = runSu("$VECTOR_CLI modules ls 2>/dev/null") ?: ""
            vectorEnabled = lsAfter.lineSequence().any { it.contains(pkg) && it.contains("enabled", ignoreCase = true) }
        }

        val overlayInstalled = runSu("test -f $MODULE_DIR/module.prop && echo YES")?.contains("YES") == true
        if (overlayInstalled && !overlayActiveNow) {
            needsReboot = true
        }

        val permsOk = SystemUtils.hasWriteSecureSettings(context) &&
            SystemUtils.canDrawOverlays(context) &&
            SystemUtils.hasUsageStatsPermission(context)

        val msg = buildString {
            append(buildSummary(overlayInstalled, overlayActiveNow, vectorCliFound, vectorEnabled, permsOk))
            if (actions.isNotEmpty()) append(" • обновлено: ${actions.joinToString(", ")}")
            if (needsReboot) append(" • нужна перезагрузка")
        }
        val st = RootBootstrapStatus(
            checked = true,
            hasRoot = true,
            permissionsGranted = permsOk,
            overlayInstalled = overlayInstalled,
            overlayActive = overlayActiveNow,
            vectorCliFound = vectorCliFound,
            vectorEnabled = vectorEnabled,
            needsReboot = needsReboot,
            message = msg,
        )
        _status.value = st
        st
    }

    fun applyQuickRuntimeProtection(context: Context) {
        val pkg = context.packageName
        val pid = Process.myPid()
        val script = buildString {
            append("pm grant $pkg android.permission.WRITE_SECURE_SETTINGS 2>/dev/null; ")
            append("pm grant $pkg android.permission.READ_LOGS 2>/dev/null; ")
            append("pm grant $pkg android.permission.DUMP 2>/dev/null; ")
            append("pm grant $pkg android.permission.RECORD_AUDIO 2>/dev/null; ")
            append("pm grant $pkg android.permission.READ_CONTACTS 2>/dev/null; ")
            append("appops set $pkg WRITE_SETTINGS allow 2>/dev/null; ")
            append("appops set $pkg SYSTEM_ALERT_WINDOW allow 2>/dev/null; ")
            append("appops set $pkg GET_USAGE_STATS allow 2>/dev/null; ")
            append("cmd appops set $pkg RUN_IN_BACKGROUND allow 2>/dev/null; ")
            append("cmd notification allow_listener $pkg/com.autolauncher.media.MediaListenerService 2>/dev/null; ")
            append("dumpsys deviceidle whitelist +$pkg 2>/dev/null; ")
            append("settings put global force_resizable_activities 1 2>/dev/null; ")
            append("echo -1000 > /proc/$pid/oom_score_adj 2>/dev/null; ")
        }
        runSu(script)
    }

    fun rebootDevice() {
        runSu("svc power reboot || reboot")
    }

    private fun installEmbeddedMagiskModule(context: Context): String? {
        return runCatching {
            val tmpDir = File(context.cacheDir, "magisk_bundle_tmp").apply {
                deleteRecursively()
                mkdirs()
            }
            val files = listOf(
                "module.prop",
                "service.sh",
                "privapp-permissions-com.autolauncher.xml",
                "AutoLauncherNoStatusBarOverlay.apk",
            )
            for (name in files) {
                context.assets.open("$BUNDLE_ASSET_DIR/$name").use { input ->
                    File(tmpDir, name).outputStream().use { out -> input.copyTo(out) }
                }
            }
            val p = tmpDir.absolutePath.replace("'", "'\\''")
            val cmd = """
                mkdir -p '$MODULE_DIR/system/etc/permissions' '$MODULE_DIR/system/product/overlay' &&
                cp '$p/module.prop' '$MODULE_DIR/module.prop' &&
                cp '$p/service.sh' '$MODULE_DIR/service.sh' &&
                cp '$p/privapp-permissions-com.autolauncher.xml' '$MODULE_DIR/system/etc/permissions/privapp-permissions-com.autolauncher.xml' &&
                cp '$p/AutoLauncherNoStatusBarOverlay.apk' '$MODULE_DIR/system/product/overlay/AutoLauncherNoStatusBarOverlay.apk' &&
                rm -f '$MODULE_DIR/system/product/overlay/TiidaNoStatusBarOverlay.apk' '$MODULE_DIR/disable' '$MODULE_DIR/remove' &&
                chmod 755 '$MODULE_DIR' '$MODULE_DIR/service.sh' '$MODULE_DIR/system' '$MODULE_DIR/system/etc' '$MODULE_DIR/system/etc/permissions' '$MODULE_DIR/system/product' '$MODULE_DIR/system/product/overlay' &&
                chmod 644 '$MODULE_DIR/module.prop' '$MODULE_DIR/system/etc/permissions/privapp-permissions-com.autolauncher.xml' '$MODULE_DIR/system/product/overlay/AutoLauncherNoStatusBarOverlay.apk' &&
                echo INSTALLED_OK
            """.trimIndent().replace("\n", " ")
            val out = runSu(cmd) ?: return "su вернул null"
            tmpDir.deleteRecursively()
            if (out.contains("INSTALLED_OK")) null else out.take(180)
        }.getOrElse { it.message ?: "asset copy error" }
    }

    private fun buildSummary(
        overlayInstalled: Boolean,
        overlayActive: Boolean,
        vectorCliFound: Boolean,
        vectorEnabled: Boolean,
        permsOk: Boolean,
    ): String {
        val perms = if (permsOk) "Права: OK" else "Права: частично"
        val rro = when {
            overlayActive -> "RRO 34/58dp: OK"
            overlayInstalled -> "RRO: нужен ребут"
            else -> "RRO: не установлен"
        }
        val vec = when {
            vectorEnabled -> "Vector: OK"
            vectorCliFound -> "Vector: выключен"
            else -> "Vector: не найден"
        }
        return "$perms • $rro • $vec"
    }

    private fun isOverlayEnabled(): Boolean {
        val dump = runSu("dumpsys overlay 2>/dev/null | grep -A 10 -E '$OVERLAY_PKG|$OVERLAY_PKG_ALT'") ?: return false
        return dump.contains("STATE_ENABLED")
    }

    private fun runSu(command: String): String? = runCatching {
        val proc = ProcessBuilder("su", "-c", command)
            .redirectErrorStream(true)
            .start()
        val text = proc.inputStream.bufferedReader().readText().trim()
        proc.waitFor()
        text
    }.getOrNull()
}
