package com.autolauncher.maphost

import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.autolauncher.core.log.AppLog
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Постоянный root-daemon `InputInjectorMain` с бинарным протоколом (0 строк, 0 split, 0 GC)
 * и приоритетом `THREAD_PRIORITY_URGENT_DISPLAY`.
 */
private class FastTouchPipe(private val apkPath: String) {
    private val lock = Any()
    private var process: Process? = null
    private var out: DataOutputStream? = null
    private var failed = false

    fun sendMotion(
        displayId: Int,
        action: Int,
        downTime: Long,
        eventTime: Long,
        count: Int,
        ids: IntArray,
        xs: FloatArray,
        ys: FloatArray,
    ): Boolean = synchronized(lock) {
        if (!ensureStarted()) return false
        return runCatching {
            val d = out ?: return false
            d.writeByte(0x4D)
            d.writeInt(displayId)
            d.writeInt(action)
            d.writeLong(downTime)
            d.writeLong(eventTime)
            d.writeInt(count)
            for (i in 0 until count) {
                d.writeInt(ids[i])
                d.writeFloat(xs[i])
                d.writeFloat(ys[i])
            }
            d.flush()
            true
        }.onFailure {
            AppLog.w("VirtualDisplayHost", "FastTouchPipe write failed: ${it.message}")
            closeLocked()
        }.getOrDefault(false)
    }

    fun warmup(): Boolean = synchronized(lock) { ensureStarted() }

    private fun ensureStarted(): Boolean {
        if (process?.isAlive == true && out != null) return true
        if (failed) return false
        return runCatching {
            val cmd = "CLASSPATH='$apkPath' app_process /system/bin com.autolauncher.maphost.InputInjectorMain"
            val proc = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
            val inp = proc.inputStream
            val b0 = inp.read()
            if (b0 == 'R'.code) {
                process = proc
                out = DataOutputStream(BufferedOutputStream(proc.outputStream, 512))
                AppLog.i("VirtualDisplayHost", "FastTouchPipe READY (binary URGENT_DISPLAY active)")
                true
            } else {
                AppLog.w("VirtualDisplayHost", "FastTouchPipe failed to start (byte=$b0)")
                proc.destroy()
                failed = true
                false
            }
        }.onFailure {
            AppLog.w("VirtualDisplayHost", "FastTouchPipe start error: ${it.message}")
            failed = true
            false
        }.getOrDefault(false)
    }

    private fun closeLocked() {
        runCatching { out?.close() }
        runCatching { process?.destroy() }
        out = null
        process = null
    }
}

/**
 * Встраивает любое Android-приложение прямо внутрь `TextureView` виджета через
 * публичный `DisplayManager.createVirtualDisplay(...)` + запуск задачи на виртуальный дисплей
 * (`am start --display <id>`) через Root (`su`) или Shizuku.
 */
object VirtualDisplayBridge {
    private const val TAG = "VirtualDisplayHost"
    private val worker = Executors.newSingleThreadScheduledExecutor()
    private val touchWorker = Executors.newSingleThreadExecutor()

    private val rootController = RootFreeformTaskController()
    private val shizukuController = ShizukuFreeformTaskController()

    private val TASK_DISPLAY_LINE = Regex("""displayId=(\d+)""")
    private val STACK_HEADER = Regex("""Stack id=(\d+).*displayId=(\d+)""")
    private val TOP_ACTIVITY = Regex("""topActivity=ComponentInfo\{([^}]+)\}""")

    @Volatile
    private var fastTouchPipe: FastTouchPipe? = null

    private val activePkgBySlot = ConcurrentHashMap<String, String>()
    private val displayIdBySlot = ConcurrentHashMap<String, Int>()
    private val launchEpochBySlot = ConcurrentHashMap<String, Long>()
    private val resolvedComponentCache = ConcurrentHashMap<String, String>()

    val isAvailable: Boolean
        get() = rootController.isPrivileged || shizukuController.isPrivileged

    fun warmupTouch(context: Context) {
        if (!rootController.isPrivileged) return
        val pipe = fastTouchPipe ?: FastTouchPipe(context.applicationInfo.sourceDir).also {
            fastTouchPipe = it
        }
        touchWorker.execute { pipe.warmup() }
    }

    fun exec(command: String): String? = when {
        rootController.isPrivileged -> rootController.runShell(command)
        shizukuController.isPrivileged -> shizukuController.runShell(command)
        else -> null
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("autolauncher_vd_components", Context.MODE_PRIVATE)

    fun resolveLaunchComponent(context: Context, packageName: String): String? {
        resolvedComponentCache[packageName]?.let { return it }
        prefs(context).getString(packageName, null)?.takeIf { it.startsWith("$packageName/") }?.let { cached ->
            resolvedComponentCache[packageName] = cached
            return cached
        }
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return null
        val comp = intent.component ?: return null
        return comp.flattenToShortString()
    }

    private fun rememberFinalComponent(context: Context, packageName: String, component: String) {
        if (!component.startsWith("$packageName/")) return
        resolvedComponentCache[packageName] = component
        prefs(context).edit().putString(packageName, component).apply()
    }

    fun launchOnDisplay(context: Context, slotId: String, packageName: String, displayId: Int) {
        warmupTouch(context)
        val component = resolveLaunchComponent(context, packageName) ?: run {
            AppLog.w(TAG, "No launch component for $packageName")
            return
        }
        val prevInThisSlot = activePkgBySlot.put(slotId, packageName)
        displayIdBySlot[slotId] = displayId
        val epoch = (launchEpochBySlot[slotId] ?: 0L) + 1L
        launchEpochBySlot[slotId] = epoch
        worker.execute {
            if (launchEpochBySlot[slotId] != epoch) return@execute
            // Закрываем только предыдущее приложение ЭТОГО слота, не трогая соседние слоты сплит-скрина!
            if (prevInThisSlot != null && prevInThisSlot != packageName && prevInThisSlot !in activePkgBySlot.filterKeys { it != slotId }.values) {
                removeStacksForPackage(prevInThisSlot)
                exec("am force-stop $prevInThisSlot")
            }
            if (packageName !in activePkgBySlot.filterKeys { it != slotId }.values) {
                // ВАЖНО: на Android 10 am force-stop не удаляет TaskRecord на displayId=0,
                // из-за чего am start --display <id> падает с "App does not support launch on secondary displays."
                removeStacksForPackage(packageName)
                exec("am force-stop $packageName")
            }
            removeStacksOnDisplay(displayId)
            val cmd = "am start --display $displayId -f 0x10008000 -n $component"
            val out = exec(cmd)
            AppLog.i(TAG, "Slot[$slotId] launched $packageName on display=$displayId ok=${out != null}")

            // Если стартовая splash-activity (цепочка из 2-3 activity, как у Organic Maps)
            // открыла основную Activity на displayId=0 — запоминаем финальную Activity и переносим на displayId!
            for (delayMs in longArrayOf(350L, 900L, 1800L)) {
                worker.schedule({
                    if (launchEpochBySlot[slotId] == epoch &&
                        activePkgBySlot[slotId] == packageName &&
                        displayIdBySlot[slotId] == displayId
                    ) {
                        rebindIfEscapedToMainDisplay(context, slotId, epoch, packageName, displayId)
                    }
                }, delayMs, TimeUnit.MILLISECONDS)
            }
        }
    }

    /**
     * Вызывается при возврате на главный экран (ON_RESUME): если приложение было развёрнуто
     * на весь экран или его стек пропал с VirtualDisplay — автоматически возвращаем его в виджет.
     */
    fun ensureLaunchedOnDisplay(context: Context, slotId: String, packageName: String, displayId: Int) {
        if (packageName.isBlank() || displayId <= 0) return
        val epoch = launchEpochBySlot[slotId] ?: 0L
        worker.execute {
            if ((launchEpochBySlot[slotId] ?: 0L) != epoch) return@execute
            if (!hasPackageOnDisplay(packageName, displayId)) {
                launchOnDisplay(context, slotId, packageName, displayId)
            }
        }
    }

    /**
     * Гарантированно разворачивает приложение из виртуального дисплея на основной экран (displayId=0)
     * в полноэкранном режиме (windowingMode=1) — работает и для Google Maps, и для Organic Maps/OsmAnd.
     */
    fun openFullscreenOnMainDisplay(context: Context, slotId: String, packageName: String) {
        if (packageName.isBlank()) return
        val epoch = (launchEpochBySlot[slotId] ?: 0L) + 1L
        launchEpochBySlot[slotId] = epoch
        val trackedDisplayId = displayIdBySlot[slotId]
        val component = resolveLaunchComponent(context, packageName)
        worker.execute {
            if (trackedDisplayId != null && trackedDisplayId > 0) {
                removeStacksOnDisplay(trackedDisplayId)
            }
            val cmd = if (component != null) {
                "am start --display 0 --windowingMode 1 -f 0x10008000 -n $component"
            } else {
                "monkey -p $packageName -c android.intent.category.LAUNCHER 1"
            }
            val out = exec(cmd)
            if (out == null) {
                runCatching {
                    context.packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
                        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                        context.startActivity(intent)
                    }
                }
            }
            AppLog.i(TAG, "Slot[$slotId] opened fullscreen $packageName on display=0 ok=${out != null}")
        }
    }

    /**
     * Строгий порядок закрытия слота:
     * 1) удалить стеки с displayId,
     * 2) force-stop (если пакет не используется соседним слотом),
     * 3) ТОЛЬКО ПОТОМ release() у VirtualDisplay и Surface.
     * Иначе Android 10 успевает выбросить задачу с умирающего дисплея на displayId=0.
     */
    fun releaseSlot(
        slotId: String,
        displayId: Int?,
        virtualDisplay: VirtualDisplay? = null,
        surface: Surface? = null,
    ) {
        launchEpochBySlot[slotId] = (launchEpochBySlot[slotId] ?: 0L) + 1L
        val pkg = activePkgBySlot.remove(slotId)
        val trackedDisplayId = displayId ?: displayIdBySlot.remove(slotId)
        displayIdBySlot.remove(slotId)
        worker.execute {
            if (trackedDisplayId != null && trackedDisplayId > 0) {
                removeStacksOnDisplay(trackedDisplayId)
            }
            if (pkg != null && pkg !in activePkgBySlot.values) {
                exec("am force-stop $pkg")
            }
            runCatching { virtualDisplay?.release() }
            runCatching { surface?.release() }
            AppLog.i(TAG, "Slot[$slotId] released display=$trackedDisplayId pkg=$pkg")
        }
    }

    private fun removeStacksOnDisplay(targetDisplayId: Int) {
        if (targetDisplayId <= 0) return
        val stackDump = exec("am stack list") ?: return
        val ids = mutableListOf<Int>()
        for (line in stackDump.lineSequence()) {
            val match = STACK_HEADER.find(line) ?: continue
            val sId = match.groupValues[1].toIntOrNull() ?: continue
            val dId = match.groupValues[2].toIntOrNull() ?: continue
            if (dId == targetDisplayId) ids.add(sId)
        }
        if (ids.isNotEmpty()) {
            exec(ids.distinct().joinToString("; ") { "am stack remove $it" })
        }
    }

    private fun removeStacksForPackage(packageName: String) {
        if (packageName.isBlank()) return
        val stackDump = exec("am stack list") ?: return
        val ids = mutableListOf<Int>()
        var currentStackId = -1
        for (line in stackDump.lineSequence()) {
            STACK_HEADER.find(line)?.let {
                currentStackId = it.groupValues[1].toIntOrNull() ?: -1
            }
            if (currentStackId > 0 && line.contains("$packageName/")) {
                ids.add(currentStackId)
            }
        }
        if (ids.isNotEmpty()) {
            exec(ids.distinct().joinToString("; ") { "am stack remove $it" })
        }
    }

    private fun hasPackageOnDisplay(packageName: String, targetDisplayId: Int): Boolean {
        val stackDump = exec("am stack list") ?: return false
        var currentDisplay = -1
        for (line in stackDump.lineSequence()) {
            TASK_DISPLAY_LINE.find(line)?.let {
                currentDisplay = it.groupValues[1].toIntOrNull() ?: -1
            }
            if (currentDisplay == targetDisplayId && line.contains("$packageName/")) {
                return true
            }
        }
        return false
    }

    private fun rebindIfEscapedToMainDisplay(
        context: Context,
        slotId: String,
        epoch: Long,
        packageName: String,
        targetDisplayId: Int,
    ) {
        if (launchEpochBySlot[slotId] != epoch) return
        val stackDump = exec("am stack list") ?: return
        if (launchEpochBySlot[slotId] != epoch) return
        var currentDisplay = -1
        var escapedStackId = -1
        for (line in stackDump.lineSequence()) {
            STACK_HEADER.find(line)?.let {
                escapedStackId = it.groupValues[1].toIntOrNull() ?: -1
                currentDisplay = it.groupValues[2].toIntOrNull() ?: -1
            }
            if (currentDisplay == 0 && line.contains("$packageName/")) {
                val comp = TOP_ACTIVITY.find(line)?.groupValues?.get(1) ?: return
                if (comp.startsWith("$packageName/") && launchEpochBySlot[slotId] == epoch) {
                    rememberFinalComponent(context, packageName, comp)
                    val removePrefix = if (escapedStackId > 0) "am stack remove $escapedStackId; " else ""
                    exec("${removePrefix}am start --display $targetDisplayId -f 0x10008000 -n $comp; am start -n com.autolauncher/.MainActivity")
                    AppLog.i(TAG, "Rebound & cached final activity $comp -> display=$targetDisplayId")
                }
                return
            }
        }
    }

    fun sendMotionEvent(context: Context, displayId: Int, event: MotionEvent): Boolean {
        val pipe = fastTouchPipe ?: FastTouchPipe(context.applicationInfo.sourceDir).also {
            fastTouchPipe = it
        }
        val count = event.pointerCount.coerceIn(1, 10)
        val ids = IntArray(count) { event.getPointerId(it) }
        val xs = FloatArray(count) { event.getX(it) }
        val ys = FloatArray(count) { event.getY(it) }
        val action = event.action
        val downTime = event.downTime
        val eventTime = event.eventTime
        touchWorker.execute {
            if (!pipe.sendMotion(displayId, action, downTime, eventTime, count, ids, xs, ys) &&
                event.actionMasked == MotionEvent.ACTION_UP && count == 1
            ) {
                exec("input -d $displayId tap ${xs[0].roundToInt()} ${ys[0].roundToInt()}")
            }
        }
        return true
    }

    fun injectTap(displayId: Int, x: Int, y: Int) {
        touchWorker.execute { exec("input -d $displayId tap $x $y") }
    }

    fun injectSwipe(displayId: Int, x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Int) {
        touchWorker.execute { exec("input -d $displayId swipe $x1 $y1 $x2 $y2 $durationMs") }
    }
}

@Composable
fun VirtualDisplaySlot(
    packageName: String,
    slotId: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val displayManager = remember(context) {
        context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    }

    var virtualDisplay by remember { mutableStateOf<VirtualDisplay?>(null) }
    var displaySurface by remember { mutableStateOf<Surface?>(null) }
    var lastLaunchedPkg by remember { mutableStateOf<String?>(null) }

    val activeDisplayId = virtualDisplay?.display?.displayId
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(activeDisplayId, packageName) {
        val dId = activeDisplayId ?: return@LaunchedEffect
        if (packageName.isBlank() || lastLaunchedPkg == packageName) return@LaunchedEffect
        lastLaunchedPkg = packageName
        VirtualDisplayBridge.launchOnDisplay(context, slotId, packageName, dId)
    }

    DisposableEffect(lifecycleOwner, slotId, activeDisplayId, packageName) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val dId = activeDisplayId ?: return@LifecycleEventObserver
                if (packageName.isNotBlank()) {
                    VirtualDisplayBridge.ensureLaunchedOnDisplay(context, slotId, packageName, dId)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(slotId) {
        onDispose {
            val vd = virtualDisplay
            val dId = vd?.display?.displayId
            val surf = displaySurface
            virtualDisplay = null
            displaySurface = null
            VirtualDisplayBridge.releaseSlot(slotId, dId, vd, surf)
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            var downX = 0f
            var downY = 0f
            var downTime = 0L
            val mainHandler = Handler(Looper.getMainLooper())
            var pendingResize: Runnable? = null

            TextureView(ctx).apply {
                isOpaque = true
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
                        val safeW = width.coerceAtLeast(100)
                        val safeH = height.coerceAtLeast(100)
                        val dpi = ctx.resources.displayMetrics.densityDpi
                        surfaceTexture.setDefaultBufferSize(safeW, safeH)
                        val surface = Surface(surfaceTexture)
                        displaySurface = surface
                        val flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or
                            DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC
                        val vd = runCatching {
                            displayManager.createVirtualDisplay(
                                "AutoLauncherSlot_$slotId",
                                safeW,
                                safeH,
                                dpi,
                                surface,
                                flags,
                            )
                        }.onFailure {
                            AppLog.e("VirtualDisplayHost", "createVirtualDisplay failed", it)
                        }.getOrNull()
                        virtualDisplay = vd
                        if (vd != null && packageName.isNotBlank()) {
                            lastLaunchedPkg = packageName
                            VirtualDisplayBridge.launchOnDisplay(ctx, slotId, packageName, vd.display.displayId)
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
                        val safeW = width.coerceAtLeast(100)
                        val safeH = height.coerceAtLeast(100)
                        val dpi = ctx.resources.displayMetrics.densityDpi
                        surfaceTexture.setDefaultBufferSize(safeW, safeH)
                        pendingResize?.let { mainHandler.removeCallbacks(it) }
                        val task = Runnable {
                            runCatching { virtualDisplay?.resize(safeW, safeH, dpi) }
                        }
                        pendingResize = task
                        mainHandler.postDelayed(task, 90L)
                    }

                    override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                        pendingResize?.let { mainHandler.removeCallbacks(it) }
                        pendingResize = null
                        val vd = virtualDisplay
                        val dId = vd?.display?.displayId
                        val surf = displaySurface
                        virtualDisplay = null
                        displaySurface = null
                        lastLaunchedPkg = null
                        if (vd != null || dId != null || surf != null) {
                            VirtualDisplayBridge.releaseSlot(slotId, dId, vd, surf)
                        }
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                }

                setOnTouchListener { v, event ->
                    val dId = virtualDisplay?.display?.displayId ?: return@setOnTouchListener false
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                            downX = event.x
                            downY = event.y
                            downTime = System.currentTimeMillis()
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                    }
                    if (VirtualDisplayBridge.sendMotionEvent(ctx, dId, event)) {
                        return@setOnTouchListener true
                    }
                    if (event.actionMasked == MotionEvent.ACTION_UP) {
                        val dx = event.x - downX
                        val dy = event.y - downY
                        if (abs(dx) < 16f && abs(dy) < 16f) {
                            VirtualDisplayBridge.injectTap(dId, event.x.roundToInt(), event.y.roundToInt())
                        } else {
                            val dt = (System.currentTimeMillis() - downTime).toInt().coerceIn(80, 600)
                            VirtualDisplayBridge.injectSwipe(
                                dId,
                                downX.roundToInt(),
                                downY.roundToInt(),
                                event.x.roundToInt(),
                                event.y.roundToInt(),
                                dt,
                            )
                        }
                    }
                    true
                }
            }
        },
        update = {
            val dId = virtualDisplay?.display?.displayId
            if (dId != null && packageName.isNotBlank() && lastLaunchedPkg != packageName) {
                lastLaunchedPkg = packageName
                VirtualDisplayBridge.launchOnDisplay(context, slotId, packageName, dId)
            }
        },
    )
}
