package com.autolauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.telemetry.TelemetryData
import com.autolauncher.telemetry.TelemetryStatus
import java.util.Locale

/**
 * Карточка телеметрии OBD2 (Nissan AutoLauncher C11, HR15DE 1.5L) в стиле Teyes CC4 Pro — Matte Graphite.
 * Все отображаемые значения берутся строго из реального TelemetryData.
 */
@Composable
fun TelemetryCard(
    data: TelemetryData,
    obdSupported: Boolean,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalAutoLauncherStyle.current
    val connected = obdSupported && data.status == TelemetryStatus.CONNECTED
    val statusColor = when {
        !obdSupported -> style.textSecondary
        connected -> style.success
        data.status == TelemetryStatus.INITIALIZING || data.status == TelemetryStatus.CONNECTING -> style.accent
        data.status == TelemetryStatus.WAITING_PERMISSION || data.status == TelemetryStatus.ERROR -> style.warning
        else -> style.textSecondary
    }
    val rpmValue = (data.rpm ?: 0).coerceIn(0, 7000)
    val rpmFraction = rpmValue / 7000f
    val coolantValue = data.coolantTempC
    val coolantFraction = ((coolantValue ?: 0).coerceIn(0, 120)) / 120f
    val speedValue = data.speedKmh
    val speedFraction = ((speedValue ?: 0).coerceIn(0, 180)) / 180f

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(style.cardRadius))
            .background(style.glassSurface)
            .border(1.dp, style.border, RoundedCornerShape(style.cardRadius))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Шапка
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                )
                Column {
                    Text(
                        text = "OBD2 · Бортовая телеметрия",
                        color = style.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (obdSupported) "${data.source}: ${data.status.label}" else "Выключено в настройках",
                        color = statusColor,
                        fontSize = 11.sp,
                    )
                }
            }
            if (obdSupported) {
                IconButton(
                    onClick = onReconnect,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(style.elevated)
                        .border(1.dp, style.borderSubtle, CircleShape),
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Переподключить",
                        tint = style.accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Кластер в стиле CC4 Pro: 3 круглых датчика сверху + 4 широкие плитки метрик снизу (без обрезки текста)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1.25f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularGaugeRing(
                    label = "ОЖ ДВС",
                    value = if (obdSupported && coolantValue != null) "${coolantValue}°" else "—",
                    sub = when {
                        !obdSupported || coolantValue == null -> "01 05"
                        coolantValue >= 102 -> "Перегрев"
                        coolantValue >= 75 -> "Норма"
                        else -> "Прогрев"
                    },
                    fraction = if (obdSupported && coolantValue != null) coolantFraction else 0f,
                    ringColor = when {
                        (coolantValue ?: 0) >= 102 -> style.error
                        (coolantValue ?: 0) >= 75 -> style.success
                        else -> style.accent
                    },
                    strokeDp = 4.dp,
                    valueSizeSp = 22,
                    modifier = Modifier.fillMaxHeight(0.86f).aspectRatio(1f),
                )

                CircularGaugeRing(
                    label = "VSS",
                    value = if (obdSupported && speedValue != null) speedValue.toString() else "—",
                    sub = "км/ч",
                    fraction = if (obdSupported && speedValue != null) speedFraction else 0f,
                    ringColor = style.accent,
                    strokeDp = 6.dp,
                    valueSizeSp = 32,
                    modifier = Modifier.fillMaxHeight().aspectRatio(1f),
                )

                CircularGaugeRing(
                    label = "ОБОРОТЫ",
                    value = if (obdSupported && data.rpm != null) data.rpm.toString() else "—",
                    sub = "об/мин",
                    fraction = if (obdSupported && data.rpm != null) rpmFraction else 0f,
                    ringColor = if (rpmValue >= 5800) style.error else style.accent,
                    strokeDp = 4.dp,
                    valueSizeSp = 22,
                    modifier = Modifier.fillMaxHeight(0.86f).aspectRatio(1f),
                )
            }

            val voltage = data.voltageV
            val throttle = data.throttlePercent
            Row(
                modifier = Modifier
                    .weight(0.9f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricBox(
                    label = "РАСХОД",
                    value = if (obdSupported && data.fuelRateLph != null) String.format(Locale.US, "%.2f", data.fuelRateLph) else "—",
                    unit = "л/ч",
                    valueColor = style.accent,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                MetricBox(
                    label = "MAF",
                    value = if (obdSupported && data.mafGps != null) String.format(Locale.US, "%.1f", data.mafGps) else "—",
                    unit = "г/с",
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                MetricBox(
                    label = "БОРТСЕТЬ",
                    value = if (obdSupported && voltage != null) String.format(Locale.US, "%.1f", voltage) else "—",
                    unit = "В",
                    barFraction = if (obdSupported && voltage != null) ((voltage - 10f) / 5f).coerceIn(0f, 1f) else 0f,
                    barColor = if ((voltage ?: 12.6f) < 12.0f) style.warning else style.success,
                    valueColor = if ((voltage ?: 12.6f) < 12.0f) style.warning else style.success,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                MetricBox(
                    label = "ДРОССЕЛЬ",
                    value = if (obdSupported && throttle != null) String.format(Locale.US, "%.1f", throttle) else "—",
                    unit = "%",
                    barFraction = if (obdSupported && throttle != null) (throttle / 100f).coerceIn(0f, 1f) else 0f,
                    barColor = style.accent,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun CircularGaugeRing(
    label: String,
    value: String,
    sub: String,
    fraction: Float,
    ringColor: Color,
    strokeDp: androidx.compose.ui.unit.Dp = 4.dp,
    valueSizeSp: Int = 22,
    modifier: Modifier = Modifier,
) {
    val style = LocalAutoLauncherStyle.current
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(style.elevated)
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeDp.toPx()
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            drawArc(
                color = ringColor.copy(alpha = 0.22f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            if (fraction > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = 135f,
                    sweepAngle = 270f * fraction.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                color = style.textSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(
                text = value,
                color = style.textPrimary,
                fontSize = valueSizeSp.sp,
                fontWeight = FontWeight.Light,
                maxLines = 1,
            )
            Text(
                text = sub,
                color = ringColor.copy(alpha = 0.9f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    unit: String = "",
    barFraction: Float? = null,
    barColor: Color = Color(0xFF38BDF8),
    valueColor: Color? = null,
    modifier: Modifier = Modifier,
) {
    val style = LocalAutoLauncherStyle.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(style.elevated)
            .border(1.dp, style.borderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            color = style.textSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = value,
                color = valueColor ?: style.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
            if (unit.isNotEmpty()) {
                Text(
                    text = unit,
                    color = style.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
        }
        if (barFraction != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0x1AFFFFFF)),
            ) {
                if (barFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(barFraction)
                            .clip(RoundedCornerShape(2.dp))
                            .background(barColor),
                    )
                }
            }
        }
    }
}

/**
 * Единая стеклянная плитка метрики OBD2 в стиле Teyes CC4 Pro — Matte Graphite.
 * (Заменила старую светлую #EDF0F5 плитку в соответствии с обновлённым макетом Stitch.)
 */
@Composable
fun ObdMetricTileCard(
    label: String,
    value: String,
    unit: String,
    obdEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val style = LocalAutoLauncherStyle.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(style.cardRadius))
            .background(style.glassSurface)
            .border(1.dp, style.border, RoundedCornerShape(style.cardRadius))
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = style.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (obdEnabled && value != "—") style.success else style.textMuted),
            )
        }
        Text(
            text = if (obdEnabled) value else "OFF",
            color = if (obdEnabled) style.textPrimary else style.textMuted,
            fontSize = 36.sp,
            fontWeight = FontWeight.Light,
            maxLines = 1,
        )
        Text(
            text = if (obdEnabled && unit.isNotEmpty()) unit else "OBD2",
            color = style.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}
