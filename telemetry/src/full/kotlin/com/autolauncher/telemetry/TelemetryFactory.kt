package com.autolauncher.telemetry

import android.content.Context

object TelemetryFactory {
    fun create(context: Context, useBtFallback: Boolean = false): TelemetryProvider =
        if (useBtFallback) BtElm327Provider(context) else UsbElm327Provider(context)
}
