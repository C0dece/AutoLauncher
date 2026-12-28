package com.autolauncher.telemetry

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Заглушка для сборки flavor lite (без OBD2 и без usb-serial зависимостей).
 */
class NoOpProvider : TelemetryProvider {
    private val _data = MutableStateFlow(
        TelemetryData(status = TelemetryStatus.DISABLED, source = "Lite")
    )
    override val data: StateFlow<TelemetryData> = _data.asStateFlow()
    override val isSupported: Boolean = false

    override fun start(config: TelemetryConfig) = Unit
    override fun stop() = Unit
    override fun reconnect(config: TelemetryConfig) = Unit
    override fun onAccOn(config: TelemetryConfig) = Unit
}
