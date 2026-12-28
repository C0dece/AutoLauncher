package com.autolauncher.updater

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.autolauncher.core.log.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

@Serializable
data class GitHubAsset(
    val name: String,
    val browser_download_url: String,
)

@Serializable
data class GitHubRelease(
    val tag_name: String,
    val name: String? = null,
    val body: String? = null,
    val assets: List<GitHubAsset> = emptyList(),
)

sealed class UpdateCheckResult {
    data class Available(
        val tagName: String,
        val apkAsset: GitHubAsset,
        val expectedSha256: String?,
        val notes: String,
    ) : UpdateCheckResult()

    data object UpToDate : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Автообновление через GitHub Releases с проверкой SHA-256
 * и установкой поверх существующего пакета (сохранение ADB-разрешений).
 */
class GitHubUpdater(
    private val context: Context,
) {
    private companion object {
        const val TAG = "Updater"
        val SHA256_REGEX = Regex("\\b([a-fA-F0-9]{64})\\b")
    }

    private val client = OkHttpClient()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkLatestRelease(
        owner: String,
        repo: String,
        currentVersionName: String,
        preferredFlavor: String,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (owner.isBlank() || repo.isBlank()) {
            return@withContext UpdateCheckResult.Error("Не указаны owner/repo GitHub")
        }
        val url = "https://api.github.com/repos/$owner/$repo/releases/latest"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "AutoLauncher/$currentVersionName")
            .build()

        runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckResult.Error("GitHub API HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                val release = json.decodeFromString<GitHubRelease>(body)
                if (compareVersions(release.tag_name, currentVersionName) <= 0) {
                    return@withContext UpdateCheckResult.UpToDate
                }
                val apkAsset = release.assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true) &&
                        it.name.contains(preferredFlavor, ignoreCase = true)
                } ?: release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                    ?: return@withContext UpdateCheckResult.Error("В релизе ${release.tag_name} не найден APK")

                val shaAsset = release.assets.firstOrNull {
                    it.name.endsWith(".sha256", ignoreCase = true) &&
                        it.name.contains(apkAsset.name.removeSuffix(".apk"), ignoreCase = true)
                }
                val expectedSha = if (shaAsset != null) {
                    fetchSha256Text(shaAsset.browser_download_url)
                } else {
                    release.body?.let { SHA256_REGEX.find(it)?.groupValues?.get(1)?.lowercase() }
                }

                UpdateCheckResult.Available(
                    tagName = release.tag_name,
                    apkAsset = apkAsset,
                    expectedSha256 = expectedSha,
                    notes = release.body.orEmpty(),
                )
            }
        }.getOrElse {
            AppLog.e(TAG, "Check failed", it)
            UpdateCheckResult.Error(it.message ?: "Ошибка сети")
        }
    }

    suspend fun downloadAndVerifyApk(
        update: UpdateCheckResult.Available,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val target = File(dir, update.apkAsset.name)
            val request = Request.Builder().url(update.apkAsset.browser_download_url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Ошибка скачивания HTTP ${response.code}")
                val stream = response.body?.byteStream() ?: error("Пустой ответ")
                target.outputStream().use { out -> stream.copyTo(out) }
            }
            val actualSha = computeSha256(target)
            AppLog.i(TAG, "Downloaded ${target.name}, sha256=$actualSha")
            if (update.expectedSha256 != null && !actualSha.equals(update.expectedSha256, ignoreCase = true)) {
                target.delete()
                error("Контрольная сумма SHA-256 не совпала")
            }
            target
        }
    }

    fun installApk(apkFile: File): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        }.onFailure {
            AppLog.e(TAG, "Install intent failed", it)
        }.getOrDefault(false)
    }

    private fun fetchSha256Text(url: String): String? = runCatching {
        val req = Request.Builder().url(url).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val raw = resp.body?.string().orEmpty()
            SHA256_REGEX.find(raw)?.groupValues?.get(1)?.lowercase()
        }
    }.getOrNull()

    private fun compareVersions(remote: String, local: String): Int {
        val r = remote.removePrefix("v").removePrefix("V").trim().split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val l = local.removePrefix("v").removePrefix("V").trim().split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val len = maxOf(r.size, l.size)
        for (i in 0 until len) {
            val rv = r.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (rv != lv) return rv.compareTo(lv)
        }
        return 0
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
