package com.autolauncher.voice

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.ContactsContract
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.autolauncher.core.log.AppLog
import com.autolauncher.media.MediaControllerHub
import com.autolauncher.shade.ShadeController
import com.autolauncher.ui.DockAction
import com.autolauncher.ui.DockController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

object VoiceState {
    private val _status = MutableStateFlow("Выключено")
    val status: StateFlow<String> = _status.asStateFlow()

    private val _lastText = MutableStateFlow("")
    val lastText: StateFlow<String> = _lastText.asStateFlow()

    private val _downloading = MutableStateFlow(false)
    val downloading: StateFlow<Boolean> = _downloading.asStateFlow()

    fun setStatus(text: String) {
        _status.value = text
    }

    fun setLastText(text: String) {
        _lastText.value = text
    }

    fun setDownloading(active: Boolean) {
        _downloading.value = active
    }
}

/**
 * Офлайн-сервис голосового управления на базе Vosk:
 * - В режиме ожидания слушает только короткую wake-phrase (грамматика Vosk).
 * - После срабатывания (или команды от кнопки руля) включает полное распознавание на 6 секунд,
 *   разбирает команду через [VoiceCommandParser] и запускает навигатор / медиа / громкость.
 */
class VoiceAssistantService : Service(), RecognitionListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var model: Model? = null
    private var speechService: SpeechService? = null
    private var wakeMode = true
    private var wakePhrase = DEFAULT_WAKE_PHRASE
    private var lastNonZeroVolume = 6
    private var toneGenerator: ToneGenerator? = null
    private var telephonyManager: TelephonyManager? = null
    private var callActive = false
    private var wasListeningBeforeCall = false

    @Suppress("DEPRECATION")
    private val phoneStateListener = object : PhoneStateListener() {
        override fun onCallStateChanged(state: Int, phoneNumber: String?) {
            when (state) {
                TelephonyManager.CALL_STATE_RINGING,
                TelephonyManager.CALL_STATE_OFFHOOK -> {
                    if (!callActive) {
                        callActive = true
                        wasListeningBeforeCall = speechService != null
                        if (wasListeningBeforeCall) {
                            AppLog.i(TAG, "Call active -> pausing Vosk microphone")
                            stopListening()
                            VoiceState.setStatus("Пауза (звонок)")
                        }
                    }
                }
                TelephonyManager.CALL_STATE_IDLE -> {
                    if (callActive) {
                        callActive = false
                        if (wasListeningBeforeCall) {
                            wasListeningBeforeCall = false
                            model?.let {
                                AppLog.i(TAG, "Call ended -> resuming Vosk wake-word")
                                startListening(it, listenForCommand = false)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundCompat()
        toneGenerator = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 65) }.getOrNull()
        telephonyManager = getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        @Suppress("DEPRECATION")
        runCatching { telephonyManager?.listen(phoneStateListener, PhoneStateListener.LISTEN_CALL_STATE) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.getStringExtra(EXTRA_WAKE_PHRASE)?.takeIf { it.isNotBlank() }?.let {
            wakePhrase = it.lowercase().trim()
        }
        val listenNow = intent?.action == ACTION_LISTEN_NOW
        if (!hasAudioPermission(this)) {
            VoiceState.setStatus("Нет разрешения RECORD_AUDIO")
            stopSelf()
            return START_NOT_STICKY
        }
        if (!isModelReady(this)) {
            VoiceState.setStatus("Модель Vosk не скачана")
            stopSelf()
            return START_NOT_STICKY
        }

        scope.launch {
            val loaded = ensureModelLoaded()
            if (loaded == null) {
                VoiceState.setStatus("Ошибка загрузки модели Vosk")
                stopSelf()
                return@launch
            }
            withContext(Dispatchers.Main) {
                startListening(loaded, listenForCommand = listenNow)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        @Suppress("DEPRECATION")
        runCatching { telephonyManager?.listen(phoneStateListener, PhoneStateListener.LISTEN_NONE) }
        stopListening()
        model?.close()
        model = null
        toneGenerator?.release()
        toneGenerator = null
        scope.cancel()
        VoiceState.setStatus("Выключено")
        super.onDestroy()
    }

    private fun ensureModelLoaded(): Model? {
        model?.let { return it }
        val dir = modelDir(this)
        return runCatching {
            Model(dir.absolutePath).also {
                model = it
                AppLog.i(TAG, "Vosk model loaded from ${dir.absolutePath}")
            }
        }.onFailure {
            AppLog.e(TAG, "Failed to load Vosk model", it)
        }.getOrNull()
    }

    private fun startListening(loadedModel: Model, listenForCommand: Boolean) {
        stopListening()
        wakeMode = !listenForCommand
        val recognizer = runCatching {
            if (wakeMode) {
                val base = wakePhrase.trim().ifEmpty { DEFAULT_WAKE_PHRASE }
                val grammar = "[\"$base\", \"авто лаунчер\", \"лаунчер\", \"[unk]\"]"
                Recognizer(loadedModel, SAMPLE_RATE, grammar)
            } else {
                Recognizer(loadedModel, SAMPLE_RATE)
            }
        }.onFailure {
            AppLog.e(TAG, "Recognizer creation failed", it)
            VoiceState.setStatus("Ошибка распознавателя")
        }.getOrNull() ?: return

        runCatching {
            val service = SpeechService(recognizer, SAMPLE_RATE)
            speechService = service
            if (wakeMode) {
                VoiceState.setStatus("Жду фразу «$wakePhrase»")
                service.startListening(this)
            } else {
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
                VoiceState.setStatus("Слушаю команду...")
                service.startListening(this, COMMAND_TIMEOUT_MS)
            }
        }.onFailure {
            AppLog.e(TAG, "SpeechService start failed", it)
            VoiceState.setStatus("Микрофон занят")
        }
    }

    private fun stopListening() {
        runCatching {
            speechService?.stop()
            speechService?.shutdown()
        }
        speechService = null
    }

    override fun onPartialResult(hypothesis: String?) {
        if (hypothesis.isNullOrBlank()) return
        val text = extractText(hypothesis, "partial")
        if (text.isBlank()) return
        if (wakeMode && matchesWakePhrase(text)) {
            AppLog.i(TAG, "Wake phrase matched (partial): $text")
            model?.let { startListening(it, listenForCommand = true) }
        } else if (!wakeMode) {
            VoiceState.setLastText(text)
        }
    }

    override fun onResult(hypothesis: String?) {
        if (hypothesis.isNullOrBlank()) return
        val text = extractText(hypothesis, "text")
        if (text.isBlank()) return
        if (wakeMode) {
            if (matchesWakePhrase(text)) {
                AppLog.i(TAG, "Wake phrase matched: $text")
                model?.let { startListening(it, listenForCommand = true) }
            }
        } else {
            AppLog.i(TAG, "Voice command: $text")
            VoiceState.setLastText(text)
            executeCommand(VoiceCommandParser.parse(text))
            model?.let { startListening(it, listenForCommand = false) }
        }
    }

    override fun onFinalResult(hypothesis: String?) {
        if (!wakeMode && !hypothesis.isNullOrBlank()) {
            val text = extractText(hypothesis, "text")
            if (text.isNotBlank()) {
                VoiceState.setLastText(text)
                executeCommand(VoiceCommandParser.parse(text))
            }
        }
        model?.let { startListening(it, listenForCommand = false) }
    }

    override fun onError(exception: Exception?) {
        AppLog.w(TAG, "Vosk error: ${exception?.message}")
        VoiceState.setStatus("Ошибка: ${exception?.message ?: "микрофон"}")
    }

    override fun onTimeout() {
        if (!wakeMode) {
            model?.let { startListening(it, listenForCommand = false) }
        }
    }

    private fun matchesWakePhrase(text: String): Boolean {
        val norm = text.lowercase()
        val phrase = wakePhrase.lowercase()
        return norm.contains(phrase) || norm.contains("авто лаунчер") || norm.contains("лаунчер")
    }

    private fun extractText(jsonStr: String, key: String): String =
        runCatching { JSONObject(jsonStr).optString(key, "").trim() }.getOrDefault("")

    private fun executeCommand(cmd: VoiceCommand) {
        when (cmd) {
            is VoiceCommand.Navigate -> {
                VoiceState.setStatus("Маршрут: ${cmd.query} (${cmd.navApp.label})")
                launchNavigation(cmd.navApp, cmd.query)
            }
            is VoiceCommand.Call -> {
                VoiceState.setStatus("Вызов: ${cmd.target}")
                launchCall(cmd.target)
            }
            VoiceCommand.MediaPlayPause -> {
                VoiceState.setStatus("Музыка: пауза / воспроизведение")
                MediaControllerHub.playPause()
            }
            VoiceCommand.MediaNext -> {
                VoiceState.setStatus("Следующий трек")
                MediaControllerHub.next()
            }
            VoiceCommand.MediaPrev -> {
                VoiceState.setStatus("Предыдущий трек")
                MediaControllerHub.previous()
            }
            VoiceCommand.VolumeUp -> adjustVolume(2)
            VoiceCommand.VolumeDown -> adjustVolume(-2)
            VoiceCommand.MuteToggle -> toggleMute()
            VoiceCommand.GoHome -> {
                VoiceState.setStatus("Домой")
                DockController.emit(DockAction.HOME)
                packageManager.getLaunchIntentForPackage(packageName)?.let {
                    startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                }
            }
            is VoiceCommand.Unknown -> {
                VoiceState.setStatus("Не понял: «${cmd.rawText}»")
            }
        }
    }

    private fun launchNavigation(navApp: NavApp, query: String) {
        val encoded = Uri.encode(query)
        val primaryIntent = when (navApp) {
            NavApp.YANDEX -> Intent(Intent.ACTION_VIEW, Uri.parse("yandexnavi://map_search?text=$encoded"))
            NavApp.TWO_GIS -> Intent(Intent.ACTION_VIEW, Uri.parse("dgis://2gis.ru/search/$encoded"))
            NavApp.GOOGLE -> Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$encoded"))
            NavApp.DEFAULT -> Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded"))
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        val ok = runCatching {
            startActivity(primaryIntent)
            true
        }.getOrDefault(false)

        if (!ok) {
            // Универсальный fallback через geo:
            runCatching {
                startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    private fun launchCall(target: String) {
        val digits = target.filter { it.isDigit() || it == '+' }
        val resolvedNumber = when {
            digits.length >= 3 -> digits
            else -> lookupPhoneNumberByName(target)
        }
        val intent = if (!resolvedNumber.isNullOrBlank()) {
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$resolvedNumber")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            // Если номер не найден — открываем штатную BT-звонилку Teyes (com.syu.bt)
            val btIntent = packageManager.getLaunchIntentForPackage(com.autolauncher.core.util.TeyesSystemApps.BLUETOOTH.packageName)
            (btIntent ?: Intent(Intent.ACTION_DIAL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    private fun lookupPhoneNumberByName(nameQuery: String): String? {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val needle = nameQuery.lowercase().trim()
        return runCatching {
            contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                ),
                null,
                null,
                null,
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val display = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().lowercase() else ""
                    if (display.contains(needle) && numIdx >= 0) {
                        return@use cursor.getString(numIdx)?.trim()
                    }
                }
                null
            }
        }.getOrNull()
    }

    private fun adjustVolume(delta: Int) {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val next = (cur + delta).coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
        ShadeController.setVolumeLevel(next)
        VoiceState.setStatus("Громкость: $next/$max")
    }

    private fun toggleMute() {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val target = if (cur > 0) {
            lastNonZeroVolume = cur
            0
        } else {
            lastNonZeroVolume.coerceAtLeast(1)
        }
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        ShadeController.setVolumeLevel(target)
        VoiceState.setStatus(if (target == 0) "Без звука" else "Звук включён")
    }

    private fun startForegroundCompat() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "AutoLauncher Voice", NotificationManager.IMPORTANCE_LOW),
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("AutoLauncher")
            .setContentText("Голосовое управление активно")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
        startForeground(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val TAG = "VoiceAssistant"
        private const val CHANNEL_ID = "autolauncher_voice"
        private const val NOTIFICATION_ID = 4301
        private const val SAMPLE_RATE = 16000.0f
        private const val COMMAND_TIMEOUT_MS = 6000
        const val DEFAULT_WAKE_PHRASE = "автолаунчер"
        const val ACTION_LISTEN_NOW = "com.autolauncher.action.VOICE_LISTEN_NOW"
        const val EXTRA_WAKE_PHRASE = "wake_phrase"
        private const val MODEL_URL = "https://alphacephei.com/vosk/models/vosk-model-small-ru-0.22.zip"

        fun modelDir(context: Context): File = File(context.filesDir, "vosk-model-ru")

        fun isModelReady(context: Context): Boolean {
            val dir = modelDir(context)
            return dir.exists() && File(dir, "am/final.mdl").exists()
        }

        fun hasAudioPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

        fun start(context: Context, wakePhrase: String = DEFAULT_WAKE_PHRASE, listenNow: Boolean = false) {
            val intent = Intent(context, VoiceAssistantService::class.java).apply {
                if (listenNow) action = ACTION_LISTEN_NOW
                putExtra(EXTRA_WAKE_PHRASE, wakePhrase)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, VoiceAssistantService::class.java))
        }

        suspend fun downloadRussianModel(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
            if (VoiceState.downloading.value) return@withContext Result.failure(IllegalStateException("Уже скачивается"))
            VoiceState.setDownloading(true)
            VoiceState.setStatus("Скачивание модели (~45 МБ)...")
            val zipFile = File(context.cacheDir, "vosk-model-small-ru-0.22.zip")
            val targetDir = modelDir(context)
            runCatching {
                val conn = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 60_000
                }
                if (conn.responseCode !in 200..299) {
                    error("HTTP ${conn.responseCode}")
                }
                conn.inputStream.use { input ->
                    zipFile.outputStream().use { out -> input.copyTo(out) }
                }
                VoiceState.setStatus("Распаковка модели...")
                if (targetDir.exists()) targetDir.deleteRecursively()
                targetDir.mkdirs()
                ZipInputStream(zipFile.inputStream()).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val rel = entry.name.substringAfter("/", "")
                        if (rel.isNotEmpty()) {
                            val outFile = File(targetDir, rel)
                            if (entry.isDirectory) {
                                outFile.mkdirs()
                            } else {
                                outFile.parentFile?.mkdirs()
                                outFile.outputStream().use { out -> zis.copyTo(out) }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
                zipFile.delete()
                if (!isModelReady(context)) {
                    error("Модель неполная после распаковки")
                }
                VoiceState.setStatus("Модель готова")
            }.onFailure {
                zipFile.delete()
                VoiceState.setStatus("Ошибка загрузки: ${it.message}")
                AppLog.e(TAG, "Model download failed", it)
            }.also {
                VoiceState.setDownloading(false)
            }
        }
    }
}
