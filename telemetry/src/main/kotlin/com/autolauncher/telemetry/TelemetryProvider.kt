package com.autolauncher.telemetry

import kotlinx.coroutines.flow.StateFlow

enum class TelemetryStatus(val label: String) {
    DISABLED("Отключено (Lite)"),
    DISCONNECTED("Не подключено"),
    WAITING_PERMISSION("Ожидание USB"),
    CONNECTING("Подключение..."),
    INITIALIZING("Инициализация ELM327..."),
    CONNECTED("Подключено"),
    ERROR("Ошибка"),
}

data class TelemetryConfig(
    val baudRate: Int = 38400,
    val pollIntervalMs: Int = 700,
    val useBtFallback: Boolean = false,
    val btMacAddress: String = "",
)

data class TelemetryData(
    val status: TelemetryStatus = TelemetryStatus.DISCONNECTED,
    val source: String = "USB",
    val rpm: Int? = null,
    val speedKmh: Int? = null,
    val coolantTempC: Int? = null,
    val voltageV: Float? = null,
    val throttlePercent: Float? = null,
    val mafGps: Float? = null,
    val fuelRateLph: Float? = null,
    val errorMessage: String? = null,
    val lastUpdatedMs: Long = 0L,
)

interface TelemetryProvider {
    val data: StateFlow<TelemetryData>
    val isSupported: Boolean

    fun start(config: TelemetryConfig)
    fun stop()
    fun reconnect(config: TelemetryConfig)
    fun onAccOn(config: TelemetryConfig)
}
