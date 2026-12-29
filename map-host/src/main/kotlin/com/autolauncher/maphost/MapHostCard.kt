package com.autolauncher.maphost

import android.content.Intent
import android.graphics.Rect
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.core.theme.autoLauncherGlass
import com.autolauncher.core.util.AppDiscovery
import com.autolauncher.core.util.DiscoveredApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Виджет окна приложения / карты:
 * - если выбрано 1 приложение — панель выбора скрыта;
 * - если выбрано 2+ приложения — панель выбора отображается сверху или снизу (`barPosition = "top" | "bottom"`);
 * - из лишних кнопок оставлена только рабочая кнопка «На весь экран».
 */
@Composable
fun MapHostCard(
    defaultNavPackage: String,
    freeformEnabled: Boolean,
    slotId: String = "map_main",
    autoLaunchEnabled: Boolean = true,
    pinnedPackages: List<String> = emptyList(),
    barPosition: String = "bottom",
    editMode: Boolean = false,
    onSlotBoundsChanged: ((Rect?) -> Unit)? = null,
    onLaunchMap: (packageName: String, bounds: Rect?) -> Unit,
    onSelectNavPackage: ((String) -> Unit)? = null,
    onConfigureApps: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val style = LocalAutoLauncherStyle.current
    val insetPx = with(density) { 2.dp.roundToPx() }

    val embeddedSupported = remember(context) { EmbeddedActivityHost.isSupported(context) }
    var hostChecked by remember { mutableStateOf(embeddedSupported) }
    var virtualDisplaySupported by remember { mutableStateOf(false) }
    var resumeTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(embeddedSupported, resumeTick) {
        if (!embeddedSupported && !virtualDisplaySupported) {
            virtualDisplaySupported = withContext(Dispatchers.IO) {
                VirtualDisplayBridge.isAvailable
            }
            hostChecked = true
        }
    }
    val inWidgetHost = embeddedSupported || virtualDisplaySupported

    var slotBounds by remember { mutableStateOf<Rect?>(null) }
    var installedMaps by remember { mutableStateOf<List<DiscoveredApp>>(emptyList()) }
    var mapsLoaded by remember { mutableStateOf(false) }
    var autoLaunched by rememberSaveable { mutableStateOf(false) }

    val pinnedKey = remember(pinnedPackages) { pinnedPackages.joinToString(",") }
    LaunchedEffect(pinnedKey) {
        installedMaps = withContext(Dispatchers.IO) {
            if (pinnedPackages.isNotEmpty()) {
                AppDiscovery.resolvePackages(context, pinnedPackages, loadIcons = true)
            } else {
                AppDiscovery.discoverMapApps(context, loadIcons = true)
            }
        }
        mapsLoaded = true
    }

    val activeApp = installedMaps.firstOrNull { it.packageName == defaultNavPackage }
        ?: installedMaps.firstOrNull()
    val activePackage = activeApp?.packageName ?: defaultNavPackage
    val navLabel = activeApp?.label ?: if (activePackage.isBlank()) "Нет приложения" else AppDiscovery.getAppLabel(context, activePackage)
    val showAppBar = installedMaps.size > 1

    val openFullscreen: () -> Unit = {
        if (activePackage.isNotBlank()) {
            if (inWidgetHost) {
                VirtualDisplayBridge.openFullscreenOnMainDisplay(context, slotId, activePackage)
            } else {
                val launch = context.packageManager.getLaunchIntentForPackage(activePackage)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(launch) }
                } else {
                    onLaunchMap(activePackage, null)
                }
            }
        }
    }

    LaunchedEffect(mapsLoaded, activeApp?.packageName, defaultNavPackage) {
        if (mapsLoaded && activeApp != null && defaultNavPackage.isBlank()) {
            onSelectNavPackage?.invoke(activeApp.packageName)
        }
    }

    LaunchedEffect(hostChecked, inWidgetHost, autoLaunchEnabled, freeformEnabled, mapsLoaded, slotBounds != null, editMode) {
        if (!hostChecked || inWidgetHost || !autoLaunchEnabled || editMode || autoLaunched || !freeformEnabled || !mapsLoaded) return@LaunchedEffect
        val bounds = slotBounds ?: return@LaunchedEffect
        if (bounds.isEmpty || bounds.width() < 120 || bounds.height() < 120) return@LaunchedEffect
        if (activePackage.isBlank()) return@LaunchedEffect
        delay(220L)
        val latestBounds = slotBounds ?: bounds
        autoLaunched = true
        onLaunchMap(activePackage, latestBounds)
    }

    val appSwitcherBar: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(style.subTile)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                installedMaps.forEach { app ->
                    val isActive = app.packageName == activePackage
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (isActive) style.accent.copy(alpha = 0.24f) else style.pillBg)
                            .border(
                                width = 1.dp,
                                color = if (isActive) style.accent.copy(alpha = 0.7f) else style.borderSubtle,
                                shape = CircleShape,
                            )
                            .clickable {
                                onSelectNavPackage?.invoke(app.packageName)
                                if (!inWidgetHost && freeformEnabled) {
                                    onLaunchMap(app.packageName, slotBounds)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        val icon = app.icon
                        if (icon != null) {
                            Image(
                                bitmap = icon.asImageBitmap(),
                                contentDescription = app.label,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Navigation,
                                contentDescription = app.label,
                                tint = if (isActive) style.accent else style.textSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
            if (activePackage.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(style.pillBg)
                        .border(1.dp, style.borderSubtle, CircleShape)
                        .clickable(onClick = openFullscreen),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "На весь экран",
                        tint = style.textPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .autoLauncherGlass(style, radius = style.cardRadius),
    ) {
        if (showAppBar && barPosition == "top") {
            appSwitcherBar()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(style.borderSubtle),
            )
        }

        // Окно приложения / карты
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(style.elevated.copy(alpha = 0.55f))
                .clipToBounds()
                .onGloballyPositioned { coords ->
                    val rootPos = coords.positionInRoot()
                    val size = coords.size
                    val windowLocation = IntArray(2)
                    view.getLocationOnScreen(windowLocation)
                    val left = (windowLocation[0] + rootPos.x).roundToInt() + insetPx
                    val top = (windowLocation[1] + rootPos.y).roundToInt() + insetPx
                    val right = (windowLocation[0] + rootPos.x + size.width).roundToInt() - insetPx
                    val bottom = (windowLocation[1] + rootPos.y + size.height).roundToInt() - insetPx
                    val next = Rect(left, top, right, bottom)
                    if (!next.isEmpty && next != slotBounds) {
                        slotBounds = next
                        onSlotBoundsChanged?.invoke(next)
                    }
                }
                .clickable(enabled = activeApp != null && inWidgetHost == false && freeformEnabled) {
                    onLaunchMap(activePackage, slotBounds)
                },
            contentAlignment = Alignment.Center,
        ) {
            if (embeddedSupported && activePackage.isNotBlank() && !editMode) {
                EmbeddedActivitySlot(
                    packageName = activePackage,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (virtualDisplaySupported && activePackage.isNotBlank() && !editMode) {
                VirtualDisplaySlot(
                    packageName = activePackage,
                    slotId = slotId,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    val activeIcon = activeApp?.icon
                    if (activeIcon != null) {
                        Image(
                            bitmap = activeIcon.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Navigation,
                            contentDescription = null,
                            tint = style.accent,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                    Text(
                        text = navLabel,
                        color = style.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (hostChecked && !inWidgetHost && !freeformEnabled && activePackage.isNotBlank() && !editMode) {
                        Text(
                            text = "Для окна нужен Root или Shizuku",
                            color = style.textSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(style.accent)
                                    .clickable(onClick = openFullscreen)
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.OpenInFull, contentDescription = null, tint = style.onAccent, modifier = Modifier.size(14.dp))
                                Text("Открыть", color = style.onAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (onConfigureApps != null) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(style.pillBg)
                                        .border(1.dp, style.borderSubtle, RoundedCornerShape(999.dp))
                                        .clickable(onClick = onConfigureApps)
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = style.textPrimary, modifier = Modifier.size(14.dp))
                                    Text("Карта", color = style.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    } else if (installedMaps.isEmpty() && onConfigureApps != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(style.accent.copy(alpha = 0.2f))
                                .clickable(onClick = onConfigureApps)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = style.accent, modifier = Modifier.size(16.dp))
                            Text("Выбрать приложение", color = style.accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            // Когда панель скрыта (выбрано 1 приложение) — показываем аккуратную кнопку «На весь экран»
            if (!showAppBar && activePackage.isNotBlank() && !editMode && inWidgetHost) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(style.surface.copy(alpha = 0.78f))
                        .border(1.dp, style.border, CircleShape)
                        .clickable(onClick = openFullscreen),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "На весь экран",
                        tint = style.textPrimary,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }

        if (showAppBar && barPosition != "top") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(style.borderSubtle),
            )
            appSwitcherBar()
        }
    }
}
