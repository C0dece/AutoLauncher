package com.autolauncher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.autolauncher.core.model.WidgetType
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.core.util.AppDiscovery
import com.autolauncher.core.util.DiscoveredApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class AppFilterTab(val label: String) {
    MAPS("Навигаторы"),
    MEDIA("Медиа"),
    ALL("Все"),
}

@Composable
fun WidgetAppsPickerOverlay(
    widgetType: WidgetType,
    initialSelected: List<String>,
    initialDefaultPackage: String = "",
    initialBarPosition: String = "bottom",
    onBarPositionChanged: ((String) -> Unit)? = null,
    onSetDefaultPackage: ((String) -> Unit)? = null,
    onSave: (List<String>) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current

    var query by remember { mutableStateOf("") }
    var activeTab by remember(widgetType) {
        mutableStateOf(if (widgetType == WidgetType.MEDIA) AppFilterTab.MEDIA else AppFilterTab.MAPS)
    }
    var selected by remember(initialSelected) { mutableStateOf(initialSelected.toSet()) }
    var defaultPkg by remember(initialDefaultPackage) { mutableStateOf(initialDefaultPackage) }
    var barPos by remember(initialBarPosition) { mutableStateOf(initialBarPosition) }

    var mapApps by remember { mutableStateOf<List<DiscoveredApp>>(emptyList()) }
    var mediaApps by remember { mutableStateOf<List<DiscoveredApp>>(emptyList()) }
    var allApps by remember { mutableStateOf<List<DiscoveredApp>>(emptyList()) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val all = AppDiscovery.discoverLaunchableApps(context, loadIcons = true)
            val maps = AppDiscovery.discoverMapApps(context, loadIcons = true)
            val media = AppDiscovery.discoverMediaApps(context, loadIcons = true)
            withContext(Dispatchers.Main) {
                allApps = all
                mapApps = maps
                mediaApps = media
            }
        }
    }

    val filtered = remember(activeTab, query, mapApps, mediaApps, allApps, selected) {
        val base = when (activeTab) {
            AppFilterTab.MAPS -> mapApps
            AppFilterTab.MEDIA -> mediaApps
            AppFilterTab.ALL -> allApps
        }
        val q = query.trim().lowercase()
        val matched = if (q.isEmpty()) base else base.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
        // Выбранные приложения всегда поднимаем наверх для наглядности
        matched.sortedWith(compareByDescending<DiscoveredApp> { it.packageName in selected }.thenBy { it.label.lowercase() })
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(onClick = onClose)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(style.cardRadius))
                .background(style.surface)
                .border(1.dp, style.border, RoundedCornerShape(style.cardRadius))
                .clickable(enabled = false) {},
        ) {
            // Заголовок
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (widgetType == WidgetType.MEDIA) "Приложения в виджете медиа" else "Приложения в виджете карты",
                        color = style.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (selected.isEmpty()) "Автоподбор по умолчанию" else "Выбрано: ${selected.size}",
                        color = style.textSecondary,
                        fontSize = 12.sp,
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = style.textSecondary)
                }
            }

            // Поиск
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Поиск приложения или пакета...", color = style.textSecondary, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = style.textSecondary) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = style.accent,
                    unfocusedBorderColor = style.border,
                    focusedTextColor = style.textPrimary,
                    unfocusedTextColor = style.textPrimary,
                    cursorColor = style.accent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )

            // Фильтр-чипы: Навигаторы / Медиа / Все (+ позиция панели для окна приложения)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFilterTab.entries.forEach { tab ->
                        val isSelected = tab == activeTab
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) style.accent.copy(alpha = 0.22f) else style.elevated)
                                .border(1.dp, if (isSelected) style.accent else style.border, RoundedCornerShape(10.dp))
                                .clickable { activeTab = tab }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = tab.label,
                                color = if (isSelected) style.accent else style.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
                if (widgetType == WidgetType.MAP_HOST && onBarPositionChanged != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Панель:", color = style.textSecondary, fontSize = 11.5.sp)
                        listOf("top" to "Сверху", "bottom" to "Снизу").forEach { (pos, label) ->
                            val isSel = barPos == pos
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSel) style.accent.copy(alpha = 0.22f) else style.elevated)
                                    .border(1.dp, if (isSel) style.accent else style.border, RoundedCornerShape(8.dp))
                                    .clickable {
                                        barPos = pos
                                        onBarPositionChanged(pos)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSel) style.accent else style.textSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
            }

            // Список приложений
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    val checked = app.packageName in selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (checked) style.accent.copy(alpha = 0.14f) else style.elevated)
                            .border(1.dp, if (checked) style.accent else style.border, RoundedCornerShape(12.dp))
                            .clickable {
                                selected = if (checked) selected - app.packageName else selected + app.packageName
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val icon = app.icon
                        if (icon != null) {
                            Image(
                                bitmap = icon.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                color = style.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = app.packageName,
                                color = style.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (onSetDefaultPackage != null) {
                            val isDefault = app.packageName == defaultPkg
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (isDefault) style.accent else style.subTile)
                                    .border(1.dp, if (isDefault) style.accent else style.borderSubtle, RoundedCornerShape(999.dp))
                                    .clickable {
                                        defaultPkg = app.packageName
                                        onSetDefaultPackage(app.packageName)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = if (isDefault) "По умолч." else "Сделать осн.",
                                    color = if (isDefault) style.onAccent else style.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        Icon(
                            imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (checked) "Выбрано" else "Не выбрано",
                            tint = if (checked) style.accent else style.textSecondary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            // Нижние кнопки
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = { selected = emptySet() }) {
                    Text("Сбросить на авто", color = style.textSecondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onClose) {
                        Text("Отмена", color = style.textSecondary)
                    }
                    Button(
                        onClick = { onSave(selected.toList()) },
                        colors = ButtonDefaults.buttonColors(containerColor = style.accent),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Готово", color = style.background, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
