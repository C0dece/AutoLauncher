package com.autolauncher.shade

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.SignalCellular4Bar
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Wifi
import android.os.BatteryManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.autolauncher.media.NotificationHub
import com.autolauncher.core.weather.WeatherProvider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.bluetooth.BluetoothManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.provider.Settings
import com.autolauncher.core.model.StatusBarItem
import com.autolauncher.core.util.RecentAppsTracker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.autolauncher.core.log.AppLog
import com.autolauncher.core.model.LauncherSettings
import com.autolauncher.core.model.ThemeTone
import com.autolauncher.core.settings.SettingsRepository
import com.autolauncher.core.theme.AutoLauncherTheme
import com.autolauncher.core.util.SystemUtils
import com.autolauncher.media.MediaControllerHub
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object ShadeController {
    private val _isOpen = MutableStateFlow(false)
    val isOpen: StateFlow<Boolean> = _isOpen.asStateFlow()

    private val _volumePopupOpen = MutableStateFlow(false)
    val volumePopupOpen: StateFlow<Boolean> = _volumePopupOpen.asStateFlow()

    data class ObdStatusSnapshot(
        val connected: Boolean = false,
        val voltageV: Float? = null,
        val coolantTempC: Int? = null,
        val rpm: Int? = null,
        val speedKmh: Int? = null,
    )

    private val _obdStatus = MutableStateFlow(ObdStatusSnapshot())
    val obdStatus: StateFlow<ObdStatusSnapshot> = _obdStatus.asStateFlow()

    fun updateObdStatus(
        connected: Boolean,
        voltageV: Float?,
        coolantTempC: Int?,
        rpm: Int? = null,
        speedKmh: Int? = null,
    ) {
        _obdStatus.value = ObdStatusSnapshot(connected, voltageV, coolantTempC, rpm, speedKmh)
    }

    private val _volumeLevel = MutableStateFlow(0)
    val volumeLevel: StateFlow<Int> = _volumeLevel.asStateFlow()

    fun setVolumeLevel(level: Int) {
        _volumeLevel.value = level.coerceAtLeast(0)
    }

    fun refreshVolume(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        _volumeLevel.value = am.getStreamVolume(AudioManager.STREAM_MUSIC)
    }

    private val _overlayActive = MutableStateFlow(false)
    val overlayActive: StateFlow<Boolean> = _overlayActive.asStateFlow()

    private val _launcherForeground = MutableStateFlow(false)
    val launcherForeground: StateFlow<Boolean> = _launcherForeground.asStateFlow()

    private val _openRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val openRequests: SharedFlow<Unit> = _openRequests.asSharedFlow()

    private val _screenOffRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val screenOffRequests: SharedFlow<Unit> = _screenOffRequests.asSharedFlow()

    private val _openSettingsTabRequests = MutableSharedFlow<Int>(extraBufferCapacity = 2)
    val openSettingsTabRequests: SharedFlow<Int> = _openSettingsTabRequests.asSharedFlow()

    fun setOverlayActive(active: Boolean) {
        _overlayActive.value = active
    }

    fun setLauncherForeground(isForeground: Boolean) {
        _launcherForeground.value = isForeground
    }

    fun open() {
        _volumePopupOpen.value = false
        _isOpen.value = true
        _openRequests.tryEmit(Unit)
    }

    fun close() {
        _isOpen.value = false
    }

    fun showVolumePopup() {
        if (_isOpen.value) return
        _volumePopupOpen.value = true
    }

    fun toggleVolumePopup() {
        if (_isOpen.value) return
        _volumePopupOpen.value = !_volumePopupOpen.value
    }

    fun hideVolumePopup() {
        _volumePopupOpen.value = false
    }

    fun toggle() {
        if (_isOpen.value) close() else open()
    }

    fun requestScreenOff() {
        _screenOffRequests.tryEmit(Unit)
    }

    fun requestOpenSettingsTab(tabIndex: Int) {
        _openSettingsTabRequests.tryEmit(tabIndex)
    }
}

private class OverlayLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val viewModelStore = ViewModelStore()

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    fun onCreate() {
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        viewModelStore.clear()
    }
}

/**
 * Полоса-триггер сверху и сама панель быстрой шторки поверх всех окон (SYSTEM_ALERT_WINDOW),
 * включая Freeform-окна навигаторов. Автоматически скрывается, если в фокусе камера заднего вида.
 */
class ShadeOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var settingsRepository: SettingsRepository? = null
    private var triggerView: View? = null
    private var triggerLifecycleOwner: OverlayLifecycleOwner? = null
    private var shadeHostView: FrameLayout? = null
    private var shadeLifecycleOwner: OverlayLifecycleOwner? = null
    private var volumeHostView: FrameLayout? = null
    private var volumeLifecycleOwner: OverlayLifecycleOwner? = null
    private var monitorJob: Job? = null
    private var stateJob: Job? = null
    private var volumeStateJob: Job? = null
    private var cameraPackages: Set<String> = LauncherSettings.DEFAULT_CAMERA_PACKAGES
    private var startY = 0f
    private var volumeReceiver: BroadcastReceiver? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        settingsRepository = SettingsRepository(applicationContext)
        ShadeController.refreshVolume(applicationContext)
        registerVolumeReceiver()
        startForegroundCompat()
        blockSystemShade(true)
        attachTriggerOverlay()
        observeShadeState()
        startCameraGuardLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val extras = intent?.getStringArrayListExtra(EXTRA_CAMERA_PACKAGES)
        if (!extras.isNullOrEmpty()) {
            cameraPackages = extras.toSet()
        }
        if (triggerView == null) {
            attachTriggerOverlay()
        }
        blockSystemShade(true)
        return START_STICKY
    }

    override fun onDestroy() {
        stateJob?.cancel()
        volumeStateJob?.cancel()
        monitorJob?.cancel()
        volumeReceiver?.let { runCatching { unregisterReceiver(it) } }
        volumeReceiver = null
        blockSystemShade(false)
        detachVolumePopup()
        detachShadePanel()
        detachTriggerOverlay()
        ShadeController.setOverlayActive(false)
        super.onDestroy()
    }

    private fun registerVolumeReceiver() {
        if (volumeReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == "android.media.VOLUME_CHANGED_ACTION") {
                    ShadeController.refreshVolume(context)
                }
            }
        }
        runCatching {
            registerReceiver(receiver, IntentFilter("android.media.VOLUME_CHANGED_ACTION"))
            volumeReceiver = receiver
        }
    }

    /**
     * Полностью скрывает системный StatusBar, пока открыт AutoLauncher
     * (`immersive.status=com.autolauncher`), и блокирует раскрытие системной шторки
     * (`disable-for-setup true` + `collapse`), не ломая mStable в сторонних приложениях.
     */
    private fun blockSystemShade(block: Boolean) {
        val policyValue = if (block) "immersive.status=$packageName" else null
        SystemUtils.setPolicyControl(this, policyValue)
        Thread {
            val policyCmd = if (block) {
                "settings put global policy_control immersive.status=$packageName"
            } else {
                "settings delete global policy_control"
            }
            val disableCmd = "cmd statusbar disable-for-setup ${if (block) "true" else "false"}"
            runCatching {
                Runtime.getRuntime().exec(arrayOf("su", "-c", "$policyCmd && $disableCmd")).waitFor()
            }
            if (block) {
                runCatching { Runtime.getRuntime().exec(arrayOf("su", "-c", "cmd statusbar collapse")).waitFor() }
            }
        }.start()
    }

    private fun collapseSystemShade() {
        scope.launch(Dispatchers.IO) {
            runCatching { Runtime.getRuntime().exec(arrayOf("su", "-c", "cmd statusbar collapse")).waitFor() }
        }
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun startForegroundCompat() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "AutoLauncher Shade Trigger",
            NotificationManager.IMPORTANCE_LOW,
        )
        nm.createNotificationChannel(channel)
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("AutoLauncher")
            .setContentText("Полоса вызова шторки активна")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .build()
        startForeground(NOTIFICATION_ID, notification)
    }

    private fun attachTriggerOverlay() {
        if (triggerView != null || !SystemUtils.canDrawOverlays(this)) {
            ShadeController.setOverlayActive(triggerView != null && SystemUtils.canDrawOverlays(this))
            return
        }
        val wm = windowManager ?: return
        val repo = settingsRepository ?: return
        val owner = OverlayLifecycleOwner().apply { onCreate() }
        val host = FrameLayout(this)
        host.setViewTreeLifecycleOwner(owner)
        host.setViewTreeViewModelStoreOwner(owner)
        host.setViewTreeSavedStateRegistryOwner(owner)

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val settings by repo.settings.collectAsState(initial = LauncherSettings())
                val isLauncherFg by ShadeController.launcherForeground.collectAsState()
                AutoLauncherTheme(settings = settings) {
                    PersistentStatusBar(
                        statusBarLeftOrder = settings.statusBarLeftOrder,
                        statusBarRightOrder = settings.statusBarRightOrder,
                        statusBarItems = settings.statusBarItems,
                        devSimulatePhoneBattery = settings.devSimulatePhoneBattery,
                        accent = ComposeColor(settings.accentColorHex),
                        transparent = settings.statusBarTransparentOnHome && isLauncherFg,
                        onOpenShade = {
                            collapseSystemShade()
                            ShadeController.open()
                        },
                    )
                }
            }
        }
        host.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val heightPx = (STATUS_BAR_HEIGHT_DP * resources.displayMetrics.density).toInt().coerceAtLeast(32)
        val dockWidthPx = (58 * resources.displayMetrics.density).toInt().coerceAtLeast(56)
        val realSize = android.graphics.Point()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealSize(realSize)
        val barWidthPx = (realSize.x - dockWidthPx).coerceAtLeast(320)
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL

        fun makeParams(windowType: Int) = WindowManager.LayoutParams(
            barWidthPx,
            heightPx,
            windowType,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
            windowAnimations = 0
        }

        val attached = runCatching {
            wm.addView(host, makeParams(TYPE_NAVIGATION_BAR_PANEL))
            AppLog.i(TAG, "Persistent status bar attached as TYPE_NAVIGATION_BAR_PANEL (${barWidthPx}x${heightPx}px)")
        }.onFailure {
            runCatching { wm.removeViewImmediate(host) }
            AppLog.w(TAG, "Status bar TYPE_NAVIGATION_BAR_PANEL failed (${it.message}), falling back to TYPE_APPLICATION_OVERLAY")
        }.isSuccess || runCatching {
            wm.addView(host, makeParams(overlayWindowType()))
            AppLog.i(TAG, "Persistent status bar attached as TYPE_APPLICATION_OVERLAY (${barWidthPx}x${heightPx}px)")
        }.onFailure {
            runCatching { wm.removeViewImmediate(host) }
            AppLog.e(TAG, "Failed to attach persistent status bar", it)
        }.isSuccess

        if (attached) {
            triggerView = host
            triggerLifecycleOwner = owner
            ShadeController.setOverlayActive(true)
        } else {
            owner.onDestroy()
            ShadeController.setOverlayActive(false)
        }
    }

    private fun detachTriggerOverlay() {
        val v = triggerView
        val owner = triggerLifecycleOwner
        triggerView = null
        triggerLifecycleOwner = null
        if (v != null) {
            runCatching { windowManager?.removeView(v) }
        }
        owner?.onDestroy()
    }

    private fun observeShadeState() {
        stateJob?.cancel()
        stateJob = scope.launch {
            ShadeController.isOpen.collect { open ->
                if (open && SystemUtils.canDrawOverlays(this@ShadeOverlayService)) {
                    ShadeController.hideVolumePopup()
                    blockSystemShade(true)
                    attachShadePanel()
                    triggerView?.visibility = View.GONE
                } else {
                    detachShadePanel()
                    triggerView?.visibility = View.VISIBLE
                }
            }
        }
        volumeStateJob?.cancel()
        volumeStateJob = scope.launch {
            ShadeController.volumePopupOpen.collect { open ->
                if (open && !ShadeController.isOpen.value && SystemUtils.canDrawOverlays(this@ShadeOverlayService)) {
                    attachVolumePopup()
                } else {
                    detachVolumePopup()
                }
            }
        }
    }

    private fun attachVolumePopup() {
        if (volumeHostView != null) return
        val wm = windowManager ?: return
        val repo = settingsRepository ?: return

        val owner = OverlayLifecycleOwner().apply { onCreate() }
        val host = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    ShadeController.hideVolumePopup()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }
        host.setViewTreeLifecycleOwner(owner)
        host.setViewTreeViewModelStoreOwner(owner)
        host.setViewTreeSavedStateRegistryOwner(owner)

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val settings by repo.settings.collectAsState(initial = LauncherSettings())
                AutoLauncherTheme(settings = settings) {
                    CenterVolumePopupOverlay(onDismiss = { ShadeController.hideVolumePopup() })
                }
            }
        }
        host.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val dockWidthPx = (58 * resources.displayMetrics.density).toInt().coerceAtLeast(56)
        val realSize = android.graphics.Point()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealSize(realSize)
        val popupWidthPx = (realSize.x - dockWidthPx).coerceAtLeast(320)

        fun makeVolumeParams(windowType: Int) = WindowManager.LayoutParams(
            popupWidthPx,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }

        val attached = runCatching {
            wm.addView(host, makeVolumeParams(TYPE_NAVIGATION_BAR_PANEL))
        }.onFailure {
            runCatching { wm.removeViewImmediate(host) }
        }.isSuccess || runCatching {
            wm.addView(host, makeVolumeParams(overlayWindowType()))
        }.onFailure {
            runCatching { wm.removeViewImmediate(host) }
        }.isSuccess

        if (attached) {
            volumeHostView = host
            volumeLifecycleOwner = owner
        } else {
            owner.onDestroy()
        }
    }

    private fun detachVolumePopup() {
        val view = volumeHostView
        val owner = volumeLifecycleOwner
        volumeHostView = null
        volumeLifecycleOwner = null
        if (view != null) {
            runCatching { windowManager?.removeView(view) }
        }
        owner?.onDestroy()
    }

    private fun attachShadePanel() {
        if (shadeHostView != null) return
        val wm = windowManager ?: return
        val repo = settingsRepository ?: return

        val owner = OverlayLifecycleOwner().apply { onCreate() }
        val host = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    ShadeController.close()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }
        host.setViewTreeLifecycleOwner(owner)
        host.setViewTreeViewModelStoreOwner(owner)
        host.setViewTreeSavedStateRegistryOwner(owner)
        // Не ставим SYSTEM_UI_FLAG_HIDE_NAVIGATION / FULLSCREEN на окно шторки,
        // чтобы при открытии шторки Android не сбрасывал mDock и приложение не растягивалось за правый док.

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val settings by repo.settings.collectAsState(initial = LauncherSettings())
                val media by MediaControllerHub.state.collectAsState()
                val isOpen by ShadeController.isOpen.collectAsState()
                AutoLauncherTheme(settings = settings) {
                    ShadeOverlayPanel(
                        visible = isOpen,
                        themeTone = settings.themeTone,
                        media = media,
                        shadeTilesOrder = settings.shadeTilesOrder,
                        shadeTilesEnabled = settings.shadeTilesEnabled,
                        devSimulatePhoneBattery = settings.devSimulatePhoneBattery,
                        onToggleTheme = {
                            scope.launch(Dispatchers.IO) {
                                repo.update { s ->
                                    val next = if (s.themeTone == ThemeTone.LIGHT) ThemeTone.GRAPHITE else ThemeTone.LIGHT
                                    s.copy(themeTone = next)
                                }
                            }
                        },
                        onMediaPrev = { MediaControllerHub.previous() },
                        onMediaPlayPause = { MediaControllerHub.playPause() },
                        onMediaNext = { MediaControllerHub.next() },
                        onSelectMediaSource = { pkg -> MediaControllerHub.selectSession(pkg) },
                        onScreenOff = { ShadeController.requestScreenOff() },
                        onOpenConstructor = {
                            bringLauncherToFront()
                            ShadeController.requestOpenSettingsTab(SHADE_SETTINGS_TAB_INDEX)
                        },
                        onOpenSettings = {
                            bringLauncherToFront()
                            ShadeController.requestOpenSettingsTab(0)
                        },
                        onClose = { ShadeController.close() },
                    )
                }
            }
        }
        host.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val dockWidthPx = (58 * resources.displayMetrics.density).toInt().coerceAtLeast(56)
        val realSize = android.graphics.Point()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealSize(realSize)
        val shadeWidthPx = (realSize.x - dockWidthPx).coerceAtLeast(320)

        fun makeShadeParams(windowType: Int) = WindowManager.LayoutParams(
            shadeWidthPx,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }

        // Прикрепляем как TYPE_NAVIGATION_BAR_PANEL (2024), чтобы шторка гарантированно перекрывала системный StatusBar.
        val attached = runCatching {
            wm.addView(host, makeShadeParams(TYPE_NAVIGATION_BAR_PANEL))
            AppLog.i(TAG, "Shade overlay panel attached as TYPE_NAVIGATION_BAR_PANEL")
        }.onFailure {
            runCatching { wm.removeViewImmediate(host) }
            AppLog.w(TAG, "Shade TYPE_NAVIGATION_BAR_PANEL failed (${it.message}), falling back to TYPE_APPLICATION_OVERLAY")
        }.isSuccess || runCatching {
            wm.addView(host, makeShadeParams(overlayWindowType()))
            AppLog.i(TAG, "Shade overlay panel shown as TYPE_APPLICATION_OVERLAY")
        }.onFailure {
            runCatching { wm.removeViewImmediate(host) }
            AppLog.e(TAG, "Failed to attach shade overlay panel", it)
        }.isSuccess

        if (attached) {
            shadeHostView = host
            shadeLifecycleOwner = owner
        } else {
            owner.onDestroy()
        }
    }

    private fun detachShadePanel() {
        val view = shadeHostView
        val owner = shadeLifecycleOwner
        shadeHostView = null
        shadeLifecycleOwner = null
        if (view != null) {
            runCatching { windowManager?.removeView(view) }
        }
        owner?.onDestroy()
    }

    private fun startCameraGuardLoop() {
        monitorJob?.cancel()
        monitorJob = scope.launch(Dispatchers.IO) {
            var tick = 0
            while (isActive) {
                val fg = SystemUtils.getForegroundPackage(this@ShadeOverlayService)
                val isCamera = fg != null && cameraPackages.any { fg.startsWith(it) }
                // Периодически подтверждаем скрытие системной шторки, чтобы она не сбрасывалась после смены окон.
                if (tick % 6 == 0) {
                    runCatching {
                        Runtime.getRuntime().exec(
                            arrayOf(
                                "su",
                                "-c",
                                "settings put global policy_control immersive.status=$packageName && cmd statusbar disable-for-setup true",
                            ),
                        ).waitFor()
                    }
                }
                tick++
                withContext(Dispatchers.Main.immediate) {
                    val hideBar = isCamera || ShadeController.isOpen.value
                    triggerView?.visibility = if (hideBar) View.GONE else View.VISIBLE
                    if (isCamera && ShadeController.isOpen.value) {
                        ShadeController.close()
                    }
                }
                delay(700L)
            }
        }
    }

    private fun bringLauncherToFront() {
        val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        } ?: return
        runCatching { startActivity(intent) }
    }

    companion object {
        const val SHADE_SETTINGS_TAB_INDEX = 3
        const val STATUS_BAR_HEIGHT_DP = 34
        private const val TYPE_NAVIGATION_BAR_PANEL = 2024
        private const val TAG = "ShadeOverlay"
        private const val CHANNEL_ID = "autolauncher_shade_overlay"
        private const val NOTIFICATION_ID = 4201
        private const val EXTRA_CAMERA_PACKAGES = "camera_packages"

        fun start(context: Context, cameraPackages: Set<String>) {
            if (!SystemUtils.canDrawOverlays(context)) {
                ShadeController.setOverlayActive(false)
                return
            }
            val intent = Intent(context, ShadeOverlayService::class.java).apply {
                putStringArrayListExtra(EXTRA_CAMERA_PACKAGES, ArrayList(cameraPackages))
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            ShadeController.setOverlayActive(false)
            context.stopService(Intent(context, ShadeOverlayService::class.java))
        }

        /** Гарантированно возвращает оригинальную системную шторку (SystemUI_2 / Teyes). */
        fun restoreSystemShade(context: Context) {
            Thread {
                runCatching {
                    Runtime.getRuntime()
                        .exec(arrayOf("su", "-c", "settings delete global policy_control && cmd statusbar disable-for-setup false"))
                        .waitFor()
                }
            }.start()
        }
    }
}

@Composable
private fun PersistentStatusBar(
    statusBarLeftOrder: List<StatusBarItem>,
    statusBarRightOrder: List<StatusBarItem>,
    statusBarItems: Set<StatusBarItem>,
    devSimulatePhoneBattery: Boolean,
    accent: ComposeColor,
    transparent: Boolean,
    onOpenShade: () -> Unit,
) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        ShadeController.refreshVolume(context)
        while (true) {
            now = Date()
            delay(15_000L)
        }
    }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    val volumeLevel by ShadeController.volumeLevel.collectAsState()
    var lastNonZeroVol by remember { mutableIntStateOf(volumeLevel.takeIf { it > 0 } ?: (maxVolume / 2).coerceAtLeast(1)) }
    LaunchedEffect(volumeLevel) {
        if (volumeLevel > 0) lastNonZeroVol = volumeLevel
    }
    val obdStatus by ShadeController.obdStatus.collectAsState()
    val notifications by NotificationHub.notifications.collectAsState()
    val weather by WeatherProvider.state.collectAsState()
    LaunchedEffect(now) {
        WeatherProvider.refreshIfNeeded(context)
    }
    val wifiEnabled = remember(now) {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        wm?.isWifiEnabled == true
    }
    val cellularConnected = remember(now) {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val cap = cm?.getNetworkCapabilities(cm.activeNetwork)
        cap?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
    }
    val btEnabled = remember(now) {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        bm?.adapter?.isEnabled == true
    }
    val phoneBatteryPct = remember(now, devSimulatePhoneBattery) {
        if (devSimulatePhoneBattery) {
            82
        } else {
            runCatching {
                val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 1..100 }
            }.getOrNull()
        }
    }
    val timeText = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(now) }
    val dateText = remember(now) { SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag("ru")).format(now) }
    val leftEnabled = remember(statusBarLeftOrder, statusBarItems) { statusBarLeftOrder.filter { it in statusBarItems } }
    val rightEnabled = remember(statusBarRightOrder, statusBarItems) { statusBarRightOrder.filter { it in statusBarItems } }
    var pulled by remember { mutableStateOf(false) }

    val style = com.autolauncher.core.theme.LocalAutoLauncherStyle.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            // Непрозрачная подложка вне главного экрана скрывает системные часы/иконки StatusBar.
            .background(
                when {
                    transparent -> ComposeColor.Transparent
                    style.isLight -> ComposeColor(0xFFF1F5F9)
                    else -> style.background
                },
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = {
                        pulled = false
                        // Немедленно сворачиваем системную шторку, чтобы не промелькнула при свайпе.
                        onOpenShade()
                        pulled = true
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (!pulled && dragAmount > 8f) {
                            pulled = true
                            onOpenShade()
                        }
                    },
                )
            }
            .clickable(onClick = onOpenShade),
    ) {
        // Едва заметный pill-хэндл по центру как подсказка жеста вытягивания шторки.
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .width(36.dp)
                .height(3.5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (style.isLight) ComposeColor(0x330F172A) else ComposeColor(0x38FFFFFF)),
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val pillBg = if (style.isLight) ComposeColor(0x140F172A) else ComposeColor(0x1AFFFFFF)
            val obdDot = if (obdStatus.connected) ComposeColor(0xFF34D399) else style.textSecondary.copy(alpha = 0.6f)
            val toggleMute: () -> Unit = {
                val target = if (volumeLevel > 0) 0 else lastNonZeroVol.coerceIn(1, maxVolume)
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                ShadeController.setVolumeLevel(target)
            }

            leftEnabled.forEach { item ->
                RenderStatusBarItem(
                    item = item,
                    context = context,
                    style = style,
                    accent = accent,
                    pillBg = pillBg,
                    obdDot = obdDot,
                    obdStatus = obdStatus,
                    notificationsCount = notifications.size,
                    phoneBatteryPct = phoneBatteryPct,
                    weatherText = weather?.formattedTemp,
                    btEnabled = btEnabled,
                    wifiEnabled = wifiEnabled,
                    cellularConnected = cellularConnected,
                    volumeLevel = volumeLevel,
                    dateText = dateText,
                    timeText = timeText,
                    onToggleMute = toggleMute,
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            rightEnabled.forEach { item ->
                RenderStatusBarItem(
                    item = item,
                    context = context,
                    style = style,
                    accent = accent,
                    pillBg = pillBg,
                    obdDot = obdDot,
                    obdStatus = obdStatus,
                    notificationsCount = notifications.size,
                    phoneBatteryPct = phoneBatteryPct,
                    weatherText = weather?.formattedTemp,
                    btEnabled = btEnabled,
                    wifiEnabled = wifiEnabled,
                    cellularConnected = cellularConnected,
                    volumeLevel = volumeLevel,
                    dateText = dateText,
                    timeText = timeText,
                    onToggleMute = toggleMute,
                )
            }
        }
        // Тонкий разделитель снизу (только на непрозрачной полосе в сторонних приложениях)
        if (!transparent) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(if (style.isLight) ComposeColor(0x1A0F172A) else ComposeColor(0x1FFFFFFF)),
            )
        }
    }
}

@Composable
private fun RenderStatusBarItem(
    item: StatusBarItem,
    context: Context,
    style: com.autolauncher.core.theme.AutoLauncherStyle,
    accent: ComposeColor,
    pillBg: ComposeColor,
    obdDot: ComposeColor,
    obdStatus: ShadeController.ObdStatusSnapshot,
    notificationsCount: Int,
    phoneBatteryPct: Int?,
    weatherText: String?,
    btEnabled: Boolean,
    wifiEnabled: Boolean,
    cellularConnected: Boolean,
    volumeLevel: Int,
    dateText: String,
    timeText: String,
    onToggleMute: () -> Unit,
) {
    when (item) {
        StatusBarItem.NOTIFICATIONS -> if (notificationsCount > 0) {
            StatusBarPill(bg = accent.copy(alpha = if (style.isLight) 0.16f else 0.22f)) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(accent))
                Text(text = "$notificationsCount", color = style.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        StatusBarItem.PHONE_BATTERY -> phoneBatteryPct?.let { pct ->
            StatusBarPill(bg = pillBg) {
                Icon(
                    imageVector = Icons.Rounded.Smartphone,
                    contentDescription = "Заряд телефона",
                    tint = if (pct <= 20) ComposeColor(0xFFF87171) else style.textSecondary,
                    modifier = Modifier.size(13.dp),
                )
                Text(text = "$pct%", color = style.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
        StatusBarItem.OBD_STATE -> StatusBarPill(bg = pillBg) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(obdDot))
            Text(text = if (obdStatus.connected) "OBD" else "OBD —", color = style.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
        StatusBarItem.VOLTAGE -> obdStatus.voltageV?.let { v ->
            StatusBarPill(bg = pillBg) {
                Text(text = String.format(Locale.US, "%.1fV", v), color = style.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
        StatusBarItem.COOLANT -> obdStatus.coolantTempC?.let { t ->
            StatusBarPill(bg = pillBg) {
                Text(text = "${t}°C", color = style.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
        StatusBarItem.RPM -> obdStatus.rpm?.let { r ->
            StatusBarPill(bg = pillBg) {
                Text(text = "$r rpm", color = style.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
        StatusBarItem.SPEED -> obdStatus.speedKmh?.let { s ->
            StatusBarPill(bg = pillBg) {
                Text(text = "$s км/ч", color = style.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
        StatusBarItem.WEATHER -> weatherText?.let { w ->
            StatusBarPill(bg = pillBg) {
                Icon(imageVector = Icons.Rounded.Cloud, contentDescription = "Погода", tint = style.textSecondary, modifier = Modifier.size(14.dp))
                Text(text = w, color = style.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
        StatusBarItem.BLUETOOTH -> Icon(
            imageVector = if (btEnabled) Icons.Rounded.Bluetooth else Icons.Rounded.BluetoothDisabled,
            contentDescription = "Bluetooth",
            tint = if (btEnabled) accent else style.textSecondary,
            modifier = Modifier
                .size(18.dp)
                .clickable {
                    runCatching {
                        com.autolauncher.core.util.TeyesSystemApps.launch(
                            context,
                            com.autolauncher.core.util.TeyesSystemApps.BLUETOOTH,
                        )
                    }
                },
        )
        StatusBarItem.WIFI -> Box(
            modifier = Modifier
                .size(20.dp)
                .clickable {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Wifi,
                contentDescription = "Wi-Fi",
                tint = if (wifiEnabled) style.textPrimary else style.textSecondary,
                modifier = Modifier.size(18.dp),
            )
            if (wifiEnabled) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(ComposeColor(0xFF34D399)),
                )
            }
        }
        StatusBarItem.VOLUME -> Box(
            modifier = Modifier
                .size(22.dp)
                .clickable(onClick = onToggleMute),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (volumeLevel == 0) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = if (volumeLevel == 0) "Звук выключен" else "Выключить звук",
                tint = if (volumeLevel == 0) ComposeColor(0xFFF87171) else style.textSecondary,
                modifier = Modifier.size(17.dp),
            )
        }
        StatusBarItem.CELLULAR -> if (cellularConnected) {
            Icon(
                imageVector = Icons.Rounded.SignalCellular4Bar,
                contentDescription = "Мобильная сеть",
                tint = style.textPrimary,
                modifier = Modifier.size(16.dp),
            )
        }
        StatusBarItem.DATE -> Text(
            text = dateText,
            color = style.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        StatusBarItem.CLOCK -> Text(
            text = timeText,
            color = style.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun StatusBarPill(
    bg: ComposeColor,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .height(20.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
    )
}

@Composable
private fun CenterVolumePopupOverlay(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val style = com.autolauncher.core.theme.LocalAutoLauncherStyle.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    val liveVolumeLevel by ShadeController.volumeLevel.collectAsState()
    var volume by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
    }
    var lastNonZeroVolume by remember {
        mutableFloatStateOf(if (volume > 0.01f) volume else 0.4f)
    }
    var touchTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(liveVolumeLevel) {
        val next = (liveVolumeLevel.toFloat() / maxVolume).coerceIn(0f, 1f)
        if (kotlin.math.abs(next - volume) > 0.001f) {
            volume = next
            if (next > 0.01f) lastNonZeroVolume = next
            touchTick++
        }
    }

    fun applyVolume(v: Float) {
        val clamped = v.coerceIn(0f, 1f)
        volume = clamped
        if (clamped > 0.01f) {
            lastNonZeroVolume = clamped
        }
        val level = (clamped * maxVolume).roundToInt().coerceIn(0, maxVolume)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, level, 0)
        ShadeController.setVolumeLevel(level)
        touchTick++
    }

    LaunchedEffect(touchTick) {
        delay(3500L)
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ComposeColor(0x55000000))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(420.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(if (style.isLight) ComposeColor(0xFFF8FAFC) else ComposeColor(0xFF14171D))
                .border(1.dp, style.border, RoundedCornerShape(22.dp))
                .clickable(onClick = {})
                .padding(14.dp),
        ) {
            ShadeBarSlider(
                icon = if (volume <= 0.01f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                label = "Громкость",
                valueText = "${(volume * maxVolume).roundToInt()}/$maxVolume",
                value = volume,
                isWhiteFill = style.brightnessWhiteSlider,
                onIconClick = {
                    if (volume > 0.01f) {
                        lastNonZeroVolume = volume
                        applyVolume(0f)
                    } else {
                        applyVolume(lastNonZeroVolume.coerceAtLeast(1f / maxVolume))
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) { v ->
                applyVolume(v)
            }
        }
    }
}
