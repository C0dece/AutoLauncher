package com.autolauncher.media

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.core.theme.autoLauncherGlass
import com.autolauncher.core.util.AppDiscovery
import com.autolauncher.core.util.DiscoveredApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun MediaWidgetCard(
    media: MediaState,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeek: ((Long) -> Unit)? = null,
    onSelectSession: ((String) -> Unit)? = null,
    pinnedPackages: List<String> = emptyList(),
    onConfigureApps: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current

    // Выбранные пользователем приложения или динамический автопоиск
    var discoveredPlayers by remember { mutableStateOf<List<DiscoveredApp>>(emptyList()) }
    val activePkgsKey = media.activeSessions.joinToString(",") { it.packageName }
    val pinnedKey = remember(pinnedPackages) { pinnedPackages.joinToString(",") }
    LaunchedEffect(activePkgsKey, pinnedKey) {
        discoveredPlayers = withContext(Dispatchers.IO) {
            if (pinnedPackages.isNotEmpty()) {
                val combined = (media.activeSessions.map { it.packageName } + pinnedPackages).distinct()
                AppDiscovery.resolvePackages(context, combined, loadIcons = true)
            } else {
                AppDiscovery.discoverMediaApps(
                    context = context,
                    extraActivePackages = media.activeSessions.map { it.packageName },
                    loadIcons = true,
                )
            }
        }
    }

    // Живое обновление прогресса каждую секунду, пока трек играет
    var livePosMs by remember(media.title, media.positionMs, media.isPlaying) {
        mutableLongStateOf(media.currentEstimatedPositionMs())
    }
    LaunchedEffect(media.isPlaying, media.title, media.positionMs, media.durationMs) {
        livePosMs = media.currentEstimatedPositionMs()
        while (media.isPlaying) {
            delay(500L)
            livePosMs = media.currentEstimatedPositionMs()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .autoLauncherGlass(style, radius = style.cardRadius),
    ) {
        val isVertical = maxHeight > maxWidth * 0.85f
        val hasDuration = media.durationMs > 0L
        val sliderVal = if (hasDuration) (livePosMs.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 1f) else 0f

        val activePlayerPkg = media.sourcePackage.ifBlank { MediaControllerHub.getLastPlayerPackage() }
        val launchSource: () -> Unit = {
            val targetPkg = activePlayerPkg.ifBlank { discoveredPlayers.firstOrNull()?.packageName.orEmpty() }
            if (targetPkg.isNotBlank()) {
                MediaControllerHub.rememberPlayer(targetPkg)
                context.packageManager.getLaunchIntentForPackage(targetPkg)?.let {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(it)
                }
            }
        }

        val sourceChipsRow: @Composable (Modifier) -> Unit = { rowMod ->
            val activePkgs = media.activeSessions.map { it.packageName }.toSet()
            Column(modifier = rowMod.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(0x14FFFFFF)),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(Color(0x0DFFFFFF))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        discoveredPlayers.forEach { app ->
                            val isActive = app.packageName == activePlayerPkg ||
                                (activePlayerPkg.isBlank() && app.packageName in activePkgs)
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) style.accent.copy(alpha = 0.24f) else Color(0x12FFFFFF))
                                    .border(
                                        width = 1.dp,
                                        color = if (isActive) style.accent.copy(alpha = 0.65f) else Color(0x16FFFFFF),
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        MediaControllerHub.rememberPlayer(app.packageName)
                                        if (app.packageName in activePkgs) {
                                            onSelectSession?.invoke(app.packageName)
                                        } else {
                                            context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { intent ->
                                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                context.startActivity(intent)
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                val appIcon = app.icon
                                if (appIcon != null) {
                                    Image(
                                        bitmap = appIcon.asImageBitmap(),
                                        contentDescription = app.label,
                                        modifier = Modifier.size(22.dp).clip(CircleShape),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Album,
                                        contentDescription = app.label,
                                        tint = if (isActive) style.accent else style.textSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                    if (activePlayerPkg.isNotBlank() || discoveredPlayers.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0x18FFFFFF))
                                .clickable(onClick = launchSource),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = "На весь экран",
                                tint = Color(0xFFE2E8F0),
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }
        }

        if (isVertical) {
            val isCompactSquare = maxHeight < 420.dp
            // Адаптивный вертикальный макет: обложка гибко сжимается, кнопки и выбор источника никогда не уезжают за край
            Column(
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                // Обложка занимает свободное место без переполнения
                Box(
                    modifier = Modifier
                        .weight(1f, fill = true)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f, matchHeightConstraintsFirst = true)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        style.accent.copy(alpha = 0.42f),
                                        Color(0xFF1E293B),
                                        style.elevated,
                                    )
                                )
                            )
                            .border(1.dp, style.border, RoundedCornerShape(18.dp))
                            .clickable(onClick = launchSource),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (media.artwork != null) {
                            Image(
                                bitmap = media.artwork.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Album,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(if (isCompactSquare) 44.dp else 58.dp),
                            )
                        }
                    }
                }

                // Трек и артист по центру
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = media.title,
                        color = style.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = media.artist,
                        color = style.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }

                // Полоса прогресса
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp)
                            .pointerInput(hasDuration, media.durationMs) {
                                if (!hasDuration || onSeek == null) return@pointerInput
                                detectTapGestures { offset ->
                                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    livePosMs = (frac * media.durationMs).toLong()
                                    onSeek(livePosMs)
                                }
                            }
                            .pointerInput(hasDuration, media.durationMs) {
                                if (!hasDuration || onSeek == null) return@pointerInput
                                detectHorizontalDragGestures(
                                    onDragEnd = { onSeek(livePosMs) },
                                ) { change, _ ->
                                    change.consume()
                                    val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    livePosMs = (frac * media.durationMs).toLong()
                                }
                            },
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        val thumbSize = 12.dp
                        val travel = (maxWidth - thumbSize).coerceAtLeast(0.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.22f)),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(sliderVal.coerceAtLeast(0.01f))
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(style.accent),
                        )
                        Box(
                            modifier = Modifier
                                .padding(start = travel * sliderVal)
                                .size(thumbSize)
                                .clip(CircleShape)
                                .background(Color.White),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(if (hasDuration) formatMs(livePosMs) else "0:00", color = style.textSecondary, fontSize = 10.5.sp)
                        Text(if (hasDuration) formatMs(media.durationMs) else media.sourceLabel, color = style.textSecondary, fontSize = 10.5.sp, maxLines = 1)
                    }
                }

                // Крупные кнопки управления
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onPrev, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Предыдущий", tint = style.textPrimary, modifier = Modifier.size(26.dp))
                    }
                    IconButton(
                        onClick = onPlayPause,
                        modifier = Modifier.size(56.dp).clip(CircleShape).background(style.playButtonBg),
                    ) {
                        Icon(
                            imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (media.isPlaying) "Пауза" else "Воспроизвести",
                            tint = style.playButtonTint,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Следующий", tint = style.textPrimary, modifier = Modifier.size(26.dp))
                    }
                }

                }
                sourceChipsRow(Modifier.fillMaxWidth())
            }
        } else {
            // Горизонтальный макет (равномерное заполнение всей высоты без пустоты сверху)
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(colors = listOf(style.accent.copy(alpha = 0.35f), style.elevated)))
                            .border(1.dp, style.border, RoundedCornerShape(16.dp))
                            .clickable(onClick = launchSource),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (media.artwork != null) {
                            Image(
                                bitmap = media.artwork.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(Icons.Rounded.Album, contentDescription = null, tint = style.accent, modifier = Modifier.size(36.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(media.sourceLabel, color = style.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(media.title, color = style.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(media.artist, color = style.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Slider(
                    value = sliderVal,
                    onValueChange = { frac -> if (hasDuration) livePosMs = (frac * media.durationMs).toLong() },
                    onValueChangeFinished = { if (hasDuration) onSeek?.invoke(livePosMs) },
                    enabled = hasDuration && onSeek != null,
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = style.border),
                    modifier = Modifier.fillMaxWidth().height(24.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    sourceChipsRow(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onPrev, modifier = Modifier.size(40.dp).clip(CircleShape).background(style.elevated)) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Предыдущий", tint = style.textPrimary)
                        }
                        IconButton(onClick = onPlayPause, modifier = Modifier.size(46.dp).clip(CircleShape).background(Color(0xFFF3F5F8))) {
                            Icon(
                                imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (media.isPlaying) "Пауза" else "Воспроизвести",
                                tint = Color(0xFF0B0E14),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        IconButton(onClick = onNext, modifier = Modifier.size(40.dp).clip(CircleShape).background(style.elevated)) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Следующий", tint = style.textPrimary)
                        }
                    }
                }
                sourceChipsRow(Modifier.fillMaxWidth())
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", min, sec)
}
