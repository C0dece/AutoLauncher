package com.autolauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.core.theme.autoLauncherGlass
import com.autolauncher.telemetry.TelemetryData
import com.autolauncher.telemetry.TelemetryStatus
import java.util.Locale

private val ObdTnum = TextStyle(fontFeatureSettings = "tnum")

/**
 * Адаптивный дашборд OBD2 (единое оформление темы, минимум текста, без пустых зон).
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
        !obdSupported -> style.textMuted
        connected -> style.accent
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

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .autoLauncherGlass(style, radius = style.cardRadius)
            .padding(12.dp),
    ) {
        val compact = maxHeight < 210.dp
        val gaugeSizeSp = if (compact) 18 else 22
        val mainGaugeSizeSp = if (compact) 24 else 32

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Компактная шапка без лишних подписей
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor),
                    )
                    Text(
                        text = if (obdSupported) "OBD2 · ${data.status.label}" else "OBD2 · выкл",
                        color = style.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (obdSupported) {
                    IconButton(
                        onClick = onReconnect,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(style.pillBg)
                            .border(1.dp, style.borderSubtle, CircleShape),
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Переподключить",
                            tint = style.accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // 3 круглых датчика занимают основное место — симметрично и без перекоса
            Row(
                modifier = Modifier
                    .weight(if (compact) 1f else 1.25f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(0.92f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    CircularGaugeRing(
                        label = "ОЖ",
                        value = if (obdSupported && coolantValue != null) "${coolantValue}°" else "—",
                        sub = when {
                            !obdSupported || coolantValue == null -> "°C"
                            coolantValue >= 102 -> "Высок."
                            coolantValue >= 75 -> "Норма"
                            else -> "Прогрев"
                        },
                        fraction = if (obdSupported && coolantValue != null) coolantFraction else 0f,
                        ringColor = when {
                            (coolantValue ?: 0) >= 102 -> style.error
                            (coolantValue ?: 0) >= 75 -> style.accent
                            else -> style.accent
                        },
                        strokeDp = 4.dp,
                        valueSizeSp = gaugeSizeSp,
                        modifier = Modifier.aspectRatio(1f, matchHeightConstraintsFirst = true),
                    )
                }

                Box(modifier = Modifier.weight(1.16f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    CircularGaugeRing(
                        label = "VSS",
                        value = if (obdSupported && speedValue != null) speedValue.toString() else "—",
                        sub = "км/ч",
                        fraction = if (obdSupported && speedValue != null) speedFraction else 0f,
                        ringColor = style.accent,
                        strokeDp = 5.5.dp,
                        valueSizeSp = mainGaugeSizeSp,
                        modifier = Modifier.aspectRatio(1f, matchHeightConstraintsFirst = true),
                    )
                }

                Box(modifier = Modifier.weight(0.92f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    CircularGaugeRing(
                        label = "RPM",
                        value = if (obdSupported && data.rpm != null) data.rpm.toString() else "—",
                        sub = "об/м",
                        fraction = if (obdSupported && data.rpm != null) rpmFraction else 0f,
                        ringColor = if (rpmValue >= 5800) style.error else style.accent,
                        strokeDp = 4.dp,
                        valueSizeSp = gaugeSizeSp,
                        modifier = Modifier.aspectRatio(1f, matchHeightConstraintsFirst = true),
                    )
                }
            }

            if (!compact) {
                val voltage = data.voltageV
                val throttle = data.throttlePercent
                Row(
                    modifier = Modifier
                        .weight(0.68f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricBox(
                        label = "РАСХОД",
                        value = if (obdSupported && data.fuelRateLph != null) String.format(Locale.US, "%.1f", data.fuelRateLph) else "—",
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
                        label = "АКБ",
                        value = if (obdSupported && voltage != null) String.format(Locale.US, "%.1f", voltage) else "—",
                        unit = "В",
                        barFraction = if (obdSupported && voltage != null) ((voltage - 10f) / 5f).coerceIn(0f, 1f) else 0f,
                        barColor = if ((voltage ?: 12.6f) < 12.0f) style.warning else style.accent,
                        valueColor = if ((voltage ?: 12.6f) < 12.0f) style.warning else style.accent,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    MetricBox(
                        label = "ГАЗ",
                        value = if (obdSupported && throttle != null) String.format(Locale.US, "%.0f", throttle) else "—",
                        unit = "%",
                        barFraction = if (obdSupported && throttle != null) (throttle / 100f).coerceIn(0f, 1f) else 0f,
                        barColor = style.accent,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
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
            .background(style.subTile)
            .padding(5.dp),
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
            modifier = Modifier.padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp),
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
                fontWeight = FontWeight.SemiBold,
                style = ObdTnum,
                maxLines = 1,
            )
            Text(
                text = sub,
                color = ringColor.copy(alpha = 0.92f),
                fontSize = 9.5.sp,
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
            .clip(RoundedCornerShape(12.dp))
            .background(style.subTile)
            .border(1.dp, style.borderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            color = style.textSecondary,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                color = valueColor ?: style.textPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                style = ObdTnum,
                maxLines = 1,
            )
            if (unit.isNotEmpty()) {
                Text(
                    text = unit,
                    color = style.textSecondary,
                    fontSize = 10.5.sp,
                    maxLines = 1,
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
                    .background(style.textPrimary.copy(alpha = 0.14f)),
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
        } else {
            Box(modifier = Modifier.fillMaxWidth().height(4.dp))
        }
    }
}

/**
 * Адаптивная плитка одной метрики OBD2 — подстраивается под ширину и высоту ячейки без пустых зон.
 */
@Composable
fun ObdMetricTileCard(
    label: String,
    value: String,
    unit: String,
    obdEnabled: Boolean,
    fraction: Float? = null,
    accentColor: Color? = null,
    modifier: Modifier = Modifier,
) {
    val style = LocalAutoLauncherStyle.current
    val tone = accentColor ?: style.accent
    val hasValue = obdEnabled && value != "—"

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .autoLauncherGlass(style, radius = style.cardRadius)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        val compact = maxHeight < 110.dp
        val valueFont = when {
            compact -> 24.sp
            maxWidth > 220.dp -> 42.sp
            else -> 34.sp
        }
        Column(
            modifier = Modifier.fillMaxSize(),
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
                    fontSize = if (compact) 11.sp else 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (hasValue) style.accent else style.textMuted),
                )
            }
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = if (obdEnabled) value else "—",
                    color = if (hasValue) style.textPrimary else style.textMuted,
                    fontSize = valueFont,
                    fontWeight = FontWeight.SemiBold,
                    style = ObdTnum,
                    maxLines = 1,
                )
                Text(
                    text = if (obdEnabled) unit else "off",
                    color = style.textSecondary,
                    fontSize = if (compact) 11.sp else 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = if (compact) 3.dp else 6.dp),
                )
            }
            if (fraction != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(style.textPrimary.copy(alpha = 0.14f)),
                ) {
                    if (obdEnabled && fraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                                .clip(RoundedCornerShape(999.dp))
                                .background(tone),
                        )
                    }
                }
            }
        }
    }
}
