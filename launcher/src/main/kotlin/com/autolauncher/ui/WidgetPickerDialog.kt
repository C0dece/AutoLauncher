package com.autolauncher.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autolauncher.core.model.LauncherSettings
import com.autolauncher.core.model.WidgetCatalogItem
import com.autolauncher.core.model.WidgetCategory
import com.autolauncher.core.theme.LocalAutoLauncherStyle

/**
 * Окно выбора виджета в стиле Teyes CC4 Pro — Matte Graphite (.stitch/screens/widget_picker.html).
 */
@Composable
fun WidgetPickerOverlay(
    obdEnabled: Boolean,
    obdSupported: Boolean,
    onAddWidget: (WidgetCatalogItem) -> Unit,
    onEnableObd: () -> Unit,
    onClose: () -> Unit,
) {
    val style = LocalAutoLauncherStyle.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val categories = listOf(WidgetCategory.GENERAL, WidgetCategory.OBD2)
    val activeCategory = categories[selectedTab]
    val items = remember(activeCategory) {
        LauncherSettings.WIDGET_CATALOG.filter { it.category == activeCategory }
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
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .clip(RoundedCornerShape(24.dp))
                .background(style.surface.copy(alpha = 0.96f))
                .border(1.dp, style.border, RoundedCornerShape(24.dp))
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
                        text = "Добавить или заменить виджет",
                        color = style.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Выберите элемент для размещения в сетке 12×6",
                        color = style.textSecondary,
                        fontSize = 12.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(style.pillBg)
                        .border(1.dp, style.borderSubtle, CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = style.textPrimary, modifier = Modifier.size(18.dp))
                }
            }

            // Пилюли-вкладки вместо M3 TabRow
            Row(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = cat.label,
                            color = if (active) Color(0xFF05070B) else style.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            HorizontalDivider(color = style.border)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (activeCategory == WidgetCategory.OBD2 && (!obdSupported || !obdEnabled)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(style.elevated)
                            .border(1.dp, style.warning.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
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
                                else "Можно добавить плитки заранее и включить опрос в настройках.",
                                color = style.textSecondary,
                                fontSize = 12.sp,
                            )
                        }
                        if (obdSupported && !obdEnabled) {
                            Button(
                                onClick = onEnableObd,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = style.accent,
                                    contentColor = Color(0xFF05070B),
                                ),
                            ) {
                                Text("Включить", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                items.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(style.elevated)
                            .border(1.dp, style.borderSubtle, RoundedCornerShape(16.dp))
                            .clickable { onAddWidget(item) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(item.title, color = style.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("${item.subtitle} · ${item.defaultColSpan}×${item.defaultRowSpan}", color = style.textSecondary, fontSize = 12.sp)
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(style.accent.copy(alpha = 0.16f))
                                .border(1.dp, style.accent.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Добавить", tint = style.accent, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}
