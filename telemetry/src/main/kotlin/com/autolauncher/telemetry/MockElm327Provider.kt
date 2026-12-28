package com.autolauncher.telemetry

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sin

/**
 * Режим эмуляции OBD2 (Nissan AutoLauncher C11 HR15DE 1.5L) для тестирования приборки
 * и компактных плиток на ПК или без подключённого ELM327.
 */
class MockElm327Provider : TelemetryProvider {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _data = MutableStateFlow(TelemetryData(status = TelemetryStatus.DISCONNECTED, source = "Эмуляция"))
    override val data: StateFlow<TelemetryData> = _data.asStateFlow()
    override val isSupported: Boolean = true

    private var job: Job? = null

    override fun start(config: TelemetryConfig) {
        job?.cancel()
        job = scope.launch {
            var tick = 0
            while (isActive) {
                val phase = tick * 0.14
                val wave = (sin(phase) + 1.0) * 0.5 // 0..1
                val rpm = (780 + wave * 3400).toInt()
                val speed = (wave * 78).toInt()
                val coolant = (68 + (tick.coerceAtMost(40) * 0.55) + sin(phase * 0.3) * 1.5).toInt().coerceIn(60, 94)
                val voltage = (14.1f + (sin(phase * 0.7) * 0.18).toFloat())
                val throttle = (6f + (wave * 42f).toFloat())
                val maf = (2.4f + (wave * 18.5f).toFloat())
                val fuel = Elm327Parser.estimateFuelRateLph(maf)

                _data.value = TelemetryData(
                    status = TelemetryStatus.CONNECTED,
                    source = "Эмуляция OBD2",
                    rpm = rpm,
                    speedKmh = speed,
                    coolantTempC = coolant,
                    voltageV = voltage,
                    throttlePercent = throttle,
                    mafGps = maf,
                    fuelRateLph = fuel,
                    lastUpdatedMs = System.currentTimeMillis(),
                )
                tick++
                delay(config.pollIntervalMs.coerceIn(500, 1000).toLong())
            }
        }
    }

    override fun stop() {
        job?.cancel()
        job = null
        _data.value = TelemetryData(status = TelemetryStatus.DISCONNECTED, source = "Эмуляция")
    }

    override fun reconnect(config: TelemetryConfig) = start(config)
    override fun onAccOn(config: TelemetryConfig) = start(config)
}
