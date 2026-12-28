package com.autolauncher.core.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import androidx.core.graphics.drawable.toBitmap
import java.util.concurrent.ConcurrentHashMap

data class DiscoveredApp(
    val packageName: String,
    val label: String,
    val icon: Bitmap? = null,
)

/**
 * Динамический поиск установленных приложений, навигаторов и аудиоплееров
 * без захардкоженных списков пакетов.
 */
object AppDiscovery {

    private val iconCache = ConcurrentHashMap<String, Bitmap>()
    private val labelCache = ConcurrentHashMap<String, String>()

    fun discoverLaunchableApps(context: Context, loadIcons: Boolean = true): List<DiscoveredApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName }
            .filter { it != context.packageName }
            .distinct()
            .mapNotNull { pkg -> buildApp(context, pkg, loadIcons) }
            .sortedBy { it.label.lowercase() }
    }

    /**
     * Находит любые установленные навигаторы через стандартный Android-интент `geo:`.
     */
    fun discoverMapApps(context: Context, loadIcons: Boolean = false): List<DiscoveredApp> {
        val pm = context.packageManager
        val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=0"))
        val fromGeo = pm.queryIntentActivities(geoIntent, 0)
            .map { it.activityInfo.packageName }
            .filter { it != context.packageName && pm.getLaunchIntentForPackage(it) != null }
            .distinct()

        return fromGeo
            .mapNotNull { pkg -> buildApp(context, pkg, loadIcons) }
            .sortedBy { it.label.lowercase() }
    }

    /**
     * Находит любые установленные аудиоплееры через стандартные Android-интенты
     * (`CATEGORY_APP_MUSIC`, `MEDIA_PLAY_FROM_SEARCH`, `ACTION_VIEW` для аудио).
     */
    fun discoverMediaApps(
        context: Context,
        extraActivePackages: Collection<String> = emptyList(),
        loadIcons: Boolean = false,
    ): List<DiscoveredApp> {
        val pm = context.packageManager
        val packages = linkedSetOf<String>()

        // 1. Активные медиа-сессии
        packages.addAll(extraActivePackages.filter { it.isNotBlank() && it != context.packageName })

        // 2. CATEGORY_APP_MUSIC
        runCatching {
            val musicIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)
            pm.queryIntentActivities(musicIntent, 0).forEach { packages.add(it.activityInfo.packageName) }
        }

        // 3. MEDIA_PLAY_FROM_SEARCH
        runCatching {
            val searchIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
            pm.queryIntentActivities(searchIntent, 0).forEach { packages.add(it.activityInfo.packageName) }
        }

        // 4. ACTION_VIEW audio/*
        runCatching {
            val audioIntent = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://media/external/audio/media/1"), "audio/*")
            pm.queryIntentActivities(audioIntent, 0).forEach { packages.add(it.activityInfo.packageName) }
        }

        return packages
            .filter { it != context.packageName && pm.getLaunchIntentForPackage(it) != null }
            .filterNot { it in NON_MEDIA_SYSTEM_PACKAGES }
            .mapNotNull { pkg -> buildApp(context, pkg, loadIcons) }
            .sortedBy { it.label.lowercase() }
    }

    fun resolvePackages(
        context: Context,
        packages: Collection<String>,
        loadIcons: Boolean = true,
    ): List<DiscoveredApp> {
        val pm = context.packageManager
        return packages
            .asSequence()
            .filter { it.isNotBlank() && it != context.packageName && pm.getLaunchIntentForPackage(it) != null }
            .distinct()
            .mapNotNull { pkg -> buildApp(context, pkg, loadIcons) }
            .toList()
    }

    fun getAppLabel(context: Context, packageName: String): String {
        if (packageName.isBlank()) return ""
        labelCache[packageName]?.let { return it }
        return runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info)?.toString().orEmpty()
        }.getOrDefault("").ifBlank { packageName.substringAfterLast('.') }
            .also { labelCache[packageName] = it }
    }

    private fun buildApp(context: Context, packageName: String, loadIcons: Boolean): DiscoveredApp? {
        val pm = context.packageManager
        return runCatching {
            val info = pm.getApplicationInfo(packageName, 0)
            val label = labelCache[packageName]
                ?: pm.getApplicationLabel(info)?.toString().orEmpty().ifBlank { packageName }
                    .also { labelCache[packageName] = it }
            val icon = if (loadIcons) {
                iconCache[packageName] ?: runCatching {
                    pm.getApplicationIcon(info).toBitmap(96, 96)
                }.getOrNull()?.also { iconCache[packageName] = it }
            } else null
            DiscoveredApp(packageName = packageName, label = label, icon = icon)
        }.getOrNull()
    }

    private val NON_MEDIA_SYSTEM_PACKAGES = setOf(
        "com.google.android.googlequicksearchbox",
        "com.google.android.gms",
        "com.android.systemui",
        "com.android.settings",
        "com.android.documentsui",
    )
}
