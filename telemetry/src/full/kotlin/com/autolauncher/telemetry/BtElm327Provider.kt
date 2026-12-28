package com.autolauncher.telemetry

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import com.autolauncher.core.log.AppLog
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
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Резервный Bluetooth SPP-провайдер для беспроводного ELM327.
 */
class BtElm327Provider(
    private val context: Context,
) : TelemetryProvider {

    private companion object {
        const val TAG = "BtELM327"
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        const val RECONNECT_DELAY_MS = 4000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _data = MutableStateFlow(TelemetryData(status = TelemetryStatus.DISCONNECTED, source = "BT"))
    override val data: StateFlow<TelemetryData> = _data.asStateFlow()
    override val isSupported: Boolean = true

    private var activeConfig = TelemetryConfig()
    private var pollJob: Job? = null
    private var socket: BluetoothSocket? = null

    override fun start(config: TelemetryConfig) {
        activeConfig = config
        restartLoop()
    }

    override fun stop() {
        pollJob?.cancel()
        pollJob = null
        closeSocket()
        _data.value = TelemetryData(status = TelemetryStatus.DISCONNECTED, source = "BT")
    }

    override fun reconnect(config: TelemetryConfig) {
        activeConfig = config
        restartLoop()
    }

    override fun onAccOn(config: TelemetryConfig) {
        activeConfig = config
        restartLoop()
    }

    @SuppressLint("MissingPermission")
    private fun restartLoop() {
        pollJob?.cancel()
        pollJob = scope.launch {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter: BluetoothAdapter? = manager?.adapter
            while (isActive) {
                try {
                    val mac = activeConfig.btMacAddress.trim()
                    if (adapter == null || !adapter.isEnabled || mac.isBlank()) {
                        _data.value = _data.value.copy(
                            status = TelemetryStatus.DISCONNECTED,
                            source = "BT",
                            errorMessage = if (mac.isBlank()) "Не задан MAC-адрес BT ELM327" else "Bluetooth выключен",
                        )
                        delay(RECONNECT_DELAY_MS)
                        continue
                    }

                    _data.value = _data.value.copy(status = TelemetryStatus.CONNECTING, source = "BT", errorMessage = null)
                    val device = adapter.getRemoteDevice(mac)
                    val btSocket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                    adapter.cancelDiscovery()
                    btSocket.connect()
                    socket = btSocket

                    val input = btSocket.inputStream
                    val output = btSocket.outputStream

                    _data.value = _data.value.copy(status = TelemetryStatus.INITIALIZING, source = "BT")
                    for (cmd in Elm327Parser.INIT_COMMANDS) {
                        sendCommand(output, input, cmd, if (cmd == "ATZ") 700L else 120L)
                    }
                    _data.value = _data.value.copy(status = TelemetryStatus.CONNECTED, source = "BT", errorMessage = null)
                    AppLog.i(TAG, "BT ELM327 connected: $mac")

                    while (isActive) {
                        val rpm = Elm327Parser.parseRpm(sendCommand(output, input, "010C"))
                        val coolant = Elm327Parser.parseCoolantTempC(sendCommand(output, input, "0105"))
                        val speed = Elm327Parser.parseSpeedKmh(sendCommand(output, input, "010D"))
                        val voltage = Elm327Parser.parseVoltageV(sendCommand(output, input, "ATRV"))
                        val maf = Elm327Parser.parseMafGps(sendCommand(output, input, "0110"))
                        val throttle = Elm327Parser.parseThrottlePercent(sendCommand(output, input, "0111"))

                        _data.value = _data.value.copy(
                            status = TelemetryStatus.CONNECTED,
                            rpm = rpm ?: _data.value.rpm,
                            coolantTempC = coolant ?: _data.value.coolantTempC,
                            speedKmh = speed ?: _data.value.speedKmh,
                            voltageV = voltage ?: _data.value.voltageV,
                            mafGps = maf ?: _data.value.mafGps,
                            throttlePercent = throttle ?: _data.value.throttlePercent,
                            fuelRateLph = Elm327Parser.estimateFuelRateLph(maf) ?: _data.value.fuelRateLph,
                            lastUpdatedMs = System.currentTimeMillis(),
                        )
                        delay(activeConfig.pollIntervalMs.coerceIn(500, 1000).toLong())
                    }
                } catch (e: IOException) {
                    AppLog.w(TAG, "BT I/O error: ${e.message}")
                    closeSocket()
                    _data.value = _data.value.copy(status = TelemetryStatus.ERROR, errorMessage = e.message)
                    delay(RECONNECT_DELAY_MS)
                } catch (e: Exception) {
                    AppLog.e(TAG, "BT ELM327 error", e)
                    closeSocket()
                    _data.value = _data.value.copy(status = TelemetryStatus.ERROR, errorMessage = e.message)
                    delay(RECONNECT_DELAY_MS)
                }
            }
        }
    }

    private fun sendCommand(output: OutputStream, input: InputStream, command: String, extraDelayMs: Long = 0L): String {
        output.write("$command\r".toByteArray(Charsets.US_ASCII))
        output.flush()
        if (extraDelayMs > 0L) Thread.sleep(extraDelayMs)

        val buf = ByteArray(256)
        val sb = StringBuilder()
        val deadline = System.currentTimeMillis() + 1000L
        while (System.currentTimeMillis() < deadline) {
            if (input.available() > 0) {
                val len = input.read(buf)
                if (len > 0) {
                    val chunk = String(buf, 0, len, Charsets.US_ASCII)
                    sb.append(chunk)
                    if (chunk.contains('>')) break
                }
            } else {
                Thread.sleep(20)
            }
        }
        return sb.toString()
    }

    private fun closeSocket() {
        val s = socket
        socket = null
        if (s != null) runCatching { s.close() }
    }
}
