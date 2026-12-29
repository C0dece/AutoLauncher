package com.autolauncher.ui

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.autolauncher.core.model.LauncherSettings
import com.autolauncher.core.model.WidgetCatalogItem
import com.autolauncher.core.model.WidgetCategory
import com.autolauncher.core.model.WidgetType
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.core.util.AppDiscovery
import com.autolauncher.core.util.DiscoveredApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class SystemWidgetEntry(
    val info: AppWidgetProviderInfo,
    val label: String,
    val appLabel: String,
    val icon: Bitmap?,
)

@Composable
fun WidgetPickerOverlay(
    obdEnabled: Boolean,
    obdSupported: Boolean,
    onAddWidget: (WidgetCatalogItem) -> Unit,
    onAddAppShortcut: (DiscoveredApp) -> Unit = {},
    onAddAppWidget: (AppWidgetProviderInfo) -> Unit = {},
    onEnableObd: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var appsSubTab by remember { mutableIntStateOf(0) } // 0 = Виджеты приложений, 1 = Приложения (ярлыки)
    val categories = listOf(WidgetCategory.GENERAL, WidgetCategory.OBD2, WidgetCategory.APPS)
    val activeCategory = categories[selectedTab]
    val catalogItems = remember(activeCategory) {
        LauncherSettings.WIDGET_CATALOG.filter { it.category == activeCategory }
    }

    var systemWidgets by remember { mutableStateOf<List<SystemWidgetEntry>>(emptyList()) }
    var launchableApps by remember { mutableStateOf<List<DiscoveredApp>>(emptyList()) }
    var appsLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(activeCategory) {
        if (activeCategory == WidgetCategory.APPS && !appsLoaded) {
            withContext(Dispatchers.IO) {
                val awm = AppWidgetManager.getInstance(context)
                val pm = context.packageManager
                val providers = runCatching { awm.installedProviders }.getOrDefault(emptyList())
                val mappedWidgets = providers.mapNotNull { info ->
                    runCatching {
                        val pkg = info.provider.packageName
                        val appLabel = AppDiscovery.getAppLabel(context, pkg)
                        val label = info.loadLabel(pm).orEmpty().ifBlank { appLabel }
                        val icon = runCatching {
                            info.loadIcon(context, context.resources.displayMetrics.densityDpi)?.toBitmap(96, 96)
                        }.getOrNull()
                        SystemWidgetEntry(info, label, appLabel, icon)
                    }.getOrNull()
                }.sortedBy { it.appLabel.lowercase() }
                val apps = AppDiscovery.discoverLaunchableApps(context, loadIcons = true)
                withContext(Dispatchers.Main) {
                    systemWidgets = mappedWidgets
                    launchableApps = apps
                    appsLoaded = true
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(onClick = onClose)
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 880.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(style.cardRadius))
                .background(style.surface.copy(alpha = 0.97f))
                .border(1.dp, style.border, RoundedCornerShape(style.cardRadius))
                .clickable(enabled = false) {},
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Виджеты и приложения",
                        color = style.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Выберите виджет, системный виджет приложения или ярлык",
                        color = style.textSecondary,
                        fontSize = 12.5.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(style.pillBg)
                        .border(1.dp, style.borderSubtle, CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = style.textPrimary, modifier = Modifier.size(18.dp))
                }
            }

            // Основные вкладки категорий
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEachIndexed { idx, cat ->
                        val active = selectedTab == idx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) style.accent else style.pillBg)
                                .border(
                                    width = 1.dp,
                                    color = if (active) style.accent else style.borderSubtle,
                                    shape = RoundedCornerShape(999.dp),
                                )
                                .clickable { selectedTab = idx }
                                .padding(horizontal = 18.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = cat.label,
                                color = if (active) style.onAccent else style.textPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                if (activeCategory == WidgetCategory.APPS) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Виджеты", "Ярлыки").forEachIndexed { idx, title ->
                            val active = appsSubTab == idx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (active) style.accent.copy(alpha = 0.22f) else style.subTile)
                                    .border(1.dp, if (active) style.accent else style.borderSubtle, RoundedCornerShape(999.dp))
                                    .clickable { appsSubTab = idx }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = title,
                                    color = if (active) style.accent else style.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = style.borderSubtle)

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (activeCategory == WidgetCategory.OBD2 && (!obdSupported || !obdEnabled)) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(style.subTile)
                                .border(1.dp, style.warning.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = if (!obdSupported) "OBD2 недоступен в сборке Lite" else "OBD2 сейчас выключен",
                                    color = style.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = if (!obdSupported) "Установите единый APK (full) для работы со сканером."
                                    else "Можно добавить виджеты заранее и включить опрос.",
                                    color = style.textSecondary,
                                    fontSize = 12.sp,
                                )
                            }
                            if (obdSupported && !obdEnabled) {
                                Button(
                                    onClick = onEnableObd,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = style.accent,
                                        contentColor = style.onAccent,
                                    ),
                                ) {
                                    Text("Включить", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                if (activeCategory == WidgetCategory.APPS) {
                    if (appsSubTab == 0) {
                        if (!appsLoaded) {
                            item {
                                Text("Загрузка виджетов приложений...", color = style.textSecondary, fontSize = 13.sp)
                            }
                        } else if (systemWidgets.isEmpty()) {
                            item {
                                Text("Сторонние виджеты приложений не найдены", color = style.textSecondary, fontSize = 13.sp)
                            }
                        } else {
                            items(systemWidgets.chunked(2)) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    pair.forEach { entry ->
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(style.subTile)
                                                .border(1.dp, style.borderSubtle, RoundedCornerShape(16.dp))
                                                .clickable { onAddAppWidget(entry.info) }
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            if (entry.icon != null) {
                                                Image(
                                                    bitmap = entry.icon.asImageBitmap(),
                                                    contentDescription = entry.label,
                                                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)),
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(42.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(style.accent.copy(alpha = 0.16f)),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(Icons.Rounded.Widgets, contentDescription = null, tint = style.accent)
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(entry.label, color = style.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(entry.appLabel, color = style.textSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            Icon(Icons.Rounded.Add, contentDescription = null, tint = style.accent, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(launchableApps.chunked(3)) { triple ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                triple.forEach { app ->
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(style.subTile)
                                            .border(1.dp, style.borderSubtle, RoundedCornerShape(14.dp))
                                            .clickable { onAddAppShortcut(app) }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        val bmp = app.icon
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = app.label,
                                                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)),
                                            )
                                        }
                                        Text(
                                            text = app.label,
                                            color = style.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Icon(Icons.Rounded.Add, contentDescription = null, tint = style.accent, modifier = Modifier.size(18.dp))
                                    }
                                }
                                repeat(3 - triple.size) { Spacer(modifier = Modifier.weight(1f)) }
                            }
                        }
                    }
                } else {
                    items(catalogItems.chunked(2)) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEach { item ->
                                val icon = when (item.type) {
                                    WidgetType.MAP_HOST -> Icons.Rounded.Map
                                    WidgetType.MEDIA -> Icons.Rounded.MusicNote
                                    WidgetType.FM_RADIO -> Icons.Rounded.Radio
                                    WidgetType.CLOCK -> Icons.Rounded.Schedule
                                    WidgetType.WEATHER -> Icons.Rounded.WbCloudy
                                    WidgetType.APP_GRID -> Icons.Rounded.Apps
                                    WidgetType.CONTACT_SHORTCUT -> Icons.Rounded.Person
                                    WidgetType.TELEMETRY -> Icons.Rounded.Dashboard
                                    WidgetType.OBD_SPEED,
                                    WidgetType.OBD_RPM,
                                    WidgetType.OBD_COOLANT,
                                    WidgetType.OBD_VOLTAGE,
                                    WidgetType.OBD_FUEL -> Icons.Rounded.Speed
                                    else -> Icons.Rounded.Widgets
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(92.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(style.subTile)
                                        .border(1.dp, style.borderSubtle, RoundedCornerShape(18.dp))
                                        .clickable { onAddWidget(item) }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(style.accent.copy(alpha = 0.16f))
                                            .border(1.dp, style.accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(icon, contentDescription = null, tint = style.accent, modifier = Modifier.size(24.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(item.title, color = style.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${item.subtitle} · ${item.defaultColSpan}×${item.defaultRowSpan}", color = style.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(style.accent.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Добавить", tint = style.accent, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
