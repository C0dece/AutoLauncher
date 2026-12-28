package com.autolauncher.ui

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.core.util.RecentAppsTracker
import com.autolauncher.core.util.SystemUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private data class ActiveAppItem(
    val packageName: String,
    val label: String,
    val icon: Bitmap?,
)

/**
 * Экран «Задачи» — показывает ТОЛЬКО реально загруженные/недавно открытые приложения
 * (без служебных com.syu.ms, Magisk и SystemUI) и позволяет выгружать их по одному или все сразу.
 */
@Composable
fun RecentsOverlay(
    onLaunchApp: (String) -> Unit,
    onSystemRecents: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    val scope = rememberCoroutineScope()
    val trackedPackages by RecentAppsTracker.packages.collectAsState()
    var apps by remember { mutableStateOf<List<ActiveAppItem>>(emptyList()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val readRam: () -> String = {
        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            val free = mi.availMem / (1024f * 1024f * 1024f)
            val total = mi.totalMem / (1024f * 1024f * 1024f)
            String.format(Locale.US, "Свободно %.1f / %.1f ГБ", free, total)
        }.getOrDefault("ОЗУ")
    }
    var ramText by remember { mutableStateOf(readRam()) }

    suspend fun loadActiveApps(): List<ActiveAppItem> = withContext(Dispatchers.IO) {
        RecentAppsTracker.init(context)
        val pm = context.packageManager
        val loaded = SystemUtils.getLoadedPackages(context)
        val recent = RecentAppsTracker.packages.value
        // Только те приложения, которые реально открывал пользователь ИЛИ чей процесс сейчас в ОЗУ (и имеют ярлык запуска)
        val candidates = (recent + loaded.filter { RecentAppsTracker.isTrackable(context, it) })
            .distinct()
            .filter { RecentAppsTracker.isTrackable(context, it) }

        candidates.mapNotNull { pkg ->
            runCatching {
                val info = pm.getApplicationInfo(pkg, 0)
                val label = pm.getApplicationLabel(info).toString()
                val icon = pm.getApplicationIcon(info).toBitmap(96, 96)
                ActiveAppItem(packageName = pkg, label = label, icon = icon)
            }.getOrNull()
        }
    }

    LaunchedEffect(trackedPackages) {
        apps = loadActiveApps()
        ramText = readRam()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 10.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .cc4Glass(style.cardRadius)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Активные задачи", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(style.pillBg)
                            .border(1.dp, style.borderSubtle, RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Memory, contentDescription = null, tint = style.accent, modifier = Modifier.size(15.dp))
                        Text(ramText, color = style.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(style.pillBg)
                            .border(1.dp, style.borderSubtle, RoundedCornerShape(999.dp))
                            .clickable {
                                onClose()
                                onSystemRecents()
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.FilterNone, contentDescription = null, tint = style.textPrimary, modifier = Modifier.size(16.dp))
                        Text("Системные", color = style.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(style.accent.copy(alpha = 0.20f))
                            .border(1.dp, style.accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .clickable {
                                val toKill = apps.map { it.packageName }.toSet()
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        toKill.forEach { SystemUtils.forceStopApp(context, it) }
                                        RecentAppsTracker.removeAll(context, toKill)
                                        SystemUtils.clearBackgroundRam(context)
                                    }
                                    apps = emptyList()
                                    ramText = readRam()
                                    statusMessage = "Выгружено приложений: ${toKill.size}"
                                }
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(16.dp))
                        Text("Выгрузить все", color = Color(0xFFBAE6FD), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
            }

            if (apps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Нет активных приложений",
                        color = style.textSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 210.dp),
                    contentPadding = PaddingValues(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    items(apps, key = { it.packageName }) { app ->
                        Box(
                            modifier = Modifier
                                .height(120.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(style.elevated)
                                .border(1.dp, style.borderSubtle, RoundedCornerShape(18.dp))
                                .clickable {
                                    onClose()
                                    onLaunchApp(app.packageName)
                                }
                                .padding(14.dp),
                        ) {
                            // Кнопка выгрузки конкретного приложения
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x26F87171))
                                    .border(1.dp, Color(0x4DF87171), CircleShape)
                                    .clickable {
                                        val pkg = app.packageName
                                        scope.launch {
                                            withContext(Dispatchers.IO) {
                                                SystemUtils.forceStopApp(context, pkg)
                                                RecentAppsTracker.remove(context, pkg)
                                            }
                                            apps = apps.filterNot { it.packageName == pkg }
                                            ramText = readRam()
                                            statusMessage = "Выгружено: ${app.label}"
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Выгрузить ${app.label}",
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier.size(16.dp),
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(end = 26.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    val bmp = app.icon
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = app.label,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp)),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(style.accent.copy(alpha = 0.2f)),
                                        )
                                    }
                                    Text(
                                        text = app.label,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = app.packageName,
                                    color = style.textSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            if (statusMessage != null) {
                Text(
                    text = statusMessage!!,
                    color = style.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}
