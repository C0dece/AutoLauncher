package com.autolauncher.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.core.theme.autoLauncherGlass
import com.autolauncher.core.util.AppDiscovery
import com.autolauncher.core.util.DiscoveredApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Меню приложений в стиле Teyes CC4 Pro — Matte Graphite (.stitch/screens/drawer.html):
 * скруглённый поиск-пилюля, 5 категорий (Все / Навигация / Медиа / Авто/OBD2 / Система),
 * крупная сетка 6 колонок и контекстное меню по долгому нажатию.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawerOverlay(
    pinnedPackages: Set<String> = emptySet(),
    dockPackages: Set<String> = emptySet(),
    onLaunchApp: (String) -> Unit,
    onPinShortcut: (DiscoveredApp) -> Unit,
    onToggleDock: (DiscoveredApp) -> Unit = {},
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    var query by remember { mutableStateOf("") }
    var activeFilter by remember { mutableIntStateOf(0) } // 0=Все, 1=Навигация, 2=Медиа, 3=Авто/OBD2, 4=Система
    var statusText by remember { mutableStateOf<String?>(null) }
    var apps by remember { mutableStateOf<List<DiscoveredApp>>(emptyList()) }
    var actionTarget by remember { mutableStateOf<DiscoveredApp?>(null) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            AppDiscovery.discoverLaunchableApps(context, loadIcons = true)
        }
    }

    val filtered = remember(apps, query, activeFilter, pinnedPackages, dockPackages) {
        val byTab = when (activeFilter) {
            1 -> apps.filter {
                val p = it.packageName.lowercase()
                val l = it.label.lowercase()
                p.contains("maps") || p.contains("osmand") || p.contains("yandex.navi") ||
                    p.contains("2gis") || p.contains("waze") || p.contains("navitel") ||
                    p.contains("organic") || l.contains("карт") || l.contains("навигат") || l.contains("2гис")
            }
            2 -> apps.filter {
                val p = it.packageName.lowercase()
                val l = it.label.lowercase()
                p.contains("music") || p.contains("youtube") || p.contains("spotify") ||
                    p.contains("auxio") || p.contains("radio") || p.contains("vlc") ||
                    p.contains("audio") || p.contains("podcast") || l.contains("музык") || l.contains("радио")
            }
            3 -> apps.filter {
                val p = it.packageName.lowercase()
                val l = it.label.lowercase()
                p.contains("obd") || p.contains("torque") || p.contains("carscanner") ||
                    p.contains("dvr") || p.contains("camera") || p.contains("canbus") ||
                    p.contains("syu") || p.contains("fyt") || p.contains("autolauncher") ||
                    l.contains("obd") || l.contains("камер") || l.contains("регистр") || l.contains("авто")
            }
            4 -> apps.filter {
                val p = it.packageName.lowercase()
                p.startsWith("com.android.") || p.startsWith("com.google.android.") ||
                    p.contains("settings") || p.contains("files") || p.contains("chrome")
            }
            else -> apps
        }
        val q = query.trim().lowercase()
        if (q.isEmpty()) byTab
        else byTab.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    val categories = remember(apps.size) {
        listOf("Все (${apps.size})", "Навигация", "Медиа", "Авто / OBD2", "Система")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 10.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .autoLauncherGlass(style, radius = style.cardRadius)
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Шапка: пилюля поиска + 5 категорий + закрыть
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Чистая пилюля поиска (вместо громоздкого M3 OutlinedTextField)
                Row(
                    modifier = Modifier
                        .widthIn(min = 210.dp, max = 260.dp)
                        .height(42.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(style.pillBg)
                        .border(1.dp, style.borderSubtle, RoundedCornerShape(999.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = style.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Поиск приложений...",
                                color = style.textSecondary,
                                fontSize = 13.sp,
                                maxLines = 1,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(color = style.textPrimary, fontSize = 13.sp),
                            cursorBrush = SolidColor(style.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Очистить",
                            tint = style.textSecondary,
                            modifier = Modifier.size(16.dp).clickable { query = "" },
                        )
                    }
                }

                // 5 пилюль-категорий
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    categories.forEachIndexed { idx, label ->
                        val active = activeFilter == idx
                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) style.accent else style.pillBg)
                                .border(
                                    width = 1.dp,
                                    color = if (active) style.accent else style.borderSubtle,
                                    shape = RoundedCornerShape(999.dp),
                                )
                                .clickable { activeFilter = idx }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color(0xFF05070B) else style.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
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

            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                contentPadding = PaddingValues(4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .combinedClickable(
                                onClick = { onLaunchApp(app.packageName) },
                                onLongClick = { actionTarget = app },
                            )
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val appIcon = app.icon
                        if (appIcon != null) {
                            Image(
                                bitmap = appIcon.asImageBitmap(),
                                contentDescription = app.label,
                                modifier = Modifier.size(66.dp).clip(RoundedCornerShape(18.dp)),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(66.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(style.accent.copy(alpha = 0.22f))
                                    .border(1.dp, style.accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
                            )
                        }
                        Text(
                            text = app.label,
                            color = style.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            Text(
                text = statusText ?: "Удерживайте иконку, чтобы добавить в док, на рабочий стол или удалить",
                color = if (statusText != null) style.accent else style.textSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Контекстное меню по долгому нажатию
        val target = actionTarget
        if (target != null) {
            val isPinned = target.packageName in pinnedPackages
            val inDock = target.packageName in dockPackages
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { actionTarget = null },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(style.surface)
                        .border(1.dp, style.border, RoundedCornerShape(22.dp))
                        .clickable(enabled = false) {}
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        target.icon?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(target.label, color = style.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(target.packageName, color = style.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    HorizontalDivider(color = style.border)
                    DrawerMenuAction(Icons.AutoMirrored.Rounded.OpenInNew, "Открыть") {
                        actionTarget = null
                        onLaunchApp(target.packageName)
                    }
                    DrawerMenuAction(
                        Icons.Rounded.AddCircleOutline,
                        if (isPinned) "Убрать с рабочего стола" else "Добавить на рабочий стол",
                    ) {
                        onPinShortcut(target)
                        statusText = if (isPinned) "«${target.label}» убрано с рабочего стола" else "«${target.label}» добавлено на экран 2"
                        actionTarget = null
                    }
                    DrawerMenuAction(
                        Icons.Rounded.PushPin,
                        if (inDock) "Убрать из дока" else "Закрепить в правом доке",
                    ) {
                        onToggleDock(target)
                        statusText = if (inDock) "«${target.label}» убрано из дока" else "«${target.label}» добавлено в док"
                        actionTarget = null
                    }
                    DrawerMenuAction(Icons.Rounded.Info, "О приложении (права / кэш)") {
                        actionTarget = null
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.parse("package:${target.packageName}")
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }
                    }
                    DrawerMenuAction(Icons.Rounded.Delete, "Удалить", tint = style.error) {
                        actionTarget = null
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_DELETE).apply {
                                    data = Uri.parse("package:${target.packageName}")
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerMenuAction(
    icon: ImageVector,
    label: String,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    val style = LocalAutoLauncherStyle.current
    val fg = tint ?: style.textPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint ?: style.accent, modifier = Modifier.size(20.dp))
        Text(label, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
