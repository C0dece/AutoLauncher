package com.autolauncher.telemetry

import android.content.Context

object TelemetryFactory {
    @Suppress("UNUSED_PARAMETER")
    fun create(context: Context, useBtFallback: Boolean = false): TelemetryProvider = NoOpProvider()
}
