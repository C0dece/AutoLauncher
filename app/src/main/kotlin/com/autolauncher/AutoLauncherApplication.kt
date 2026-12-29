package com.autolauncher

import android.app.Application
import android.content.Context
import com.autolauncher.core.log.AppLog
import com.autolauncher.core.settings.SettingsRepository
import com.autolauncher.core.util.RootSystemBootstrap
import com.autolauncher.core.util.SystemUtils
import com.autolauncher.telemetry.MockElm327Provider
import com.autolauncher.telemetry.TelemetryConfig
import com.autolauncher.telemetry.TelemetryData
import com.autolauncher.telemetry.TelemetryFactory
import com.autolauncher.telemetry.TelemetryProvider
import com.autolauncher.telemetry.TelemetryStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AutoLauncherApplication : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set

    @Volatile
    lateinit var telemetryProvider: TelemetryProvider
        private set

    private val _telemetryData = MutableStateFlow(TelemetryData(status = TelemetryStatus.DISCONNECTED))
    val telemetryData: StateFlow<TelemetryData> = _telemetryData.asStateFlow()

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var forwardJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        installCrashWatchdog()
        settingsRepository = SettingsRepository(this)
        telemetryProvider = TelemetryFactory.create(this, useBtFallback = false)
        AppLog.i("App", "AutoLauncher started (edition=${BuildConfig.EDITION_NAME}, obd=${BuildConfig.OBD_ENABLED})")

        appScope.launch {
            runCatching { RootSystemBootstrap.ensureInstalled(this@AutoLauncherApplication, force = false) }
            val s = settingsRepository.settings.first()
            recreateTelemetryIfNeeded(
                enabled = s.obdEnabled,
                emulated = s.obdEmulationEnabled,
                useBtFallback = s.obdUseBtFallback,
                config = TelemetryConfig(
                    baudRate = s.obdBaudRate,
                    pollIntervalMs = s.obdPollIntervalMs,
                    useBtFallback = s.obdUseBtFallback,
                    btMacAddress = s.obdBtMacAddress,
                ),
            )
        }
    }

    fun recreateTelemetryIfNeeded(
        enabled: Boolean,
        emulated: Boolean,
        useBtFallback: Boolean,
        config: TelemetryConfig,
    ) {
        forwardJob?.cancel()
        telemetryProvider.stop()

        if (!enabled) {
            AppLog.i("App", "OBD2 module disabled by user")
            _telemetryData.value = TelemetryData(status = TelemetryStatus.DISCONNECTED, source = "Выкл.")
            return
        }

        telemetryProvider = if (emulated) {
            AppLog.i("App", "OBD2 switched to EMULATION mode (HR15DE demo)")
            MockElm327Provider()
        } else {
            TelemetryFactory.create(this, useBtFallback = useBtFallback)
        }

        forwardJob = appScope.launch {
            telemetryProvider.data.collect { _telemetryData.value = it }
        }
        telemetryProvider.start(config)
    }

    /**
     * Страховка от crash-loop: если лаунчер упал 2 раза за 30 секунд —
     * пишем лог и автоматически запускаем родной лаунчер (Teyes / системный HOME).
     */
    private fun installCrashWatchdog() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                AppLog.e("Watchdog", "Uncaught exception on ${thread.name}", throwable)
                val prefs = getSharedPreferences("autolauncher_watchdog", Context.MODE_PRIVATE)
                val now = System.currentTimeMillis()
                val lastCrash = prefs.getLong("last_crash_ms", 0L)
                val isCrashLoop = (now - lastCrash) in 1L..30_000L
                prefs.edit().putLong("last_crash_ms", now).apply()
                if (isCrashLoop) {
                    AppLog.e("Watchdog", "Crash loop detected -> launching fallback home launcher")
                    SystemUtils.launchFallbackHome(this)
                }
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }
}
