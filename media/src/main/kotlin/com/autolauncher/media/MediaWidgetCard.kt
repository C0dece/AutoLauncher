package com.autolauncher.media

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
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
    defaultMediaPackage: String = "",
    pinnedPackages: List<String> = emptyList(),
    onConfigureApps: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current

    // В плеере показываются именно АКТИВНЫЕ сессии (реально запущенные плееры)
    var activeApps by remember { mutableStateOf<List<DiscoveredApp>>(emptyList()) }
    val activePkgsKey = media.activeSessions.joinToString(",") { it.packageName }
    LaunchedEffect(activePkgsKey, defaultMediaPackage) {
        activeApps = withContext(Dispatchers.IO) {
            val activePkgs = media.activeSessions.map { it.packageName }.distinct()
            if (activePkgs.isNotEmpty()) {
                AppDiscovery.resolvePackages(context, activePkgs, loadIcons = true)
            } else {
                emptyList()
            }
        }
    }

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
        val isCompactH = maxHeight < 170.dp
        val isVertical = maxHeight > maxWidth * 0.92f && maxHeight >= 220.dp
        val hasDuration = media.durationMs > 0L
        val sliderVal = if (hasDuration) (livePosMs.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 1f) else 0f

        val activePlayerPkg = media.sourcePackage
            .ifBlank { defaultMediaPackage }
            .ifBlank { MediaControllerHub.getLastPlayerPackage() }

        val launchSource: () -> Unit = {
            val targetPkg = activePlayerPkg
                .ifBlank { activeApps.firstOrNull()?.packageName.orEmpty() }
                .ifBlank { pinnedPackages.firstOrNull().orEmpty() }
            if (targetPkg.isNotBlank()) {
                MediaControllerHub.rememberPlayer(targetPkg)
                context.packageManager.getLaunchIntentForPackage(targetPkg)?.let {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(it) }
                }
            } else {
                onConfigureApps?.invoke()
            }
        }

        val progressBar: @Composable (Modifier) -> Unit = { pMod ->
            BoxWithConstraints(
                modifier = pMod
                    .fillMaxWidth()
                    .height(18.dp)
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
                val thumbSize = 11.dp
                val travel = (maxWidth - thumbSize).coerceAtLeast(0.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(style.textPrimary.copy(alpha = 0.20f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(sliderVal.coerceAtLeast(if (hasDuration) 0.01f else 0f))
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(style.accent),
                )
                if (hasDuration) {
                    Box(
                        modifier = Modifier
                            .padding(start = travel * sliderVal)
                            .size(thumbSize)
                            .clip(CircleShape)
                            .background(style.textPrimary),
                    )
                }
            }
        }

        val activeBar: @Composable () -> Unit = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .background(style.subTile)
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
                    if (activeApps.isEmpty()) {
                        val fallbackLabel = if (defaultMediaPackage.isNotBlank()) {
                            AppDiscovery.getAppLabel(context, defaultMediaPackage)
                        } else {
                            "Нет активных"
                        }
                        Text(
                            text = fallbackLabel,
                            color = style.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = launchSource)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    } else {
                        activeApps.forEach { app ->
                            val isActive = app.packageName == media.sourcePackage
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) style.accent.copy(alpha = 0.24f) else style.pillBg)
                                    .border(
                                        width = 1.dp,
                                        color = if (isActive) style.accent else style.borderSubtle,
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        MediaControllerHub.rememberPlayer(app.packageName)
                                        onSelectSession?.invoke(app.packageName)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                val appIcon = app.icon
                                if (appIcon != null) {
                                    Image(
                                        bitmap = appIcon.asImageBitmap(),
                                        contentDescription = app.label,
                                        modifier = Modifier.size(19.dp).clip(CircleShape),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Album,
                                        contentDescription = app.label,
                                        tint = if (isActive) style.accent else style.textSecondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onConfigureApps != null) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(style.pillBg)
                                .border(1.dp, style.borderSubtle, CircleShape)
                                .clickable(onClick = onConfigureApps),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Плеер по умолчанию",
                                tint = style.textSecondary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                    if (activePlayerPkg.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(style.pillBg)
                                .border(1.dp, style.borderSubtle, CircleShape)
                                .clickable(onClick = launchSource),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = "Открыть плеер",
                                tint = style.textPrimary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
        }

        if (isVertical) {
            Column(modifier = Modifier.fillMaxSize()) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    val coverSize = minOf(maxWidth, maxHeight * 0.56f).coerceAtLeast(88.dp)
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(coverSize)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(style.accent.copy(alpha = 0.28f), style.elevated),
                                    ),
                                )
                                .border(1.dp, style.accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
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
                                    tint = style.accent,
                                    modifier = Modifier.size((coverSize * 0.34f).coerceIn(32.dp, 64.dp)),
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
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
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            progressBar(Modifier)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(if (hasDuration) formatMs(livePosMs) else "0:00", color = style.textSecondary, fontSize = 10.sp)
                                Text(if (hasDuration) formatMs(media.durationMs) else media.sourceLabel, color = style.textSecondary, fontSize = 10.sp, maxLines = 1)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = onPrev, modifier = Modifier.size(42.dp)) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Предыдущий", tint = style.textPrimary, modifier = Modifier.size(28.dp))
                            }
                            IconButton(
                                onClick = onPlayPause,
                                modifier = Modifier.size(56.dp).clip(CircleShape).background(style.accent),
                            ) {
                                Icon(
                                    imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (media.isPlaying) "Пауза" else "Воспроизвести",
                                    tint = style.onAccent,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            IconButton(onClick = onNext, modifier = Modifier.size(42.dp)) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Следующий", tint = style.textPrimary, modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(style.borderSubtle))
                activeBar()
            }
        } else {
            // Горизонтальный / квадратный макет без пустоты сверху — контент занимает всю высоту
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = if (isCompactH) 8.dp else 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(1f, matchHeightConstraintsFirst = true)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(colors = listOf(style.accent.copy(alpha = 0.35f), style.elevated)))
                            .border(1.dp, style.borderSubtle, RoundedCornerShape(14.dp))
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
                                tint = style.accent,
                                modifier = Modifier.size(if (isCompactH) 28.dp else 38.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = media.title,
                                color = style.textPrimary,
                                fontSize = if (isCompactH) 14.sp else 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = media.artist,
                                color = style.textSecondary,
                                fontSize = if (isCompactH) 11.sp else 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (!isCompactH) {
                            Column {
                                progressBar(Modifier)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(if (hasDuration) formatMs(livePosMs) else "0:00", color = style.textSecondary, fontSize = 10.sp)
                                    Text(if (hasDuration) formatMs(media.durationMs) else media.sourceLabel, color = style.textSecondary, fontSize = 10.sp, maxLines = 1)
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onPrev,
                                modifier = Modifier.size(if (isCompactH) 34.dp else 40.dp).clip(CircleShape).background(style.pillBg),
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Предыдущий", tint = style.textPrimary, modifier = Modifier.size(22.dp))
                            }
                            IconButton(
                                onClick = onPlayPause,
                                modifier = Modifier.size(if (isCompactH) 38.dp else 46.dp).clip(CircleShape).background(style.accent),
                            ) {
                                Icon(
                                    imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (media.isPlaying) "Пауза" else "Воспроизвести",
                                    tint = style.onAccent,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            IconButton(
                                onClick = onNext,
                                modifier = Modifier.size(if (isCompactH) 34.dp else 40.dp).clip(CircleShape).background(style.pillBg),
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Следующий", tint = style.textPrimary, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }
                if (!isCompactH) {
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(style.borderSubtle))
                    activeBar()
                }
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
