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
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAsset> = emptyList(),
)

sealed class UpdateCheckResult {
    data class Available(
        val tagName: String,
        val apkAsset: GitHubAsset,
        val expectedSha256: String?,
        val notes: String,
        val isNewer: Boolean,
        val isSameVersion: Boolean,
        val isPrerelease: Boolean = false,
    ) : UpdateCheckResult()

    data object UpToDate : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

sealed class InstallResult {
    data object RootInstalled : InstallResult()
    data object PromptLaunched : InstallResult()
    data class Failed(val message: String) : InstallResult()
}

/**
 * Автообновление через GitHub Releases с проверкой SHA-256.
 * Поддерживает установку любой версии (новее, переустановка, откат) и тихую root-установку.
 */
class GitHubUpdater(
    private val context: Context,
) {
    companion object {
        const val DEFAULT_OWNER = "C0dece"
        const val DEFAULT_REPO = "AutoLauncher"
        private const val TAG = "Updater"
        private val SHA256_REGEX = Regex("\\b([a-fA-F0-9]{64})\\b")
    }

    private val client = OkHttpClient()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkLatestRelease(
        owner: String = DEFAULT_OWNER,
        repo: String = DEFAULT_REPO,
        currentVersionName: String,
        preferredFlavor: String,
        allowAnyVersion: Boolean = true,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val safeOwner = owner.trim().ifBlank { DEFAULT_OWNER }
        val safeRepo = repo.trim().ifBlank { DEFAULT_REPO }

        runCatching {
            val releases = fetchReleases(safeOwner, safeRepo, currentVersionName)
                .filter { !it.draft }
            val release = releases.firstOrNull { findApkAsset(it, preferredFlavor) != null }
                ?: return@withContext UpdateCheckResult.Error("В GitHub Releases не найден APK")

            val cmp = compareVersions(release.tag_name, currentVersionName)
            if (!allowAnyVersion && cmp <= 0) {
                return@withContext UpdateCheckResult.UpToDate
            }

            val apkAsset = findApkAsset(release, preferredFlavor)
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
                isNewer = cmp > 0,
                isSameVersion = cmp == 0,
                isPrerelease = release.prerelease,
            )
        }.getOrElse {
            AppLog.e(TAG, "Check failed", it)
            UpdateCheckResult.Error(it.message ?: "Ошибка сети")
        }
    }

    private fun fetchReleases(
        owner: String,
        repo: String,
        currentVersionName: String,
    ): List<GitHubRelease> {
        val listUrl = "https://api.github.com/repos/$owner/$repo/releases?per_page=15"
        val listReq = Request.Builder()
            .url(listUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "AutoLauncher/$currentVersionName")
            .build()
        client.newCall(listReq).execute().use { response ->
            if (response.isSuccessful) {
                val body = response.body?.string().orEmpty()
                val parsed = json.decodeFromString<List<GitHubRelease>>(body)
                if (parsed.isNotEmpty()) return parsed
            }
        }
        val latestUrl = "https://api.github.com/repos/$owner/$repo/releases/latest"
        val latestReq = Request.Builder()
            .url(latestUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "AutoLauncher/$currentVersionName")
            .build()
        client.newCall(latestReq).execute().use { response ->
            if (!response.isSuccessful) error("GitHub API HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            return listOf(json.decodeFromString<GitHubRelease>(body))
        }
    }

    private fun findApkAsset(release: GitHubRelease, preferredFlavor: String): GitHubAsset? {
        return release.assets.firstOrNull {
            it.name.endsWith(".apk", ignoreCase = true) &&
                it.name.contains(preferredFlavor, ignoreCase = true)
        } ?: release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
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

    /**
     * Сначала пробует тихую root-установку (`pm install -r -d -t -g`), которая
     * позволяет ставить любую версию (включая откат и переустановку).
     * Если root недоступен — открывает системный установщик через FileProvider.
     */
    suspend fun installApk(apkFile: File): InstallResult = withContext(Dispatchers.IO) {
        val rootAttempt = tryRootInstall(apkFile)
        if (rootAttempt == null) {
            return@withContext InstallResult.RootInstalled
        }
        AppLog.w(TAG, "Root install unavailable/failed ($rootAttempt), falling back to PackageInstaller")

        withContext(Dispatchers.Main) {
            runCatching {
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
                InstallResult.PromptLaunched
            }.getOrElse {
                AppLog.e(TAG, "Install intent failed", it)
                InstallResult.Failed(it.message ?: rootAttempt)
            }
        }
    }

    /** Возвращает null при успехе, иначе текст ошибки. */
    private fun tryRootInstall(apkFile: File): String? {
        return runCatching {
            val safePath = apkFile.absolutePath.replace("'", "'\\''")
            val tmpPath = "/data/local/tmp/autolauncher_update.apk"
            val cmd = "cp '$safePath' '$tmpPath' && chmod 644 '$tmpPath' && pm install -r -d -t -g '$tmpPath'; rc=$?; rm -f '$tmpPath'; exit \$rc"
            val proc = ProcessBuilder("su", "-c", cmd)
                .redirectErrorStream(true)
                .start()
            val output = proc.inputStream.bufferedReader().readText().trim()
            val code = proc.waitFor()
            if (code == 0 && output.contains("Success", ignoreCase = true)) {
                AppLog.i(TAG, "Root install succeeded: $output")
                null
            } else {
                output.ifBlank { "su exit=$code" }.take(240)
            }
        }.getOrElse { it.message ?: "su error" }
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
