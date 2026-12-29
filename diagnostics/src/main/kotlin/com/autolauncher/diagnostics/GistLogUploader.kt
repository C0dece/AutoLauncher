package com.autolauncher.diagnostics

import android.content.Context
import android.os.Build
import android.os.Environment
import com.autolauncher.core.log.AppLog
import com.autolauncher.core.util.SystemUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Serializable
private data class GistFileContent(val content: String)

@Serializable
private data class GistCreateRequest(
    val description: String,
    val public: Boolean = false,
    val files: Map<String, GistFileContent>,
)

@Serializable
private data class GistCreateResponse(
    val html_url: String,
    val id: String,
)

data class LogSnapshot(
    val appLog: String,
    val logcatTail: String,
    val systemSummary: String,
    val rootDiagnostics: String = "",
) {
    fun toCombinedText(): String = buildString {
        appendLine("=== SYSTEM SUMMARY ===")
        appendLine(systemSummary.trim())
        if (rootDiagnostics.isNotBlank()) {
            appendLine("\n=== ROOT / CC3 / VECTOR ===")
            appendLine(rootDiagnostics.trim())
        }
        appendLine("\n=== APP LOG ===")
        appendLine(appLog.trim())
        appendLine("\n=== LOGCAT TAIL ===")
        appendLine(logcatTail.trim())
    }
}

object DiagnosticsCollector {

    private fun runCmd(vararg cmd: String, maxChars: Int = 16_000): String? = runCatching {
        val proc = ProcessBuilder(*cmd).redirectErrorStream(true).start()
        val text = proc.inputStream.bufferedReader().readText()
        proc.waitFor()
        text.trim().takeLast(maxChars)
    }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun runSu(command: String, maxChars: Int = 20_000): String? =
        runCmd("su", "-c", command, maxChars = maxChars)

    suspend fun collect(
        context: Context,
        mediaListenerClassName: String,
    ): LogSnapshot = withContext(Dispatchers.IO) {
        val appLog = AppLog.exportText().ifBlank { "(журнал приложения пуст)" }
        val hasRoot = runSu("id", maxChars = 128)?.contains("uid=0") == true

        val logcat = when {
            hasRoot -> runSu("logcat -d -t 500 -v time", maxChars = 48_000)
                ?.let { AppLog.redact(it) }
                ?: "Ошибка чтения logcat через root"
            SystemUtils.hasReadLogs(context) -> runCmd("logcat", "-d", "-t", "300", "-v", "time", maxChars = 32_000)
                ?.let { AppLog.redact(it) }
                ?: "Ошибка чтения logcat"
            else -> "READ_LOGS не выдан и root недоступен"
        }

        val summary = buildString {
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
            appendLine("Display: ${Build.DISPLAY} / Fingerprint: ${Build.FINGERPRINT}")
            appendLine("Package: ${context.packageName}")
            appendLine("Timestamp: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())}")
            appendLine("ROOT: $hasRoot")
            appendLine("OVERLAY: ${SystemUtils.canDrawOverlays(context)}")
            appendLine("WRITE_SETTINGS: ${SystemUtils.canWriteSettings(context)}")
            appendLine("WRITE_SECURE_SETTINGS: ${SystemUtils.hasWriteSecureSettings(context)}")
            appendLine("USAGE_STATS: ${SystemUtils.hasUsageStatsPermission(context)}")
            appendLine("NOTIFICATION_LISTENER: ${SystemUtils.isNotificationListenerEnabled(context, mediaListenerClassName)}")
            appendLine("BATTERY_WHITELIST: ${SystemUtils.isBatteryOptimizationIgnored(context)}")
            appendLine("READ_LOGS: ${SystemUtils.hasReadLogs(context)}")
            appendLine("DUMP: ${SystemUtils.hasDumpPermission(context)}")
            if (SystemUtils.hasDumpPermission(context) || hasRoot) {
                val mem = if (hasRoot) {
                    runSu("dumpsys meminfo ${context.packageName}", maxChars = 2500)
                } else {
                    runCmd("dumpsys", "meminfo", context.packageName, maxChars = 2500)
                }
                if (!mem.isNullOrBlank()) {
                    appendLine("\n--- dumpsys meminfo ---")
                    appendLine(AppLog.redact(mem))
                }
            }
        }

        val rootDiag = if (hasRoot) {
            buildString {
                runSu("getprop | grep -iE 'ro\\.fyt\\.|ro\\.syu\\.|persist\\.sys\\.fyt|ro\\.build\\.version\\.incremental|ro\\.product\\.model'", maxChars = 4000)?.let {
                    appendLine("--- FYT / BUILD PROPS ---")
                    appendLine(it)
                }
                runSu("dumpsys window displays | grep -E 'mOverscan|mDisplayInfoOverscan|mNavigationBarPosition|mStable=|mDock=|mContent=|mCurrentFocus|init='", maxChars = 4000)?.let {
                    appendLine("\n--- WINDOW DISPLAYS ---")
                    appendLine(it)
                }
                runSu("dumpsys activity services ${context.packageName} | grep -E 'ServiceRecord|isForeground'", maxChars = 2500)?.let {
                    appendLine("\n--- SERVICES ---")
                    appendLine(it)
                }
                runSu("ls -la /data/adb/modules/ 2>&1; echo '---'; /data/adb/modules/zygisk_vector/cli modules ls 2>&1; echo '---'; /data/adb/modules/zygisk_vector/cli log cat 2>&1 | tail -n 60", maxChars = 6000)?.let {
                    appendLine("\n--- MAGISK / VECTOR ---")
                    appendLine(AppLog.redact(it))
                }
                runSu("cmd overlay list android | grep -E '^\\[x\\]' ; echo '---'; pm list packages | grep -E 'com\\.syu\\.|com\\.teyes\\.|com\\.android\\.launcher|com\\.tpms' | sort", maxChars = 4000)?.let {
                    appendLine("\n--- OVERLAYS & TEYES PACKAGES ---")
                    appendLine(it)
                }
            }
        } else {
            ""
        }

        LogSnapshot(
            appLog = appLog,
            logcatTail = logcat,
            systemSummary = summary,
            rootDiagnostics = rootDiag,
        )
    }

    suspend fun saveReportToFile(context: Context, snapshot: LogSnapshot): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val ts = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
            val fileName = "AutoLauncher_diag_$ts.txt"
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: File(context.cacheDir, "diag")
            dir.mkdirs()
            val file = File(dir, fileName)
            file.writeText(AppLog.redact(snapshot.toCombinedText()))
            AppLog.i("Diagnostics", "Saved report: ${file.absolutePath}")
            file
        }
    }
}

/**
 * Отправка диагностических логов в секретный GitHub Gist (`public: false`)
 * для удобного чтения и доработки с ПК.
 */
class GistLogUploader {
    private val client = OkHttpClient()
    private val json = Json { ignoreUnknownKeys = true }
    private val mediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun upload(
        githubToken: String,
        snapshot: LogSnapshot,
        edition: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val token = githubToken.trim()
            if (token.isBlank()) {
                error("Токен Gist не задан. Сохраните отчёт в файл или заберите с ПК: scripts/pull_cc3_diag.ps1")
            }

            val ts = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date())
            val files = mutableMapOf(
                "01_system_summary.txt" to GistFileContent(AppLog.redact(snapshot.systemSummary)),
                "02_app_log.txt" to GistFileContent(AppLog.redact(snapshot.appLog)),
                "03_logcat_tail.txt" to GistFileContent(AppLog.redact(snapshot.logcatTail)),
            )
            if (snapshot.rootDiagnostics.isNotBlank()) {
                files["04_root_cc3_vector.txt"] = GistFileContent(AppLog.redact(snapshot.rootDiagnostics))
            }
            val payload = GistCreateRequest(
                description = "AutoLauncher ($edition) logs $ts",
                public = false,
                files = files,
            )
            val body = json.encodeToString(payload).toRequestBody(mediaType)
            val request = Request.Builder()
                .url("https://api.github.com/gists")
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer $token")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val respBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("GitHub Gist HTTP ${response.code}: ${respBody.take(200)}")
                }
                val parsed = json.decodeFromString<GistCreateResponse>(respBody)
                AppLog.i("GistUploader", "Logs uploaded to Gist id=${parsed.id}")
                parsed.html_url
            }
        }
    }
}
