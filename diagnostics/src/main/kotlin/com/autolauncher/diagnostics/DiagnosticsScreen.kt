package com.autolauncher.diagnostics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autolauncher.core.log.AppLog
import com.autolauncher.core.theme.LocalAutoLauncherStyle
import com.autolauncher.media.MediaListenerService
import kotlinx.coroutines.launch

@Composable
fun DiagnosticsPanel(
    edition: String,
    gistToken: String,
) {
    val context = LocalContext.current
    val style = LocalAutoLauncherStyle.current
    val scope = rememberCoroutineScope()
    val uploader = remember { GistLogUploader() }

    var previewText by remember {
        mutableStateOf(
            AppLog.exportText().ifBlank { "Нажмите «Собрать и сохранить», чтобы получить полный отчёт (логи, root, Vector, экраны)." },
        )
    }
    var statusText by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Диагностика магнитолы",
            color = style.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                enabled = !busy,
                onClick = {
                    busy = true
                    statusText = "Сбор полных данных..."
                    scope.launch {
                        val snap = DiagnosticsCollector.collect(context, MediaListenerService::class.java.name)
                        val saved = DiagnosticsCollector.saveReportToFile(context, snap)
                        previewText = snap.toCombinedText().take(8000)
                        statusText = saved.fold(
                            onSuccess = { "Отчёт сохранён: ${it.absolutePath}" },
                            onFailure = { "Собрано, но не удалось сохранить: ${it.message}" },
                        )
                        busy = false
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("Собрать и сохранить", color = style.textPrimary)
            }

            if (gistToken.isNotBlank()) {
                Button(
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = style.accent, contentColor = style.onAccent),
                    onClick = {
                        busy = true
                        statusText = "Загрузка в GitHub Gist..."
                        scope.launch {
                            val snap = DiagnosticsCollector.collect(context, MediaListenerService::class.java.name)
                            val res = uploader.upload(gistToken, snap, edition)
                            statusText = res.fold(
                                onSuccess = { "Gist создан: $it" },
                                onFailure = { "Ошибка: ${it.message}" },
                            )
                            busy = false
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Отправить в Gist")
                }
            }
        }

        if (statusText != null) {
            Text(
                text = statusText!!,
                color = style.accent,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(style.elevated)
                    .padding(10.dp),
            )
        }

        Text(
            text = previewText,
            color = style.textSecondary,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 240.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(style.background)
                .border(1.dp, style.border, RoundedCornerShape(10.dp))
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
                .padding(10.dp),
        )
    }
}
