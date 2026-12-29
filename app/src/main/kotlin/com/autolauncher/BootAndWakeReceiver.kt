package com.autolauncher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.autolauncher.core.log.AppLog
import com.autolauncher.core.util.RootSystemBootstrap
import com.autolauncher.shade.ShadeOverlayService
import com.autolauncher.telemetry.TelemetryConfig
import com.autolauncher.ui.AlwaysOnDockService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootAndWakeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        AppLog.i("BootWake", "Received action=$action")
        val app = context.applicationContext as? AutoLauncherApplication ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                RootSystemBootstrap.applyQuickRuntimeProtection(context)
                val s = app.settingsRepository.settings.first()
                // Всегда поднимаем наш док и шторку (после reboot, ACC_ON и обновления APK),
                // чтобы не оставалась голая стандартная панель Google.
                AlwaysOnDockService.start(context, s.cameraPackages)
                if (s.shadeOverlayEnabled) {
                    ShadeOverlayService.start(context, s.cameraPackages)
                }
                if (s.obdEnabled && (action == "com.syu.ms.action.ACC_ON" || action == "com.fyt.acc.on" || action == Intent.ACTION_BOOT_COMPLETED)) {
                    app.telemetryProvider.onAccOn(
                        TelemetryConfig(
                            baudRate = s.obdBaudRate,
                            pollIntervalMs = s.obdPollIntervalMs,
                            useBtFallback = s.obdUseBtFallback,
                            btMacAddress = s.obdBtMacAddress,
                        )
                    )
                }
            } finally {
                pending.finish()
            }
        }
    }
}
