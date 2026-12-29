package com.autolauncher

import android.app.ActivityManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import android.graphics.Rect
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.autolauncher.core.model.LauncherSettings
import com.autolauncher.core.theme.AutoLauncherTheme
import com.autolauncher.core.util.RecentAppsTracker
import com.autolauncher.maphost.AutoFreeformTaskController
import com.autolauncher.maphost.MapHostController
import com.autolauncher.media.MediaControllerHub
import com.autolauncher.shade.ShadeController
import com.autolauncher.shade.ShadeOverlayService
import com.autolauncher.telemetry.TelemetryConfig
import com.autolauncher.ui.AlwaysOnDockService
import com.autolauncher.ui.LauncherScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var mapHostController: MapHostController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = AndroidColor.TRANSPARENT
        window.navigationBarColor = AndroidColor.TRANSPARENT
        applyImmersiveSticky()

        val app = application as AutoLauncherApplication
        val freeformController = AutoFreeformTaskController()
        mapHostController = MapHostController(this, freeformController)
        freeformController.requestPermissionIfNeeded()

        setContent {
            val loadedSettings by app.settingsRepository.settings.collectAsState(initial = null)
            val settings = loadedSettings ?: LauncherSettings()
            val telemetry by app.telemetryData.collectAsState()
            LaunchedEffect(telemetry) {
                ShadeController.updateObdStatus(
                    connected = telemetry.status == com.autolauncher.telemetry.TelemetryStatus.CONNECTED,
                    voltageV = telemetry.voltageV,
                    coolantTempC = telemetry.coolantTempC,
                    rpm = telemetry.rpm,
                    speedKmh = telemetry.speedKmh,
                )
            }
            val media by MediaControllerHub.state.collectAsState()
            val shadeOpen by ShadeController.isOpen.collectAsState()
            val shadeOverlayActive by ShadeController.overlayActive.collectAsState()
            val scope = rememberCoroutineScope()
            var screenDimmedOff by remember { mutableStateOf(false) }
            var mapSlotBounds by remember { mutableStateOf<Rect?>(null) }

            AutoLauncherTheme(settings = settings) {
                if (screenDimmedOff) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                            .clickable {
                                setWindowBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
                                screenDimmedOff = false
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Нажмите, чтобы включить экран", color = Color(0xFF444A55))
                    }
                } else {
                    LauncherScreen(
                        settings = settings,
                        telemetry = telemetry,
                        media = media,
                        shadeOpen = shadeOpen && !shadeOverlayActive,
                        freeformEnabled = mapHostController.isFreeformEnabled(),
                        obdSupported = BuildConfig.OBD_ENABLED,
                        edition = BuildConfig.EDITION_NAME,
                        versionName = BuildConfig.VERSION_NAME,
                        defaultGistToken = BuildConfig.GIST_TOKEN,
                        mapSlotBounds = mapSlotBounds,
                        onMapSlotBoundsChanged = { nextBounds ->
                            mapSlotBounds = nextBounds
                            if (nextBounds != null && !nextBounds.isEmpty) {
                                mapHostController.resizeActiveIfSupported(nextBounds)
                            }
                        },
                        onUpdateSettings = { transform ->
                            scope.launch { app.settingsRepository.update(transform) }
                        },
                        onLaunchMap = { pkg, bounds ->
                            val target = pkg.ifBlank { settings.defaultNavPackage }
                            if (target.isNotBlank()) {
                                mapHostController.launchInBounds(target, bounds)
                            }
                        },
                        onMediaPrev = { MediaControllerHub.previous() },
                        onMediaPlayPause = { MediaControllerHub.playPause() },
                        onMediaNext = { MediaControllerHub.next() },
                        onMediaSeek = { pos -> MediaControllerHub.seekTo(pos) },
                        onSelectMediaSession = { pkg -> MediaControllerHub.selectSession(pkg) },
                        onReconnectObd = {
                            scope.launch {
                                app.recreateTelemetryIfNeeded(
                                    enabled = settings.obdEnabled,
                                    emulated = settings.obdEmulationEnabled,
                                    useBtFallback = settings.obdUseBtFallback,
                                    config = TelemetryConfig(
                                        baudRate = settings.obdBaudRate,
                                        pollIntervalMs = settings.obdPollIntervalMs,
                                        useBtFallback = settings.obdUseBtFallback,
                                        btMacAddress = settings.obdBtMacAddress,
                                    ),
                                )
                            }
                        },
                        onOpenShade = { ShadeController.open() },
                        onCloseShade = { ShadeController.close() },
                        onScreenOff = {
                            setWindowBrightness(0.01f)
                            screenDimmedOff = true
                        },
                        onBringToFront = {
                            runCatching {
                                val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                                am?.moveTaskToFront(taskId, ActivityManager.MOVE_TASK_NO_USER_ACTION)
                                @Suppress("DEPRECATION")
                                overridePendingTransition(0, 0)
                            }
                        },
                        onHideMap = {
                            mapHostController.hideActiveMap()
                        },
                    )
                }
            }

            LaunchedEffect(Unit) {
                ShadeController.screenOffRequests.collect {
                    setWindowBrightness(0.01f)
                    screenDimmedOff = true
                }
            }
            LaunchedEffect(loadedSettings?.shadeOverlayEnabled, loadedSettings?.cameraPackages) {
                val s = loadedSettings ?: return@LaunchedEffect
                RecentAppsTracker.init(this@MainActivity)
                if (s.shadeOverlayEnabled) {
                    ShadeOverlayService.start(this@MainActivity, s.cameraPackages)
                } else {
                    ShadeOverlayService.stop(this@MainActivity)
                }
                AlwaysOnDockService.start(this@MainActivity, s.cameraPackages)
            }
            LaunchedEffect(
                loadedSettings?.obdEnabled,
                loadedSettings?.obdEmulationEnabled,
                loadedSettings?.obdUseBtFallback,
                loadedSettings?.obdBaudRate,
                loadedSettings?.obdPollIntervalMs,
                loadedSettings?.obdBtMacAddress,
            ) {
                val s = loadedSettings ?: return@LaunchedEffect
                app.recreateTelemetryIfNeeded(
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
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveSticky()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveSticky()
    }

    private fun applyImmersiveSticky() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    private fun setWindowBrightness(value: Float) {
        val params = window.attributes
        params.screenBrightness = value
        window.attributes = params
    }
}
