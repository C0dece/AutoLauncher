package com.autolauncher.core.util

import android.app.usage.UsageStatsManager
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Хранит реально открывавшиеся пользователем приложения (для пилюль в статус-баре и экрана «Задачи»).
 * Защищает служебные пакеты Teyes CC3 (FYT=53 / UMS512) и Magisk от показа в списке и выгрузки.
 */
object RecentAppsTracker {
    private const val PREFS_NAME = "autolauncher_recent_apps"
    private const val KEY_LIST = "packages"
    private const val MAX_ITEMS = 16

    /** Служебные пакеты FYT7862 / Teyes CC3 (build 42109) и Magisk, которые нельзя выгружать. */
    val PROTECTED_PACKAGES: Set<String> = TeyesSystemApps.CORE_PROTECTED_PACKAGES

    private val _packages = MutableStateFlow<List<String>>(emptyList())
    val packages: StateFlow<List<String>> = _packages.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            initialized = true
            val appCtx = context.applicationContext
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val saved = prefs.getString(KEY_LIST, null)
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { isTrackable(appCtx, it) }
                .orEmpty()
            val seed = if (saved.isNotEmpty()) {
                saved
            } else {
                loadFromUsageStats(appCtx)
            }
            _packages.value = seed.distinct().take(MAX_ITEMS)
        }
    }

    fun isTrackable(context: Context, packageName: String): Boolean {
        if (packageName.isBlank()) return false
        if (packageName == context.packageName) return false
        if (packageName in PROTECTED_PACKAGES) return false
        return context.packageManager.getLaunchIntentForPackage(packageName) != null
    }

    fun record(context: Context, packageName: String) {
        val appCtx = context.applicationContext
        init(appCtx)
        if (!isTrackable(appCtx, packageName)) return
        val next = (listOf(packageName) + _packages.value.filterNot { it == packageName }).take(MAX_ITEMS)
        _packages.value = next
        persist(appCtx, next)
    }

    fun remove(context: Context, packageName: String) {
        val appCtx = context.applicationContext
        init(appCtx)
        val next = _packages.value.filterNot { it == packageName }
        _packages.value = next
        persist(appCtx, next)
    }

    fun removeAll(context: Context, toRemove: Set<String>) {
        val appCtx = context.applicationContext
        init(appCtx)
        val next = _packages.value.filterNot { it in toRemove }
        _packages.value = next
        persist(appCtx, next)
    }

    private fun persist(context: Context, list: List<String>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LIST, list.joinToString(","))
            .apply()
    }

    private fun loadFromUsageStats(context: Context): List<String> {
        if (!SystemUtils.hasUsageStatsPermission(context)) return emptyList()
        return runCatching {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val end = System.currentTimeMillis()
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, end - 24L * 3600L * 1000L, end)
                ?: return emptyList()
            stats
                .filter { it.lastTimeUsed > 0L && isTrackable(context, it.packageName) }
                .sortedByDescending { it.lastTimeUsed }
                .map { it.packageName }
                .distinct()
                .take(MAX_ITEMS)
        }.getOrDefault(emptyList())
    }
}
