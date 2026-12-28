package com.autolauncher.diagnostics

import android.content.Context
import android.os.Build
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
)

object DiagnosticsCollector {

    suspend fun collect(
        context: Context,
        mediaListenerClassName: String,
    ): LogSnapshot = withContext(Dispatchers.IO) {
        val appLog = AppLog.exportText().ifBlank { "(журнал приложения пуст)" }

        val logcat = if (SystemUtils.hasReadLogs(context)) {
            runCatching {
                val proc = ProcessBuilder("logcat", "-d", "-t", "200", "-v", "time").start()
                val text = proc.inputStream.bufferedReader().readText()
                AppLog.redact(text.takeLast(32_000))
            }.getOrElse { "Ошибка чтения logcat: ${it.message}" }
        } else {
            "READ_LOGS не выдан (выполните adb shell pm grant ${context.packageName} android.permission.READ_LOGS)"
        }

        val summary = buildString {
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
            appendLine("Package: ${context.packageName}")
            appendLine("Timestamp: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())}")
            appendLine("OVERLAY: ${SystemUtils.canDrawOverlays(context)}")
            appendLine("WRITE_SETTINGS: ${SystemUtils.canWriteSettings(context)}")
            appendLine("WRITE_SECURE_SETTINGS: ${SystemUtils.hasWriteSecureSettings(context)}")
            appendLine("USAGE_STATS: ${SystemUtils.hasUsageStatsPermission(context)}")
            appendLine("NOTIFICATION_LISTENER: ${SystemUtils.isNotificationListenerEnabled(context, mediaListenerClassName)}")
            appendLine("BATTERY_WHITELIST: ${SystemUtils.isBatteryOptimizationIgnored(context)}")
            appendLine("READ_LOGS: ${SystemUtils.hasReadLogs(context)}")
            appendLine("DUMP: ${SystemUtils.hasDumpPermission(context)}")
            if (SystemUtils.hasDumpPermission(context)) {
                val mem = runCatching {
                    ProcessBuilder("dumpsys", "meminfo", context.packageName).start()
                        .inputStream.bufferedReader().readText().take(2500)
                }.getOrNull()
                if (!mem.isNullOrBlank()) {
                    appendLine("\n--- dumpsys meminfo ---")
                    appendLine(AppLog.redact(mem))
                }
            }
        }

        LogSnapshot(appLog = appLog, logcatTail = logcat, systemSummary = summary)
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
            if (token.isBlank()) error("Не задан GitHub Gist токен (scope: gists:write)")

            val ts = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date())
            val payload = GistCreateRequest(
                description = "AutoLauncher ($edition) logs $ts",
                public = false,
                files = mapOf(
                    "01_system_summary.txt" to GistFileContent(AppLog.redact(snapshot.systemSummary)),
                    "02_app_log.txt" to GistFileContent(AppLog.redact(snapshot.appLog)),
                    "03_logcat_tail.txt" to GistFileContent(AppLog.redact(snapshot.logcatTail)),
                ),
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
