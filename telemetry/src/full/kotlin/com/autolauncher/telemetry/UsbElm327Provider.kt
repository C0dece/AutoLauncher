package com.autolauncher.telemetry

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import androidx.core.content.ContextCompat
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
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

class UsbElm327Provider(
    private val context: Context,
) : TelemetryProvider {

    private companion object {
        const val TAG = "UsbELM327"
        const val ACTION_USB_PERMISSION = "com.autolauncher.USB_PERMISSION"
        const val WRITE_TIMEOUT_MS = 1000
        const val READ_TIMEOUT_MS = 1000
        const val RECONNECT_DELAY_MS = 3000L
    }

    private val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _data = MutableStateFlow(TelemetryData(status = TelemetryStatus.DISCONNECTED, source = "USB"))
    override val data: StateFlow<TelemetryData> = _data.asStateFlow()
    override val isSupported: Boolean = true

    private var activeConfig = TelemetryConfig()
    private var pollJob: Job? = null
    private var activePort: UsbSerialPort? = null
    private var receiverRegistered = false

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                ACTION_USB_PERMISSION -> {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    AppLog.i(TAG, "USB permission result: granted=$granted")
                    if (granted) {
                        restartPollingLoop()
                    } else {
                        _data.value = _data.value.copy(
                            status = TelemetryStatus.WAITING_PERMISSION,
                            errorMessage = "Нет доступа к USB-адаптеру ELM327",
                        )
                    }
                }

                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    AppLog.i(TAG, "USB device attached — reconnecting ELM327")
                    restartPollingLoop()
                }

                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    AppLog.w(TAG, "USB device detached")
                    closePort()
                    _data.value = _data.value.copy(
                        status = TelemetryStatus.DISCONNECTED,
                        errorMessage = "USB-адаптер отключён",
                    )
                }
            }
        }
    }

    override fun start(config: TelemetryConfig) {
        activeConfig = config
        registerReceiverIfNeeded()
        restartPollingLoop()
    }

    override fun stop() {
        pollJob?.cancel()
        pollJob = null
        closePort()
        unregisterReceiverIfNeeded()
        _data.value = TelemetryData(status = TelemetryStatus.DISCONNECTED, source = "USB")
    }

    override fun reconnect(config: TelemetryConfig) {
        activeConfig = config
        AppLog.i(TAG, "Manual reconnect (baud=${config.baudRate}, poll=${config.pollIntervalMs}ms)")
        restartPollingLoop()
    }

    override fun onAccOn(config: TelemetryConfig) {
        activeConfig = config
        AppLog.i(TAG, "ACC ON detected — reconnecting USB ELM327")
        restartPollingLoop()
    }

    private fun registerReceiverIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(context, usbReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true
    }

    private fun unregisterReceiverIfNeeded() {
        if (!receiverRegistered) return
        runCatching { context.unregisterReceiver(usbReceiver) }
        receiverRegistered = false
    }

    private fun restartPollingLoop() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                try {
                    val driver = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager).firstOrNull()
                    if (driver == null) {
                        _data.value = _data.value.copy(
                            status = TelemetryStatus.DISCONNECTED,
                            source = "USB",
                            errorMessage = "Адаптер USB ELM327 не найден",
                        )
                        delay(RECONNECT_DELAY_MS)
                        continue
                    }

                    val device = driver.device
                    if (!usbManager.hasPermission(device)) {
                        requestPermission(device)
                        _data.value = _data.value.copy(
                            status = TelemetryStatus.WAITING_PERMISSION,
                            source = "USB",
                            errorMessage = "Подтвердите доступ к USB-адаптеру",
                        )
                        delay(RECONNECT_DELAY_MS)
                        continue
                    }

                    _data.value = _data.value.copy(
                        status = TelemetryStatus.CONNECTING,
                        source = "USB",
                        errorMessage = null,
                    )

                    val connection = usbManager.openDevice(device)
                    if (connection == null) {
                        _data.value = _data.value.copy(
                            status = TelemetryStatus.ERROR,
                            errorMessage = "Не удалось открыть USB-порт",
                        )
                        delay(RECONNECT_DELAY_MS)
                        continue
                    }

                    val port = driver.ports.firstOrNull() ?: throw IOException("Устройство без serial-порта")
                    port.open(connection)
                    port.setParameters(
                        activeConfig.baudRate,
                        8,
                        UsbSerialPort.STOPBITS_1,
                        UsbSerialPort.PARITY_NONE,
                    )
                    port.dtr = true
                    port.rts = true
                    activePort = port

                    _data.value = _data.value.copy(
                        status = TelemetryStatus.INITIALIZING,
                        source = "USB (${activeConfig.baudRate})",
                        errorMessage = null,
                    )

                    initElm327(port)

                    _data.value = _data.value.copy(
                        status = TelemetryStatus.CONNECTED,
                        source = "USB (${activeConfig.baudRate})",
                        errorMessage = null,
                    )
                    AppLog.i(TAG, "ELM327 initialized successfully at ${activeConfig.baudRate} baud")

                    while (isActive) {
                        pollOnce(port)
                        delay(activeConfig.pollIntervalMs.coerceIn(500, 1000).toLong())
                    }
                } catch (e: IOException) {
                    AppLog.w(TAG, "USB I/O error: ${e.message}")
                    closePort()
                    _data.value = _data.value.copy(
                        status = TelemetryStatus.ERROR,
                        errorMessage = e.message ?: "Ошибка USB",
                    )
                    delay(RECONNECT_DELAY_MS)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    AppLog.e(TAG, "Unexpected OBD2 error", e)
                    closePort()
                    _data.value = _data.value.copy(
                        status = TelemetryStatus.ERROR,
                        errorMessage = e.message ?: "Сбой OBD2",
                    )
                    delay(RECONNECT_DELAY_MS)
                }
            }
        }
    }

    private fun requestPermission(device: UsbDevice) {
        val intent = Intent(ACTION_USB_PERMISSION).setPackage(context.packageName)
        val pending = PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        usbManager.requestPermission(device, pending)
    }

    private fun initElm327(port: UsbSerialPort) {
        for (cmd in Elm327Parser.INIT_COMMANDS) {
            val response = sendCommand(port, cmd, extraDelayMs = if (cmd == "ATZ") 700L else 120L)
            AppLog.i(TAG, "Init $cmd -> ${Elm327Parser.cleanResponse(response)}")
        }
    }

    private fun pollOnce(port: UsbSerialPort) {
        val rpm = Elm327Parser.parseRpm(sendCommand(port, "010C"))
        val coolant = Elm327Parser.parseCoolantTempC(sendCommand(port, "0105"))
        val speed = Elm327Parser.parseSpeedKmh(sendCommand(port, "010D"))
        val voltage = Elm327Parser.parseVoltageV(sendCommand(port, "ATRV"))
        val maf = Elm327Parser.parseMafGps(sendCommand(port, "0110"))
        val throttle = Elm327Parser.parseThrottlePercent(sendCommand(port, "0111"))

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
            errorMessage = null,
        )
    }

    private fun sendCommand(port: UsbSerialPort, command: String, extraDelayMs: Long = 0L): String {
        val bytes = "$command\r".toByteArray(Charsets.US_ASCII)
        port.write(bytes, WRITE_TIMEOUT_MS)
        if (extraDelayMs > 0L) {
            Thread.sleep(extraDelayMs)
        }
        val readBuffer = ByteArray(256)
        val result = StringBuilder()
        val deadline = System.currentTimeMillis() + READ_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            val len = port.read(readBuffer, 200)
            if (len > 0) {
                val chunk = String(readBuffer, 0, len, Charsets.US_ASCII)
                result.append(chunk)
                if (chunk.contains('>')) break
            }
        }
        return result.toString()
    }

    private fun closePort() {
        val port = activePort
        activePort = null
        if (port != null) {
            runCatching { port.close() }
        }
    }
}
