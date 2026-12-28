package com.autolauncher.ui

import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.core.theme.autoLauncherGlass
import com.autolauncher.media.MediaState
import com.autolauncher.telemetry.TelemetryData
import java.util.Locale
import kotlin.math.abs

// Токены из teyes_cc4_pro_1_1_1/code.html
private val Cc4GlassFill = Color(0xB8181C24) // rgba(24, 28, 36, 0.72)
private val Cc4GlassBorder = Color(0x17FFFFFF) // rgba(255, 255, 255, 0.09)
private val Cc4SubTileFillAlt = Color(0x0DFFFFFF)
private val Cc4SubTileBorder = Color(0x12FFFFFF)
private val Cc4Accent = Color(0xFF38BDF8)
private val Cc4AccentSoft = Color(0xFF7DD3FC)
private val Cc4TextPrimary = Color(0xFFF8FAFC)
private val Cc4TextSecondary = Color(0xFF94A3B8)

private val TnumStyle = TextStyle(fontFeatureSettings = "tnum")

/**
 * Единая стеклянная карточка (Liquid Glass) — делегирует общему модификатору из :core.
 */
@Composable
internal fun Modifier.cc4Glass(radius: Dp = 18.dp): Modifier {
    return this.autoLauncherGlass(LocalAutoLauncherStyle.current, radius = radius)
}

/**
 * Главный экран AutoLauncher (1280×720).
 * Оставлен виджет FM-радио и свободная зона справа под будущие виджеты.
 */
@Composable
fun Cc4HomePage(
    @Suppress("UNUSED_PARAMETER") telemetry: TelemetryData,
    @Suppress("UNUSED_PARAMETER") media: MediaState,
    @Suppress("UNUSED_PARAMETER") obdEnabled: Boolean,
    @Suppress("UNUSED_PARAMETER") defaultNavPackage: String,
    @Suppress("UNUSED_PARAMETER") freeformEnabled: Boolean,
    @Suppress("UNUSED_PARAMETER") mapWidgetId: String,
    @Suppress("UNUSED_PARAMETER") mapPinnedPackages: List<String>,
    @Suppress("UNUSED_PARAMETER") onSlotBoundsChanged: (Rect?) -> Unit,
    @Suppress("UNUSED_PARAMETER") onLaunchMap: (String, Rect?) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSelectNavPackage: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onConfigureMapApps: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onConfigureMediaApps: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onMediaPrev: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onMediaPlayPause: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onMediaNext: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onMediaSeek: (Long) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSelectMediaSession: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onReconnectObd: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenObdPage: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onToggleSplit: () -> Unit,
    onLaunchPackage: (String) -> Unit,
    onEnterEditMode: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    // Локальное состояние FM-радио
    val presets = remember { listOf(106.5f, 101.2f, 103.7f, 105.7f, 88.7f) }
    var radioFreq by remember { mutableFloatStateOf(106.5f) }
    var radioPlaying by remember { mutableStateOf(false) }

    val gap = 10.dp
    val cardRadius = 18.dp

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        // ЛЕВАЯ КОЛОНКА (5/12): FM-радио
        Column(
            modifier = Modifier
                .weight(5f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            FmRadioCard(
                frequency = radioFreq,
                presets = presets,
                isPlaying = radioPlaying,
                radius = cardRadius,
                onOpenRadio = {
                    val radio = listOf("com.syu.radio", "com.syu.music")
                        .firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }
                    if (radio != null) onLaunchPackage(radio)
                },
                onSelectPreset = { radioFreq = it },
                onPrev = {
                    val idx = presets.indexOfFirst { abs(it - radioFreq) < 0.05f }
                    radioFreq = if (idx > 0) presets[idx - 1] else presets.last()
                },
                onNext = {
                    val idx = presets.indexOfFirst { abs(it - radioFreq) < 0.05f }
                    radioFreq = if (idx in 0 until presets.lastIndex) presets[idx + 1] else presets.first()
                },
                onTogglePlay = { radioPlaying = !radioPlaying },
                onOpenDsp = {
                    val eq = listOf("com.syu.eq", "com.android.musicfx")
                        .firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }
                    if (eq != null) onLaunchPackage(eq)
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }

        // ПРАВАЯ КОЛОНКА (7/12): свободная зона под будущие виджеты (долгое нажатие — конструктор экранов)
        Box(
            modifier = Modifier
                .weight(7f)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    detectTapGestures(onLongPress = { onEnterEditMode() })
                },
        )
    }
}

@Composable
private fun FmRadioCard(
    frequency: Float,
    presets: List<Float>,
    isPlaying: Boolean,
    radius: Dp,
    onOpenRadio: () -> Unit,
    onSelectPreset: (Float) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onTogglePlay: () -> Unit,
    onOpenDsp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .cc4Glass(radius)
            .padding(horizontal = 15.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenRadio),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Cc4Accent.copy(alpha = 0.15f))
                        .border(1.dp, Cc4Accent.copy(alpha = 0.30f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sensors,
                        contentDescription = null,
                        tint = Cc4AccentSoft,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FM-радио",
                        color = Cc4TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    Text(
                        text = "Teyes · FM",
                        color = Cc4AccentSoft,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = String.format(Locale.US, "%.2f", frequency),
                    color = Cc4TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.5).sp,
                    style = TnumStyle,
                    maxLines = 1,
                )
                Text("MHz", color = Cc4TextSecondary, fontSize = 10.sp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            presets.forEach { preset ->
                val active = abs(preset - frequency) < 0.05f
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (active) Cc4Accent.copy(alpha = 0.20f) else Cc4SubTileFillAlt)
                        .border(
                            1.dp,
                            if (active) Cc4Accent.copy(alpha = 0.42f) else Cc4SubTileBorder,
                            RoundedCornerShape(7.dp),
                        )
                        .clickable { onSelectPreset(preset) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f", preset),
                        color = if (active) Cc4AccentSoft else Cc4TextSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        style = TnumStyle,
                        maxLines = 1,
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .padding(horizontal = 6.dp),
            ) {
                val ticks = 21
                val step = size.width / (ticks - 1)
                val centerY = size.height * 0.56f
                for (i in 0 until ticks) {
                    val x = i * step
                    val isMajor = i % 5 == 0
                    val isCenter = i == 10
                    val h = when {
                        isCenter -> 18.dp.toPx()
                        isMajor -> 14.dp.toPx()
                        else -> 7.dp.toPx()
                    }
                    val strokeW = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx()
                    val color = when {
                        isCenter -> Color.White.copy(alpha = 0.72f)
                        isMajor -> Color.White.copy(alpha = 0.50f)
                        else -> Color.White.copy(alpha = 0.25f)
                    }
                    drawLine(
                        color = color,
                        start = Offset(x, centerY - h / 2f),
                        end = Offset(x, centerY + h / 2f),
                        strokeWidth = strokeW,
                    )
                }
                val cx = size.width / 2f
                val triW = 8.dp.toPx()
                val triH = 6.dp.toPx()
                val tri = Path().apply {
                    moveTo(cx - triW / 2f, 0f)
                    lineTo(cx + triW / 2f, 0f)
                    lineTo(cx, triH)
                    close()
                }
                drawPath(tri, color = Cc4Accent)
                drawLine(
                    color = Cc4Accent,
                    start = Offset(cx, triH - 1f),
                    end = Offset(cx, size.height),
                    strokeWidth = 2.dp.toPx(),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(48.dp)) {
                Text("106", color = Cc4TextSecondary, fontSize = 10.sp, style = TnumStyle)
                Text("107", color = Cc4TextSecondary, fontSize = 10.sp, style = TnumStyle)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onPrev),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Предыдущая", tint = Cc4TextPrimary, modifier = Modifier.size(26.dp))
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Cc4Accent)
                    .clickable(onClick = onTogglePlay),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Пауза" else "Играть",
                    tint = Color(0xFF05070B),
                    modifier = Modifier.size(26.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onNext),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Следующая", tint = Cc4TextPrimary, modifier = Modifier.size(26.dp))
            }
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x1AFFFFFF))
                    .clickable(onClick = onOpenDsp)
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = "DSP", tint = Cc4TextPrimary, modifier = Modifier.size(14.dp))
                Text("DSP", color = Cc4TextPrimary, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
