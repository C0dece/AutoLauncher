package com.autolauncher.ui

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.media.AudioManager
import android.net.wifi.WifiManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.graphics.drawable.toBitmap
import com.autolauncher.core.model.DockPosition
import com.autolauncher.core.model.GridPreset
import com.autolauncher.core.model.LauncherSettings
import com.autolauncher.core.model.StatusBarItem
import com.autolauncher.core.model.ThemeTone
import com.autolauncher.core.model.WidgetPlacement
import com.autolauncher.core.model.WidgetType
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.core.theme.autoLauncherGlass
import com.autolauncher.core.util.AppDiscovery
import com.autolauncher.core.util.GridLayoutMath
import com.autolauncher.core.util.RecentAppsTracker
import com.autolauncher.core.util.SystemUtils
import com.autolauncher.maphost.EmbeddedActivityHost
import com.autolauncher.maphost.MapHostCard
import com.autolauncher.maphost.VirtualDisplayBridge
import com.autolauncher.media.MediaState
import com.autolauncher.media.MediaWidgetCard
import com.autolauncher.shade.ShadeController
import com.autolauncher.shade.ShadeOverlayPanel
import com.autolauncher.shade.ShadeOverlayService
import com.autolauncher.telemetry.TelemetryData
import com.autolauncher.telemetry.TelemetryStatus
import kotlinx.coroutines.Dispatchers
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LauncherScreen(
    settings: LauncherSettings,
    telemetry: TelemetryData,
    media: MediaState,
    shadeOpen: Boolean,
    freeformEnabled: Boolean,
    obdSupported: Boolean,
    edition: String,
    versionName: String,
    defaultGistToken: String = "",
    mapSlotBounds: Rect? = null,
    onMapSlotBoundsChanged: (Rect?) -> Unit = {},
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onLaunchMap: (String, Rect?) -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaSeek: (Long) -> Unit,
    onSelectMediaSession: (String) -> Unit,
    onReconnectObd: () -> Unit,
    onOpenShade: () -> Unit,
    onCloseShade: () -> Unit,
    onScreenOff: () -> Unit,
    onBringToFront: () -> Unit = {},
    onHideMap: () -> Unit = {},
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    val pagerScope = rememberCoroutineScope()
    var showSettings by remember { mutableStateOf(false) }
    var settingsInitialTab by remember { mutableIntStateOf(0) }
    var showAppDrawer by remember { mutableStateOf(false) }
    var showWidgetPicker by remember { mutableStateOf(false) }
    var showRecents by remember { mutableStateOf(false) }
    var showLogbook by remember { mutableStateOf(false) }
    var editLayoutMode by remember { mutableStateOf(false) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> ShadeController.setLauncherForeground(true)
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> ShadeController.setLauncherForeground(false)
                else -> Unit
            }
        }
        ShadeController.setLauncherForeground(true)
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            ShadeController.setLauncherForeground(false)
        }
    }

    LaunchedEffect(Unit) {
        ShadeController.openSettingsTabRequests.collect { tabIndex ->
            showAppDrawer = false
            showRecents = false
            showLogbook = false
            editLayoutMode = false
            settingsInitialTab = tabIndex
            showSettings = true
        }
    }
    var configuringWidgetId by remember { mutableStateOf<String?>(null) }

    // Полноэкранный сплит-скрин (как в Teyes CC4 Pro) с перетаскиваемой полосой 25/50/75
    var splitModeActive by remember { mutableStateOf(false) }
    var splitLeftPkg by remember { mutableStateOf("") }
    var splitRightPkg by remember { mutableStateOf("") }
    var pickingSplitSide by remember { mutableStateOf<String?>(null) } // "left" | "right"

    val enterEditMode: () -> Unit = {
        showSettings = false
        showAppDrawer = false
        showRecents = false
        showLogbook = false
        splitModeActive = false
        editLayoutMode = true
        if (!settings.customGridEnabled) {
            onUpdateSettings { it.copy(customGridEnabled = true) }
        }
    }

    val pageCount = remember(settings.widgetPlacements, settings.pageCount) {
        maxOf(
            settings.pageCount,
            (settings.widgetPlacements.maxOfOrNull { it.page } ?: 0) + 1,
        ).coerceIn(1, 8)
    }
    val pagerState = rememberPagerState(pageCount = { pageCount })

    val embeddedHostSupported = remember(context) {
        EmbeddedActivityHost.isSupported(context)
    }
    var appWidgetHostReady by remember { mutableStateOf(false) }
    val appWidgetHost = remember(context) {
        android.appwidget.AppWidgetHost(context.applicationContext, 1042)
    }
    val appWidgetManager = remember(context) {
        android.appwidget.AppWidgetManager.getInstance(context.applicationContext)
    }
    DisposableEffect(appWidgetHost) {
        runCatching { appWidgetHost.startListening() }
        appWidgetHostReady = true
        onDispose { runCatching { appWidgetHost.stopListening() } }
    }

    // Когда используется Freeform (без ActivityView) и открыт оверлей/конструктор/другая страница —
    // скрываем Freeform-окно карты. Для нативного ActivityView ничего скрывать не нужно:
    // окно само живёт внутри виджета и плавно уезжает вместе со страницей.
    val isMapObscured = freeformEnabled && !embeddedHostSupported && (
        showSettings ||
            showAppDrawer ||
            showWidgetPicker ||
            configuringWidgetId != null ||
            editLayoutMode ||
            pagerState.currentPage != 0 ||
            pagerState.isScrollInProgress
        )
    var hadObscured by remember { mutableStateOf(false) }
    LaunchedEffect(isMapObscured, mapSlotBounds) {
        if (isMapObscured) {
            hadObscured = true
            onHideMap()
            onBringToFront()
        } else if (hadObscured) {
            hadObscured = false
            val bounds = mapSlotBounds
            val activeMapPkg = settings.widgetPlacements
                .firstOrNull { it.type == WidgetType.MAP_HOST }
                ?.activePackage
                ?.takeIf { it.isNotBlank() }
                ?: settings.defaultNavPackage
            if (bounds != null && !bounds.isEmpty && activeMapPkg.isNotBlank()) {
                delay(120L)
                onLaunchMap(activeMapPkg, bounds)
            }
        }
    }

    val bgBrush = Brush.verticalGradient(
        colors = listOf(style.background, style.backgroundBottom),
    )

    // Пользовательские обои (декодируются на Dispatchers.IO с ограничением до 1280×720)
    var wallpaperBitmap by remember(style.wallpaperPath) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(style.wallpaperPath) {
        val path = style.wallpaperPath
        if (path.isBlank()) {
            wallpaperBitmap = null
        } else {
            wallpaperBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(path)
                    if (!file.exists()) return@runCatching null
                    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeFile(path, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > 1280 && bounds.outHeight / sample > 720) sample *= 2
                    val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
                    android.graphics.BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }

    val handleRecents: () -> Unit = {
        showSettings = false
        showAppDrawer = false
        showLogbook = false
        showRecents = !showRecents
    }
    val openSystemRecents: () -> Unit = {
        pagerScope.launch(Dispatchers.IO) {
            VirtualDisplayBridge.exec("input keyevent 187")
        }
    }

    val launchPkg: (String) -> Unit = { pkg ->
        pagerScope.launch(Dispatchers.IO) {
            SystemUtils.launchOnMainDisplay(context, pkg)
        }
    }

    val isSplitMode = splitModeActive

    val handleBack: () -> Unit = {
        when {
            shadeOpen -> onCloseShade()
            pickingSplitSide != null -> pickingSplitSide = null
            configuringWidgetId != null -> configuringWidgetId = null
            showWidgetPicker -> showWidgetPicker = false
            showLogbook -> showLogbook = false
            showRecents -> showRecents = false
            showAppDrawer -> showAppDrawer = false
            showSettings -> showSettings = false
            editLayoutMode -> editLayoutMode = false
            splitModeActive -> {
                splitModeActive = false
                pickingSplitSide = null
            }
            pagerState.currentPage != 0 -> pagerScope.launch { pagerState.animateScrollToPage(0) }
            else -> pagerScope.launch(Dispatchers.IO) {
                VirtualDisplayBridge.exec("input keyevent 4")
            }
        }
    }

    val toggleSplitScreen: () -> Unit = {
        if (splitModeActive) {
            splitModeActive = false
            pickingSplitSide = null
        } else {
            val mapWidget = settings.widgetPlacements.firstOrNull { it.type == WidgetType.MAP_HOST }
            val left = mapWidget?.activePackage?.takeIf { it.isNotBlank() }
                ?: settings.defaultNavPackage.takeIf { it.isNotBlank() }
            val candidates = (
                AppDiscovery.discoverMapApps(context, loadIcons = false).map { it.packageName } +
                    AppDiscovery.discoverMediaApps(context, loadIcons = false).map { it.packageName } +
                    AppDiscovery.discoverLaunchableApps(context, loadIcons = false).map { it.packageName }
                ).distinct()
            val resolvedLeft = left ?: candidates.firstOrNull().orEmpty()
            val resolvedRight = candidates.firstOrNull { it != resolvedLeft }.orEmpty()
            splitLeftPkg = resolvedLeft
            splitRightPkg = resolvedRight
            editLayoutMode = false
            splitModeActive = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush),
    ) {
        if (wallpaperBitmap != null) {
            Image(
                bitmap = wallpaperBitmap!!,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = style.wallpaperDim.coerceIn(0f, 0.85f))),
            )
        } else if (!style.isLight) {
            Image(
                painter = androidx.compose.ui.res.painterResource(id = R.drawable.default_wallpaper),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (style.wallpaperDim * 0.65f).coerceIn(0.12f, 0.6f))),
            )
        }
        if (style.glowEnabled) {
            val baseGlow = (style.glowIntensity * 0.42f).coerceIn(0.06f, 0.24f)
            val (c1, c2) = when (style.bgGlowStyle) {
                1 -> Offset(640f, 360f) to Offset(640f, 360f)
                2 -> Offset(60f, 60f) to Offset(1220f, 660f)
                else -> Offset(420f, -40f) to Offset(940f, 340f)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                style.glowPrimary.copy(alpha = baseGlow * 0.58f),
                                Color.Transparent,
                            ),
                            center = c1,
                            radius = 700f,
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                style.glowSecondary.copy(alpha = baseGlow * 0.80f),
                                Color.Transparent,
                            ),
                            center = c2,
                            radius = 660f,
                        ),
                    ),
            )
        }
        val topBarOverlayActive by ShadeController.overlayActive.collectAsState()
        val mainContent: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier = modifier.fillMaxSize()) {
                if (topBarOverlayActive) {
                    Spacer(modifier = Modifier.height(ShadeOverlayService.STATUS_BAR_HEIGHT_DP.dp))
                } else {
                    LauncherStatusBar(
                        settings = settings,
                        telemetry = telemetry,
                        editMode = editLayoutMode,
                        splitActive = isSplitMode,
                        onToggleEdit = { editLayoutMode = !editLayoutMode },
                        onOpenPicker = { showWidgetPicker = true },
                        onOpenShade = onOpenShade,
                        onOpenApps = {
                            showSettings = false; showRecents = false; showLogbook = false
                            showAppDrawer = !showAppDrawer
                        },
                        onOpenSettings = {
                            showAppDrawer = false; showRecents = false; showLogbook = false
                            showSettings = !showSettings
                        },
                        onOpenObdPage = {
                            showSettings = false; showAppDrawer = false; showRecents = false; showLogbook = false; splitModeActive = false
                            pagerScope.launch { pagerState.animateScrollToPage(1) }
                        },
                        onOpenMaps = {
                            val mapPkg = settings.widgetPlacements.firstOrNull { it.type == WidgetType.MAP_HOST }?.activePackage
                                ?.takeIf { it.isNotBlank() } ?: settings.defaultNavPackage
                            if (mapPkg.isNotBlank()) launchPkg(mapPkg)
                        },
                    )
                }

                // Полноэкранные разделы ВСЕГДА внутри mainContent — правый док НЕ скрывается (как в Stitch!)
                when {
                    showSettings -> {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            SettingsOverlay(
                                settings = settings,
                                edition = edition,
                                versionName = versionName,
                                obdSupported = obdSupported,
                                defaultGistToken = defaultGistToken,
                                initialTab = settingsInitialTab,
                                onUpdateSettings = onUpdateSettings,
                                onReconnectObd = onReconnectObd,
                                onClose = { showSettings = false },
                                onEnterEditMode = enterEditMode,
                            )
                        }
                    }

                    showAppDrawer -> {
                        val pinnedPackages = remember(settings.widgetPlacements) {
                            settings.widgetPlacements
                                .filter { it.type == WidgetType.APP_SHORTCUT }
                                .mapNotNull { it.appPackage }
                                .toSet()
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            AppDrawerOverlay(
                                pinnedPackages = pinnedPackages,
                                dockPackages = settings.dockPackages.toSet(),
                                onLaunchApp = { pkg ->
                                    showAppDrawer = false
                                    launchPkg(pkg)
                                },
                                onToggleDock = { app ->
                                    onUpdateSettings { s ->
                                        val next = if (app.packageName in s.dockPackages) {
                                            s.dockPackages - app.packageName
                                        } else {
                                            (s.dockPackages + app.packageName).take(5)
                                        }
                                        s.copy(dockPackages = next)
                                    }
                                },
                                onPinShortcut = { app ->
                                    val id = "w_app_${app.packageName.hashCode()}"
                                    onUpdateSettings { s ->
                                        if (s.widgetPlacements.any { it.id == id || it.appPackage == app.packageName }) {
                                            s.copy(
                                                widgetPlacements = s.widgetPlacements.filterNot {
                                                    it.id == id || it.appPackage == app.packageName
                                                }
                                            )
                                        } else {
                                            val targetPage = pagerState.currentPage.coerceAtLeast(1)
                                            val slot = GridLayoutMath.findFreeSpot(
                                                placements = s.widgetPlacements,
                                                preferredPage = targetPage,
                                                cols = s.gridPreset.cols,
                                                rows = s.gridPreset.rows,
                                                colSpan = 1,
                                                rowSpan = 1,
                                            )
                                            s.copy(
                                                widgetPlacements = s.widgetPlacements + WidgetPlacement(
                                                    id = id,
                                                    type = WidgetType.APP_SHORTCUT,
                                                    page = slot.first,
                                                    col = slot.second,
                                                    row = slot.third,
                                                    colSpan = 1,
                                                    rowSpan = 1,
                                                    appPackage = app.packageName,
                                                    appLabel = app.label,
                                                )
                                            )
                                        }
                                    }
                                },
                                onClose = { showAppDrawer = false },
                            )
                        }
                    }

                    showRecents -> {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            RecentsOverlay(
                                onLaunchApp = launchPkg,
                                onSystemRecents = openSystemRecents,
                                onClose = { showRecents = false },
                            )
                        }
                    }

                    showLogbook -> {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            ObdLogbookOverlay(
                                telemetry = telemetry,
                                obdEnabled = settings.obdEnabled,
                                obdSupported = obdSupported,
                                onReconnectObd = onReconnectObd,
                                onClose = { showLogbook = false },
                            )
                        }
                    }

                    splitModeActive -> {
                        SplitScreenHost(
                            leftPackage = splitLeftPkg,
                            rightPackage = splitRightPkg,
                            onPickLeftApp = { pickingSplitSide = "left" },
                            onPickRightApp = { pickingSplitSide = "right" },
                            onSelectLeftApp = { splitLeftPkg = it },
                            onSelectRightApp = { splitRightPkg = it },
                            onExitSplit = {
                                splitModeActive = false
                                pickingSplitSide = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )
                    }

                    else -> {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    userScrollEnabled = !editLayoutMode,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) { page ->
                    val pageWidgets = settings.widgetPlacements.filter { it.page == page }
                    val mapWidget = settings.widgetPlacements.firstOrNull { it.type == WidgetType.MAP_HOST }
                    val mediaWidget = settings.widgetPlacements.firstOrNull { it.type == WidgetType.MEDIA }
                    if (page == 0 && !editLayoutMode && !settings.customGridEnabled) {
                        Cc4HomePage(
                            telemetry = telemetry,
                            media = media,
                            obdEnabled = settings.obdEnabled,
                            defaultNavPackage = mapWidget?.activePackage?.takeIf { it.isNotBlank() } ?: settings.defaultNavPackage,
                            freeformEnabled = freeformEnabled,
                            mapWidgetId = mapWidget?.id ?: "w_map",
                            mapPinnedPackages = mapWidget?.pinnedPackages ?: emptyList(),
                            onSlotBoundsChanged = onMapSlotBoundsChanged,
                            onLaunchMap = onLaunchMap,
                            onSelectNavPackage = { pkg ->
                                val targetId = mapWidget?.id ?: "w_map"
                                onUpdateSettings { s ->
                                    s.copy(
                                        defaultNavPackage = pkg,
                                        widgetPlacements = s.widgetPlacements.map { w ->
                                            if (w.id == targetId) w.copy(activePackage = pkg) else w
                                        },
                                    )
                                }
                            },
                            onConfigureMapApps = { configuringWidgetId = mapWidget?.id ?: "w_map" },
                            onConfigureMediaApps = { configuringWidgetId = mediaWidget?.id ?: "w_media" },
                            onMediaPrev = onMediaPrev,
                            onMediaPlayPause = onMediaPlayPause,
                            onMediaNext = onMediaNext,
                            onMediaSeek = onMediaSeek,
                            onSelectMediaSession = onSelectMediaSession,
                            onReconnectObd = onReconnectObd,
                            onOpenObdPage = { pagerScope.launch { pagerState.animateScrollToPage(1) } },
                            onToggleSplit = toggleSplitScreen,
                            onLaunchPackage = launchPkg,
                            onEnterEditMode = enterEditMode,
                        )
                    } else if (page == 1 && !editLayoutMode && !settings.customGridEnabled) {
                        Cc4TelemetryPage(
                            telemetry = telemetry,
                            obdEnabled = settings.obdEnabled,
                            obdSupported = obdSupported,
                            onReconnectObd = onReconnectObd,
                            onOpenLogbook = { showLogbook = true },
                        )
                    } else {
                    WidgetGridPage(
                        cols = settings.gridPreset.cols,
                        rows = settings.gridPreset.rows,
                        widgets = pageWidgets,
                        allPlacements = settings.widgetPlacements,
                        page = page,
                        pageCount = pageCount,
                        editMode = editLayoutMode,
                        telemetry = telemetry,
                        media = media,
                        themeTone = settings.themeTone,
                        obdEnabled = settings.obdEnabled,
                        defaultNavPackage = settings.defaultNavPackage,
                        defaultMediaPackage = settings.defaultMediaPackage,
                        freeformEnabled = freeformEnabled,
                        obdSupported = obdSupported,
                        appWidgetHost = if (appWidgetHostReady) appWidgetHost else null,
                        appWidgetManager = appWidgetManager,
                        onSlotBoundsChanged = onMapSlotBoundsChanged,
                        onLaunchMap = onLaunchMap,
                        onSelectNavPackage = { widgetId, pkg ->
                            onUpdateSettings { s ->
                                s.copy(
                                    defaultNavPackage = pkg,
                                    widgetPlacements = s.widgetPlacements.map { w ->
                                        if (w.id == widgetId) w.copy(activePackage = pkg) else w
                                    },
                                )
                            }
                        },
                        onConfigureWidgetApps = { widgetId ->
                            configuringWidgetId = widgetId
                        },
                        onMediaPrev = onMediaPrev,
                        onMediaPlayPause = onMediaPlayPause,
                        onMediaNext = onMediaNext,
                        onMediaSeek = onMediaSeek,
                        onSelectMediaSession = onSelectMediaSession,
                        onReconnectObd = onReconnectObd,
                        onToggleTheme = {
                            val next = if (settings.themeTone == ThemeTone.LIGHT) ThemeTone.GRAPHITE else ThemeTone.LIGHT
                            onUpdateSettings { it.copy(themeTone = next) }
                        },
                        onOpenShade = onOpenShade,
                        onOpenSettings = { showSettings = true },
                        onOpenObdPage = { pagerScope.launch { pagerState.animateScrollToPage(1) } },
                        onLaunchPackage = { pkg ->
                            context.packageManager.getLaunchIntentForPackage(pkg)?.let { intent ->
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            }
                        },
                        onUpdatePlacement = { id, col, row, colSpan, rowSpan ->
                            onUpdateSettings { s ->
                                val target = s.widgetPlacements.firstOrNull { it.id == id } ?: return@onUpdateSettings s
                                if (!GridLayoutMath.canPlace(
                                        placements = s.widgetPlacements,
                                        page = target.page,
                                        col = col,
                                        row = row,
                                        colSpan = colSpan,
                                        rowSpan = rowSpan,
                                        cols = s.gridPreset.cols,
                                        rows = s.gridPreset.rows,
                                        excludeId = id,
                                    )
                                ) {
                                    s
                                } else {
                                    s.copy(
                                        widgetPlacements = s.widgetPlacements.map { w ->
                                            if (w.id != id) w else w.copy(col = col, row = row, colSpan = colSpan, rowSpan = rowSpan)
                                        },
                                    )
                                }
                            }
                        },
                        onMoveWidgetToPage = { id, delta ->
                            val targetPage = (page + delta).coerceIn(0, pageCount - 1)
                            if (targetPage != page) {
                                onUpdateSettings { s ->
                                    val target = s.widgetPlacements.firstOrNull { it.id == id } ?: return@onUpdateSettings s
                                    val spot = GridLayoutMath.findFreeSpot(
                                        placements = s.widgetPlacements.filterNot { it.id == id },
                                        preferredPage = targetPage,
                                        cols = s.gridPreset.cols,
                                        rows = s.gridPreset.rows,
                                        colSpan = target.colSpan.coerceAtMost(s.gridPreset.cols),
                                        rowSpan = target.rowSpan.coerceAtMost(s.gridPreset.rows),
                                    )
                                    s.copy(
                                        widgetPlacements = s.widgetPlacements.map { w ->
                                            if (w.id != id) w else w.copy(page = spot.first, col = spot.second, row = spot.third)
                                        },
                                        pageCount = maxOf(s.pageCount, spot.first + 1).coerceIn(1, 8),
                                    )
                                }
                                pagerScope.launch { pagerState.animateScrollToPage(targetPage) }
                            }
                        },
                        onDeleteWidget = { id ->
                            val deleted = settings.widgetPlacements.firstOrNull { it.id == id }
                            if (deleted?.appWidgetId != null) {
                                runCatching { appWidgetHost.deleteAppWidgetId(deleted.appWidgetId!!) }
                            }
                            onUpdateSettings { s ->
                                s.copy(widgetPlacements = s.widgetPlacements.filterNot { it.id == id })
                            }
                        },
                        onEmptyCellClick = { showWidgetPicker = true },
                        onEnterEditMode = enterEditMode,
                    )
                    }
                }

                if (editLayoutMode) {
                    // Нижняя панель конструктора: только виджеты и управление/навигация экранами (тема и сетка — в настройках)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(style.accent)
                                .clickable { showWidgetPicker = true }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = style.onAccent, modifier = Modifier.size(18.dp))
                            Text("Виджет", color = style.onAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (pageCount > 1) {
                            Row(
                                modifier = Modifier
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(style.pillBg)
                                    .border(1.dp, style.borderSubtle, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                IconButton(
                                    onClick = {
                                        val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                        pagerScope.launch { pagerState.animateScrollToPage(prev) }
                                    },
                                    enabled = pagerState.currentPage > 0,
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Предыдущий экран",
                                        tint = if (pagerState.currentPage > 0) style.textPrimary else style.textMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Text(
                                    text = "${pagerState.currentPage + 1} / $pageCount",
                                    color = style.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                )
                                IconButton(
                                    onClick = {
                                        val next = (pagerState.currentPage + 1).coerceAtMost(pageCount - 1)
                                        pagerScope.launch { pagerState.animateScrollToPage(next) }
                                    },
                                    enabled = pagerState.currentPage < pageCount - 1,
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "Следующий экран",
                                        tint = if (pagerState.currentPage < pageCount - 1) style.textPrimary else style.textMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        if (pageCount < 8) {
                            Row(
                                modifier = Modifier
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(style.pillBg)
                                    .border(1.dp, style.borderSubtle, RoundedCornerShape(999.dp))
                                    .clickable {
                                        val nextCount = (pageCount + 1).coerceAtMost(8)
                                        onUpdateSettings { it.copy(pageCount = nextCount, customGridEnabled = true) }
                                        pagerScope.launch { pagerState.animateScrollToPage(nextCount - 1) }
                                    }
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.ViewCarousel, contentDescription = null, tint = style.textPrimary, modifier = Modifier.size(17.dp))
                                Text("+ Экран", color = style.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                        if (pageCount > 1) {
                            Row(
                                modifier = Modifier
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(style.pillBg)
                                    .border(1.dp, style.borderSubtle, RoundedCornerShape(999.dp))
                                    .clickable {
                                        val removePage = pagerState.currentPage
                                        val nextCount = (pageCount - 1).coerceAtLeast(1)
                                        val targetPage = removePage.coerceAtMost(nextCount - 1)
                                        onUpdateSettings { s ->
                                            val updatedPlacements = s.widgetPlacements
                                                .filterNot { it.page == removePage }
                                                .map { w ->
                                                    if (w.page > removePage) w.copy(page = w.page - 1) else w
                                                }
                                            s.copy(
                                                pageCount = nextCount,
                                                widgetPlacements = updatedPlacements,
                                            )
                                        }
                                        pagerScope.launch { pagerState.animateScrollToPage(targetPage) }
                                    }
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, tint = style.textPrimary, modifier = Modifier.size(17.dp))
                                Text("Удалить экран", color = style.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(style.pillBg)
                                .border(1.dp, style.borderSubtle, RoundedCornerShape(999.dp))
                                .clickable {
                                    val page = pagerState.currentPage
                                    onUpdateSettings { s ->
                                        s.copy(widgetPlacements = s.widgetPlacements.filterNot { it.page == page })
                                    }
                                }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = style.textPrimary, modifier = Modifier.size(17.dp))
                            Text("Очистить", color = style.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        Row(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(style.accent)
                                .clickable { editLayoutMode = false }
                                .padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = style.onAccent, modifier = Modifier.size(18.dp))
                            Text("Готово", color = style.onAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                // Индикатор страниц в стиле Teyes CC4 Pro (чистые круглые точки)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(pageCount) { idx ->
                        val isCurrent = pagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    pagerScope.launch { pagerState.animateScrollToPage(idx) }
                                }
                                .padding(horizontal = 5.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isCurrent) 9.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(if (isCurrent) Color.White else Color.White.copy(alpha = 0.35f)),
                            )
                        }
                    }
                }
                }
                }
                }
            }
        }

        val openMapsFromDock: () -> Unit = {
            val mapPkg = settings.widgetPlacements.firstOrNull { it.type == WidgetType.MAP_HOST }?.activePackage
                ?.takeIf { it.isNotBlank() } ?: settings.defaultNavPackage
            if (mapPkg.isNotBlank()) launchPkg(mapPkg) else showAppDrawer = true
        }
        val openMusicFromDock: () -> Unit = {
            val musicPkg = media.sourcePackage.takeIf { it.isNotBlank() }
                ?: AppDiscovery.discoverMediaApps(context, loadIcons = false).firstOrNull()?.packageName
            if (!musicPkg.isNullOrBlank()) launchPkg(musicPkg) else showAppDrawer = true
        }
        val openContactsFromDock: () -> Unit = {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                    type = android.provider.ContactsContract.Contacts.CONTENT_TYPE
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }.onFailure { showAppDrawer = true }
        }
        val openDialerFromDock: () -> Unit = {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { showAppDrawer = true }
        }
        val dockHome: () -> Unit = {
            showSettings = false; showAppDrawer = false; showRecents = false; showLogbook = false
            splitModeActive = false; pickingSplitSide = null
            pagerScope.launch { pagerState.animateScrollToPage(0) }
        }

        val dockOverlayActive by DockController.overlayActive.collectAsState()
        val pendingDockAction by DockController.pendingAction.collectAsState()
        LaunchedEffect(showRecents, showAppDrawer, splitModeActive, showSettings) {
            DockController.setActiveSlot(
                when {
                    showRecents -> DockAction.RECENTS
                    showAppDrawer -> DockAction.APPS
                    splitModeActive -> DockAction.SPLIT
                    showSettings -> DockAction.SETTINGS
                    else -> DockAction.HOME
                },
            )
        }
        fun handleDockAction(action: DockAction) {
            when (action) {
                DockAction.HOME -> dockHome()
                DockAction.BACK -> handleBack()
                DockAction.RECENTS -> {
                    showSettings = false; showAppDrawer = false; showLogbook = false
                    showRecents = !showRecents
                }
                DockAction.APPS -> {
                    showSettings = false; showRecents = false; showLogbook = false
                    showAppDrawer = !showAppDrawer
                }
                DockAction.SPLIT -> {
                    showSettings = false; showAppDrawer = false; showRecents = false; showLogbook = false
                    toggleSplitScreen()
                }
                DockAction.SETTINGS -> {
                    showAppDrawer = false; showRecents = false; showLogbook = false
                    showSettings = !showSettings
                }
                else -> Unit
            }
        }
        LaunchedEffect(pendingDockAction) {
            val action = DockController.consumePendingAction() ?: return@LaunchedEffect
            handleDockAction(action)
        }
        LaunchedEffect(Unit) {
            DockController.actions.collect { action ->
                DockController.consumePendingAction()
                handleDockAction(action)
            }
        }

        when (settings.dockPosition) {
            DockPosition.RIGHT -> Row(modifier = Modifier.fillMaxSize()) {
                mainContent(Modifier.weight(1f))
                // Всегда резервируем ширину под AlwaysOnDockService (58.dp), чтобы старый LauncherDock не мигал при загрузке.
                Spacer(modifier = Modifier.width(DockController.DOCK_WIDTH_DP.dp).fillMaxHeight())
            }

            DockPosition.LEFT -> Row(modifier = Modifier.fillMaxSize()) {
                LauncherDock(
                    vertical = true,
                    dockPackages = settings.dockPackages,
                    activeDrawer = showAppDrawer,
                    activeRecents = showRecents,
                    activeSplit = splitModeActive,
                    activeSettings = showSettings,
                    onHome = dockHome,
                    onBack = handleBack,
                    onRecents = handleRecents,
                    onMaps = openMapsFromDock,
                    onMusic = openMusicFromDock,
                    onContacts = openContactsFromDock,
                    onCall = openDialerFromDock,
                    onSplit = { showSettings = false; showAppDrawer = false; showRecents = false; showLogbook = false; toggleSplitScreen() },
                    onSettings = { showAppDrawer = false; showRecents = false; showLogbook = false; showSettings = !showSettings },
                )
                mainContent(Modifier.weight(1f))
            }

            DockPosition.BOTTOM -> Column(modifier = Modifier.fillMaxSize()) {
                mainContent(Modifier.weight(1f))
                LauncherDock(
                    vertical = false,
                    dockPackages = settings.dockPackages,
                    activeDrawer = showAppDrawer,
                    activeRecents = showRecents,
                    activeSplit = splitModeActive,
                    activeSettings = showSettings,
                    onHome = dockHome,
                    onBack = handleBack,
                    onRecents = handleRecents,
                    onMaps = openMapsFromDock,
                    onMusic = openMusicFromDock,
                    onContacts = openContactsFromDock,
                    onCall = openDialerFromDock,
                    onSplit = { showSettings = false; showAppDrawer = false; showRecents = false; showLogbook = false; toggleSplitScreen() },
                    onSettings = { showAppDrawer = false; showRecents = false; showLogbook = false; showSettings = !showSettings },
                )
            }

            DockPosition.HIDDEN -> mainContent(Modifier.fillMaxSize())
        }

        ShadeOverlayPanel(
            visible = shadeOpen,
            themeTone = settings.themeTone,
            media = media,
            shadeTilesOrder = settings.shadeTilesOrder,
            shadeTilesEnabled = settings.shadeTilesEnabled,
            onToggleTheme = {
                val next = if (settings.themeTone == ThemeTone.LIGHT) ThemeTone.GRAPHITE else ThemeTone.LIGHT
                onUpdateSettings { it.copy(themeTone = next) }
            },
            onMediaPrev = onMediaPrev,
            onMediaPlayPause = onMediaPlayPause,
            onMediaNext = onMediaNext,
            onScreenOff = onScreenOff,
            onOpenConstructor = {
                showAppDrawer = false; showRecents = false; showLogbook = false; editLayoutMode = false
                settingsInitialTab = ShadeOverlayService.SHADE_SETTINGS_TAB_INDEX
                showSettings = true
            },
            onOpenSettings = {
                showAppDrawer = false; showRecents = false; showLogbook = false
                settingsInitialTab = 0
                showSettings = true
            },
            onSelectMediaSource = onSelectMediaSession,
            onClose = onCloseShade,
        )

        // (Полноэкранные AppDrawer/Recents/Logbook/Settings рендерятся внутри mainContent — док всегда виден!)

        if (showWidgetPicker) {
            val contactPicker = androidx.activity.compose.rememberLauncherForActivityResult(
                contract = androidx.activity.result.contract.ActivityResultContracts.PickContact(),
            ) { contactUri ->
                if (contactUri != null) {
                    val info = runCatching {
                        context.contentResolver.query(contactUri, null, null, null, null)?.use { c ->
                            if (!c.moveToFirst()) return@use null
                            val idIdx = c.getColumnIndex(android.provider.ContactsContract.Contacts._ID)
                            val nameIdx = c.getColumnIndex(android.provider.ContactsContract.Contacts.DISPLAY_NAME)
                            val contactId = if (idIdx >= 0) c.getString(idIdx) else return@use null
                            val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty() else "Контакт"
                            val phone = context.contentResolver.query(
                                android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                                arrayOf(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER),
                                "${android.provider.ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                                arrayOf(contactId),
                                null,
                            )?.use { pc ->
                                if (pc.moveToFirst()) pc.getString(0) else null
                            }
                            if (!phone.isNullOrBlank()) name to phone else null
                        }
                    }.getOrNull()
                    if (info != null) {
                        val (cName, cPhone) = info
                        val id = "w_contact_${System.currentTimeMillis() % 100000}"
                        onUpdateSettings { s ->
                            val slot = GridLayoutMath.findFreeSpot(
                                placements = s.widgetPlacements,
                                preferredPage = pagerState.currentPage,
                                cols = s.gridPreset.cols,
                                rows = s.gridPreset.rows,
                                colSpan = 1,
                                rowSpan = 1,
                            )
                            s.copy(
                                widgetPlacements = s.widgetPlacements + WidgetPlacement(
                                    id = id,
                                    type = WidgetType.CONTACT_SHORTCUT,
                                    page = slot.first,
                                    col = slot.second,
                                    row = slot.third,
                                    colSpan = 1,
                                    rowSpan = 1,
                                    appPackage = cPhone,
                                    appLabel = cName,
                                ),
                                pageCount = maxOf(s.pageCount, slot.first + 1).coerceIn(1, 8),
                                customGridEnabled = true,
                            )
                        }
                        showWidgetPicker = false
                    }
                }
            }
            val contactsPermLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
            ) { granted ->
                if (granted) contactPicker.launch(null)
            }
            var pendingWidgetBindId by remember { mutableStateOf<Int?>(null) }
            var pendingWidgetBindInfo by remember { mutableStateOf<android.appwidget.AppWidgetProviderInfo?>(null) }
            val addBoundAppWidget: (Int, android.appwidget.AppWidgetProviderInfo) -> Unit = { wid, info ->
                val densityDpi = context.resources.displayMetrics.density
                val estCol = (info.minWidth / (100f * densityDpi)).roundToInt().coerceIn(2, settings.gridPreset.cols)
                val estRow = (info.minHeight / (100f * densityDpi)).roundToInt().coerceIn(2, settings.gridPreset.rows)
                val id = "w_sys_${wid}"
                onUpdateSettings { s ->
                    val spot = GridLayoutMath.findFreeSpot(
                        placements = s.widgetPlacements,
                        preferredPage = pagerState.currentPage,
                        cols = s.gridPreset.cols,
                        rows = s.gridPreset.rows,
                        colSpan = estCol.coerceAtMost(s.gridPreset.cols),
                        rowSpan = estRow.coerceAtMost(s.gridPreset.rows),
                    )
                    s.copy(
                        widgetPlacements = s.widgetPlacements + WidgetPlacement(
                            id = id,
                            type = WidgetType.APP_WIDGET,
                            page = spot.first,
                            col = spot.second,
                            row = spot.third,
                            colSpan = estCol.coerceAtMost(s.gridPreset.cols),
                            rowSpan = estRow.coerceAtMost(s.gridPreset.rows),
                            appPackage = info.provider.packageName,
                            appLabel = info.loadLabel(context.packageManager).orEmpty(),
                            appWidgetId = wid,
                        ),
                        pageCount = maxOf(s.pageCount, spot.first + 1).coerceIn(1, 8),
                        customGridEnabled = true,
                    )
                }
                showWidgetPicker = false
            }
            val bindWidgetLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                contract = androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
            ) { result ->
                val wid = pendingWidgetBindId
                val info = pendingWidgetBindInfo
                pendingWidgetBindId = null
                pendingWidgetBindInfo = null
                if (result.resultCode == android.app.Activity.RESULT_OK && wid != null && info != null) {
                    addBoundAppWidget(wid, info)
                } else if (wid != null) {
                    runCatching { appWidgetHost.deleteAppWidgetId(wid) }
                }
            }
            SystemModalOverlay(
                settings = settings,
                onDismiss = { showWidgetPicker = false },
            ) {
                WidgetPickerOverlay(
                    obdEnabled = settings.obdEnabled,
                    obdSupported = obdSupported,
                    onAddWidget = { item ->
                        if (item.type == WidgetType.CONTACT_SHORTCUT) {
                            if (androidx.core.content.ContextCompat.checkSelfPermission(
                                    context,
                                    android.Manifest.permission.READ_CONTACTS,
                                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                            ) {
                                contactPicker.launch(null)
                            } else {
                                contactsPermLauncher.launch(android.Manifest.permission.READ_CONTACTS)
                            }
                            return@WidgetPickerOverlay
                        }
                        val id = "w_${item.type.name.lowercase()}_${System.currentTimeMillis() % 100000}"
                        onUpdateSettings { s ->
                            val spanW = item.defaultColSpan.coerceAtMost(s.gridPreset.cols)
                            val spanH = item.defaultRowSpan.coerceAtMost(s.gridPreset.rows)
                            val spot = GridLayoutMath.findFreeSpot(
                                placements = s.widgetPlacements,
                                preferredPage = pagerState.currentPage,
                                cols = s.gridPreset.cols,
                                rows = s.gridPreset.rows,
                                colSpan = spanW,
                                rowSpan = spanH,
                            )
                            s.copy(
                                widgetPlacements = s.widgetPlacements + WidgetPlacement(
                                    id = id,
                                    type = item.type,
                                    page = spot.first,
                                    col = spot.second,
                                    row = spot.third,
                                    colSpan = spanW,
                                    rowSpan = spanH,
                                    appLabel = item.title,
                                ),
                                pageCount = maxOf(s.pageCount, spot.first + 1).coerceIn(1, 8),
                                customGridEnabled = true,
                            )
                        }
                        showWidgetPicker = false
                    },
                    onAddAppShortcut = { app ->
                        val id = "w_app_${app.packageName.hashCode()}_${System.currentTimeMillis() % 1000}"
                        onUpdateSettings { s ->
                            val spot = GridLayoutMath.findFreeSpot(
                                placements = s.widgetPlacements,
                                preferredPage = pagerState.currentPage,
                                cols = s.gridPreset.cols,
                                rows = s.gridPreset.rows,
                                colSpan = 2.coerceAtMost(s.gridPreset.cols),
                                rowSpan = 2.coerceAtMost(s.gridPreset.rows),
                            )
                            s.copy(
                                widgetPlacements = s.widgetPlacements + WidgetPlacement(
                                    id = id,
                                    type = WidgetType.APP_SHORTCUT,
                                    page = spot.first,
                                    col = spot.second,
                                    row = spot.third,
                                    colSpan = 2.coerceAtMost(s.gridPreset.cols),
                                    rowSpan = 2.coerceAtMost(s.gridPreset.rows),
                                    appPackage = app.packageName,
                                    appLabel = app.label,
                                ),
                                pageCount = maxOf(s.pageCount, spot.first + 1).coerceIn(1, 8),
                                customGridEnabled = true,
                            )
                        }
                        showWidgetPicker = false
                    },
                    onAddAppWidget = { info ->
                        val wid = appWidgetHost.allocateAppWidgetId()
                        val bound = runCatching {
                            appWidgetManager.bindAppWidgetIdIfAllowed(wid, info.provider)
                        }.getOrDefault(false)
                        if (bound) {
                            addBoundAppWidget(wid, info)
                        } else {
                            pendingWidgetBindId = wid
                            pendingWidgetBindInfo = info
                            val intent = Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                                putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, wid)
                                putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                            }
                            runCatching { bindWidgetLauncher.launch(intent) }.onFailure {
                                pendingWidgetBindId = null
                                pendingWidgetBindInfo = null
                                runCatching { appWidgetHost.deleteAppWidgetId(wid) }
                            }
                        }
                    },
                    onEnableObd = {
                        onUpdateSettings { it.copy(obdEnabled = true) }
                        onReconnectObd()
                    },
                    onClose = { showWidgetPicker = false },
                )
            }
        }

        if (pickingSplitSide != null) {
            val side = pickingSplitSide!!
            val currentPkg = if (side == "left") splitLeftPkg else splitRightPkg
            SystemModalOverlay(
                settings = settings,
                onDismiss = { pickingSplitSide = null },
            ) {
                WidgetAppsPickerOverlay(
                    widgetType = WidgetType.MAP_HOST,
                    initialSelected = if (currentPkg.isNotBlank()) listOf(currentPkg) else emptyList(),
                    onSave = { selected ->
                        val picked = selected.lastOrNull() ?: selected.firstOrNull()
                        if (!picked.isNullOrBlank()) {
                            if (side == "left") splitLeftPkg = picked else splitRightPkg = picked
                        }
                        pickingSplitSide = null
                    },
                    onClose = { pickingSplitSide = null },
                )
            }
        }

        // (Recents/Logbook/Settings теперь внутри mainContent)

        val configuringWidget = configuringWidgetId?.let { targetId ->
            settings.widgetPlacements.firstOrNull { it.id == targetId }
        }
        if (configuringWidget != null) {
            SystemModalOverlay(
                settings = settings,
                onDismiss = { configuringWidgetId = null },
            ) {
                WidgetAppsPickerOverlay(
                    widgetType = configuringWidget.type,
                    initialSelected = configuringWidget.pinnedPackages,
                    initialDefaultPackage = if (configuringWidget.type == WidgetType.MEDIA) {
                        settings.defaultMediaPackage
                    } else {
                        configuringWidget.activePackage.orEmpty().ifBlank { settings.defaultNavPackage }
                    },
                    initialBarPosition = configuringWidget.barPosition,
                    onBarPositionChanged = { nextPos ->
                        onUpdateSettings { s ->
                            s.copy(
                                widgetPlacements = s.widgetPlacements.map { w ->
                                    if (w.id == configuringWidget.id) w.copy(barPosition = nextPos) else w
                                },
                            )
                        }
                    },
                    onSetDefaultPackage = { pkg ->
                        onUpdateSettings { s ->
                            if (configuringWidget.type == WidgetType.MEDIA) {
                                s.copy(defaultMediaPackage = pkg)
                            } else {
                                s.copy(
                                    defaultNavPackage = pkg,
                                    widgetPlacements = s.widgetPlacements.map { w ->
                                        if (w.id == configuringWidget.id) w.copy(activePackage = pkg) else w
                                    },
                                )
                            }
                        }
                    },
                    onSave = { selectedPackages ->
                        onUpdateSettings { s ->
                            s.copy(
                                widgetPlacements = s.widgetPlacements.map { w ->
                                    if (w.id != configuringWidget.id) w
                                    else {
                                        val nextActive = when {
                                            w.activePackage != null && (selectedPackages.isEmpty() || w.activePackage in selectedPackages) -> w.activePackage
                                            else -> selectedPackages.firstOrNull()
                                        }
                                        w.copy(
                                            pinnedPackages = selectedPackages,
                                            activePackage = nextActive,
                                        )
                                    }
                                },
                            )
                        }
                        configuringWidgetId = null
                    },
                    onClose = { configuringWidgetId = null },
                )
            }
        }
    }
}

@Composable
private fun LauncherStatusBar(
    settings: LauncherSettings,
    telemetry: TelemetryData,
    editMode: Boolean,
    splitActive: Boolean,
    onToggleEdit: () -> Unit,
    onOpenPicker: () -> Unit,
    onOpenShade: () -> Unit,
    onOpenApps: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenObdPage: () -> Unit = {},
    onOpenMaps: () -> Unit = {},
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(15_000L)
        }
    }

    val volumeLevel = remember(now) {
        audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
    }

    val wifiEnabled = remember(now) {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        wm?.isWifiEnabled == true
    }
    val btEnabled = remember(now) {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        bm?.adapter?.isEnabled == true
    }
    val timeText = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(now) }
    val dateText = remember(now) { SimpleDateFormat("EEE, dd MMM", Locale.forLanguageTag("ru")).format(now) }
    val tnum = remember { TextStyle(fontFeatureSettings = "tnum") }
    val pillFill = Color(0x1CFFFFFF) // rgba(255, 255, 255, 0.11)
    val pillBorder = Color(0x0FFFFFFF) // rgba(255, 255, 255, 0.06)

    var pulledDown by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { pulledDown = false },
                    onVerticalDrag = { _, dragAmount ->
                        if (!pulledDown && dragAmount > 10f) {
                            pulledDown = true
                            onOpenShade()
                        }
                    },
                )
            }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        val orderedEnabledStatus = remember(settings.statusBarOrder, settings.statusBarItems) {
            settings.statusBarOrder.filter { it in settings.statusBarItems }
        }
        val showRecentsInBar = false
        // Пилюли слева: 3 последних реально открытых приложения (если включено в настройках закрытой шторки)
        if (showRecentsInBar) {
            val recentPkgs by RecentAppsTracker.packages.collectAsState()
            val recentTabs = remember(recentPkgs) {
                RecentAppsTracker.init(context)
                recentPkgs.take(3).mapNotNull { pkg ->
                    runCatching {
                        val info = context.packageManager.getApplicationInfo(pkg, 0)
                        pkg to context.packageManager.getApplicationLabel(info).toString()
                    }.getOrNull()
                }
            }
            recentTabs.forEach { (pkg, label) ->
                Row(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(pillFill)
                        .border(1.dp, pillBorder, RoundedCornerShape(999.dp))
                        .clickable {
                            RecentAppsTracker.record(context, pkg)
                            context.packageManager.getLaunchIntentForPackage(pkg)?.let {
                                context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        color = Color(0xFFF1F5F9),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        if (editMode) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(style.accent)
                    .clickable(onClick = onOpenPicker)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = style.background, modifier = Modifier.size(16.dp))
                Text("Добавить", color = style.background, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        } else {
            IconButton(
                onClick = onToggleEdit,
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Редактировать экраны",
                    tint = Color(0xFFCBD5E1),
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Остальные элементы закрытой шторки — строго в порядке из настроек
        orderedEnabledStatus.forEach { item ->
            when (item) {
                StatusBarItem.NOTIFICATIONS,
                StatusBarItem.PHONE_BATTERY,
                StatusBarItem.WEATHER,
                StatusBarItem.RPM,
                StatusBarItem.SPEED -> Unit
                StatusBarItem.BLUETOOTH -> IconButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = if (btEnabled) Icons.Rounded.Bluetooth else Icons.Rounded.BluetoothDisabled,
                        contentDescription = "Bluetooth",
                        tint = if (btEnabled) style.accent else Color(0xFFCBD5E1),
                        modifier = Modifier.size(19.dp),
                    )
                }
                StatusBarItem.CELLULAR -> Icon(
                    imageVector = Icons.Rounded.SignalCellularAlt,
                    contentDescription = "Сеть",
                    tint = Color(0xFFCBD5E1),
                    modifier = Modifier.size(19.dp),
                )
                StatusBarItem.WIFI -> Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clickable {
                            runCatching {
                                context.startActivity(Intent(android.provider.Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = "Wi-Fi",
                        tint = if (wifiEnabled) Color(0xFFF1F5F9) else Color(0xFF94A3B8),
                        modifier = Modifier.size(19.dp),
                    )
                    if (wifiEnabled) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 2.dp, bottom = 3.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF34D399)),
                        )
                    }
                }
                StatusBarItem.VOLUME -> Row(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(pillFill)
                        .border(1.dp, pillBorder, RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenShade)
                        .padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Громкость / Шторка", tint = Color(0xFFF1F5F9), modifier = Modifier.size(17.dp))
                    Text(
                        text = volumeLevel.toString(),
                        color = Color(0xFFF1F5F9),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = tnum,
                    )
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = Color(0xFFCBD5E1), modifier = Modifier.size(16.dp))
                }
                StatusBarItem.DATE -> Text(
                    text = dateText,
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                StatusBarItem.CLOCK -> Text(
                    text = timeText,
                    color = Color(0xFFF8FAFC),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.3).sp,
                    style = tnum,
                    modifier = Modifier.padding(start = 2.dp),
                )
                StatusBarItem.VOLTAGE -> Text(
                    text = telemetry.voltageV?.let { String.format(Locale.US, "%.1fВ", it) } ?: "— В",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = tnum,
                )
                StatusBarItem.COOLANT -> Text(
                    text = telemetry.coolantTempC?.let { "$it°C" } ?: "— °C",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = tnum,
                )
                StatusBarItem.OBD_STATE -> Text(
                    text = if (telemetry.status == TelemetryStatus.CONNECTED) "OBD OK" else "OBD —",
                    color = if (telemetry.status == TelemetryStatus.CONNECTED) Color(0xFF34D399) else Color(0xFF94A3B8),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun LauncherDock(
    vertical: Boolean,
    dockPackages: List<String>,
    activeDrawer: Boolean,
    activeRecents: Boolean = false,
    activeSplit: Boolean,
    activeSettings: Boolean,
    onHome: () -> Unit,
    onBack: () -> Unit,
    onRecents: () -> Unit,
    onMaps: () -> Unit = {},
    onMusic: () -> Unit = {},
    onContacts: () -> Unit = {},
    onCall: () -> Unit = {},
    onSplit: () -> Unit,
    onSettings: () -> Unit,
) {
    val style = LocalAutoLauncherStyle.current

    // 1-в-1 по .stitch/screens/*.html: 3 сгруппированных блока (3 | 4 | 2) с 2 разделителями
    val groupSys = listOf(
        Triple(Icons.Rounded.Home, "Домой", onHome) to (!activeDrawer && !activeRecents && !activeSplit && !activeSettings),
        Triple(Icons.AutoMirrored.Rounded.ArrowBack, "Назад", onBack) to false,
        Triple(Icons.Rounded.FilterNone, "Задачи", onRecents) to activeRecents,
    )
    val groupApps = listOf(
        Triple(Icons.Rounded.Map, "Карты", onMaps) to false,
        Triple(Icons.Rounded.MusicNote, "Музыка", onMusic) to false,
        Triple(Icons.Rounded.Contacts, "Контакты", onContacts) to false,
        Triple(Icons.Rounded.Call, "Вызов", onCall) to false,
    )
    val groupUtil = listOf(
        Triple(Icons.Rounded.VerticalSplit, "Сплит", onSplit) to activeSplit,
        Triple(Icons.Rounded.Settings, "Настр.", onSettings) to activeSettings,
    )

    val renderButton: @Composable (Pair<Triple<androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit>, Boolean>) -> Unit = { (triple, isActive) ->
        val (icon, label, action) = triple
        Column(
            modifier = Modifier
                .then(if (vertical) Modifier.fillMaxWidth() else Modifier.width(64.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(if (isActive) style.accent.copy(alpha = 0.25f) else style.subTile)
                .border(
                    width = 1.dp,
                    color = if (isActive) style.accent.copy(alpha = 0.50f) else style.borderSubtle,
                    shape = RoundedCornerShape(14.dp),
                )
                .clickable(onClick = action)
                .padding(vertical = 7.dp, horizontal = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) Color(0xFFBAE6FD) else style.textPrimary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = label,
                color = if (isActive) Color(0xFFBAE6FD) else style.textSecondary,
                fontSize = 10.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }

    val renderDivider: @Composable () -> Unit = {
        Box(
            modifier = if (vertical) {
                Modifier.width(56.dp).height(1.dp).background(Color(0x26FFFFFF))
            } else {
                Modifier.width(1.dp).height(26.dp).background(Color(0x26FFFFFF))
            },
        )
    }

    if (vertical) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(100.dp)
                .padding(end = 10.dp, start = 4.dp, top = 4.dp, bottom = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .cc4Glass(22.dp)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) { groupSys.forEach { renderButton(it) } }
                renderDivider()
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) { groupApps.forEach { renderButton(it) } }
                renderDivider()
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) { groupUtil.forEach { renderButton(it) } }
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(style.glassSurface)
                    .border(1.dp, style.border, RoundedCornerShape(24.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                groupSys.forEach { renderButton(it) }
                renderDivider()
                groupApps.forEach { renderButton(it) }
                renderDivider()
                groupUtil.forEach { renderButton(it) }
            }
        }
    }
}

@Composable
private fun WidgetGridPage(
    cols: Int,
    rows: Int,
    widgets: List<WidgetPlacement>,
    allPlacements: List<WidgetPlacement>,
    page: Int,
    pageCount: Int,
    editMode: Boolean,
    telemetry: TelemetryData,
    media: MediaState,
    themeTone: ThemeTone,
    obdEnabled: Boolean,
    defaultNavPackage: String,
    defaultMediaPackage: String,
    freeformEnabled: Boolean,
    obdSupported: Boolean,
    appWidgetHost: android.appwidget.AppWidgetHost?,
    appWidgetManager: android.appwidget.AppWidgetManager,
    onSlotBoundsChanged: (Rect?) -> Unit,
    onLaunchMap: (String, Rect?) -> Unit,
    onSelectNavPackage: (widgetId: String, pkg: String) -> Unit,
    onConfigureWidgetApps: (widgetId: String) -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaSeek: (Long) -> Unit,
    onSelectMediaSession: (String) -> Unit,
    onReconnectObd: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenShade: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenObdPage: () -> Unit,
    onLaunchPackage: (String) -> Unit,
    onUpdatePlacement: (id: String, col: Int, row: Int, colSpan: Int, rowSpan: Int) -> Unit,
    onMoveWidgetToPage: (id: String, delta: Int) -> Unit,
    onDeleteWidget: (id: String) -> Unit,
    onEmptyCellClick: () -> Unit = {},
    onEnterEditMode: () -> Unit = {},
) {
    val style = LocalAutoLauncherStyle.current
    val density = LocalDensity.current
    val gap = 12.dp

    // Текущее состояние перетаскивания или изменения размера (id, col, row, colSpan, rowSpan, valid)
    var dragPreview by remember(page, editMode) {
        mutableStateOf<GridPreviewState?>(null)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(editMode) {
                if (!editMode) {
                    detectTapGestures(onLongPress = { onEnterEditMode() })
                }
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        val totalW = maxWidth
        val totalH = maxHeight
        val cellW = (totalW - gap * (cols - 1)) / cols
        val cellH = (totalH - gap * (rows - 1)) / rows
        val stepXPx = with(density) { (cellW + gap).toPx() }.coerceAtLeast(1f)
        val stepYPx = with(density) { (cellH + gap).toPx() }.coerceAtLeast(1f)

        // Пустая страница без виджетов — аккуратная подсказка вместо пустого экрана
        if (widgets.isEmpty() && !editMode) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(style.glassSurface)
                        .border(1.dp, style.border, RoundedCornerShape(20.dp))
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Пустая страница ${page + 1}",
                        color = style.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Удерживайте экран, чтобы добавить виджеты или ярлыки",
                        color = style.textSecondary,
                        fontSize = 13.sp,
                    )
                }
            }
        }

        // Пунктирная сетка 12×6 с «+» в каждой ячейке — 1-в-1 по .stitch/screens/edit.html
        if (editMode) {
            val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val gx = (cellW + gap) * c
                    val gy = (cellH + gap) * r
                    val gw = if (c == cols - 1) totalW - gx else cellW
                    val gh = if (r == rows - 1) totalH - gy else cellH
                    Box(
                        modifier = Modifier
                            .offset(x = gx, y = gy)
                            .size(width = gw, height = gh)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x05FFFFFF))
                            .clickable(onClick = onEmptyCellClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawRoundRect(
                                color = Color(0x3894A3B8),
                                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                                style = Stroke(width = 1.5.dp.toPx(), pathEffect = dashEffect),
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Добавить виджет",
                            tint = Color(0x7094A3B8),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Подсветка целевой области при drag-and-drop или resize
        dragPreview?.let { preview ->
            val px = (cellW + gap) * preview.col
            val py = (cellH + gap) * preview.row
            val cEnd = (preview.col + preview.colSpan).coerceAtMost(cols)
            val rEnd = (preview.row + preview.rowSpan).coerceAtMost(rows)
            val pw = if (cEnd == cols) totalW - px else cellW * (cEnd - preview.col) + gap * (cEnd - preview.col - 1)
            val ph = if (rEnd == rows) totalH - py else cellH * (rEnd - preview.row) + gap * (rEnd - preview.row - 1)
            val tint = if (preview.valid) style.accent else Color(0xFFF87171)
            Box(
                modifier = Modifier
                    .zIndex(5f)
                    .offset(x = px, y = py)
                    .size(width = pw.coerceAtLeast(0.dp), height = ph.coerceAtLeast(0.dp))
                    .clip(RoundedCornerShape(style.cardRadius))
                    .background(tint.copy(alpha = 0.16f))
                    .border(2.dp, tint, RoundedCornerShape(style.cardRadius)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(tint)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (preview.valid) "${preview.colSpan}×${preview.rowSpan}" else "Занято",
                        color = style.background,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        widgets.forEach { w ->
            val cStart = w.col.coerceIn(0, cols - 1)
            val rStart = w.row.coerceIn(0, rows - 1)
            val cEnd = (cStart + w.colSpan).coerceIn(cStart + 1, cols)
            val rEnd = (rStart + w.rowSpan).coerceIn(rStart + 1, rows)

            // Точное вычисление краёв без субпиксельного дрейфа
            val x = (cellW + gap) * cStart
            val y = (cellH + gap) * rStart
            val width = if (cEnd == cols) totalW - x else cellW * (cEnd - cStart) + gap * (cEnd - cStart - 1)
            val height = if (rEnd == rows) totalH - y else cellH * (rEnd - rStart) + gap * (rEnd - rStart - 1)

            val isActiveDrag = dragPreview?.widgetId == w.id
            var dragAccumX by remember(w.id, w.col, w.row, editMode) { mutableFloatStateOf(0f) }
            var dragAccumY by remember(w.id, w.col, w.row, editMode) { mutableFloatStateOf(0f) }
            var resizeAccumX by remember(w.id, w.colSpan, w.rowSpan, editMode) { mutableFloatStateOf(0f) }
            var resizeAccumY by remember(w.id, w.colSpan, w.rowSpan, editMode) { mutableFloatStateOf(0f) }

            val activeMapPackage = w.activePackage?.takeIf { it.isNotBlank() } ?: defaultNavPackage
            val canConfigureApps = w.type == WidgetType.MAP_HOST || w.type == WidgetType.MEDIA

            Box(
                modifier = Modifier
                    .zIndex(if (isActiveDrag) 10f else 1f)
                    .offset(x = x, y = y)
                    .size(width = width, height = height)
                    .then(
                        if (editMode) {
                            Modifier.border(
                                width = if (isActiveDrag) 2.dp else 1.5.dp,
                                color = if (isActiveDrag) style.accent else style.accent.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(style.cardRadius),
                            )
                        } else {
                            Modifier
                        },
                    ),
            ) {
                when (w.type) {
                    WidgetType.MAP_HOST -> MapHostCard(
                        defaultNavPackage = activeMapPackage,
                        freeformEnabled = freeformEnabled,
                        slotId = w.id,
                        pinnedPackages = w.pinnedPackages,
                        barPosition = w.barPosition,
                        editMode = editMode,
                        onSlotBoundsChanged = onSlotBoundsChanged,
                        onLaunchMap = onLaunchMap,
                        onSelectNavPackage = { pkg -> onSelectNavPackage(w.id, pkg) },
                        onConfigureApps = { onConfigureWidgetApps(w.id) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    WidgetType.BRIGHTNESS -> BrightnessSliderWidget(modifier = Modifier.fillMaxSize())
                    WidgetType.VOLUME -> VolumeSliderWidget(modifier = Modifier.fillMaxSize())

                    WidgetType.MEDIA -> MediaWidgetCard(
                        media = media,
                        onPrev = onMediaPrev,
                        onPlayPause = onMediaPlayPause,
                        onNext = onMediaNext,
                        onSeek = onMediaSeek,
                        onSelectSession = onSelectMediaSession,
                        defaultMediaPackage = defaultMediaPackage,
                        pinnedPackages = w.pinnedPackages,
                        onConfigureApps = { onConfigureWidgetApps(w.id) },
                    )

                    WidgetType.FM_RADIO -> FmRadioWidget(
                        onLaunchPackage = onLaunchPackage,
                        radius = style.cardRadius,
                        modifier = Modifier.fillMaxSize(),
                    )

                    WidgetType.TELEMETRY -> TelemetryCard(
                        data = telemetry,
                        obdSupported = obdSupported && obdEnabled,
                        onReconnect = onReconnectObd,
                    )

                    WidgetType.OBD_RPM -> ObdMetricTileCard(
                        label = "RPM",
                        value = telemetry.rpm?.toString() ?: "—",
                        unit = "об/мин",
                        obdEnabled = obdEnabled,
                        fraction = telemetry.rpm?.let { (it / 7000f).coerceIn(0f, 1f) } ?: 0f,
                        accentColor = if ((telemetry.rpm ?: 0) >= 5800) style.error else style.accent,
                    )
                    WidgetType.OBD_COOLANT -> ObdMetricTileCard(
                        label = "ОЖ",
                        value = telemetry.coolantTempC?.toString() ?: "—",
                        unit = "°C",
                        obdEnabled = obdEnabled,
                        fraction = telemetry.coolantTempC?.let { (it / 120f).coerceIn(0f, 1f) } ?: 0f,
                        accentColor = if ((telemetry.coolantTempC ?: 0) >= 102) style.error else style.accent,
                    )
                    WidgetType.OBD_VOLTAGE -> ObdMetricTileCard(
                        label = "АКБ",
                        value = telemetry.voltageV?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                        unit = "В",
                        obdEnabled = obdEnabled,
                        fraction = telemetry.voltageV?.let { ((it - 10f) / 5f).coerceIn(0f, 1f) } ?: 0f,
                        accentColor = if ((telemetry.voltageV ?: 12.6f) < 12.0f) style.warning else style.accent,
                    )
                    WidgetType.OBD_SPEED -> ObdMetricTileCard(
                        label = "СКОРОСТЬ",
                        value = telemetry.speedKmh?.toString() ?: "—",
                        unit = "км/ч",
                        obdEnabled = obdEnabled,
                        fraction = telemetry.speedKmh?.let { (it / 180f).coerceIn(0f, 1f) } ?: 0f,
                        accentColor = style.accent,
                    )
                    WidgetType.OBD_FUEL -> ObdMetricTileCard(
                        label = "РАСХОД",
                        value = telemetry.fuelRateLph?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                        unit = "л/ч",
                        obdEnabled = obdEnabled,
                        fraction = telemetry.fuelRateLph?.let { (it / 15f).coerceIn(0f, 1f) } ?: 0f,
                        accentColor = style.accent,
                    )

                    WidgetType.QUICK_ACTIONS -> Box(modifier = Modifier.fillMaxSize())

                    WidgetType.APP_WIDGET -> AndroidAppWidgetCard(
                        appWidgetId = w.appWidgetId,
                        appWidgetHost = appWidgetHost,
                        appWidgetManager = appWidgetManager,
                    )

                    WidgetType.CLOCK -> ClockCard()

                    WidgetType.WEATHER -> WeatherCard()

                    WidgetType.APP_GRID -> AppGridCard(
                        pinnedPackages = w.pinnedPackages,
                        onLaunchPackage = onLaunchPackage,
                    )

                    WidgetType.APP_SHORTCUT -> AppShortcutCard(
                        appPackage = w.appPackage,
                        appLabel = w.appLabel,
                        onLaunch = { w.appPackage?.let(onLaunchPackage) },
                    )

                    WidgetType.CONTACT_SHORTCUT -> ContactShortcutCard(
                        name = w.appLabel ?: "Контакт",
                        phone = w.appPackage.orEmpty(),
                    )
                }

                if (editMode) {
                    val widgetTitle = when (w.type) {
                        WidgetType.MAP_HOST -> "Карта"
                        WidgetType.MEDIA -> "Медиа"
                        WidgetType.FM_RADIO -> "FM-радио"
                        WidgetType.TELEMETRY -> "OBD2"
                        WidgetType.OBD_RPM -> "RPM"
                        WidgetType.OBD_COOLANT -> "ОЖ"
                        WidgetType.OBD_VOLTAGE -> "АКБ"
                        WidgetType.OBD_SPEED -> "Скорость"
                        WidgetType.OBD_FUEL -> "Расход"
                        WidgetType.QUICK_ACTIONS -> "Быстрые"
                        WidgetType.CLOCK -> "Часы"
                        WidgetType.WEATHER -> "Погода"
                        WidgetType.APP_GRID -> "Ярлыки 3×2"
                        WidgetType.APP_SHORTCUT -> w.appLabel ?: "Ярлык"
                        WidgetType.APP_WIDGET -> w.appLabel ?: "Виджет"
                        WidgetType.CONTACT_SHORTCUT -> w.appLabel ?: "Контакт"
                        WidgetType.BRIGHTNESS -> "Яркость"
                        WidgetType.VOLUME -> "Громкость"
                    }
                    // WYSIWYG слой редактирования — 1-в-1 по .stitch/screens/edit.html (без чёрного затемнения!)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(style.cardRadius))
                            .pointerInput(w.id, w.col, w.row, w.colSpan, w.rowSpan, allPlacements, cols, rows) {
                                detectDragGestures(
                                    onDragStart = {
                                        dragAccumX = 0f
                                        dragAccumY = 0f
                                        dragPreview = GridPreviewState(
                                            widgetId = w.id,
                                            col = w.col,
                                            row = w.row,
                                            colSpan = w.colSpan,
                                            rowSpan = w.rowSpan,
                                            valid = true,
                                        )
                                    },
                                    onDragCancel = { dragPreview = null },
                                    onDragEnd = {
                                        val final = dragPreview
                                        dragPreview = null
                                        if (final != null && final.widgetId == w.id && final.valid &&
                                            (final.col != w.col || final.row != w.row)
                                        ) {
                                            onUpdatePlacement(w.id, final.col, final.row, w.colSpan, w.rowSpan)
                                        }
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragAccumX += dragAmount.x
                                        dragAccumY += dragAmount.y
                                        val dCol = (dragAccumX / stepXPx).roundToInt()
                                        val dRow = (dragAccumY / stepYPx).roundToInt()
                                        val nextCol = (w.col + dCol).coerceIn(0, (cols - w.colSpan).coerceAtLeast(0))
                                        val nextRow = (w.row + dRow).coerceIn(0, (rows - w.rowSpan).coerceAtLeast(0))
                                        val valid = GridLayoutMath.canPlace(
                                            placements = allPlacements,
                                            page = w.page,
                                            col = nextCol,
                                            row = nextRow,
                                            colSpan = w.colSpan,
                                            rowSpan = w.rowSpan,
                                            cols = cols,
                                            rows = rows,
                                            excludeId = w.id,
                                        )
                                        dragPreview = GridPreviewState(w.id, nextCol, nextRow, w.colSpan, w.rowSpan, valid)
                                    },
                                )
                            },
                    ) {
                        // Слева сверху: drag_indicator
                        Icon(
                            imageVector = Icons.Rounded.DragIndicator,
                            contentDescription = "Переместить",
                            tint = Color(0x9994A3B8),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .size(20.dp),
                        )

                        // Справа сверху: перенос на соседний экран + настройка + удаление
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (page > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(style.pillBg)
                                        .border(1.5.dp, style.border, CircleShape)
                                        .clickable { onMoveWidgetToPage(w.id, -1) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "На предыдущий экран",
                                        tint = style.textPrimary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                            if (page < pageCount - 1) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(style.pillBg)
                                        .border(1.5.dp, style.border, CircleShape)
                                        .clickable { onMoveWidgetToPage(w.id, 1) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "На следующий экран",
                                        tint = style.textPrimary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                            if (canConfigureApps) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(style.accent)
                                        .border(2.dp, style.background, CircleShape)
                                        .clickable { onConfigureWidgetApps(w.id) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapHoriz,
                                        contentDescription = "Заменить / настроить",
                                        tint = style.onAccent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(style.error)
                                    .border(2.dp, style.background, CircleShape)
                                    .clickable { onDeleteWidget(w.id) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Убрать",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        // Снизу слева компактный бейдж размера (не перекрывает контент)
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xB30F1115))
                                .border(1.dp, style.borderSubtle, RoundedCornerShape(999.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "$widgetTitle · ${w.colSpan}×${w.rowSpan}",
                                color = Color(0xFFE2E8F0),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }

                    // Угловая ручка изменения размера (ширина И высота одновременно)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(style.accent)
                            .border(1.5.dp, style.background, RoundedCornerShape(10.dp))
                            .pointerInput(w.id, w.col, w.row, w.colSpan, w.rowSpan, allPlacements, cols, rows) {
                                detectDragGestures(
                                    onDragStart = {
                                        resizeAccumX = 0f
                                        resizeAccumY = 0f
                                        dragPreview = GridPreviewState(
                                            widgetId = w.id,
                                            col = w.col,
                                            row = w.row,
                                            colSpan = w.colSpan,
                                            rowSpan = w.rowSpan,
                                            valid = true,
                                        )
                                    },
                                    onDragCancel = { dragPreview = null },
                                    onDragEnd = {
                                        val final = dragPreview
                                        dragPreview = null
                                        if (final != null && final.widgetId == w.id && final.valid &&
                                            (final.colSpan != w.colSpan || final.rowSpan != w.rowSpan)
                                        ) {
                                            onUpdatePlacement(w.id, w.col, w.row, final.colSpan, final.rowSpan)
                                        }
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        resizeAccumX += dragAmount.x
                                        resizeAccumY += dragAmount.y
                                        val dCol = (resizeAccumX / stepXPx).roundToInt()
                                        val dRow = (resizeAccumY / stepYPx).roundToInt()
                                        val nextW = (w.colSpan + dCol).coerceIn(1, (cols - w.col).coerceAtLeast(1))
                                        val nextH = (w.rowSpan + dRow).coerceIn(1, (rows - w.row).coerceAtLeast(1))
                                        val valid = GridLayoutMath.canPlace(
                                            placements = allPlacements,
                                            page = w.page,
                                            col = w.col,
                                            row = w.row,
                                            colSpan = nextW,
                                            rowSpan = nextH,
                                            cols = cols,
                                            rows = rows,
                                            excludeId = w.id,
                                        )
                                        dragPreview = GridPreviewState(w.id, w.col, w.row, nextW, nextH, valid)
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("↘", color = style.background, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private data class GridPreviewState(
    val widgetId: String,
    val col: Int,
    val row: Int,
    val colSpan: Int,
    val rowSpan: Int,
    val valid: Boolean,
)

@Composable
private fun ContactShortcutCard(
    name: String,
    phone: String,
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .autoLauncherGlass(style, radius = style.cardRadius)
            .clickable(enabled = phone.isNotBlank()) {
                val intent = Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:$phone"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
            }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(style.accent.copy(alpha = 0.2f))
                .border(1.dp, style.accent.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Call,
                contentDescription = name,
                tint = style.accent,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = name,
            color = style.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AndroidAppWidgetCard(
    appWidgetId: Int?,
    appWidgetHost: android.appwidget.AppWidgetHost?,
    appWidgetManager: android.appwidget.AppWidgetManager,
) {
    val style = LocalAutoLauncherStyle.current
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .autoLauncherGlass(style, radius = style.cardRadius)
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (appWidgetId == null || appWidgetHost == null) {
            Text(
                text = "Виджет недоступен",
                color = style.textSecondary,
                fontSize = 12.sp,
            )
        } else {
            val info = remember(appWidgetId) {
                runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }.getOrNull()
            }
            if (info == null) {
                Text(
                    text = "Провайдер удалён",
                    color = style.textSecondary,
                    fontSize = 12.sp,
                )
            } else {
                androidx.compose.ui.viewinterop.AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = {
                        appWidgetHost.createView(context, appWidgetId, info).apply {
                            setAppWidget(appWidgetId, info)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun AppShortcutCard(
    appPackage: String?,
    appLabel: String?,
    onLaunch: () -> Unit,
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    val iconBmp = remember(appPackage) {
        if (appPackage.isNullOrBlank()) null
        else runCatching { context.packageManager.getApplicationIcon(appPackage).toBitmap(96, 96) }.getOrNull()
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .autoLauncherGlass(style, radius = style.cardRadius)
            .clickable(enabled = !appPackage.isNullOrBlank(), onClick = onLaunch)
            .padding(8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (iconBmp != null) {
            Image(
                bitmap = iconBmp.asImageBitmap(),
                contentDescription = appLabel,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
            )
        }
        Text(
            text = appLabel ?: "Приложение",
            color = style.textPrimary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun WeatherCard() {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    val weather by com.autolauncher.core.weather.WeatherProvider.state.collectAsState()
    LaunchedEffect(Unit) {
        com.autolauncher.core.weather.WeatherProvider.refreshIfNeeded(context)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .autoLauncherGlass(style, radius = style.cardRadius)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = weather?.formattedTemp ?: "—°",
                color = style.textPrimary,
                fontSize = 36.sp,
                fontWeight = FontWeight.Light,
                maxLines = 1,
            )
            Icon(
                imageVector = Icons.Rounded.WbCloudy,
                contentDescription = "Погода",
                tint = style.accent,
                modifier = Modifier.size(30.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Погода · CC3",
                color = style.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(
                text = weather?.label ?: "Нет данных",
                color = style.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AppGridCard(
    pinnedPackages: List<String>,
    onLaunchPackage: (String) -> Unit,
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    var apps by remember(pinnedPackages) {
        mutableStateOf<List<com.autolauncher.core.util.DiscoveredApp>>(emptyList())
    }
    LaunchedEffect(pinnedPackages) {
        apps = kotlinx.coroutines.withContext(Dispatchers.IO) {
            if (pinnedPackages.isNotEmpty()) {
                AppDiscovery.resolvePackages(context, pinnedPackages.take(6), loadIcons = true)
            } else {
                val all = AppDiscovery.discoverLaunchableApps(context, loadIcons = true)
                val preferred = listOf(
                    "com.google.android.apps.maps",
                    "com.google.android.youtube",
                    "com.android.chrome",
                    "com.android.settings",
                    "net.osmand",
                    "org.oxycblt.auxio",
                )
                val picked = preferred.mapNotNull { pkg -> all.firstOrNull { it.packageName == pkg } }
                (picked + all.filterNot { it in picked }).take(6)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .autoLauncherGlass(style, radius = style.cardRadius)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        apps.chunked(3).take(2).forEach { rowApps ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                rowApps.forEach { app ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onLaunchPackage(app.packageName) }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val bmp = app.icon
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = app.label,
                                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(style.elevated),
                            )
                        }
                        Text(
                            text = app.label,
                            color = style.textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(3 - rowApps.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ClockCard() {
    val style = LocalAutoLauncherStyle.current
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1_000L)
        }
    }
    val cal = remember(now) { Calendar.getInstance().apply { time = now } }
    val hours = cal.get(Calendar.HOUR) % 12
    val minutes = cal.get(Calendar.MINUTE)
    val seconds = cal.get(Calendar.SECOND)
    val timeText = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(now) }
    val dateText = remember(now) { SimpleDateFormat("EEEE, d MMMM", Locale.forLanguageTag("ru")).format(now) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .autoLauncherGlass(style, radius = style.cardRadius)
            .padding(12.dp),
    ) {
        if (maxWidth > maxHeight * 1.45f) {
            // Адаптивный цифровой режим в едином оформлении темы
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = timeText,
                    color = style.textPrimary,
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Light,
                    maxLines = 1,
                )
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = dateText.replaceFirstChar { it.uppercase() },
                        color = style.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(style.subTile)
                            .border(1.dp, style.borderSubtle, RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "CC3",
                            color = style.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        } else {
            // Компактный аналоговый режим для квадратной карточки 2×2
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(6.dp),
                ) {
                    val radius = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)

                    drawCircle(
                        color = style.border,
                        radius = radius,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                    for (i in 0 until 60) {
                        val angle = Math.toRadians((i * 6 - 90).toDouble())
                        val isHour = i % 5 == 0
                        val inner = radius * if (isHour) 0.78f else 0.88f
                        val outer = radius * 0.94f
                        drawLine(
                            color = if (isHour) style.textPrimary.copy(alpha = 0.85f) else style.textSecondary.copy(alpha = 0.35f),
                            start = Offset(
                                center.x + (kotlin.math.cos(angle) * inner).toFloat(),
                                center.y + (kotlin.math.sin(angle) * inner).toFloat(),
                            ),
                            end = Offset(
                                center.x + (kotlin.math.cos(angle) * outer).toFloat(),
                                center.y + (kotlin.math.sin(angle) * outer).toFloat(),
                            ),
                            strokeWidth = if (isHour) 2.dp.toPx() else 1.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                    fun hand(degrees: Float, lengthRatio: Float, widthDp: Float, color: Color) {
                        val rad = Math.toRadians((degrees - 90f).toDouble())
                        drawLine(
                            color = color,
                            start = center,
                            end = Offset(
                                center.x + (kotlin.math.cos(rad) * radius * lengthRatio).toFloat(),
                                center.y + (kotlin.math.sin(rad) * radius * lengthRatio).toFloat(),
                            ),
                            strokeWidth = widthDp.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                    hand((hours + minutes / 60f) * 30f, 0.50f, 3.0f, style.textPrimary)
                    hand((minutes + seconds / 60f) * 6f, 0.72f, 2.0f, style.textPrimary)
                    hand(seconds * 6f, 0.80f, 1.3f, style.accent)
                    drawCircle(color = style.accent, radius = 3.dp.toPx(), center = center)
                }
                Text(
                    text = timeText,
                    color = style.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}


