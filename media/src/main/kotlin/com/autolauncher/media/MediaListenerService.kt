package com.autolauncher.media

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.KeyEvent
import com.autolauncher.core.log.AppLog
import com.autolauncher.core.util.AppDiscovery
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaSessionSummary(
    val packageName: String,
    val label: String,
    val isPlaying: Boolean,
)

data class MediaState(
    val title: String = "Нет активного трека",
    val artist: String = "Запустите плеер или нажмите Play",
    val sourcePackage: String = "",
    val sourceLabel: String = "Аудио",
    val isPlaying: Boolean = false,
    val artwork: Bitmap? = null,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val lastPositionUpdateElapsedMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val hasActiveSession: Boolean = false,
    val activeSessions: List<MediaSessionSummary> = emptyList(),
) {
    fun currentEstimatedPositionMs(): Long {
        if (!isPlaying || lastPositionUpdateElapsedMs <= 0L) return positionMs.coerceAtLeast(0L)
        val delta = ((SystemClock.elapsedRealtime() - lastPositionUpdateElapsedMs) * playbackSpeed).toLong()
        val est = positionMs + delta.coerceAtLeast(0L)
        return if (durationMs > 0L) est.coerceIn(0L, durationMs) else est.coerceAtLeast(0L)
    }
}

data class ShadeNotificationAction(
    val title: String,
    val intent: PendingIntent? = null,
    val onClickLocal: (() -> Unit)? = null,
)

data class ShadeNotificationItem(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val isClearable: Boolean,
    val contentIntent: PendingIntent?,
    val actions: List<ShadeNotificationAction> = emptyList(),
)

object NotificationHub {
    private val _systemNotifications = MutableStateFlow<List<ShadeNotificationItem>>(emptyList())
    private val _demoNotifications = MutableStateFlow<List<ShadeNotificationItem>>(emptyList())
    private val _notifications = MutableStateFlow<List<ShadeNotificationItem>>(emptyList())
    val notifications: StateFlow<List<ShadeNotificationItem>> = _notifications.asStateFlow()

    // Ключи уведомлений (в т.ч. системных isClearable=false), которые пользователь смахнул вручную
    private val dismissedKeys = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    @Volatile
    private var listenerRef: MediaListenerService? = null

    internal fun attach(service: MediaListenerService?) {
        listenerRef = service
    }

    internal fun update(items: List<ShadeNotificationItem>) {
        // Если уведомление полностью исчезло из системы, убираем его ключ из dismissedKeys,
        // чтобы при повторном появлении оно снова отобразилось.
        val activeKeys = items.map { it.key }.toSet()
        synchronized(dismissedKeys) {
            dismissedKeys.retainAll(activeKeys)
        }
        _systemNotifications.value = items.filterNot { it.key in dismissedKeys }
        publish()
    }

    private fun publish() {
        _notifications.value = _demoNotifications.value + _systemNotifications.value
    }

    fun dismiss(key: String) {
        if (key.startsWith("demo:")) {
            _demoNotifications.value = _demoNotifications.value.filterNot { it.key == key }
            publish()
            return
        }
        dismissedKeys.add(key)
        _systemNotifications.value = _systemNotifications.value.filterNot { it.key == key }
        publish()
        runCatching { listenerRef?.cancelNotification(key) }
    }

    fun clearAll() {
        _demoNotifications.value = emptyList()
        val toDismiss = _systemNotifications.value.map { it.key }
        dismissedKeys.addAll(toDismiss)
        _systemNotifications.value = emptyList()
        publish()
        runCatching { listenerRef?.cancelAllNotifications() }
    }

    fun seedDemoNotifications() {
        val items = listOf(
            ShadeNotificationItem(
                key = "demo:nav",
                packageName = "ru.yandex.yandexnavi",
                appLabel = "Яндекс.Навигатор",
                title = "Найдена более быстрая дорога",
                text = "Через проспект Ленина быстрее на 11 минут. Перестроить маршрут?",
                isClearable = true,
                contentIntent = null,
                actions = listOf(
                    ShadeNotificationAction("Перестроить", onClickLocal = { dismiss("demo:nav") }),
                    ShadeNotificationAction("Оставить", onClickLocal = { dismiss("demo:nav") }),
                ),
            ),
            ShadeNotificationItem(
                key = "demo:msg",
                packageName = "org.telegram.messenger",
                appLabel = "Telegram",
                title = "Алексей",
                text = "Ты уже выехал? На парковке у въезда свободно.",
                isClearable = true,
                contentIntent = null,
                actions = listOf(
                    ShadeNotificationAction("Ответить", onClickLocal = { dismiss("demo:msg") }),
                    ShadeNotificationAction("Прочитано", onClickLocal = { dismiss("demo:msg") }),
                ),
            ),
            ShadeNotificationItem(
                key = "demo:sys",
                packageName = "com.autolauncher",
                appLabel = "AutoLauncher System",
                title = "Обновление баз камер",
                text = "Доступен свежий пакет данных SpeedCam (12.4 МБ).",
                isClearable = true,
                contentIntent = null,
                actions = listOf(
                    ShadeNotificationAction("Обновить", onClickLocal = { dismiss("demo:sys") }),
                    ShadeNotificationAction("Позже", onClickLocal = { dismiss("demo:sys") }),
                ),
            ),
        )
        _demoNotifications.value = items
        publish()
    }
}

object MediaControllerHub {
    private val _state = MutableStateFlow(MediaState())
    val state: StateFlow<MediaState> = _state.asStateFlow()

    private const val PREFS_NAME = "autolauncher_media_prefs"
    private const val KEY_LAST_PLAYER = "last_media_package"

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var activeController: MediaController? = null

    @Volatile
    private var allControllers: List<MediaController> = emptyList()

    @Volatile
    private var lastPlayerPackage: String = ""

    internal fun attachContext(context: Context) {
        val app = context.applicationContext
        appContext = app
        if (lastPlayerPackage.isBlank()) {
            lastPlayerPackage = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LAST_PLAYER, "")
                .orEmpty()
        }
    }

    fun getLastPlayerPackage(): String = lastPlayerPackage

    fun rememberPlayer(packageName: String) {
        if (packageName.isBlank()) return
        lastPlayerPackage = packageName
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_LAST_PLAYER, packageName)
            ?.apply()
    }

    internal fun updateControllers(selected: MediaController?, all: List<MediaController>) {
        activeController = selected
        allControllers = all
        refreshFromController(selected)
    }

    internal fun refreshFromController(controller: MediaController?) {
        val ctx = appContext
        val summaries = allControllers.map { c ->
            MediaSessionSummary(
                packageName = c.packageName,
                label = if (ctx != null) AppDiscovery.getAppLabel(ctx, c.packageName) else c.packageName.substringAfterLast('.'),
                isPlaying = c.playbackState?.state == PlaybackState.STATE_PLAYING,
            )
        }

        if (controller == null) {
            val savedPkg = lastPlayerPackage
            val savedLabel = if (savedPkg.isNotBlank() && ctx != null) AppDiscovery.getAppLabel(ctx, savedPkg) else "Аудио"
            _state.value = MediaState(
                sourcePackage = savedPkg,
                sourceLabel = savedLabel,
                activeSessions = summaries,
            )
            return
        }

        val meta = controller.metadata
        val playback = controller.playbackState
        val pkg = controller.packageName.orEmpty()
        if (pkg.isNotBlank()) {
            rememberPlayer(pkg)
        }
        val label = if (ctx != null) AppDiscovery.getAppLabel(ctx, pkg) else pkg.substringAfterLast('.')
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        val isPlaying = playback?.state == PlaybackState.STATE_PLAYING

        if (!isPlaying && title.isNullOrBlank()) {
            _state.value = MediaState(
                sourcePackage = pkg.ifBlank { lastPlayerPackage },
                sourceLabel = label,
                activeSessions = summaries,
            )
            return
        }

        _state.value = MediaState(
            title = title?.takeIf { it.isNotBlank() } ?: "Воспроизведение",
            artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: label,
            sourcePackage = pkg,
            sourceLabel = label,
            isPlaying = isPlaying,
            artwork = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART),
            durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
            positionMs = playback?.position ?: 0L,
            lastPositionUpdateElapsedMs = playback?.lastPositionUpdateTime ?: SystemClock.elapsedRealtime(),
            playbackSpeed = playback?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
            hasActiveSession = true,
            activeSessions = summaries,
        )
    }

    fun selectSession(packageName: String) {
        rememberPlayer(packageName)
        val target = allControllers.firstOrNull { it.packageName == packageName } ?: return
        activeController = target
        refreshFromController(target)
    }

    fun playPause() {
        val c = activeController
        if (c != null) {
            rememberPlayer(c.packageName)
            val isPlaying = c.playbackState?.state == PlaybackState.STATE_PLAYING
            runCatching {
                if (isPlaying) c.transportControls.pause() else c.transportControls.play()
                return
            }
        }
        val ctx = appContext
        val savedPkg = lastPlayerPackage
        if (ctx != null && savedPkg.isNotBlank()) {
            runCatching {
                ctx.packageManager.getLaunchIntentForPackage(savedPkg)?.let { intent ->
                    intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(intent)
                }
            }
        }
        sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    }

    fun next() {
        val c = activeController
        if (c != null) {
            runCatching {
                c.transportControls.skipToNext()
                return
            }
        }
        sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    fun previous() {
        val c = activeController
        if (c != null) {
            runCatching {
                c.transportControls.skipToPrevious()
                return
            }
        }
        sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    fun seekTo(positionMs: Long) {
        runCatching { activeController?.transportControls?.seekTo(positionMs.coerceAtLeast(0L)) }
    }

    private fun sendMediaKey(keyCode: Int) {
        val ctx = appContext ?: return
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
    }
}

/**
 * Универсальный захват медиа-сессий любых аудиоплееров (Auxio, Vinyl, VLC,
 * Яндекс Музыка, VK Музыка, YouTube, YT Music, BT-аудио Huawei) через MediaSessionManager.
 */
class MediaListenerService : NotificationListenerService() {

    private companion object {
        const val TAG = "MediaListener"
        val IGNORED_PACKAGES = setOf(
            "com.google.android.googlequicksearchbox",
            "com.google.android.gms",
            "com.android.systemui",
        )
    }

    private var sessionManager: MediaSessionManager? = null
    private var currentController: MediaController? = null
    private var lastCandidates: List<MediaController> = emptyList()

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            MediaControllerHub.refreshFromController(currentController)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            MediaControllerHub.refreshFromController(currentController)
        }

        override fun onSessionDestroyed() {
            pickBestSession(sessionManager?.getActiveSessions(componentName()).orEmpty())
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        pickBestSession(controllers.orEmpty())
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        MediaControllerHub.attachContext(this)
        NotificationHub.attach(this)
        refreshNotifications()
        AppLog.i(TAG, "Notification listener connected")
        sessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        runCatching {
            val component = componentName()
            sessionManager?.addOnActiveSessionsChangedListener(sessionsListener, component)
            pickBestSession(sessionManager?.getActiveSessions(component).orEmpty())
        }.onFailure { AppLog.e(TAG, "Failed to bind active media sessions", it) }
    }

    override fun onListenerDisconnected() {
        detachController()
        NotificationHub.attach(null)
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshNotifications()
    }

    private fun refreshNotifications() {
        val list = runCatching { activeNotifications }.getOrNull().orEmpty()
        val items = list
            .filter { sbn ->
                if (sbn.packageName == packageName) return@filter false
                val n = sbn.notification ?: return@filter false
                val extras = n.extras
                // Медиа-уведомления (плееры) уже отображаются в блоке плеера — не дублируем в списке
                if (n.category == Notification.CATEGORY_TRANSPORT) return@filter false
                if (extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true) return@filter false
                val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
                title.isNotBlank() || text.isNotBlank()
            }
            .sortedByDescending { it.postTime }
            .take(15)
            .mapNotNull { sbn ->
                runCatching {
                    val n = sbn.notification
                    val extras = n.extras
                    val parsedActions = n.actions
                        ?.mapNotNull { act ->
                            val label = act.title?.toString()?.trim().orEmpty()
                            val pi = act.actionIntent
                            if (label.isNotBlank() && pi != null) ShadeNotificationAction(label, pi) else null
                        }
                        ?.take(3)
                        .orEmpty()
                    ShadeNotificationItem(
                        key = sbn.key,
                        packageName = sbn.packageName,
                        appLabel = AppDiscovery.getAppLabel(this, sbn.packageName),
                        title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
                        text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
                        isClearable = sbn.isClearable,
                        contentIntent = n.contentIntent,
                        actions = parsedActions,
                    )
                }.getOrNull()
            }
        NotificationHub.update(items)
    }

    private fun pickBestSession(controllers: List<MediaController>) {
        val candidates = controllers.filter { c ->
            c.playbackState?.state == PlaybackState.STATE_PLAYING ||
                (c.packageName !in IGNORED_PACKAGES && !c.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank()) ||
                c.packageName !in IGNORED_PACKAGES
        }
        lastCandidates = candidates

        val preferred = candidates.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: candidates.firstOrNull { !it.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank() }
            ?: candidates.firstOrNull()

        if (preferred?.sessionToken == currentController?.sessionToken) {
            MediaControllerHub.updateControllers(currentController, lastCandidates)
            return
        }
        detachController()
        currentController = preferred
        preferred?.registerCallback(controllerCallback)
        MediaControllerHub.updateControllers(preferred, lastCandidates)
        if (preferred != null) {
            AppLog.i(TAG, "Active media session: ${preferred.packageName}")
        }
    }

    private fun detachController() {
        currentController?.let { runCatching { it.unregisterCallback(controllerCallback) } }
        currentController = null
        MediaControllerHub.updateControllers(null, lastCandidates)
    }

    private fun componentName() = ComponentName(this, MediaListenerService::class.java)
}
