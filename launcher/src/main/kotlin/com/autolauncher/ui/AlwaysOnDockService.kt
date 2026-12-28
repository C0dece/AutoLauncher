package com.autolauncher.ui

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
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
import com.autolauncher.core.settings.SettingsRepository
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.core.theme.AutoLauncherTheme
import com.autolauncher.core.util.RecentAppsTracker
import com.autolauncher.core.util.SystemUtils
import com.autolauncher.maphost.VirtualDisplayBridge
import com.autolauncher.shade.ShadeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import android.media.AudioManager
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.autolauncher.core.util.TeyesSystemApps
import java.util.concurrent.ConcurrentHashMap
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

enum class DockAction {
    HOME,
    BACK,
    RECENTS,
    APPS,
    MAPS,
    MUSIC,
    CONTACTS,
    CALL,
    SPLIT,
    SETTINGS,
}

/**
 * Шина синхронизации между боковой панелью задач и MainActivity / LauncherScreen.
 */
object DockController {
    const val DOCK_WIDTH_DP = 58

    private val _overlayActive = MutableStateFlow(false)
    val overlayActive: StateFlow<Boolean> = _overlayActive.asStateFlow()

    private val _activeSlot = MutableStateFlow(DockAction.HOME)
    val activeSlot: StateFlow<DockAction> = _activeSlot.asStateFlow()

    private val _actions = MutableSharedFlow<DockAction>(extraBufferCapacity = 4)
    val actions: SharedFlow<DockAction> = _actions.asSharedFlow()

    private val _pendingAction = MutableStateFlow<DockAction?>(null)
    val pendingAction: StateFlow<DockAction?> = _pendingAction.asStateFlow()

    fun setOverlayActive(active: Boolean) {
        _overlayActive.value = active
    }

    fun setActiveSlot(slot: DockAction) {
        _activeSlot.value = slot
    }

    fun emit(action: DockAction) {
        _pendingAction.value = action
        _actions.tryEmit(action)
    }

    fun consumePendingAction(): DockAction? {
        val a = _pendingAction.value
        _pendingAction.value = null
        return a
    }
}

private class DockLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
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
 * Узкая боковая панель задач (58.dp, чисто иконки без подписей, прижата к правому краю).
 * В связке с системным хуком AutoLauncherDockHook (LSPosed/Vector) и RRO navigation_bar_width=58dp
 * использует нативный резерв NAV_BAR_RIGHT без `wm overscan`, белых полос и калибровок.
 * Прикрепляется как TYPE_NAVIGATION_BAR_PANEL (2024) поверх пустого NavigationBar0
 * (с fallback на TYPE_APPLICATION_OVERLAY, если хук не активен).
 * Автоматически скрывается при активной камере заднего вида и при открытой шторке.
 */
class AlwaysOnDockService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var settingsRepository: SettingsRepository? = null
    private var dockHostView: FrameLayout? = null
    private var dockOwner: DockLifecycleOwner? = null
    private var splitPickerView: FrameLayout? = null
    private var splitPickerOwner: DockLifecycleOwner? = null
    private val _activeForegroundPkg = MutableStateFlow<String?>(null)
    private val _activeSplitPair = MutableStateFlow<Pair<String, String>?>(null)
    private val _splitPickerOpen = MutableStateFlow(false)
    private var cameraGuardJob: Job? = null
    private var cameraPackages: Set<String> = LauncherSettings.DEFAULT_CAMERA_PACKAGES

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        settingsRepository = SettingsRepository(applicationContext)
        startForegroundCompat()
        resetLegacyOverscanOnce()
        attachDockOverlay()
        startCameraGuardLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val extras = intent?.getStringArrayListExtra(EXTRA_CAMERA_PACKAGES)
        if (!extras.isNullOrEmpty()) {
            cameraPackages = extras.toSet()
        }
        if (dockHostView == null) {
            attachDockOverlay()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        cameraGuardJob?.cancel()
        detachSplitPickerOverlay()
        detachDockOverlay()
        DockController.setOverlayActive(false)
        super.onDestroy()
    }

    private fun startForegroundCompat() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "AutoLauncher Taskbar",
            NotificationManager.IMPORTANCE_LOW,
        )
        nm.createNotificationChannel(channel)
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("AutoLauncher")
            .setContentText("Панель задач активна")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .build()
        startForeground(NOTIFICATION_ID, notification)
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun dockWidthPx(): Int =
        (DockController.DOCK_WIDTH_DP * resources.displayMetrics.density).toInt().coerceAtLeast(56)

    private fun resetLegacyOverscanOnce() {
        scope.launch(Dispatchers.IO) {
            runCatching {
                Runtime.getRuntime().exec(arrayOf("su", "-c", "wm overscan reset")).waitFor()
            }
        }
    }

    private fun attachDockOverlay() {
        if (dockHostView != null || !SystemUtils.canDrawOverlays(this)) {
            DockController.setOverlayActive(dockHostView != null && SystemUtils.canDrawOverlays(this))
            return
        }
        val wm = windowManager ?: return
        val owner = DockLifecycleOwner().apply { onCreate() }
        val host = FrameLayout(this)
        host.setViewTreeLifecycleOwner(owner)
        host.setViewTreeViewModelStoreOwner(owner)
        host.setViewTreeSavedStateRegistryOwner(owner)

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val repo = settingsRepository
                val settings by (repo?.settings ?: kotlinx.coroutines.flow.flowOf(LauncherSettings()))
                    .collectAsState(initial = LauncherSettings())
                val active by DockController.activeSlot.collectAsState()
                AutoLauncherTheme(settings = settings) {
                    val style = LocalAutoLauncherStyle.current
                    Row(
                        modifier = Modifier
                            .width(DockController.DOCK_WIDTH_DP.dp)
                            .fillMaxHeight()
                            // Единая поверхность со шторкой (без грязного градиента и лишних рамок).
                            .background(if (style.isLight) Color(0xFFF8FAFC) else Color(0xFF14171D)),
                    ) {
                        // Тонкий разделитель слева в стиле шторки
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(if (style.isLight) Color(0x1A0F172A) else Color(0x1FFFFFFF)),
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            // Группа 1 (верх): МЕНЮ / ПАНЕЛЬКИ (все с подсветкой активного состояния)
                            val fgPkg by _activeForegroundPkg.collectAsState()
                            val splitPair by _activeSplitPair.collectAsState()
                            val pickerOpen by _splitPickerOpen.collectAsState()
                            val launcherFg by ShadeController.launcherForeground.collectAsState()
                            val volumeOpen by ShadeController.volumePopupOpen.collectAsState()
                            val inLauncher = launcherFg && splitPair == null && !pickerOpen
                            val isHomeActive = inLauncher && active == DockAction.HOME
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                TaskbarIconBtn(Icons.Rounded.Home, "Домой", isHomeActive) { handleAction(DockAction.HOME) }
                                TaskbarIconBtn(Icons.Rounded.FilterNone, "Открытые окна", inLauncher && active == DockAction.RECENTS) { handleAction(DockAction.RECENTS) }
                                TaskbarIconBtn(Icons.Rounded.VerticalSplit, "Сплит-скрин", pickerOpen || splitPair != null) { handleAction(DockAction.SPLIT) }
                                ShadeDockButton()
                                TaskbarIconBtn(Icons.AutoMirrored.Rounded.VolumeUp, "Громкость", volumeOpen) { ShadeController.toggleVolumePopup() }
                                TaskbarIconBtn(Icons.Rounded.Apps, "Приложения", inLauncher && active == DockAction.APPS) { handleAction(DockAction.APPS) }
                                TaskbarIconBtn(Icons.Rounded.Settings, "Настройки", inLauncher && active == DockAction.SETTINGS) { handleAction(DockAction.SETTINGS) }
                            }

                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(1.dp)
                                    .background(if (style.isLight) Color(0x1A0F172A) else Color(0x1FFFFFFF)),
                            )

                            // Группа 2 (центр): 3 последних / активных приложения (тап по активному — скрывает)
                            DockRecentAppsSection(
                                service = this@AlwaysOnDockService,
                                activePkgFlow = _activeForegroundPkg,
                                splitPairFlow = _activeSplitPair,
                                onLaunchPkg = { pkg -> launchPackageOnMainDisplay(pkg) },
                                onHideActive = {
                                    _activeForegroundPkg.value = null
                                    DockController.emit(DockAction.HOME)
                                    bringLauncherToFront()
                                },
                                onFallbackAction = ::handleAction,
                            )

                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(1.dp)
                                    .background(if (style.isLight) Color(0x1A0F172A) else Color(0x1FFFFFFF)),
                            )

                            // Группа 3: шаги громкости + / − (ужато)
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(0.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                TaskbarIconBtn(Icons.Rounded.Add, "Громкость +", false, compact = true) { adjustMusicVolume(1) }
                                TaskbarIconBtn(Icons.Rounded.Remove, "Громкость −", false, compact = true) { adjustMusicVolume(-1) }
                            }

                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(1.dp)
                                    .background(if (style.isLight) Color(0x1A0F172A) else Color(0x1FFFFFFF)),
                            )

                            // Группа 4 (низ): кнопка Назад (ужато)
                            TaskbarIconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Назад", false, compact = true) { handleAction(DockAction.BACK) }
                        }
                    }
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

        val widthPx = dockWidthPx()
        val realSize = android.graphics.Point()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealSize(realSize)
        val screenWidthPx = realSize.x.coerceAtLeast(resources.displayMetrics.widthPixels)
        val heightPx = realSize.y.coerceAtLeast(resources.displayMetrics.heightPixels)
        val baseFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL

        fun makeParams(windowType: Int) = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            windowType,
            baseFlags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.START or Gravity.TOP
            x = (screenWidthPx - widthPx).coerceAtLeast(0)
            y = 0
            windowAnimations = 0
        }

        // Сначала пробуем TYPE_NAVIGATION_BAR_PANEL (2024) — поверх NavigationBar0 через AutoLauncherDockHook.
        // Если хук не активен (например, без LSPosed/Vector), мягко откатываемся на TYPE_APPLICATION_OVERLAY.
        val attached = runCatching {
            val params = makeParams(TYPE_NAVIGATION_BAR_PANEL)
            wm.addView(host, params)
            AppLog.i(TAG, "Taskbar attached as TYPE_NAVIGATION_BAR_PANEL (${widthPx}x${heightPx}px, x=${params.x})")
        }.onFailure {
            runCatching { wm.removeViewImmediate(host) }
            AppLog.w(TAG, "TYPE_NAVIGATION_BAR_PANEL unavailable (${it.message}), falling back to TYPE_APPLICATION_OVERLAY")
        }.isSuccess || runCatching {
            val params = makeParams(overlayWindowType())
            wm.addView(host, params)
            AppLog.i(TAG, "Taskbar attached as TYPE_APPLICATION_OVERLAY (${widthPx}x${heightPx}px, x=${params.x})")
        }.onFailure {
            runCatching { wm.removeViewImmediate(host) }
            AppLog.e(TAG, "TYPE_APPLICATION_OVERLAY failed: ${it.javaClass.simpleName}: ${it.message}", it)
        }.isSuccess

        if (attached) {
            dockHostView = host
            dockOwner = owner
            DockController.setOverlayActive(true)
        } else {
            owner.onDestroy()
            DockController.setOverlayActive(false)
            AppLog.e(TAG, "Failed to attach taskbar")
        }
    }

    private fun detachDockOverlay() {
        val view = dockHostView
        val owner = dockOwner
        dockHostView = null
        dockOwner = null
        if (view != null) {
            runCatching { windowManager?.removeView(view) }
        }
        owner?.onDestroy()
    }

    private fun handleAction(action: DockAction) {
        when (action) {
            DockAction.HOME -> {
                detachSplitPickerOverlay()
                if (ShadeController.isOpen.value) ShadeController.close()
                if (_activeSplitPair.value != null) {
                    exitNativeSplitScreen()
                }
                _activeForegroundPkg.value = null
                DockController.emit(DockAction.HOME)
                bringLauncherToFront()
            }
            DockAction.RECENTS, DockAction.APPS, DockAction.SETTINGS -> {
                detachSplitPickerOverlay()
                if (ShadeController.isOpen.value) ShadeController.close()
                _activeForegroundPkg.value = null
                DockController.emit(action)
                bringLauncherToFront()
            }
            DockAction.SPLIT -> {
                if (ShadeController.isOpen.value) ShadeController.close()
                if (splitPickerView != null) {
                    detachSplitPickerOverlay()
                } else {
                    attachSplitPickerOverlay()
                }
            }
            DockAction.BACK -> {
                if (splitPickerView != null) {
                    detachSplitPickerOverlay()
                    return
                }
                if (ShadeController.isOpen.value) {
                    ShadeController.close()
                    return
                }
                scope.launch(Dispatchers.IO) {
                    runCatching {
                        Runtime.getRuntime().exec(arrayOf("su", "-c", "input keyevent 4")).waitFor()
                    }
                }
            }
            DockAction.MAPS -> launchFirst(listOf("ru.yandex.yandexnavi", "net.osmand", "com.google.android.apps.maps"))
            DockAction.MUSIC -> launchFirst(listOf("ru.yandex.music", "com.syu.music", "org.oxycblt.auxio"))
            DockAction.CONTACTS -> launchAction(Intent.ACTION_VIEW, "content://contacts/people/")
            DockAction.CALL -> {
                TeyesSystemApps.launch(this, TeyesSystemApps.BLUETOOTH)
            }
        }
    }

    /**
     * Запускает нативный Android 10 / Teyes Split Screen (stackdivider) для выбранной пары
     * с выбранной пропорцией ширины. Предварительно принудительно останавливает копии,
     * застрявшие на VirtualDisplay (displayId != 0), чтобы не было чёрного экрана.
     */
    private fun launchNativeSplitPair(leftPkg: String, rightPkg: String, leftRatio: Float) {
        detachSplitPickerOverlay()
        scope.launch(Dispatchers.IO) {
            val leftComp = packageManager.getLaunchIntentForPackage(leftPkg)?.component ?: return@launch
            val rightComp = packageManager.getLaunchIntentForPackage(rightPkg)?.component ?: return@launch
            RecentAppsTracker.record(this@AlwaysOnDockService, leftPkg)
            RecentAppsTracker.record(this@AlwaysOnDockService, rightPkg)

            // Безопасно сбрасываем возможные старые задачи на secondary display (VirtualDisplay).
            val stacks = runCatching {
                val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "am stack list"))
                val out = p.inputStream.bufferedReader().readText()
                p.waitFor()
                out
            }.getOrDefault("")
            val secondaryPkgs = Regex("""displayId=([1-9]\d*).*?topActivity=ComponentInfo\{([^/]+)/""", setOf(RegexOption.DOT_MATCHES_ALL))
                .findAll(stacks)
                .map { it.groupValues[2] }
                .toSet()

            val preStop = buildString {
                if (leftPkg in secondaryPkgs) append("am force-stop '$leftPkg' && ")
                if (rightPkg in secondaryPkgs) append("am force-stop '$rightPkg' && ")
            }
            val realSize = android.graphics.Point()
            @Suppress("DEPRECATION")
            windowManager?.defaultDisplay?.getRealSize(realSize)
            val usableW = (realSize.x - dockWidthPx()).coerceAtLeast(600)
            val fullH = realSize.y.coerceAtLeast(480)
            val splitX = (usableW * leftRatio.coerceIn(0.30f, 0.75f)).toInt()
            val resizeCmd = if (kotlin.math.abs(leftRatio - 0.5f) > 0.02f) {
                " && sleep 0.3 && am stack resize-docked-stack 0 0 $splitX $fullH 0 0 $splitX $fullH"
            } else ""

            val cmd = "${preStop}am start --display 0 --windowingMode 3 -n '${leftComp.packageName}/${leftComp.className}' " +
                "&& sleep 0.4 && am start --display 0 --windowingMode 4 -n '${rightComp.packageName}/${rightComp.className}'$resizeCmd"
            val ok = runCatching {
                val code = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd)).waitFor()
                AppLog.i(TAG, "Native split pair: $leftPkg | $rightPkg ratio=$leftRatio (exit=$code)")
                code == 0
            }.getOrDefault(false)
            if (ok) {
                _activeSplitPair.value = leftPkg to rightPkg
            }
        }
    }

    /**
     * Гарантированный выход из нативного Android 10 / Teyes Split Screen без чёрного экрана.
     * Использует системный хук AutoLauncherDockHook (`ActivityTaskManagerService.dismissSplitScreenMode(true)`),
     * который корректно закрывает даже пустой `split-screen-primary` стек.
     */
    private fun exitNativeSplitScreen() {
        _activeSplitPair.value = null
        detachSplitPickerOverlay()
        runCatching {
            sendBroadcast(Intent("com.autolauncher.action.DISMISS_SPLIT"))
        }
        scope.launch(Dispatchers.IO) {
            runCatching {
                Runtime.getRuntime()
                    .exec(arrayOf("su", "-c", "am broadcast -a com.autolauncher.action.DISMISS_SPLIT"))
                    .waitFor()
            }
        }
    }

    private fun attachSplitPickerOverlay() {
        val wm = windowManager ?: return
        if (splitPickerView != null) return

        val owner = DockLifecycleOwner().apply { onCreate() }
        val host = FrameLayout(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
        }
        val repo = settingsRepository
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val settings by (repo?.settings ?: kotlinx.coroutines.flow.flowOf(LauncherSettings()))
                    .collectAsState(initial = LauncherSettings())
                AutoLauncherTheme(settings = settings) {
                    SplitPickerOverlayContent(
                        service = this@AlwaysOnDockService,
                        initialLeftPkg = _activeSplitPair.value?.first ?: _activeForegroundPkg.collectAsState().value,
                        initialRightPkg = _activeSplitPair.value?.second,
                        isSplitActive = _activeSplitPair.collectAsState().value != null,
                        onLaunchSplit = { left, right, ratio -> launchNativeSplitPair(left, right, ratio) },
                        onExitSplit = { exitNativeSplitScreen() },
                        onOpenRecents = {
                            detachSplitPickerOverlay()
                            bringLauncherToFront()
                            DockController.emit(DockAction.RECENTS)
                        },
                        onClose = { detachSplitPickerOverlay() },
                    )
                }
            }
        }
        host.addView(composeView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val realSize = android.graphics.Point()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealSize(realSize)
        val widthPx = (realSize.x - dockWidthPx()).coerceAtLeast(320)
        val heightPx = realSize.y.coerceAtLeast(resources.displayMetrics.heightPixels)
        val params = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.START or Gravity.TOP
            x = 0
            y = 0
        }

        val ok = runCatching {
            wm.addView(host, params)
            true
        }.getOrElse {
            AppLog.e(TAG, "Failed to attach SplitPickerOverlay: ${it.message}", it)
            false
        }
        if (ok) {
            splitPickerView = host
            splitPickerOwner = owner
            _splitPickerOpen.value = true
        } else {
            owner.onDestroy()
        }
    }

    private fun detachSplitPickerOverlay() {
        val view = splitPickerView
        val owner = splitPickerOwner
        splitPickerView = null
        splitPickerOwner = null
        _splitPickerOpen.value = false
        if (view != null) {
            runCatching { windowManager?.removeView(view) }
        }
        owner?.onDestroy()
    }

    private fun bringLauncherToFront() {
        val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        } ?: return
        runCatching { startActivity(intent) }
    }

    private fun launchFirst(candidates: List<String>) {
        val pkg = candidates.firstOrNull { packageManager.getLaunchIntentForPackage(it) != null } ?: return
        RecentAppsTracker.record(this, pkg)
        val intent = packageManager.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return
        runCatching { startActivity(intent) }
    }

    private fun launchAction(action: String, uri: String?) {
        val intent = Intent(action).apply {
            if (uri != null) data = android.net.Uri.parse(uri)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    private fun adjustMusicVolume(direction: Int) {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val next = (cur + direction).coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
        ShadeController.setVolumeLevel(next)
        ShadeController.showVolumePopup()
    }

    private fun launchPackageOnMainDisplay(pkg: String) {
        scope.launch(Dispatchers.IO) {
            SystemUtils.launchOnMainDisplay(this@AlwaysOnDockService, pkg)
        }
    }

    private fun isPackageVisibleOnMainDisplay(pkg: String): Boolean {
        val stacks = runCatching {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "am stack list"))
            val out = p.inputStream.bufferedReader().readText()
            p.waitFor()
            out
        }.getOrDefault("")
        if (stacks.isBlank()) return true
        // Ищем блоки стеков для displayId=0 и проверяем, есть ли в них видимая активность данного пакета.
        val stackBlocks = stacks.split(Regex("""(?=Stack id=\d+)"""))
        val onMain = stackBlocks.any { block ->
            block.contains("displayId=0") &&
                block.contains("visible=true") &&
                block.contains("ComponentInfo{$pkg/")
        }
        return onMain
    }

    private fun startCameraGuardLoop() {
        cameraGuardJob?.cancel()
        cameraGuardJob = scope.launch {
            var lastRecordedFg: String? = null
            while (isActive) {
                val fg = withContext(Dispatchers.IO) {
                    SystemUtils.getForegroundPackage(this@AlwaysOnDockService)
                }
                // Док скрываем ТОЛЬКО при активной камере заднего вида.
                val isCamera = fg != null && fg in cameraPackages
                // Опираемся на реальный Lifecycle MainActivity, чтобы приложения в VirtualDisplay не сбивали док.
                if (ShadeController.launcherForeground.value) {
                    _activeForegroundPkg.value = null
                    lastRecordedFg = null
                } else if (fg != null && fg != packageName && fg !in cameraPackages) {
                    val onMain = if (fg == lastRecordedFg) {
                        true
                    } else {
                        withContext(Dispatchers.IO) { isPackageVisibleOnMainDisplay(fg) }
                    }
                    if (onMain) {
                        _activeForegroundPkg.value = fg
                        if (fg != lastRecordedFg) {
                            lastRecordedFg = fg
                            RecentAppsTracker.record(this@AlwaysOnDockService, fg)
                        }
                    }
                } else if (fg == packageName) {
                    _activeForegroundPkg.value = null
                    lastRecordedFg = null
                }
                val desiredVis = if (isCamera) View.GONE else View.VISIBLE
                if (dockHostView?.visibility != desiredVis) {
                    dockHostView?.visibility = desiredVis
                    if (isCamera) detachSplitPickerOverlay()
                }
                delay(400L)
            }
        }
    }

    companion object {
        private const val TAG = "AlwaysOnDockService"
        private const val CHANNEL_ID = "autolauncher_dock_channel"
        private const val NOTIFICATION_ID = 1042
        private const val EXTRA_CAMERA_PACKAGES = "camera_packages"
        private const val TYPE_NAVIGATION_BAR_PANEL = 2024

        fun start(context: Context, cameraPackages: Set<String> = LauncherSettings.DEFAULT_CAMERA_PACKAGES) {
            if (!SystemUtils.canDrawOverlays(context)) return
            val intent = Intent(context, AlwaysOnDockService::class.java).apply {
                putStringArrayListExtra(EXTRA_CAMERA_PACKAGES, ArrayList(cameraPackages))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AlwaysOnDockService::class.java))
        }
    }
}

private val dockIconCache = ConcurrentHashMap<String, ImageBitmap>()

@Composable
private fun ShadeDockButton() {
    val isOpen by ShadeController.isOpen.collectAsState()
    TaskbarIconBtn(Icons.Rounded.Tune, "Шторка", isOpen) { ShadeController.toggle() }
}

@Composable
private fun DockRecentAppsSection(
    service: AlwaysOnDockService,
    activePkgFlow: StateFlow<String?>,
    splitPairFlow: StateFlow<Pair<String, String>?>,
    onLaunchPkg: (String) -> Unit,
    onHideActive: () -> Unit,
    onFallbackAction: (DockAction) -> Unit,
) {
    val recentPkgs by RecentAppsTracker.packages.collectAsState()
    val activePkg by activePkgFlow.collectAsState()
    val splitPair by splitPairFlow.collectAsState()
    val style = LocalAutoLauncherStyle.current
    val shown = remember(recentPkgs, activePkg, splitPair) {
        RecentAppsTracker.init(service)
        val base = buildList {
            if (splitPair != null) {
                add(splitPair!!.first)
                add(splitPair!!.second)
            } else if (!activePkg.isNullOrBlank() && activePkg != service.packageName) {
                add(activePkg!!)
            }
            addAll(recentPkgs)
        }
        base.filter { service.packageManager.getLaunchIntentForPackage(it) != null }
            .distinct()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 122.dp) // ровно 3 видимых элемента (3×38dp + 2×4dp), остальные — вертикальным скроллом
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (shown.isEmpty()) {
            // Если недавних приложений ещё нет — одна спокойная иконка-подсказка «История».
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onFallbackAction(DockAction.RECENTS) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = "Здесь появятся последние открытые приложения",
                    tint = style.textSecondary.copy(alpha = 0.45f),
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            shown.forEach { pkg ->
                val isLit = if (splitPair != null) {
                    pkg == splitPair!!.first || pkg == splitPair!!.second
                } else {
                    pkg == activePkg
                }
                TaskbarRecentAppBtn(
                    packageName = pkg,
                    isForeground = isLit,
                    onClick = {
                        if (ShadeController.isOpen.value) ShadeController.close()
                        if (pkg == activePkg && splitPair == null) {
                            // Если приложение уже на экране — сворачиваем/скрываем его (возврат на рабочий стол).
                            onHideActive()
                        } else {
                            onLaunchPkg(pkg)
                        }
                    },
                    onLongClick = {
                        // Долгое нажатие на иконку в доке — быстрое закрытие приложения (в т.ч. текущего).
                        CoroutineScope(Dispatchers.IO).launch {
                            SystemUtils.forceStopApp(service, pkg)
                            RecentAppsTracker.remove(service, pkg)
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TaskbarRecentAppBtn(
    packageName: String,
    isForeground: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val style = LocalAutoLauncherStyle.current
    val interactionSource = remember { MutableInteractionSource() }
    val appIcon = remember(packageName) {
        dockIconCache[packageName] ?: runCatching {
            val bmp = context.packageManager.getApplicationIcon(packageName)
                .toBitmap(width = 72, height = 72)
                .asImageBitmap()
            dockIconCache[packageName] = bmp
            bmp
        }.getOrNull()
    }
    // Чистая иконка без плашек и рамок; долгое нажатие закрывает приложение.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (appIcon != null) {
            Image(
                bitmap = appIcon,
                contentDescription = packageName,
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = packageName,
                tint = style.textSecondary,
                modifier = Modifier.size(22.dp),
            )
        }
        if (isForeground) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(3.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp))
                    .background(if (style.isLightAccent) Color(0xFFE2E8F0) else style.accent),
            )
        }
    }
}

private data class SplitCandidate(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
)

@Composable
private fun SplitPickerOverlayContent(
    service: AlwaysOnDockService,
    initialLeftPkg: String?,
    initialRightPkg: String?,
    isSplitActive: Boolean,
    onLaunchSplit: (String, String, Float) -> Unit,
    onExitSplit: () -> Unit,
    onOpenRecents: () -> Unit,
    onClose: () -> Unit,
) {
    val style = LocalAutoLauncherStyle.current
    var apps by remember { mutableStateOf<List<SplitCandidate>>(emptyList()) }
    var leftPkg by remember { mutableStateOf(initialLeftPkg?.takeIf { it != service.packageName }) }
    var rightPkg by remember { mutableStateOf(initialRightPkg?.takeIf { it != service.packageName }) }
    var pickingLeft by remember { mutableStateOf(leftPkg == null) }
    var leftRatio by remember { mutableStateOf(0.5f) }
    val ratios = remember { listOf(0.4f to "40/60", 0.5f to "50/50", 0.6f to "60/40", 0.7f to "70/30") }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            val pm = service.packageManager
            val recent = RecentAppsTracker.packages.value
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val allPkgs = pm.queryIntentActivities(intent, 0)
                .map { it.activityInfo.packageName }
                .filter { it != service.packageName && it != "android" }
                .distinct()
            val ordered = (recent + allPkgs).distinct()
            ordered.mapNotNull { pkg ->
                if (pm.getLaunchIntentForPackage(pkg) == null) return@mapNotNull null
                runCatching {
                    val info = pm.getApplicationInfo(pkg, 0)
                    val label = pm.getApplicationLabel(info).toString()
                    val bmp = dockIconCache[pkg] ?: pm.getApplicationIcon(info)
                        .toBitmap(width = 72, height = 72)
                        .asImageBitmap()
                        .also { dockIconCache[pkg] = it }
                    SplitCandidate(pkg, label, bmp)
                }.getOrNull()
            }
        }
        apps = loaded
        if (leftPkg == null) {
            leftPkg = loaded.firstOrNull()?.packageName
        }
        if (rightPkg == null) {
            rightPkg = loaded.firstOrNull { it.packageName != leftPkg }?.packageName
        }
    }

    val leftApp = apps.firstOrNull { it.packageName == leftPkg }
    val rightApp = apps.firstOrNull { it.packageName == rightPkg }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .background(Color(0x99000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .widthIn(max = 760.dp)
                .fillMaxHeight(0.80f)
                .heightIn(max = 480.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(if (style.isLight) Color(0xFFF8FAFC) else Color(0xFF14171D))
                .border(1.dp, if (style.isLight) Color(0x1A0F172A) else Color(0x1FFFFFFF), RoundedCornerShape(22.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Заголовок
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Разделённый экран",
                    color = style.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (style.isLight) Color(0x140F172A) else Color(0x1AFFFFFF))
                            .clickable(onClick = onOpenRecents)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Открытые окна", color = style.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (style.isLight) Color(0x140F172A) else Color(0x1AFFFFFF))
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = style.textPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Слоты Левое / Правое окно
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SplitSlotChip(
                    title = "Левое окно",
                    app = leftApp,
                    selected = pickingLeft,
                    modifier = Modifier.weight(1f),
                    onClick = { pickingLeft = true },
                )
                SplitSlotChip(
                    title = "Правое окно",
                    app = rightApp,
                    selected = !pickingLeft,
                    modifier = Modifier.weight(1f),
                    onClick = { pickingLeft = false },
                )
            }

            // Пропорция ширины окон
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Ширина:", color = style.textSecondary, fontSize = 12.sp)
                ratios.forEach { (r, label) ->
                    val selected = kotlin.math.abs(leftRatio - r) < 0.02f
                    Box(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (selected) style.accent.copy(alpha = 0.22f)
                                else if (style.isLight) Color(0x100F172A) else Color(0x14FFFFFF),
                            )
                            .clickable { leftRatio = r }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (selected) (if (style.isLightAccent) style.textPrimary else style.accent) else style.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            // Адаптивная сетка приложений
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(apps, key = { it.packageName }) { item ->
                    val isSelected = item.packageName == leftPkg || item.packageName == rightPkg
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSelected) style.accent.copy(alpha = 0.16f)
                                else Color.Transparent,
                            )
                            .clickable {
                                if (pickingLeft) {
                                    leftPkg = item.packageName
                                    if (rightPkg == item.packageName) rightPkg = null
                                    pickingLeft = false
                                } else {
                                    rightPkg = item.packageName
                                    if (leftPkg == item.packageName) leftPkg = null
                                }
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (item.icon != null) {
                            Image(
                                bitmap = item.icon,
                                contentDescription = item.label,
                                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)),
                            )
                        } else {
                            Icon(Icons.Rounded.Apps, contentDescription = item.label, tint = style.textSecondary, modifier = Modifier.size(32.dp))
                        }
                        Text(
                            text = item.label,
                            color = style.textPrimary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Нижняя панель действий: крупный выход из сплита + запуск новой пары
            val canLaunch = !leftPkg.isNullOrBlank() && !rightPkg.isNullOrBlank() && leftPkg != rightPkg
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isSplitActive) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x33EF4444))
                            .border(1.dp, Color(0x66EF4444), RoundedCornerShape(12.dp))
                            .clickable(onClick = onExitSplit),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Выйти из сплит-скрина",
                            color = Color(0xFFFCA5A5),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (canLaunch) style.accent else Color(0x22FFFFFF))
                        .clickable(enabled = canLaunch) {
                            onLaunchSplit(leftPkg!!, rightPkg!!, leftRatio)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val pct = (leftRatio * 100).toInt()
                    Text(
                        text = if (canLaunch) "Открыть $pct / ${100 - pct}" else "Выберите два приложения",
                        color = if (canLaunch) style.onAccent else style.textSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SplitSlotChip(
    title: String,
    app: SplitCandidate?,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val style = LocalAutoLauncherStyle.current
    Row(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) style.accent.copy(alpha = 0.16f)
                else if (style.isLight) Color(0x100F172A) else Color(0x14FFFFFF),
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) style.accent else Color.Transparent,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (app?.icon != null) {
            Image(
                bitmap = app.icon,
                contentDescription = app.label,
                modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)),
            )
        } else {
            Icon(Icons.Rounded.VerticalSplit, contentDescription = null, tint = style.textSecondary, modifier = Modifier.size(24.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = style.textSecondary, fontSize = 10.sp)
            Text(
                text = app?.label ?: "Не выбрано",
                color = style.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TaskbarIconBtn(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val style = LocalAutoLauncherStyle.current
    val interactionSource = remember { MutableInteractionSource() }
    val activeBg = when {
        !isActive -> Color.Transparent
        style.isLightAccent -> Color(0x26FFFFFF)
        else -> style.accent.copy(alpha = 0.22f)
    }
    val iconTint = when {
        !isActive -> style.textSecondary
        style.isLightAccent -> style.textPrimary
        else -> style.accent
    }
    val slotHeight = if (compact) 32.dp else 40.dp
    val boxSize = if (compact) 30.dp else 38.dp
    val iconSize = if (compact) 19.dp else 21.dp
    // Полная ширина дока кликабельна, без квадратных рамок и тяжёлого ховера.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(slotHeight)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(boxSize)
                .clip(RoundedCornerShape(if (compact) 9.dp else 11.dp))
                .background(activeBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
