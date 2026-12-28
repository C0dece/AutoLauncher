package com.autolauncher.shade

import android.app.ActivityManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.abs
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autolauncher.core.model.LauncherSettings
import com.autolauncher.core.model.ShadeTileItem
import com.autolauncher.core.model.ThemeTone
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.core.theme.autoLauncherGlass
import com.autolauncher.core.util.SystemUtils
import com.autolauncher.core.weather.WeatherProvider
import com.autolauncher.media.MediaState
import com.autolauncher.media.NotificationHub
import com.autolauncher.media.ShadeNotificationItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Верхняя полноширинная шторка быстрых настроек в стиле Teyes CC4 Pro — Matte Graphite:
 * сетка 4×2 крупных плиток, 2 толстых слайдера в ряд и универсальный бар мини-плеера.
 */
@Composable
fun ShadeOverlayPanel(
    visible: Boolean,
    themeTone: ThemeTone,
    media: MediaState,
    shadeTilesOrder: List<ShadeTileItem> = LauncherSettings.DEFAULT_SHADE_TILES_ORDER,
    shadeTilesEnabled: Set<ShadeTileItem> = LauncherSettings.DEFAULT_SHADE_TILES_ENABLED,
    devSimulatePhoneBattery: Boolean = false,
    onToggleTheme: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onScreenOff: () -> Unit,
    onOpenConstructor: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onSelectMediaSource: (String) -> Unit = {},
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    val isLight = themeTone == ThemeTone.LIGHT
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    val wifiInfo = remember(visible) {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val enabled = wm?.isWifiEnabled == true
        val ssid = runCatching {
            @Suppress("DEPRECATION")
            wm?.connectionInfo?.ssid?.trim('"')?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
        }.getOrNull()
        enabled to ssid
    }
    val wifiEnabled = wifiInfo.first
    val wifiName = wifiInfo.second
    val btEnabled = remember(visible) {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        bm?.adapter?.isEnabled == true
    }
    val ramInfo = remember(visible) {
        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            val free = mi.availMem / (1024f * 1024f * 1024f)
            val total = mi.totalMem / (1024f * 1024f * 1024f)
            String.format(Locale.US, "%.1f / %.1f ГБ", free, total)
        }.getOrNull()
    }
    val batteryPct = remember(visible) {
        runCatching {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 1..100 }
        }.getOrNull()
    }
    val now = remember(visible) { Date() }
    val timeText = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(now) }
    val dateText = remember(now) { SimpleDateFormat("EEE, dd MMM", Locale.forLanguageTag("ru")).format(now) }

    var brightness by remember(visible) {
        val current = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 198)
        }.getOrDefault(198)
        mutableFloatStateOf(current / 255f)
    }
    var volume by remember(visible) {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
    }
    var muted by remember(visible) {
        mutableStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0)
    }
    var ramLabel by remember(visible, ramInfo) { mutableStateOf(ramInfo ?: "Очистить") }
    var lastStatus by remember(visible) { mutableStateOf<String?>(null) }
    var expandedFull by remember(visible) { mutableStateOf(false) }
    var confirmReboot by remember(visible) { mutableStateOf(false) }
    val weather by WeatherProvider.state.collectAsState()
    val liveVolumeLevel by ShadeController.volumeLevel.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(visible) {
        if (visible) {
            WeatherProvider.refreshIfNeeded(context)
        }
    }

    val shadeBgBrush = style.shadeBgBrush
    val shadeBorderBrush = style.glassBorderBrush
    val bottomShape = if (expandedFull) {
        RoundedCornerShape(0.dp)
    } else {
        RoundedCornerShape(bottomStart = style.cardRadius.coerceAtLeast(16.dp), bottomEnd = style.cardRadius.coerceAtLeast(16.dp))
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.18f))
                .clickable(onClick = onClose),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (expandedFull) Modifier.fillMaxHeight() else Modifier)
                    .clip(bottomShape)
                    .background(shadeBgBrush)
                    .border(1.dp, shadeBorderBrush, bottomShape)
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = rememberDraggableState { },
                        onDragStopped = { velocity ->
                            when {
                                velocity > 240f && !expandedFull -> expandedFull = true
                                velocity < -240f -> if (expandedFull) expandedFull = false else onClose()
                            }
                        },
                    )
                    .clickable(enabled = false) {}
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Компактная шапка: часы, дата, кнопки справа (без лишнего текста про авто/мотор)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = timeText,
                            color = style.textPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = dateText,
                            color = style.textSecondary,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                        )
                        if (batteryPct != null) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(style.accent.copy(alpha = 0.15f))
                                    .border(1.dp, style.accent.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(style.accent),
                                )
                                Text(
                                    text = "Заряд $batteryPct%",
                                    color = style.accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Индикаторы закрытой шторки + погода + заряд телефона по BT (эмуляция из настроек разработчика)
                        if (weather != null) {
                            Row(
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(style.pillBg)
                                    .border(1.dp, style.borderSubtle, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Rounded.WbCloudy, contentDescription = "Погода", tint = style.accent, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "${weather!!.formattedTemp} ${weather!!.label}",
                                    color = style.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                        if (devSimulatePhoneBattery) {
                            Row(
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(style.pillBg)
                                    .border(1.dp, style.borderSubtle, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Smartphone, contentDescription = "Заряд телефона", tint = style.textPrimary, modifier = Modifier.size(15.dp))
                                Text("82%", color = style.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Icon(
                            imageVector = if (btEnabled) Icons.Rounded.Bluetooth else Icons.Rounded.BluetoothDisabled,
                            contentDescription = "Bluetooth",
                            tint = if (btEnabled) style.accent else style.textSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                        Box(modifier = Modifier.size(19.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Wifi,
                                contentDescription = "Wi-Fi",
                                tint = if (wifiEnabled) style.textPrimary else style.textSecondary,
                                modifier = Modifier.size(17.dp),
                            )
                            if (wifiEnabled) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF34D399)),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(style.pillBg)
                                .border(1.dp, style.borderSubtle, CircleShape)
                                .clickable {
                                    onClose()
                                    onOpenSettings()
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Настройки",
                                tint = style.textPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0x26FFFFFF))
                                .clickable(onClick = onClose),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Скрыть шторку",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                // 3 ровные колонки одной высоты (116dp):
                // Слева: компактная сетка 2×2 (по 54dp) · По центру: 2 слайдера (по 54dp) · Справа: узкий плеер
                val controlHeight = 116.dp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    // Колонка 1: компактная сетка 2×2
                    Column(
                        modifier = Modifier
                            .weight(0.35f)
                            .height(controlHeight),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ShadeToggleTile(
                                icon = Icons.Rounded.Wifi,
                                title = "Wi-Fi",
                                subtitle = wifiName ?: if (wifiEnabled) "Вкл." else "Выкл.",
                                active = wifiEnabled,
                                compact = true,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            ) {
                                onClose()
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }
                            ShadeToggleTile(
                                icon = if (btEnabled) Icons.Rounded.Bluetooth else Icons.Rounded.BluetoothDisabled,
                                title = "Bluetooth",
                                subtitle = if (btEnabled) "Вкл." else "Выкл.",
                                active = btEnabled,
                                compact = true,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            ) {
                                onClose()
                                runCatching {
                                    com.autolauncher.core.util.TeyesSystemApps.launch(
                                        context,
                                        com.autolauncher.core.util.TeyesSystemApps.BLUETOOTH,
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ShadeToggleTile(
                                icon = if (isLight) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                title = if (isLight) "День" else "Ночь",
                                subtitle = if (isLight) "Светлая" else "Графит",
                                active = !isLight && style.shadeHighlightAllTiles,
                                compact = true,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                onClick = onToggleTheme,
                            )
                            ShadeToggleTile(
                                icon = Icons.Rounded.VisibilityOff,
                                title = "Гасить",
                                subtitle = "Экран",
                                active = false,
                                compact = true,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            ) {
                                onClose()
                                onScreenOff()
                            }
                        }
                    }

                    // Колонка 2: 2 горизонтальных слайдера друг над другом (в сторону плеера)
                    Column(
                        modifier = Modifier
                            .weight(0.34f)
                            .height(controlHeight),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ShadeBarSlider(
                            icon = Icons.Rounded.Brightness6,
                            label = "Яркость",
                            valueText = "${(brightness * 100).roundToInt()}%",
                            value = brightness,
                            isWhiteFill = style.brightnessWhiteSlider,
                            onIconClick = {
                                if (SystemUtils.canWriteSettings(context)) {
                                    runCatching {
                                        val curMode = Settings.System.getInt(
                                            context.contentResolver,
                                            Settings.System.SCREEN_BRIGHTNESS_MODE,
                                            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                                        )
                                        val nextMode = if (curMode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC) {
                                            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                                        } else {
                                            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                                        }
                                        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, nextMode)
                                        lastStatus = if (nextMode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC) {
                                            "Автояркость включена"
                                        } else {
                                            "Ручная яркость"
                                        }
                                    }
                                } else {
                                    lastStatus = "Нет права WRITE_SETTINGS для яркости"
                                }
                            },
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        ) { v ->
                            brightness = v
                            if (SystemUtils.canWriteSettings(context)) {
                                runCatching {
                                    Settings.System.putInt(
                                        context.contentResolver,
                                        Settings.System.SCREEN_BRIGHTNESS,
                                        (v * 255).toInt().coerceIn(10, 255),
                                    )
                                }
                            } else {
                                lastStatus = "Нет права WRITE_SETTINGS для яркости"
                            }
                        }

                        ShadeBarSlider(
                            icon = if (muted || volume <= 0.01f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            label = "Громкость",
                            valueText = if (muted || volume <= 0.01f) "Выкл." else "${(volume * 100).roundToInt()}%",
                            value = volume,
                            isWhiteFill = style.brightnessWhiteSlider,
                            onIconClick = {
                                muted = !muted
                                if (muted) {
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
                                    volume = 0f
                                    ShadeController.setVolumeLevel(0)
                                } else {
                                    val restore = (maxVolume * 0.4f).roundToInt().coerceAtLeast(1)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, restore, 0)
                                    volume = restore.toFloat() / maxVolume
                                    ShadeController.setVolumeLevel(restore)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        ) { v ->
                            volume = v
                            muted = v <= 0.01f
                            val level = (v * maxVolume).toInt().coerceIn(0, maxVolume)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, level, 0)
                            ShadeController.setVolumeLevel(level)
                        }
                    }

                    // Колонка 3: более узкий плеер справа, точно той же высоты (156dp)
                    var livePosMs by remember(media.title, media.positionMs, media.isPlaying) {
                        mutableLongStateOf(media.currentEstimatedPositionMs())
                    }
                    LaunchedEffect(visible, media.isPlaying, media.title, media.positionMs, media.durationMs) {
                        livePosMs = media.currentEstimatedPositionMs()
                        while (visible && media.isPlaying) {
                            delay(500L)
                            livePosMs = media.currentEstimatedPositionMs()
                        }
                    }
                    Row(
                        modifier = Modifier
                            .weight(0.31f)
                            .height(controlHeight)
                            .autoLauncherGlass(style, radius = 14.dp, elevated = true)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Слева: квадратная обложка во всю высоту карточки (100×100dp)
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(style.accent.copy(alpha = 0.20f))
                                .border(1.dp, style.accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            val artwork = media.artwork
                            if (artwork != null) {
                                Image(
                                    bitmap = artwork.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.Album,
                                    contentDescription = null,
                                    tint = style.accent,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                        }

                        // Справа: заголовок + источник + прогресс плотно сверху, внизу кнопки по центру между обложкой и временем
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(end = 4.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            val tightTextStyle = remember {
                                TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                            }
                            Column {
                                Text(
                                    text = media.title,
                                    color = style.textPrimary,
                                    fontSize = 14.5.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = tightTextStyle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                val srcLabel = media.sourceLabel.trim().uppercase(Locale.getDefault()).ifEmpty { "АУДИО" }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (media.hasActiveSession) Color(0xFF34D399) else style.textSecondary),
                                    )
                                    Text(
                                        text = srcLabel,
                                        color = style.textSecondary,
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp,
                                        letterSpacing = 0.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        style = tightTextStyle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                val progress = if (media.durationMs > 0L) {
                                    (livePosMs.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (isLight) Color(0x240F172A) else Color(0x2EFFFFFF)),
                                ) {
                                    if (progress > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(progress)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(if (isLight) style.accent else Color.White),
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .clickable(onClick = onMediaPrev),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Назад", tint = style.textPrimary, modifier = Modifier.size(24.dp))
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(style.playButtonBg)
                                                .clickable(onClick = onMediaPlayPause),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = "Пауза/Пуск",
                                                tint = style.playButtonTint,
                                                modifier = Modifier.size(26.dp),
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .clickable(onClick = onMediaNext),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.SkipNext, contentDescription = "Далее", tint = style.textPrimary, modifier = Modifier.size(24.dp))
                                        }
                                    }
                                }

                                if (media.durationMs > 0L) {
                                    Text(
                                        text = "${formatShadeDuration(livePosMs)} / ${formatShadeDuration(media.durationMs)}",
                                        color = style.textSecondary,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                if (lastStatus != null) {
                    Text(
                        text = lastStatus!!,
                        color = style.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                // Живые системные уведомления показываются только при втором свайпе вниз (FULL).
                val notifications by NotificationHub.notifications.collectAsState()
                if (expandedFull) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .then(if (expandedFull) Modifier.weight(1f) else Modifier),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (notifications.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(32.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Уведомления · ${notifications.size}",
                                    color = style.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(style.pillBg)
                                        .border(1.dp, style.borderSubtle, RoundedCornerShape(999.dp))
                                        .clickable { NotificationHub.clearAll() }
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "Очистить все",
                                        color = style.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (expandedFull) {
                                            Modifier.weight(1f)
                                        } else {
                                            Modifier.heightIn(max = 112.dp)
                                        },
                                    )
                                    .clipToBounds()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                notifications.forEach { item ->
                                    androidx.compose.runtime.key(item.key) {
                                        SwipeableNotificationCard(
                                            item = item,
                                            onDismiss = { NotificationHub.dismiss(item.key) },
                                            onOpen = {
                                                runCatching { item.contentIntent?.send() }
                                                onClose()
                                            },
                                        )
                                    }
                                }
                            }
                        } else if (expandedFull) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // Нижняя ручка: тап переключает половина <-> во весь рост, свайп вниз раскрывает, свайп вверх сворачивает/закрывает
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = rememberDraggableState { },
                            onDragStopped = { velocity ->
                                when {
                                    velocity > 250f -> expandedFull = true
                                    velocity < -250f -> {
                                        if (expandedFull) expandedFull = false else onClose()
                                    }
                                }
                            },
                        )
                        .clickable { expandedFull = !expandedFull },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(style.textSecondary.copy(alpha = 0.45f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun SwipeableNotificationCard(
    item: ShadeNotificationItem,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
) {
    val style = LocalAutoLauncherStyle.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 64.dp.toPx() }
    val flyOutPx = with(density) { 600.dp.toPx() }
    val offsetX = remember(item.key) { Animatable(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .draggable(
                enabled = true,
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta ->
                    scope.launch {
                        offsetX.snapTo(offsetX.value + delta)
                    }
                },
                onDragStopped = { velocity ->
                    val current = offsetX.value
                    val shouldDismiss = abs(current) >= dismissThresholdPx || abs(velocity) >= 350f
                    if (shouldDismiss) {
                        val target = if (current > 0f || (current == 0f && velocity > 0f)) flyOutPx else -flyOutPx
                        scope.launch {
                            offsetX.animateTo(target, animationSpec = tween(150))
                            onDismiss()
                        }
                    } else {
                        scope.launch {
                            offsetX.animateTo(0f, animationSpec = tween(180))
                        }
                    }
                },
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .graphicsLayer {
                    alpha = (1f - (abs(offsetX.value) / (dismissThresholdPx * 2.8f))).coerceIn(0.15f, 1f)
                }
                .autoLauncherGlass(style, radius = 13.dp, elevated = true)
                .clickable { if (abs(offsetX.value) < 6f) onOpen() }
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(item.appLabel, color = style.accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        if (item.title.isNotBlank()) {
                            Text(item.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (item.text.isNotBlank()) {
                        Text(
                            item.text,
                            color = style.textSecondary,
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0x18FFFFFF))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Убрать", tint = style.textSecondary, modifier = Modifier.size(15.dp))
                }
            }
            if (item.actions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item.actions.forEach { act ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(style.accent.copy(alpha = 0.16f))
                                .border(1.dp, style.accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                .clickable {
                                    act.onClickLocal?.invoke() ?: run {
                                        runCatching { act.intent?.send() }
                                        onOpen()
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = act.title,
                                color = Color(0xFFBAE6FD),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShadeToggleTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    active: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val style = LocalAutoLauncherStyle.current
    val useLightFill = active && (style.brightnessWhiteSlider || style.isLightAccent)
    val activeFill = if (style.brightnessWhiteSlider && active) Color(0xFFF1F5F9) else style.accent
    val iconTint = when {
        useLightFill -> Color(0xFF0F172A)
        active -> style.onAccent
        style.isLight -> Color(0xFF334155)
        else -> Color.White.copy(alpha = 0.78f)
    }
    val titleTint = when {
        useLightFill -> Color(0xFF0F172A)
        active -> style.onAccent
        else -> style.textPrimary
    }
    val subTint = when {
        useLightFill -> Color(0xFF334155)
        active -> style.onAccent.copy(alpha = 0.82f)
        else -> style.textSecondary.copy(alpha = 0.85f)
    }
    val tightTextStyle = remember {
        TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
    }

    Row(
        modifier = modifier
            .autoLauncherGlass(
                style = style,
                radius = 14.dp,
                elevated = !active,
                tint = if (active) activeFill else null,
                alphaScale = 1.25f,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 12.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 11.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = iconTint,
            modifier = Modifier.size(if (compact) 21.dp else 23.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Text(
                text = title,
                color = titleTint,
                fontSize = if (compact) 12.5.sp else 13.5.sp,
                lineHeight = if (compact) 14.sp else 15.sp,
                fontWeight = FontWeight.SemiBold,
                style = tightTextStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = subTint,
                fontSize = if (compact) 10.5.sp else 11.sp,
                lineHeight = if (compact) 12.sp else 13.sp,
                fontWeight = FontWeight.Normal,
                style = tightTextStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun ShadeBarSlider(
    icon: ImageVector,
    label: String,
    valueText: String,
    value: Float,
    isWhiteFill: Boolean = false,
    onIconClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onValueChange: (Float) -> Unit,
) {
    val style = LocalAutoLauncherStyle.current
    val clamped = value.coerceIn(0f, 1f)
    val effectiveWhite = isWhiteFill || style.isLightAccent
    val fillTint = Color(0xFF0F172A)
    val trackTint = Color.White

    BoxWithConstraints(
        modifier = modifier
            .autoLauncherGlass(style, radius = 14.dp, elevated = true)
            .clip(RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onValueChange(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onValueChange(frac)
                }
            },
    ) {
        val fillWidth = (maxWidth * clamped).coerceAtLeast(if (clamped > 0.01f) 2.dp else 0.dp)
        // Слой 1: фон + светлый текст на тёмной части дорожки
        SliderContentRow(
            icon = icon,
            label = label,
            valueText = valueText,
            tint = trackTint,
            onIconClick = onIconClick,
        )
        // Слой 2: заливка + тёмный текст, обрезанный строго по правой границе заливки (100% контраст даже посреди цифры!)
        if (clamped > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        clipRect(right = size.width * clamped) {
                            this@drawWithContent.drawContent()
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(fillWidth)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isWhiteFill) {
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xFFF8FAFC), Color(0xFFE2E8F0)),
                                )
                            } else {
                                Brush.horizontalGradient(
                                    colors = listOf(style.accent.copy(alpha = 0.75f), style.accent.copy(alpha = 0.95f)),
                                )
                            },
                        ),
                )
                SliderContentRow(
                    icon = icon,
                    label = label,
                    valueText = valueText,
                    tint = if (effectiveWhite) fillTint else Color.White,
                    onIconClick = null,
                )
            }
        }
    }
}

@Composable
private fun SliderContentRow(
    icon: ImageVector,
    label: String,
    valueText: String,
    tint: Color,
    onIconClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .then(if (onIconClick != null) Modifier.clickable(onClick = onIconClick) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = label,
                color = tint,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = valueText,
            color = tint,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

private fun formatShadeDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", totalSec / 60L, totalSec % 60L)
}
