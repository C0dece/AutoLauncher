package com.autolauncher.ui

import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.core.theme.autoLauncherGlass
import com.autolauncher.core.util.SystemUtils
import com.autolauncher.telemetry.TelemetryData
import com.autolauncher.telemetry.TelemetryStatus
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Страница телеметрии Nissan AutoLauncher C11 HR15DE — 1-в-1 по .stitch/screens/telemetry.html:
 * - Верхний кластер: 3 метрики слева | круглый ОЖ | большой центральный спидометр | круглый RPM | 3 метрики справа
 * - Нижний ряд (3 | 6 | 3): 2 капсульных слайдера (Яркость/Громкость) | HR15DE смесь/нагрузка/АКБ | ELM327 USB & DTC
 * Все доступные значения берутся строго из реального TelemetryData.
 */
@Composable
fun Cc4TelemetryPage(
    telemetry: TelemetryData,
    obdEnabled: Boolean,
    obdSupported: Boolean,
    onReconnectObd: () -> Unit,
    onOpenLogbook: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var brightness by remember {
        val current = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 210)
        }.getOrDefault(210)
        mutableFloatStateOf(current / 255f)
    }
    var volume by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
    }

    val active = obdSupported && obdEnabled

    val coolant = telemetry.coolantTempC
    val rpm = telemetry.rpm
    val speed = telemetry.speedKmh
    val voltage = telemetry.voltageV
    val throttle = telemetry.throttlePercent
    val maf = telemetry.mafGps
    val fuelRate = telemetry.fuelRateLph

    val gap = 12.dp
    val radius = style.cardRadius

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        // ============================================================
        // ВЕРХНЯЯ ПОЛОВИНА: Главный кластер OBD2 Live
        // ============================================================
        Row(
            modifier = Modifier
                .weight(1.16f)
                .fillMaxWidth()
                .autoLauncherGlass(style, radius = radius)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Слева: 3 плитки (Пробег, Время · Сожжено, Мгн. расход)
            Column(
                modifier = Modifier
                    .width(178.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ClusterSideTile(
                    label = "Пробег поездки",
                    value = "—",
                    unit = "км",
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                ClusterSideTile(
                    label = "Время · Сожжено",
                    value = "—",
                    unit = "л",
                    valueColor = Color(0xFF7DD3FC),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                ClusterSideTile(
                    label = maf?.let { String.format(Locale.US, "Расход (MAF %.1f г/с)", it) } ?: "Мгн. расход (MAF)",
                    value = if (active && fuelRate != null) String.format(Locale.US, "%.2f", fuelRate) else "—",
                    unit = "л/ч",
                    valueColor = style.accent,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }

            // Центр-лево: ОЖ ДВС (01 05)
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                val coolantColor = when {
                    coolant == null -> style.success
                    coolant >= 102 -> style.error
                    coolant >= 75 -> style.success
                    else -> style.accent
                }
                StitchRoundGauge(
                    title = "ОЖ ДВС (01 05)",
                    value = if (active && coolant != null) "${coolant}°" else "—",
                    subtitle = when {
                        coolant == null -> "Норма 85–95 °C"
                        coolant >= 102 -> "Перегрев!"
                        coolant >= 75 -> "Норма"
                        else -> "Прогрев"
                    },
                    fraction = if (active && coolant != null) (coolant.coerceIn(0, 120) / 120f) else 0.0f,
                    ringColor = coolantColor,
                    strokeDp = 3.dp,
                    valueSizeSp = 32,
                    modifier = Modifier.fillMaxHeight(0.80f).aspectRatio(1f),
                )
                Text(
                    text = "PID 01 05",
                    color = style.textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            // Центр: Большой круглый спидометр (VSS · 01 0D)
            Box(
                modifier = Modifier
                    .weight(1.25f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                StitchRoundGauge(
                    title = "VSS · 01 0D",
                    value = if (active && speed != null) speed.toString() else "0",
                    subtitle = "км/ч",
                    fraction = if (active && speed != null) (speed.coerceIn(0, 180) / 180f) else 0.0f,
                    ringColor = style.accent,
                    strokeDp = 6.dp,
                    valueSizeSp = 54,
                    isMain = true,
                    modifier = Modifier.fillMaxHeight(0.96f).aspectRatio(1f),
                )
            }

            // Центр-право: Обороты (01 0C)
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                val rpmColor = if ((rpm ?: 0) >= 5800) style.error else style.accent
                StitchRoundGauge(
                    title = "Обороты (01 0C)",
                    value = if (active && rpm != null) rpm.toString() else "—",
                    subtitle = "об/мин",
                    fraction = if (active && rpm != null) (rpm.coerceIn(0, 7000) / 7000f) else 0.0f,
                    ringColor = rpmColor,
                    strokeDp = 3.dp,
                    valueSizeSp = 30,
                    modifier = Modifier.fillMaxHeight(0.80f).aspectRatio(1f),
                )
                Text(
                    text = throttle?.let { String.format(Locale.US, "Дроссель: %.1f%%", it) } ?: "Дроссель: — (01 11)",
                    color = style.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            // Справа: 3 плитки (Бортсеть, Уровень топлива, Воздух на впуске)
            Column(
                modifier = Modifier
                    .width(178.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ClusterSideTile(
                    label = "Бортсеть (ATRV)",
                    value = if (active && voltage != null) String.format(Locale.US, "%.1f", voltage) else "—",
                    unit = "В",
                    valueColor = if (voltage != null && voltage < 12.0f) style.warning else style.success,
                    alignEnd = true,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                ClusterSideTile(
                    label = "Дроссель (01 11)",
                    value = if (active && throttle != null) String.format(Locale.US, "%.1f", throttle) else "—",
                    unit = "%",
                    alignEnd = true,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                ClusterSideTile(
                    label = "Впуск IAT (01 0F)",
                    value = "—",
                    unit = "°C",
                    alignEnd = true,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }

        // Нижний ряд: слайдеры Яркость + Громкость (3/12), правая часть освобождена
        Row(
            modifier = Modifier
                .weight(0.95f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            Column(
                modifier = Modifier
                    .weight(3f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                BrightnessSliderWidget(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
                VolumeSliderWidget(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }

            androidx.compose.foundation.layout.Spacer(
                modifier = Modifier
                    .weight(9f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun ClusterSideTile(
    label: String,
    value: String,
    unit: String,
    valueColor: Color = Color.White,
    alignEnd: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val style = LocalAutoLauncherStyle.current
    Column(
        modifier = modifier
            .autoLauncherGlass(style, radius = 14.dp, elevated = true)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            color = style.textSecondary,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(value, color = valueColor, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(unit, color = style.textSecondary, fontSize = 11.sp, modifier = Modifier.padding(bottom = 2.dp))
        }
    }
}

@Composable
private fun StitchRoundGauge(
    title: String,
    value: String,
    subtitle: String,
    fraction: Float,
    ringColor: Color,
    strokeDp: Dp,
    valueSizeSp: Int,
    isMain: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val style = LocalAutoLauncherStyle.current
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.08f),
                        Color.White.copy(alpha = 0.02f),
                    ),
                ),
            )
            .border(1.dp, style.borderSubtle, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = strokeDp.toPx()
            val inset = s / 2f
            val arcSize = Size(size.width - s, size.height - s)
            if (isMain) {
                drawCircle(
                    color = ringColor.copy(alpha = 0.35f),
                    radius = (size.minDimension - s) / 2f,
                    center = center,
                    style = Stroke(width = s),
                )
            } else {
                drawCircle(
                    color = ringColor.copy(alpha = 0.45f),
                    radius = (size.minDimension - s) / 2f,
                    center = center,
                    style = Stroke(width = s),
                )
            }
            if (fraction > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = 135f,
                    sweepAngle = 270f * fraction.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = s, cap = StrokeCap.Round),
                )
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(title, color = style.textSecondary, fontSize = if (isMain) 11.sp else 10.sp, maxLines = 1)
            Text(value, color = Color.White, fontSize = valueSizeSp.sp, fontWeight = FontWeight.Light, maxLines = 1)
            Box(
                modifier = if (!isMain) {
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(ringColor.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                } else Modifier,
            ) {
                Text(
                    text = subtitle,
                    color = if (isMain) style.textSecondary else ringColor,
                    fontSize = if (isMain) 14.sp else 10.sp,
                    fontWeight = if (isMain) FontWeight.Normal else FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun BrightnessSliderWidget(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var value by remember {
        val cur = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 255)
        }.getOrDefault(255)
        mutableFloatStateOf((cur / 255f).coerceIn(0.05f, 1f))
    }
    val style = LocalAutoLauncherStyle.current
    AnimatedLevelSliderCard(
        label = "Яркость",
        valueText = "${(value * 100).roundToInt()}%",
        fraction = value,
        fillColor = if (style.brightnessWhiteSlider) Color(0xFFF1F5F9) else style.accent,
        activeTextColor = if (style.brightnessWhiteSlider) Color(0xFF0F172A) else style.onAccent,
        icon = Icons.Rounded.LightMode,
        onValueChange = { next ->
            val v = next.coerceIn(0.05f, 1f)
            value = v
            if (SystemUtils.canWriteSettings(context)) {
                runCatching {
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS,
                        (v * 255).toInt().coerceIn(10, 255),
                    )
                }
            }
        },
        modifier = modifier,
    )
}

@Composable
internal fun VolumeSliderWidget(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var value by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
    }
    val style = LocalAutoLauncherStyle.current
    val level = (value * maxVolume).roundToInt()
    AnimatedLevelSliderCard(
        label = "Громкость",
        valueText = if (level == 0) "0 · Mute" else "$level / $maxVolume",
        fraction = value,
        fillColor = if (style.brightnessWhiteSlider) Color(0xFFF1F5F9) else style.accent,
        activeTextColor = if (style.brightnessWhiteSlider) Color(0xFF0F172A) else style.onAccent,
        icon = if (level == 0) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
        onValueChange = { next ->
            val v = next.coerceIn(0f, 1f)
            value = v
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (v * maxVolume).roundToInt().coerceIn(0, maxVolume), 0)
        },
        modifier = modifier,
    )
}

@Composable
private fun AnimatedLevelSliderCard(
    label: String,
    valueText: String,
    fraction: Float,
    fillColor: Color,
    activeTextColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalAutoLauncherStyle.current
    val animatedFrac by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "slider_fill",
    )
    Box(
        modifier = modifier
            .cc4Glass(style.cardRadius)
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .autoLauncherGlass(style, radius = 999.dp, elevated = true)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        onValueChange(offset.x / size.width.toFloat())
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        onValueChange(change.position.x / size.width.toFloat())
                    }
                },
        ) {
            if (animatedFrac > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedFrac)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    fillColor.copy(alpha = 0.28f),
                                    fillColor.copy(alpha = 0.50f),
                                ),
                            ),
                        )
                        .border(1.dp, fillColor.copy(alpha = 0.55f), RoundedCornerShape(999.dp)),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (animatedFrac > 0.10f) fillColor else Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = label,
                        color = activeTextColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = valueText,
                    color = if (animatedFrac > 0.10f) fillColor else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }
    }
}
