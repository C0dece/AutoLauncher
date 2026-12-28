package com.autolauncher.diagnostics

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.core.util.SystemUtils
import com.autolauncher.media.MediaListenerService

data class PermissionCheckItem(
    val title: String,
    val description: String,
    val granted: Boolean,
    val action: (() -> Unit)? = null,
)

@Composable
fun PermissionWizardPanel(
    obdSupported: Boolean,
    onRefresh: () -> Unit,
    onFinish: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    val pkg = context.packageName
    val mediaService = MediaListenerService::class.java.name

    val items = buildList {
        add(
            PermissionCheckItem(
                title = "Оверлей (SYSTEM_ALERT_WINDOW)",
                description = "Полоса вызова шторки поверх всех окон",
                granted = SystemUtils.canDrawOverlays(context),
                action = {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$pkg"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
            )
        )
        add(
            PermissionCheckItem(
                title = "Доступ к уведомлениям (MediaListener)",
                description = "Метаданные, обложки и управление BT / Яндекс / VK / YouTube",
                granted = SystemUtils.isNotificationListenerEnabled(context, mediaService),
                action = {
                    context.startActivity(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
            )
        )
        add(
            PermissionCheckItem(
                title = "Статистика использования (Usage Stats)",
                description = "Защита камеры заднего вида Teyes от перекрытия",
                granted = SystemUtils.hasUsageStatsPermission(context),
                action = {
                    context.startActivity(
                        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
            )
        )
        add(
            PermissionCheckItem(
                title = "Изменение настроек (WRITE_SETTINGS)",
                description = "Регулировка яркости экрана из шторки",
                granted = SystemUtils.canWriteSettings(context),
                action = {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$pkg"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
            )
        )
        add(
            PermissionCheckItem(
                title = "Безопасные настройки (WRITE_SECURE_SETTINGS)",
                description = "Выдаётся через ADB/Bugjaeger для immersive.status=*",
                granted = SystemUtils.hasWriteSecureSettings(context),
            )
        )
        add(
            PermissionCheckItem(
                title = "Исключение оптимизации батареи",
                description = "Стабильная работа шторки и телеметрии в фоне",
                granted = SystemUtils.isBatteryOptimizationIgnored(context),
                action = {
                    context.startActivity(
                        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
            )
        )
        if (obdSupported) {
            add(
                PermissionCheckItem(
                    title = "Чтение логов и дампы (READ_LOGS / DUMP)",
                    description = "Выдаётся через Bugjaeger для диагностики и Gist",
                    granted = SystemUtils.hasReadLogs(context) && SystemUtils.hasDumpPermission(context),
                )
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(style.elevated)
                    .border(1.dp, style.border, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = if (item.granted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = if (item.granted) Color(0xFF4ADE80) else Color(0xFFF59E0B),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.title, color = style.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(item.description, color = style.textSecondary, fontSize = 12.sp)
                }
                if (!item.granted && item.action != null) {
                    OutlinedButton(onClick = item.action) {
                        Text("Открыть", color = style.accent, fontSize = 12.sp)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = onRefresh, modifier = Modifier.weight(1f)) {
                Text("Проверить снова", color = style.textPrimary)
            }
            if (onFinish != null) {
                Button(
                    onClick = onFinish,
                    colors = ButtonDefaults.buttonColors(containerColor = style.accent),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Готово")
                }
            }
        }
    }
}
