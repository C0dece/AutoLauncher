package com.autolauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LastPage
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import com.autolauncher.core.util.DiscoveredApp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.core.util.AppDiscovery
import com.autolauncher.maphost.VirtualDisplaySlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Полноэкранный сплит-скрин в стиле Teyes CC4 Pro:
 * два живых приложения на всю высоту рабочей зоны + перетаскиваемая полоса-разделитель
 * с прилипанием (snap) к пропорциям 25/75, 50/50, 75/25.
 */
@Composable
fun SplitScreenHost(
    leftPackage: String,
    rightPackage: String,
    onPickLeftApp: () -> Unit,
    onPickRightApp: () -> Unit,
    onSelectLeftApp: (String) -> Unit = {},
    onSelectRightApp: (String) -> Unit = {},
    onExitSplit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    val density = LocalDensity.current

    var committedFraction by remember { mutableFloatStateOf(0.5f) }
    var isDragging by remember { mutableStateOf(false) }
    var rawDragFraction by remember { mutableFloatStateOf(0.5f) }
    var leftLabel by remember(leftPackage) { mutableStateOf(leftPackage) }
    var rightLabel by remember(rightPackage) { mutableStateOf(rightPackage) }

    var quickApps by remember { mutableStateOf<List<DiscoveredApp>>(emptyList()) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val found = (AppDiscovery.discoverMapApps(context, loadIcons = true) +
                AppDiscovery.discoverMediaApps(context, loadIcons = true))
                .distinctBy { it.packageName }
                .take(4)
            withContext(Dispatchers.Main) {
                quickApps = found
            }
        }
    }

    LaunchedEffect(leftPackage, rightPackage) {
        withContext(Dispatchers.IO) {
            val l = AppDiscovery.getAppLabel(context, leftPackage)
            val r = AppDiscovery.getAppLabel(context, rightPackage)
            withContext(Dispatchers.Main) {
                leftLabel = l
                rightLabel = r
            }
        }
    }

    val snapTargets = remember { floatArrayOf(0.25f, 0.5f, 0.75f) }
    fun nearestSnap(value: Float): Float =
        snapTargets.minByOrNull { abs(it - value) } ?: 0.5f

    fun magneticFraction(value: Float): Float {
        val target = nearestSnap(value)
        return if (abs(target - value) <= 0.045f) target else value
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(style.background),
    ) {
        val dividerWidth = 14.dp
        val touchHitboxWidth = 36.dp
        val dividerWidthPx = with(density) { dividerWidth.toPx() }
        val touchHitboxPx = with(density) { touchHitboxWidth.toPx() }
        val totalPx = with(density) { (maxWidth - dividerWidth).toPx() }.coerceAtLeast(1f)
        val leftWeight = committedFraction.coerceIn(0.22f, 0.78f)
        val rightWeight = 1f - leftWeight
        val previewFraction = magneticFraction(rawDragFraction).coerceIn(0.22f, 0.78f)
        val isSnapped = abs(nearestSnap(previewFraction) - previewFraction) < 0.001f

        // Реальный Row привязан только к committedFraction:
        // во время перетаскивания панели и VirtualDisplay не ресайзятся (последний кадр заморожен).
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        ) {
            // Левое приложение (1-в-1 со скриншота Stitch: живое окно + вертикальная мини-панель справа)
            Row(
                modifier = Modifier
                    .weight(leftWeight)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, style.border, RoundedCornerShape(20.dp))
                    .background(style.glassSurface),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(Color(0xFF0E1014))
                        .clipToBounds(),
                ) {
                    if (leftPackage.isNotBlank()) {
                        VirtualDisplaySlot(
                            packageName = leftPackage,
                            slotId = "split_left",
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                SplitPaneMiniSidebar(
                    activePackage = leftPackage,
                    quickApps = quickApps,
                    onPick = onPickLeftApp,
                    onSelectApp = onSelectLeftApp,
                    onClose = null,
                )
            }

            // Тонкая визуальная полоса-разделитель без пресетов
            Box(
                modifier = Modifier
                    .width(dividerWidth)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(52.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isDragging) style.accent else style.border),
                )
            }

            // Правое приложение (1-в-1 со скриншота Stitch: живое окно + вертикальная мини-панель справа)
            Row(
                modifier = Modifier
                    .weight(rightWeight)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, style.border, RoundedCornerShape(20.dp))
                    .background(style.glassSurface),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(Color(0xFF14171D))
                        .clipToBounds(),
                ) {
                    if (rightPackage.isNotBlank()) {
                        VirtualDisplaySlot(
                            packageName = rightPackage,
                            slotId = "split_right",
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                SplitPaneMiniSidebar(
                    activePackage = rightPackage,
                    quickApps = quickApps,
                    onPick = onPickRightApp,
                    onSelectApp = onSelectRightApp,
                    onClose = onExitSplit,
                )
            }
        }

        // Лёгкий оверлей-превью во время перетаскивания (0 ресайза панелей)
        if (isDragging) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f))
                    .zIndex(1f),
            )

            // Риски магнитных точек 25 / 50 / 75
            snapTargets.forEach { target ->
                val active = abs(previewFraction - target) < 0.001f
                val markerX = (totalPx * target + dividerWidthPx * 0.5f - with(density) { 1.5.dp.toPx() }).roundToInt()
                Box(
                    modifier = Modifier
                        .zIndex(2f)
                        .offset { IntOffset(markerX, 0) }
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(if (active) 56.dp else 28.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (active) style.accent else Color.White.copy(alpha = 0.45f)),
                    )
                }
            }

            // Движущаяся призрачная полоса-превью
            val lineWidthPx = with(density) { 4.dp.toPx() }
            val previewX = (totalPx * previewFraction + (dividerWidthPx - lineWidthPx) * 0.5f).roundToInt()
            Box(
                modifier = Modifier
                    .zIndex(3f)
                    .offset { IntOffset(previewX, 0) }
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(style.accent),
            )
        }

        // Расширенная невидимая зона захвата пальцем поверх тонкого разделителя
        val handleX = (totalPx * leftWeight + (dividerWidthPx - touchHitboxPx) * 0.5f).roundToInt()
        Box(
            modifier = Modifier
                .zIndex(4f)
                .offset { IntOffset(handleX, 0) }
                .width(touchHitboxWidth)
                .fillMaxHeight()
                .pointerInput(totalPx, committedFraction) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            rawDragFraction = committedFraction
                            isDragging = true
                        },
                        onDragCancel = {
                            isDragging = false
                            rawDragFraction = committedFraction
                        },
                        onDragEnd = {
                            isDragging = false
                            committedFraction = nearestSnap(rawDragFraction)
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            rawDragFraction = (rawDragFraction + dragAmount / totalPx).coerceIn(0.22f, 0.78f)
                        },
                    )
                },
        )

        // Компактный индикатор пропорций во время перетаскивания
        if (isDragging) {
            val leftPct = (previewFraction * 100f).roundToInt()
            val rightPct = 100 - leftPct
            Box(
                modifier = Modifier
                    .zIndex(5f)
                    .align(Alignment.TopCenter)
                    .padding(top = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(style.surface.copy(alpha = 0.94f))
                    .border(if (isSnapped) 1.5.dp else 1.dp, if (isSnapped) style.accent else style.border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "$leftPct / $rightPct",
                    color = if (isSnapped) style.accent else style.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun SplitPaneMiniSidebar(
    activePackage: String,
    quickApps: List<DiscoveredApp>,
    onPick: () -> Unit,
    onSelectApp: (String) -> Unit,
    onClose: (() -> Unit)?,
) {
    val style = LocalAutoLauncherStyle.current
    Row(modifier = Modifier.fillMaxHeight()) {
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(Color(0x14FFFFFF)),
        )
        Column(
            modifier = Modifier
                .width(50.dp)
                .fillMaxHeight()
                .background(Color(0x0AFFFFFF))
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.LastPage, contentDescription = "Сменить", tint = Color(0xFFCBD5E1), modifier = Modifier.size(20.dp))
                }
                if (onClose != null) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть сплит", tint = Color(0xFFCBD5E1), modifier = Modifier.size(20.dp))
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onPick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.OpenInFull, contentDescription = "Открыть", tint = Color(0xFFCBD5E1), modifier = Modifier.size(18.dp))
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Выбрать", tint = Color(0xFFCBD5E1), modifier = Modifier.size(20.dp))
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                quickApps.forEach { app ->
                    val isActive = app.packageName == activePackage
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (isActive) Color.White else Color(0xFF1E2430))
                            .border(
                                width = if (isActive) 2.dp else 1.dp,
                                color = if (isActive) Color.White.copy(alpha = 0.85f) else Color(0x28FFFFFF),
                                shape = CircleShape,
                            )
                            .clickable { onSelectApp(app.packageName) },
                        contentAlignment = Alignment.Center,
                    ) {
                        val icon = app.icon
                        if (icon != null) {
                            Image(
                                bitmap = icon.asImageBitmap(),
                                contentDescription = app.label,
                                modifier = Modifier.size(26.dp).clip(CircleShape),
                            )
                        } else {
                            Icon(Icons.Rounded.Tune, contentDescription = app.label, tint = style.accent, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
