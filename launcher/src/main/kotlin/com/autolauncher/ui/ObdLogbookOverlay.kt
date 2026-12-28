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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.telemetry.TelemetryData
import com.autolauncher.telemetry.TelemetryStatus
import java.util.Locale

/**
 * Бортовой журнал (OBD Учёт) в стиле Teyes CC4 Pro (.stitch/screens/obd_logbook.html).
 * Показывает реальный снимок всех текущих PID TelemetryData и статус подключения ELM327.
 */
@Composable
fun ObdLogbookOverlay(
    telemetry: TelemetryData,
    obdEnabled: Boolean,
    obdSupported: Boolean,
    onReconnectObd: () -> Unit,
    onClose: () -> Unit,
) {
    val style = LocalAutoLauncherStyle.current
    val active = obdEnabled && obdSupported
    val connected = active && telemetry.status == TelemetryStatus.CONNECTED

    val rows = listOf(
        Triple("PID 01 0C", "Обороты двигателя (RPM)", telemetry.rpm?.let { "$it об/мин" } ?: "—"),
        Triple("PID 01 0D", "Скорость автомобиля (VSS)", telemetry.speedKmh?.let { "$it км/ч" } ?: "—"),
        Triple("PID 01 05", "Температура ОЖ (Coolant)", telemetry.coolantTempC?.let { "$it °C" } ?: "—"),
        Triple("ATRV", "Напряжение бортсети (АКБ)", telemetry.voltageV?.let { String.format(Locale.US, "%.2f В", it) } ?: "—"),
        Triple("PID 01 11", "Положение дросселя", telemetry.throttlePercent?.let { String.format(Locale.US, "%.1f %%", it) } ?: "—"),
        Triple("PID 01 10", "Массовый расход воздуха (MAF)", telemetry.mafGps?.let { String.format(Locale.US, "%.2f г/с", it) } ?: "—"),
        Triple("CALC", "Мгновенный расход топлива", telemetry.fuelRateLph?.let { String.format(Locale.US, "%.2f л/ч", it) } ?: "—"),
        Triple("PID 01 06/07", "Топливные коррекции STFT/LTFT", "Нет данных (PID не подключён)"),
        Triple("PID 01 2F", "Уровень топлива в баке", "Нет данных (PID не подключён)"),
        Triple("PID 01 0F", "Температура воздуха на впуске", "Нет данных (PID не подключён)"),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 10.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(style.cardRadius))
                .background(style.glassSurface)
                .border(1.dp, style.border, RoundedCornerShape(style.cardRadius))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Бортовой журнал (OBD Учёт)", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text("OBD2 телеметрия · ${telemetry.source}: ${telemetry.status.label}", color = style.textSecondary, fontSize = 12.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (active) {
                        Row(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(style.accent.copy(alpha = 0.20f))
                                .border(1.dp, style.accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                .clickable(onClick = onReconnectObd)
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(16.dp))
                            Text("Переподключить", color = Color(0xFFBAE6FD), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
            }

            // 3 сводные плитки
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LogSummaryTile("Статус ELM327", if (connected) "Подключено" else telemetry.status.label, if (connected) style.success else style.textSecondary, Modifier.weight(1f))
                LogSummaryTile("Ошибки ЭБУ", telemetry.errorMessage ?: "Нет активных ошибок", if (telemetry.errorMessage != null) style.warning else style.success, Modifier.weight(1f))
                LogSummaryTile("Хранение поездок", "Локальная БД не подключена", style.textSecondary, Modifier.weight(1f))
            }

            HorizontalDivider(color = style.border)

            // Таблица текущих показаний PID
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rows.forEach { (pid, title, value) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(style.elevated)
                            .border(1.dp, style.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(style.subTile)
                                    .border(1.dp, style.borderSubtle, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(pid, color = Color(0xFF7DD3FC), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(title, color = style.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        Text(
                            text = value,
                            color = if (value.startsWith("—") || value.startsWith("Нет данных")) style.textSecondary else Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LogSummaryTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val style = LocalAutoLauncherStyle.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(style.elevated)
            .border(1.dp, style.borderSubtle, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(label, color = style.textSecondary, fontSize = 11.sp)
        Text(value, color = valueColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
