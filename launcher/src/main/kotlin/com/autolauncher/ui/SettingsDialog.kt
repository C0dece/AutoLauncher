package com.autolauncher.ui

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autolauncher.core.model.DockPosition
import com.autolauncher.core.model.GlassPreset
import com.autolauncher.core.model.GridPreset
import com.autolauncher.core.model.LauncherSettings
import com.autolauncher.core.model.ShadeTileItem
import com.autolauncher.core.model.StatusBarItem
import com.autolauncher.core.model.ThemeTone
import com.autolauncher.core.model.applyGlassPreset
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.core.theme.autoLauncherGlass
import com.autolauncher.core.util.AppDiscovery
import com.autolauncher.core.util.DiscoveredApp
import com.autolauncher.core.util.RootSystemBootstrap
import com.autolauncher.core.util.SystemUtils
import com.autolauncher.diagnostics.DiagnosticsPanel
import com.autolauncher.diagnostics.PermissionWizardPanel
import com.autolauncher.media.NotificationHub
import com.autolauncher.shade.ShadeController
import com.autolauncher.shade.ShadeOverlayService
import com.autolauncher.updater.GitHubUpdater
import com.autolauncher.updater.InstallResult
import com.autolauncher.updater.UpdateCheckResult
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Wifi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val ACCENT_PRESETS = listOf(
    0xFF0A84FFL, // Slate Blue (референс)
    0xFF38BDF8L, // Sky CC4 Pro
    0xFF06B6D4L, // Cyan
    0xFF4C7DF0L, // Royal Blue
    0xFF14B8A6L, // Teal
    0xFF34D399L, // Emerald
    0xFF84CC16L, // Lime
    0xFFF59E0BL, // Amber
    0xFFD97706L, // Gold / Sand
    0xFFFB7185L, // Coral
    0xFFF43F5EL, // Rose
    0xFFA855F7L, // Violet
    0xFFE2E8F0L, // Matte White (матово-белый акцент)
)

@Composable
fun SettingsOverlay(
    settings: LauncherSettings,
    edition: String,
    versionName: String,
    obdSupported: Boolean,
    defaultGistToken: String = "",
    initialTab: Int = 0,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onReconnectObd: () -> Unit,
    onClose: () -> Unit,
    onEnterEditMode: () -> Unit = {},
) {
    val style = LocalAutoLauncherStyle.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 5)) }
    val tabs = listOf(
        "Внешний вид" to Icons.Rounded.Palette,
        "Сетка и док" to Icons.Rounded.GridView,
        "OBD2" to Icons.Rounded.DirectionsCar,
        "Шторка" to Icons.Rounded.Layers,
        "Камера" to Icons.Rounded.Videocam,
        "Система" to Icons.Rounded.Tune,
    )

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Левый рейл категорий — отдельная карточка .cc4-glass (1-в-1 по settings_appearance.html)
        Column(
            modifier = Modifier
                .width(248.dp)
                .fillMaxHeight()
                .autoLauncherGlass(style, radius = style.cardRadius)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
                Text(
                    "НАСТРОЙКИ CC4 PRO",
                    color = style.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
                tabs.forEachIndexed { index, (title, icon) ->
                    val active = selectedTab == index
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) style.accent.copy(alpha = 0.22f) else Color.Transparent)
                            .border(
                                width = if (active) 1.dp else 0.dp,
                                color = if (active) style.accent.copy(alpha = 0.6f) else Color.Transparent,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable { selectedTab = index }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (active) style.accent else style.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = title,
                            color = if (active) style.accent else style.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(style.elevated)
                        .border(1.dp, style.borderSubtle, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Teyes CC3 · v$versionName",
                        color = style.textSecondary,
                        fontSize = 11.sp,
                    )
                    Text(
                        text = "CC4 Pro UI · $edition",
                        color = style.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            // Правая отдельная карточка параметров (.cc4-glass)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .autoLauncherGlass(style, radius = style.cardRadius),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tabs[selectedTab].first,
                        color = style.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(style.elevated)
                            .border(1.dp, style.border, CircleShape)
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = style.textPrimary, modifier = Modifier.size(18.dp))
                    }
                }
                HorizontalDivider(color = style.border)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (selectedTab) {
                        0 -> AppearanceTab(settings, onUpdateSettings)
                        1 -> GridAndDockTab(settings, onUpdateSettings, onEnterEditMode)
                        2 -> ObdTab(settings, obdSupported, onUpdateSettings, onReconnectObd)
                        3 -> ShadeTab(settings, onUpdateSettings)
                        4 -> CameraTab(settings, onUpdateSettings)
                        5 -> SystemAndAboutTab(settings, edition, versionName, obdSupported, defaultGistToken, onUpdateSettings, onReconnectObd)
                    }
                }
            }
    }
}

@Composable
private fun AppearanceTab(
    settings: LauncherSettings,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val style = LocalAutoLauncherStyle.current

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val dest = File(context.filesDir, "custom_wallpaper.jpg")
                val copied = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    }
                    dest.exists() && dest.length() > 0L
                }.getOrDefault(false)
                if (copied) {
                    withContext(Dispatchers.Main) {
                        onUpdateSettings { it.copy(wallpaperPath = dest.absolutePath) }
                    }
                }
            }
        }
    }

    // Живое мини-превью текущего стиля
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .autoLauncherGlass(style, radius = style.cardRadius)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .autoLauncherGlass(style, radius = 12.dp, tint = style.accent, alphaScale = 1.25f)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.Wifi, contentDescription = null, tint = style.onAccent, modifier = Modifier.size(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("Wi-Fi", color = style.onAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("Вкл.", color = style.onAccent.copy(alpha = 0.82f), fontSize = 10.sp)
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Превью стиля · ${settings.themeTone.label}",
                color = style.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Text(
                text = "Карточки ${(settings.cardAlpha * 100).toInt()}% · Шторка ${(settings.shadeAlpha * 100).toInt()}% · Рамка ${String.format(java.util.Locale.US, "%.1f", settings.borderWidthDp)}dp",
                color = style.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(style.playButtonBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = style.playButtonTint, modifier = Modifier.size(22.dp))
        }
    }

    // 9 полноценных тем (сетка 3×3)
    SectionTitle("Тема и фон рабочего стола (${ThemeTone.entries.size})")
    val themePreviews = listOf(
        ThemeTone.GRAPHITE to listOf(Color(0xFF131A24), Color(0xFF1B232F), Color(0xFF2B3544)),
        ThemeTone.AURORA to listOf(Color(0xFF060E14), Color(0xFF0D2D34), Color(0xFF1D4E89)),
        ThemeTone.TITANIUM to listOf(Color(0xFF0C0D10), Color(0xFF272A31), Color(0xFF92400E)),
        ThemeTone.DARK to listOf(Color(0xFF050608), Color(0xFF111318), Color(0xFF1E293B)),
        ThemeTone.MIDNIGHT to listOf(Color(0xFF0A0F1E), Color(0xFF16203B), Color(0xFF2563EB)),
        ThemeTone.FOREST to listOf(Color(0xFF0A1412), Color(0xFF162A25), Color(0xFF059669)),
        ThemeTone.BURGUNDY to listOf(Color(0xFF160B10), Color(0xFF2B1620), Color(0xFFBE123C)),
        ThemeTone.AMOLED to listOf(Color(0xFF000000), Color(0xFF050608), Color(0xFF14181F)),
        ThemeTone.LIGHT to listOf(Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFF94A3B8)),
    )
    themePreviews.chunked(3).forEach { rowItems ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            rowItems.forEach { (tone, colors) ->
                val selected = settings.themeTone == tone
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) style.accent.copy(alpha = 0.16f) else style.subTile)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) style.accent else style.borderSubtle,
                            shape = RoundedCornerShape(14.dp),
                        )
                        .clickable { onUpdateSettings { it.copy(themeTone = tone) } }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(androidx.compose.ui.graphics.Brush.linearGradient(colors = colors))
                            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(8.dp)),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = tone.label,
                            color = if (selected) style.textPrimary else style.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (selected) {
                            Text("Активно", color = style.accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    // Свои обои
    SectionTitle("Свои обои рабочего стола")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(style.subTile)
            .border(1.dp, style.borderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (settings.wallpaperPath.isNotBlank()) "Установлены свои обои" else "Обои не выбраны",
                color = style.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Лучше всего смотрятся тёмные фото — сквозь дымчатое стекло",
                color = style.textSecondary,
                fontSize = 11.sp,
            )
        }
        Button(
            onClick = { wallpaperPicker.launch("image/*") },
            colors = ButtonDefaults.buttonColors(containerColor = style.accent, contentColor = style.onAccent),
        ) {
            Text("Выбрать", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
        }
        if (settings.wallpaperPath.isNotBlank()) {
            OutlinedButton(
                onClick = {
                    val path = settings.wallpaperPath
                    onUpdateSettings { it.copy(wallpaperPath = "") }
                    scope.launch(Dispatchers.IO) { runCatching { File(path).delete() } }
                },
            ) {
                Text("Убрать", color = style.textPrimary, fontSize = 12.5.sp)
            }
        }
    }
    if (settings.wallpaperPath.isNotBlank()) {
        AppearanceSliderCard(
            title = "Затемнение обоев",
            valueText = "${(settings.wallpaperDim * 100).toInt()}%",
            value = settings.wallpaperDim,
            range = 0.0f..0.85f,
            onChange = { v -> onUpdateSettings { it.copy(wallpaperDim = v) } },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    // Быстрые пресеты стекла + сброс
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionTitle("Быстрый стиль стекла")
        Text(
            text = "Сбросить стиль",
            color = style.accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    onUpdateSettings { s ->
                        s.copy(
                            themeTone = ThemeTone.GRAPHITE,
                            accentColorHex = 0xFF0A84FF,
                            playButtonWhite = true,
                            brightnessWhiteSlider = true,
                            shadeHighlightAllTiles = false,
                        ).applyGlassPreset(GlassPreset.SLATE)
                    }
                }
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlassPreset.entries.forEach { preset ->
            val target = remember(preset, settings.themeTone) { settings.applyGlassPreset(preset) }
            val active = kotlin.math.abs(settings.cardAlpha - target.cardAlpha) < 0.03f &&
                kotlin.math.abs(settings.shadeAlpha - target.shadeAlpha) < 0.03f &&
                kotlin.math.abs(settings.borderWidthDp - target.borderWidthDp) < 0.1f
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) style.accent.copy(alpha = 0.24f) else style.subTile)
                    .border(
                        width = 1.dp,
                        color = if (active) style.accent else style.borderSubtle,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .clickable { onUpdateSettings { it.applyGlassPreset(preset) } }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = preset.label,
                    color = if (active) style.textPrimary else style.textSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }

    // 2 колонки: Акцентный цвет + Скругление карточек
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(style.subTile)
                .border(1.dp, style.borderSubtle, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Акцентный цвет (${ACCENT_PRESETS.size})", color = style.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ACCENT_PRESETS.chunked(6).forEach { rowHex ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowHex.forEach { hex ->
                            val selected = settings.accentColorHex == hex
                            val borderColor = if (selected) {
                                if (hex == 0xFFE2E8F0L) Color(0xFF38BDF8) else Color.White
                            } else {
                                Color(0x30FFFFFF)
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(if (selected) 2.5.dp else 1.dp, borderColor, CircleShape)
                                    .clickable { onUpdateSettings { it.copy(accentColorHex = hex) } },
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(style.subTile)
                .border(1.dp, style.borderSubtle, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Скругление карточек", color = style.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(12f to "Строгое", 20f to "Среднее", 26f to "Мягкое").forEach { (dpVal, label) ->
                    val active = kotlin.math.abs(settings.cardRadiusDp - dpVal) < 2.5f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (active) style.accent.copy(alpha = 0.25f) else style.subTile)
                            .border(1.dp, if (active) style.accent.copy(alpha = 0.6f) else style.borderSubtle, RoundedCornerShape(11.dp))
                            .clickable { onUpdateSettings { it.copy(cardRadiusDp = dpVal) } }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, color = if (active) style.textPrimary else style.textSecondary, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
                    }
                }
            }
        }
    }

    SectionTitle("Прозрачность поверхностей")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AppearanceSliderCard(
            title = "Карточки и окна",
            valueText = "${(settings.cardAlpha * 100).toInt()}%",
            value = settings.cardAlpha,
            range = 0.45f..1.0f,
            onChange = { v -> onUpdateSettings { it.copy(cardAlpha = v) } },
            modifier = Modifier.weight(1f),
        )
        AppearanceSliderCard(
            title = "Шторка",
            valueText = "${(settings.shadeAlpha * 100).toInt()}%",
            value = settings.shadeAlpha,
            range = 0.55f..1.0f,
            onChange = { v -> onUpdateSettings { it.copy(shadeAlpha = v) } },
            modifier = Modifier.weight(1f),
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AppearanceSliderCard(
            title = "Правый док",
            valueText = "${(settings.dockAlpha * 100).toInt()}%",
            value = settings.dockAlpha,
            range = 0.50f..1.0f,
            onChange = { v -> onUpdateSettings { it.copy(dockAlpha = v) } },
            modifier = Modifier.weight(1f),
        )
        AppearanceSliderCard(
            title = "Статус-бар",
            valueText = "${(settings.statusBarAlpha * 100).toInt()}%",
            value = settings.statusBarAlpha,
            range = 0.40f..1.0f,
            onChange = { v -> onUpdateSettings { it.copy(statusBarAlpha = v) } },
            modifier = Modifier.weight(1f),
        )
    }

    SectionTitle("Рамки и форма")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AppearanceSliderCard(
            title = "Яркость рамок",
            valueText = "${(settings.borderAlpha * 100).toInt()}%",
            value = settings.borderAlpha,
            range = 0.0f..0.45f,
            onChange = { v -> onUpdateSettings { it.copy(borderAlpha = v) } },
            modifier = Modifier.weight(1f),
        )
        AppearanceSliderCard(
            title = "Толщина рамок",
            valueText = String.format(java.util.Locale.US, "%.1f dp", settings.borderWidthDp),
            value = settings.borderWidthDp,
            range = 0.0f..2.0f,
            onChange = { v -> onUpdateSettings { it.copy(borderWidthDp = v) } },
            modifier = Modifier.weight(1f),
        )
    }

    SectionTitle("Атмосфера и контраст")
    SwitchRow(
        title = "Мягкое фоновое свечение",
        checked = settings.glowEnabled,
        onCheckedChange = { v -> onUpdateSettings { it.copy(glowEnabled = v) } },
    )
    if (settings.glowEnabled) {
        AppearanceSliderCard(
            title = "Интенсивность свечения",
            valueText = "${(settings.glowIntensity * 100).toInt()}%",
            value = settings.glowIntensity,
            range = 0.04f..0.45f,
            onChange = { v -> onUpdateSettings { it.copy(glowIntensity = v) } },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(0 to "Свечение сверху", 1 to "По центру", 2 to "По краям").forEach { (id, label) ->
                val active = settings.bgGlowStyle == id
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (active) style.accent.copy(alpha = 0.24f) else style.subTile)
                        .border(1.dp, if (active) style.accent else style.borderSubtle, RoundedCornerShape(11.dp))
                        .clickable { onUpdateSettings { it.copy(bgGlowStyle = id) } }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = if (active) style.textPrimary else style.textSecondary, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
                }
            }
        }
    }
    SwitchRow(
        title = "Белая контрастная кнопка Play (как в референсе)",
        checked = settings.playButtonWhite,
        onCheckedChange = { v -> onUpdateSettings { it.copy(playButtonWhite = v) } },
    )
    SwitchRow(
        title = "Матовый белый стиль интерфейса (как у яркости)",
        checked = settings.brightnessWhiteSlider,
        onCheckedChange = { v -> onUpdateSettings { it.copy(brightnessWhiteSlider = v) } },
    )
    SwitchRow(
        title = "Подсвечивать все активные плитки шторки цветом акцента",
        checked = settings.shadeHighlightAllTiles,
        onCheckedChange = { v -> onUpdateSettings { it.copy(shadeHighlightAllTiles = v) } },
    )
    SwitchRow(
        title = "Прозрачная верхняя полоса на главном экране",
        checked = settings.statusBarTransparentOnHome,
        onCheckedChange = { v -> onUpdateSettings { it.copy(statusBarTransparentOnHome = v) } },
    )
}

@Composable
private fun AppearanceSliderCard(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalAutoLauncherStyle.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(style.subTile)
            .border(1.dp, style.borderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = style.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(valueText, color = style.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        ThinSlider(
            value = value,
            range = range,
            onChange = onChange,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GridAndDockTab(
    settings: LauncherSettings,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onEnterEditMode: () -> Unit = {},
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    var installedMaps by remember { mutableStateOf<List<DiscoveredApp>>(emptyList()) }

    LaunchedEffect(Unit) {
        installedMaps = withContext(Dispatchers.IO) {
            AppDiscovery.discoverMapApps(context, loadIcons = false)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onEnterEditMode,
            colors = ButtonDefaults.buttonColors(
                containerColor = style.accent,
                contentColor = style.onAccent,
            ),
        ) {
            Text("Редактировать экраны и виджеты", fontWeight = FontWeight.SemiBold)
        }
        if (settings.customGridEnabled) {
            OutlinedButton(
                onClick = { onUpdateSettings { it.copy(customGridEnabled = false) } },
            ) {
                Text("Классический экран CC4", color = style.textPrimary)
            }
        }
    }

    HorizontalDivider(color = style.border)

    SettingRow("Плотность сетки") {
        SegmentedPillRow(
            items = GridPreset.entries.map { it.label },
            selectedIndex = GridPreset.entries.indexOf(settings.gridPreset),
            onSelect = { idx -> onUpdateSettings { it.copy(gridPreset = GridPreset.entries[idx]) } },
        )
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = {
                onUpdateSettings {
                    it.copy(
                        gridPreset = GridPreset.G12X6,
                        widgetPlacements = LauncherSettings.defaultPlacements(),
                    )
                }
            },
        ) {
            Text("Применить раскладку CC4 (12×6)", color = style.accent)
        }
        OutlinedButton(
            onClick = { onUpdateSettings { it.copy(widgetPlacements = LauncherSettings.defaultPlacements()) } },
        ) {
            Text("Сбросить виджеты по умолчанию", color = style.textPrimary)
        }
    }

    HorizontalDivider(color = style.border)

    SettingRow("Расположение дока") {
        SegmentedPillRow(
            items = DockPosition.entries.map { it.label },
            selectedIndex = DockPosition.entries.indexOf(settings.dockPosition),
            onSelect = { idx -> onUpdateSettings { it.copy(dockPosition = DockPosition.entries[idx]) } },
        )
    }

    HorizontalDivider(color = style.border)

    SectionTitle("Автозапуск в фоне (для кнопок на руле)")
    Text(
        text = "Навигатор по умолчанию запускается для быстрой работы кнопок на руле и виджета карты.",
        color = style.textSecondary,
        fontSize = 12.sp,
    )
    if (installedMaps.isEmpty()) {
        Text("Установленных навигаторов (geo:) не найдено.", color = style.textSecondary, fontSize = 12.sp)
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            installedMaps.forEach { app ->
                TogglePillChip(
                    label = app.label,
                    selected = settings.defaultNavPackage == app.packageName,
                    onClick = { onUpdateSettings { it.copy(defaultNavPackage = app.packageName) } },
                )
            }
        }
    }
}

@Composable
private fun ObdTab(
    settings: LauncherSettings,
    obdSupported: Boolean,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onReconnectObd: () -> Unit,
) {
    val style = LocalAutoLauncherStyle.current
    if (!obdSupported) {
        Text(
            text = "В этой сборке (lite) модуль OBD2 отключён.",
            color = style.textSecondary,
            fontSize = 14.sp,
        )
        return
    }

    SwitchRow(
        title = "Включить модуль OBD2-телеметрии",
        checked = settings.obdEnabled,
        onCheckedChange = { enabled ->
            onUpdateSettings { it.copy(obdEnabled = enabled) }
            onReconnectObd()
        },
    )
    if (settings.obdEnabled) {
        HorizontalDivider(color = style.border)
        if (!settings.obdEmulationEnabled) {
            SettingRow("Скорость порта (baud)") {
                val rates = listOf(38400, 115200)
                SegmentedPillRow(
                    items = rates.map { "$it" },
                    selectedIndex = rates.indexOf(settings.obdBaudRate).coerceAtLeast(0),
                    onSelect = { idx ->
                        onUpdateSettings { it.copy(obdBaudRate = rates[idx]) }
                        onReconnectObd()
                    },
                )
            }
        }
        SliderRow(
            label = "Интервал опроса PID",
            valueLabel = "${settings.obdPollIntervalMs} мс",
            value = settings.obdPollIntervalMs.toFloat(),
            range = 500f..1000f,
            onChange = { v -> onUpdateSettings { it.copy(obdPollIntervalMs = v.toInt()) } },
        )
        HorizontalDivider(color = style.border)
        SwitchRow(
            title = "Резервный Bluetooth ELM327",
            checked = settings.obdUseBtFallback,
            onCheckedChange = { v ->
                onUpdateSettings { it.copy(obdUseBtFallback = v) }
                onReconnectObd()
            },
        )
        if (settings.obdUseBtFallback) {
            OutlinedTextField(
                value = settings.obdBtMacAddress,
                onValueChange = { v -> onUpdateSettings { it.copy(obdBtMacAddress = v) } },
                label = { Text("MAC-адрес BT ELM327") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        OutlinedButton(onClick = onReconnectObd) {
            Text("Переподключить ELM327", color = style.accent)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShadeTab(
    settings: LauncherSettings,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    var policyMessage by remember { mutableStateOf<String?>(null) }

    SectionTitle("Закрытая шторка: слева")
    Text(
        text = "Перетаскивайте за ≡ для порядка. Стрелка → переносит элемент в правую часть.",
        color = style.textSecondary,
        fontSize = 12.sp,
    )
    ReorderableToggleList(
        items = settings.statusBarLeftOrder,
        enabled = settings.statusBarItems,
        labelOf = { it.label },
        sideMoveIcon = Icons.AutoMirrored.Rounded.ArrowForward,
        sideMoveDesc = "Перенести вправо",
        onSideMove = { item ->
            onUpdateSettings { s ->
                s.copy(
                    statusBarLeftOrder = s.statusBarLeftOrder.filterNot { it == item },
                    statusBarRightOrder = listOf(item) + s.statusBarRightOrder.filterNot { it == item },
                )
            }
        },
        onToggle = { item ->
            onUpdateSettings { s ->
                val next = if (item in s.statusBarItems) s.statusBarItems - item else s.statusBarItems + item
                s.copy(statusBarItems = next)
            }
        },
        onMove = { from, to ->
            onUpdateSettings { s ->
                val list = s.statusBarLeftOrder.toMutableList()
                if (from in list.indices && to in list.indices) {
                    val moved = list.removeAt(from)
                    list.add(to, moved)
                }
                s.copy(statusBarLeftOrder = list)
            }
        },
    )

    HorizontalDivider(color = style.border)

    SectionTitle("Закрытая шторка: справа")
    Text(
        text = "Перетаскивайте за ≡ для порядка. Стрелка ← переносит элемент в левую часть.",
        color = style.textSecondary,
        fontSize = 12.sp,
    )
    ReorderableToggleList(
        items = settings.statusBarRightOrder,
        enabled = settings.statusBarItems,
        labelOf = { it.label },
        sideMoveIcon = Icons.AutoMirrored.Rounded.ArrowBack,
        sideMoveDesc = "Перенести влево",
        onSideMove = { item ->
            onUpdateSettings { s ->
                s.copy(
                    statusBarRightOrder = s.statusBarRightOrder.filterNot { it == item },
                    statusBarLeftOrder = s.statusBarLeftOrder.filterNot { it == item } + item,
                )
            }
        },
        onToggle = { item ->
            onUpdateSettings { s ->
                val next = if (item in s.statusBarItems) s.statusBarItems - item else s.statusBarItems + item
                s.copy(statusBarItems = next)
            }
        },
        onMove = { from, to ->
            onUpdateSettings { s ->
                val list = s.statusBarRightOrder.toMutableList()
                if (from in list.indices && to in list.indices) {
                    val moved = list.removeAt(from)
                    list.add(to, moved)
                }
                s.copy(statusBarRightOrder = list)
            }
        },
    )

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(
            onClick = {
                onUpdateSettings {
                    it.copy(
                        statusBarLeftOrder = LauncherSettings.DEFAULT_STATUS_BAR_LEFT_ORDER,
                        statusBarRightOrder = LauncherSettings.DEFAULT_STATUS_BAR_RIGHT_ORDER,
                        statusBarOrder = LauncherSettings.DEFAULT_STATUS_BAR_ORDER,
                        statusBarItems = LauncherSettings.DEFAULT_STATUS_BAR_ITEMS,
                    )
                }
            },
        ) {
            Text("Сбросить порядок", color = style.textPrimary)
        }
    }

    HorizontalDivider(color = style.border)

    SectionTitle("Режим шторки")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (settings.shadeOverlayEnabled) {
            Button(
                onClick = { },
                colors = ButtonDefaults.buttonColors(containerColor = style.accent, contentColor = style.onAccent),
            ) { Text("Шторка AutoLauncher") }
            OutlinedButton(
                onClick = {
                    onUpdateSettings { it.copy(shadeOverlayEnabled = false) }
                    ShadeOverlayService.stop(context)
                    ShadeOverlayService.restoreSystemShade(context)
                    policyMessage = "Включена оригинальная шторка Teyes (SystemUI)"
                },
            ) { Text("Оригинальная Teyes", color = style.textPrimary) }
        } else {
            OutlinedButton(
                onClick = {
                    onUpdateSettings { it.copy(shadeOverlayEnabled = true) }
                    ShadeOverlayService.start(context, settings.cameraPackages)
                    policyMessage = "Включена шторка AutoLauncher"
                },
            ) { Text("Шторка AutoLauncher", color = style.textPrimary) }
            Button(
                onClick = {
                    ShadeOverlayService.restoreSystemShade(context)
                    policyMessage = "Включена оригинальная шторка Teyes (SystemUI)"
                },
                colors = ButtonDefaults.buttonColors(containerColor = style.accent, contentColor = style.onAccent),
            ) { Text("Оригинальная Teyes") }
        }
    }

    SwitchRow(
        title = "Прозрачная верхняя полоса на главном экране",
        checked = settings.statusBarTransparentOnHome,
        onCheckedChange = { enabled ->
            onUpdateSettings { it.copy(statusBarTransparentOnHome = enabled) }
        },
    )

    if (policyMessage != null) {
        Text(policyMessage!!, color = style.textSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun CameraTab(
    settings: LauncherSettings,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
) {
    val style = LocalAutoLauncherStyle.current
    var cameraText by remember(settings.cameraPackages) {
        mutableStateOf(settings.cameraPackages.joinToString(", "))
    }

    SectionTitle("Камера заднего вида")
    Text(
        text = "Когда открывается любой из указанных пакетов, верхний статус-бар, шторка и правый док автоматически скрываются, чтобы не перекрывать изображение с камеры.",
        color = style.textSecondary,
        fontSize = 13.sp,
    )

    OutlinedTextField(
        value = cameraText,
        onValueChange = { raw ->
            cameraText = raw
            val parsed = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            onUpdateSettings { it.copy(cameraPackages = parsed) }
        },
        label = { Text("Пакеты камеры заднего вида (через запятую)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )

    OutlinedButton(
        onClick = {
            onUpdateSettings { it.copy(cameraPackages = LauncherSettings.DEFAULT_CAMERA_PACKAGES) }
        },
    ) {
        Text("Сбросить список пакетов камеры", color = style.textPrimary)
    }
}

@Composable
private fun <T> ReorderableToggleList(
    items: List<T>,
    enabled: Set<T>,
    labelOf: (T) -> String,
    sideMoveIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    sideMoveDesc: String? = null,
    onSideMove: ((T) -> Unit)? = null,
    onToggle: (T) -> Unit,
    onMove: (Int, Int) -> Unit,
) {
    val style = LocalAutoLauncherStyle.current
    val currentItems by rememberUpdatedState(items)
    val currentOnMove by rememberUpdatedState(onMove)
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(120f) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEachIndexed { index, item ->
            val isOn = item in enabled
            val isDragging = draggingIndex == index
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer {
                        translationY = if (isDragging) dragOffsetY else 0f
                        scaleX = if (isDragging) 1.015f else 1f
                        scaleY = if (isDragging) 1.015f else 1f
                        shadowElevation = if (isDragging) 10f else 0f
                    }
                    .onSizeChanged { sz ->
                        if (sz.height > 0) rowHeightPx = sz.height.toFloat() + 10f
                    }
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when {
                            isDragging -> style.elevated
                            isOn -> style.elevated
                            else -> style.elevated.copy(alpha = 0.5f)
                        },
                    )
                    .border(
                        width = if (isDragging) 1.5.dp else 1.dp,
                        color = when {
                            isDragging -> style.accent
                            isOn -> style.accent.copy(alpha = 0.45f)
                            else -> style.borderSubtle
                        },
                        shape = RoundedCornerShape(12.dp),
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isDragging) style.accent.copy(alpha = 0.2f) else style.subTile)
                        .pointerInput(item) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    draggingIndex = currentItems.indexOf(item)
                                    dragOffsetY = 0f
                                },
                                onDragEnd = {
                                    draggingIndex = -1
                                    dragOffsetY = 0f
                                },
                                onDragCancel = {
                                    draggingIndex = -1
                                    dragOffsetY = 0f
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    if (draggingIndex < 0) return@detectVerticalDragGestures
                                    dragOffsetY += dragAmount
                                    val threshold = (rowHeightPx * 0.65f).coerceAtLeast(36f)
                                    while (dragOffsetY > threshold && draggingIndex < currentItems.lastIndex) {
                                        val next = draggingIndex + 1
                                        currentOnMove(draggingIndex, next)
                                        draggingIndex = next
                                        dragOffsetY -= rowHeightPx
                                    }
                                    while (dragOffsetY < -threshold && draggingIndex > 0) {
                                        val prev = draggingIndex - 1
                                        currentOnMove(draggingIndex, prev)
                                        draggingIndex = prev
                                        dragOffsetY += rowHeightPx
                                    }
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = "Перетащить для изменения порядка",
                        tint = if (isDragging) style.accent else style.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = "${index + 1}.",
                    color = style.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.width(22.dp),
                )
                Text(
                    text = labelOf(item),
                    color = if (isOn) style.textPrimary else style.textSecondary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                if (sideMoveIcon != null && onSideMove != null) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(style.subTile)
                            .clickable { onSideMove(item) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = sideMoveIcon,
                            contentDescription = sideMoveDesc,
                            tint = style.textSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                Switch(
                    checked = isOn,
                    onCheckedChange = { onToggle(item) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SystemAndAboutTab(
    settings: LauncherSettings,
    edition: String,
    versionName: String,
    obdSupported: Boolean,
    defaultGistToken: String = "",
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onReconnectObd: () -> Unit,
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    val scope = rememberCoroutineScope()
    val updater = remember { GitHubUpdater(context) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var availableUpdate by remember { mutableStateOf<UpdateCheckResult.Available?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var installingUpdate by remember { mutableStateOf(false) }
    var showGistToken by remember { mutableStateOf(false) }

    fun checkUpdates() {
        if (checkingUpdate || installingUpdate) return
        checkingUpdate = true
        updateStatus = "Проверка обновлений..."
        scope.launch {
            when (
                val res = updater.checkLatestRelease(
                    owner = settings.githubOwner,
                    repo = settings.githubRepo,
                    currentVersionName = versionName,
                    preferredFlavor = edition,
                    allowAnyVersion = true,
                )
            ) {
                is UpdateCheckResult.UpToDate -> {
                    availableUpdate = null
                    updateStatus = "Установлена актуальная версия ($versionName)."
                }
                is UpdateCheckResult.Error -> {
                    availableUpdate = null
                    updateStatus = "Не удалось проверить: ${res.message}"
                }
                is UpdateCheckResult.Available -> {
                    availableUpdate = res
                    updateStatus = when {
                        res.isNewer -> "Доступно обновление ${res.tagName} (${res.apkAsset.name})."
                        res.isSameVersion -> "Последний релиз ${res.tagName} совпадает с текущей версией ($versionName)."
                        else -> "Доступен релиз ${res.tagName} (старше текущей $versionName — можно установить)."
                    }
                }
            }
            checkingUpdate = false
        }
    }

    LaunchedEffect(Unit) {
        checkUpdates()
        RootSystemBootstrap.checkStatus(context)
    }

    val rootStatus by RootSystemBootstrap.status.collectAsState()
    var rootBusy by remember { mutableStateOf(false) }

    SectionTitle("Подсистема Root (всё в одном APK)")
    Text(
        text = if (rootStatus.checked) rootStatus.message else "Проверка root-подсистем...",
        color = style.textSecondary,
        fontSize = 12.sp,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            enabled = !rootBusy,
            onClick = {
                rootBusy = true
                scope.launch {
                    RootSystemBootstrap.ensureInstalled(context, force = true)
                    rootBusy = false
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = style.accent, contentColor = style.onAccent),
            modifier = Modifier.weight(1f),
        ) {
            Text(if (rootBusy) "Настройка..." else "Настроить всё (Root)")
        }
        if (rootStatus.needsReboot) {
            OutlinedButton(
                enabled = !rootBusy,
                onClick = {
                    scope.launch(Dispatchers.IO) { RootSystemBootstrap.rebootDevice() }
                },
            ) {
                Text("Перезагрузить", color = style.textPrimary)
            }
        }
    }

    HorizontalDivider(color = style.border)

    SectionTitle("Обновление")
    Text(
        text = "Текущая версия: v$versionName • $edition • AutoLauncher",
        color = style.textSecondary,
        fontSize = 12.sp,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val pending = availableUpdate
        if (pending != null) {
            Button(
                enabled = !checkingUpdate && !installingUpdate,
                onClick = {
                    installingUpdate = true
                    updateStatus = "Загрузка ${pending.apkAsset.name}..."
                    scope.launch {
                        updater.downloadAndVerifyApk(pending).fold(
                            onSuccess = { apk ->
                                updateStatus = "Установка ${pending.tagName}..."
                                when (val inst = updater.installApk(apk)) {
                                    is InstallResult.RootInstalled -> updateStatus = "Готово! Установлена версия ${pending.tagName}."
                                    is InstallResult.PromptLaunched -> updateStatus = "Подтвердите установку на экране."
                                    is InstallResult.Failed -> updateStatus = "Ошибка установки: ${inst.message}"
                                }
                            },
                            onFailure = { updateStatus = "Сбой загрузки: ${it.message}" },
                        )
                        installingUpdate = false
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = style.accent, contentColor = style.onAccent),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    when {
                        pending.isNewer -> "Обновить до ${pending.tagName}"
                        pending.isSameVersion -> "Переустановить ${pending.tagName}"
                        else -> "Установить ${pending.tagName}"
                    },
                )
            }
        }
        OutlinedButton(
            enabled = !checkingUpdate && !installingUpdate,
            onClick = { checkUpdates() },
            modifier = if (pending != null) Modifier else Modifier.fillMaxWidth(),
        ) {
            Text(if (checkingUpdate) "Проверка..." else "Проверить", color = style.textPrimary)
        }
    }
    if (updateStatus != null) {
        Text(updateStatus!!, color = style.textSecondary, fontSize = 12.sp)
    }

    HorizontalDivider(color = style.border)

    SectionTitle("Проверка прав (Мастер первого запуска)")
    if (refreshTick >= 0) {
        PermissionWizardPanel(
            obdSupported = obdSupported,
            onRefresh = { refreshTick++ },
            onFinish = { onUpdateSettings { it.copy(firstRunCompleted = true) } },
        )
    }

    HorizontalDivider(color = style.border)

    DiagnosticsPanel(
        edition = edition,
        gistToken = settings.gistToken.trim().ifBlank { defaultGistToken },
    )

    OutlinedButton(
        onClick = { showGistToken = !showGistToken },
    ) {
        Text(
            if (showGistToken) "Скрыть токен Gist" else "Токен Gist (необязательно)",
            color = style.textSecondary,
            fontSize = 12.sp,
        )
    }
    if (showGistToken) {
        OutlinedTextField(
            value = settings.gistToken,
            onValueChange = { v -> onUpdateSettings { it.copy(gistToken = v) } },
            label = { Text("GitHub PAT (gists:write)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    HorizontalDivider(color = style.border)
    Text(
        text = "AutoLauncher v$versionName • edition=$edition • Teyes CC3",
        color = style.textSecondary,
        fontSize = 12.sp,
    )
    HorizontalDivider(color = style.border)
    SectionTitle("Для разработчиков")
    SwitchRow(
        title = "Режим эмуляции OBD2 (демо)",
        checked = settings.obdEmulationEnabled,
        onCheckedChange = { emu ->
            onUpdateSettings { it.copy(obdEmulationEnabled = emu) }
            onReconnectObd()
        },
    )
    SwitchRow(
        title = "Эмуляция заряда телефона (BT · 82%)",
        checked = settings.devSimulatePhoneBattery,
        onCheckedChange = { v -> onUpdateSettings { it.copy(devSimulatePhoneBattery = v) } },
    )
    HorizontalDivider(color = style.border)
    var confirmReboot by remember { mutableStateOf(false) }
    val rebootScope = rememberCoroutineScope()
    SectionTitle("Голосовое управление (офлайн Vosk)")
    val voiceStatus by com.autolauncher.voice.VoiceState.status.collectAsState()
    val voiceDownloading by com.autolauncher.voice.VoiceState.downloading.collectAsState()
    var modelReady by remember { mutableStateOf(com.autolauncher.voice.VoiceAssistantService.isModelReady(context)) }
    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted && modelReady && settings.voiceWakeEnabled) {
            com.autolauncher.voice.VoiceAssistantService.start(context, settings.voiceWakePhrase)
        }
    }
    SwitchRow(
        title = "Слушать ключевую фразу в фоне",
        checked = settings.voiceWakeEnabled,
        onCheckedChange = { enabled ->
            onUpdateSettings { it.copy(voiceWakeEnabled = enabled) }
            if (enabled) {
                if (!com.autolauncher.voice.VoiceAssistantService.hasAudioPermission(context)) {
                    micPermLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                } else if (modelReady) {
                    com.autolauncher.voice.VoiceAssistantService.start(context, settings.voiceWakePhrase)
                }
            } else {
                com.autolauncher.voice.VoiceAssistantService.stop(context)
            }
        },
    )
    OutlinedTextField(
        value = settings.voiceWakePhrase,
        onValueChange = { v -> onUpdateSettings { it.copy(voiceWakePhrase = v) } },
        label = { Text("Ключевая фраза активации") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            enabled = !voiceDownloading,
            onClick = {
                scope.launch {
                    val res = com.autolauncher.voice.VoiceAssistantService.downloadRussianModel(context)
                    modelReady = res.isSuccess && com.autolauncher.voice.VoiceAssistantService.isModelReady(context)
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = style.accent, contentColor = style.onAccent),
        ) {
            Text(if (modelReady) "Обновить модель RU" else "Скачать модель RU (~45 МБ)")
        }
        if (modelReady) {
            OutlinedButton(
                onClick = {
                    if (!com.autolauncher.voice.VoiceAssistantService.hasAudioPermission(context)) {
                        micPermLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                    } else {
                        com.autolauncher.voice.VoiceAssistantService.start(context, settings.voiceWakePhrase, listenNow = true)
                    }
                },
            ) {
                Text("Проверить голос", color = style.textPrimary)
            }
        }
    }
    Text("Статус: $voiceStatus • Модель: ${if (modelReady) "готова" else "не скачана"}", color = style.textSecondary, fontSize = 12.sp)

    HorizontalDivider(color = style.border)

    SectionTitle("Системные приложения Teyes")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            com.autolauncher.core.util.TeyesSystemApps.SETTINGS,
            com.autolauncher.core.util.TeyesSystemApps.CANBUS,
            com.autolauncher.core.util.TeyesSystemApps.STEER,
            com.autolauncher.core.util.TeyesSystemApps.EQUALIZER,
            com.autolauncher.core.util.TeyesSystemApps.ANDROID_SETTINGS,
        ).forEach { target ->
            OutlinedButton(
                onClick = { com.autolauncher.core.util.TeyesSystemApps.launch(context, target) },
            ) {
                Text(target.label, color = style.textPrimary)
            }
        }
    }

    HorizontalDivider(color = style.border)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Аварийный выход в штатный лаунчер",
            color = style.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        OutlinedButton(
            onClick = { SystemUtils.launchFallbackHome(context) },
        ) {
            Text("Штатный лаунчер", color = style.textPrimary)
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Перезагрузка магнитолы",
            color = style.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Button(
            onClick = {
                if (!confirmReboot) {
                    confirmReboot = true
                } else {
                    confirmReboot = false
                    rebootScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching { Runtime.getRuntime().exec(arrayOf("su", "-c", "reboot")) }
                    }
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (confirmReboot) Color(0xFFDC2626) else style.elevated,
            ),
        ) {
            Text(
                text = if (confirmReboot) "Точно перезагрузить?" else "Перезагрузить",
                color = if (confirmReboot) Color.White else style.textPrimary,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    val style = LocalAutoLauncherStyle.current
    Text(text = text, color = style.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun SettingRow(label: String, control: @Composable () -> Unit) {
    val style = LocalAutoLauncherStyle.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = style.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(end = 16.dp),
        )
        control()
    }
}

@Composable
private fun SegmentedPillRow(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val style = LocalAutoLauncherStyle.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(style.elevated)
            .border(1.dp, style.border, RoundedCornerShape(999.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items.forEachIndexed { idx, label ->
            val active = idx == selectedIndex
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (active) style.accent else Color.Transparent)
                    .clickable { onSelect(idx) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text(
                    text = label,
                    color = if (active) style.onAccent else style.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val style = LocalAutoLauncherStyle.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, color = style.textPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun TogglePillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val style = LocalAutoLauncherStyle.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) style.accent else style.elevated)
            .border(1.dp, if (selected) style.accent else style.border, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = if (selected) style.onAccent else style.textPrimary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun ThinSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalAutoLauncherStyle.current
    val span = (range.endInclusive - range.start).coerceAtLeast(0.0001f)
    val fraction = ((value - range.start) / span).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .height(30.dp)
            .pointerInput(range.start, range.endInclusive) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onChange(range.start + f * span)
                }
            }
            .pointerInput(range.start, range.endInclusive) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val f = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onChange(range.start + f * span)
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val thumbSize = 20.dp
        val travelWidth = (maxWidth - thumbSize).coerceAtLeast(0.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (style.isLight) Color(0x280F172A) else Color(0x24FFFFFF)),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(style.accent),
        )
        Box(
            modifier = Modifier
                .padding(start = travelWidth * fraction)
                .size(thumbSize)
                .clip(CircleShape)
                .background(style.accent)
                .border(2.5.dp, Color.White, CircleShape),
        )
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    val style = LocalAutoLauncherStyle.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = label,
            color = style.textPrimary,
            fontSize = 14.sp,
            modifier = Modifier.width(200.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        ThinSlider(
            value = value,
            range = range,
            onChange = onChange,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = valueLabel,
            color = style.accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(52.dp),
        )
    }
}
