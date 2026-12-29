package com.autolauncher.ui

import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.rounded.Radio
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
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

private val TnumStyle = TextStyle(fontFeatureSettings = "tnum")

/**
 * Единая стеклянная карточка (Liquid Glass) — делегирует общему модификатору из :core.
 */
@Composable
internal fun Modifier.cc4Glass(radius: Dp = 18.dp): Modifier {
    return this.autoLauncherGlass(LocalAutoLauncherStyle.current, radius = radius)
}

/**
 * Классический главный экран AutoLauncher (1280×720).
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
    val style = LocalAutoLauncherStyle.current
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FmRadioWidget(
            onLaunchPackage = onLaunchPackage,
            radius = style.cardRadius,
            modifier = Modifier
                .weight(5f)
                .fillMaxHeight(),
        )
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
internal fun FmRadioWidget(
    onLaunchPackage: (String) -> Unit,
    radius: Dp = LocalAutoLauncherStyle.current.cardRadius,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val presets = remember { listOf(106.5f, 101.2f, 103.7f, 105.7f, 88.7f) }
    var radioFreq by remember { mutableFloatStateOf(106.5f) }
    var radioPlaying by remember { mutableStateOf(false) }

    FmRadioCard(
        frequency = radioFreq,
        presets = presets,
        isPlaying = radioPlaying,
        radius = radius,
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
        modifier = modifier,
    )
}

@Composable
internal fun FmRadioCard(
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
    val style = LocalAutoLauncherStyle.current
    BoxWithConstraints(
        modifier = modifier
            .cc4Glass(radius)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        val compact = maxHeight < 190.dp
        val showScale = maxHeight >= 165.dp

        Column(
            modifier = Modifier.fillMaxSize(),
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
                            .size(if (compact) 34.dp else 40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(style.accent.copy(alpha = 0.16f))
                            .border(1.dp, style.accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Radio,
                            contentDescription = null,
                            tint = style.accent,
                            modifier = Modifier.size(if (compact) 18.dp else 22.dp),
                        )
                    }
                    Text(
                        text = "FM",
                        color = style.textPrimary,
                        fontSize = if (compact) 14.sp else 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f", frequency),
                        color = style.textPrimary,
                        fontSize = if (compact) 24.sp else 30.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.5).sp,
                        style = TnumStyle,
                        maxLines = 1,
                    )
                    Text(
                        text = "MHz",
                        color = style.textSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(bottom = if (compact) 3.dp else 5.dp),
                    )
                }
            }

            if (showScale) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .padding(horizontal = 4.dp),
                ) {
                    val ticks = 21
                    val step = size.width / (ticks - 1)
                    val centerY = size.height * 0.60f
                    for (i in 0 until ticks) {
                        val x = i * step
                        val isMajor = i % 5 == 0
                        val isCenter = i == 10
                        val h = when {
                            isCenter -> 16.dp.toPx()
                            isMajor -> 12.dp.toPx()
                            else -> 6.dp.toPx()
                        }
                        val strokeW = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx()
                        val color = when {
                            isCenter -> style.textPrimary.copy(alpha = 0.8f)
                            isMajor -> style.textSecondary.copy(alpha = 0.6f)
                            else -> style.textSecondary.copy(alpha = 0.3f)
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
                    drawPath(tri, color = style.accent)
                    drawLine(
                        color = style.accent,
                        start = Offset(cx, triH - 1f),
                        end = Offset(cx, size.height),
                        strokeWidth = 2.dp.toPx(),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                presets.forEach { preset ->
                    val active = abs(preset - frequency) < 0.05f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(if (compact) 28.dp else 32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) style.accent.copy(alpha = 0.22f) else style.subTile)
                            .border(
                                1.dp,
                                if (active) style.accent.copy(alpha = 0.60f) else style.borderSubtle,
                                RoundedCornerShape(8.dp),
                            )
                            .clickable { onSelectPreset(preset) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.1f", preset),
                            color = if (active) style.accent else style.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            style = TnumStyle,
                            maxLines = 1,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 34.dp else 38.dp)
                        .clip(CircleShape)
                        .background(style.pillBg)
                        .clickable(onClick = onPrev),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Предыдущая", tint = style.textPrimary, modifier = Modifier.size(22.dp))
                }
                Box(
                    modifier = Modifier
                        .size(if (compact) 38.dp else 44.dp)
                        .clip(CircleShape)
                        .background(style.playButtonBg)
                        .clickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Пауза" else "Играть",
                        tint = style.playButtonTint,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(if (compact) 34.dp else 38.dp)
                        .clip(CircleShape)
                        .background(style.pillBg)
                        .clickable(onClick = onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Следующая", tint = style.textPrimary, modifier = Modifier.size(22.dp))
                }
                Row(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(style.pillBg)
                        .border(1.dp, style.borderSubtle, RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenDsp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = "DSP", tint = style.textPrimary, modifier = Modifier.size(14.dp))
                    Text("DSP", color = style.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
