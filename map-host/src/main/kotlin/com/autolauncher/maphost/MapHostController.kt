package com.autolauncher.maphost

import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.provider.Settings
import com.autolauncher.core.log.AppLog
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
import java.lang.reflect.Method
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Управляет запуском приложений (навигаторов и любых выбранных пользователем)
 * в режиме Freeform поверх выделенной области виджета.
 */
interface FreeformTaskController {
    val backendName: String
    val isPrivileged: Boolean
    fun dismissTask(packageName: String): Boolean = false
    fun dismissAllExcept(keepPackage: String?): Boolean = false
    fun resizeTask(packageName: String, bounds: Rect): Boolean = false
    fun requestPermissionIfNeeded() {}
}

/**
 * Общая логика парсинга `am stack list` и управления freeform-окнами через shell-команды.
 */
abstract class ShellCommandFreeformController : FreeformTaskController {
    private companion object {
        val STACK_HEADER = Regex("""Stack id=(\d+)""")
        val TASK_LINE = Regex("""taskId=(\d+):\s+([^/\s]+)/""")
    }

    protected abstract fun execCommand(command: String): String?

    fun runShell(command: String): String? = execCommand(command)

    override fun dismissTask(packageName: String): Boolean {
        if (!isPrivileged || packageName.isBlank()) return false
        val stacks = parseFreeformTasks().filter { it.packageName == packageName }
        return removeStacks(stacks)
    }

    override fun dismissAllExcept(keepPackage: String?): Boolean {
        if (!isPrivileged) return false
        val stacks = parseFreeformTasks().filter { keepPackage == null || it.packageName != keepPackage }
        return removeStacks(stacks)
    }

    private fun removeStacks(stacks: List<FreeformTaskEntry>): Boolean {
        if (stacks.isEmpty()) return false
        val stackIds = stacks.map { it.stackId }.distinct()
        val combined = stackIds.joinToString("; ") { "am stack remove $it" }
        val ok = execCommand(combined) != null
        if (ok) {
            AppLog.i("Freeform/$backendName", "Removed freeform stacks $stackIds")
        }
        return ok
    }

    override fun resizeTask(packageName: String, bounds: Rect): Boolean {
        if (!isPrivileged || packageName.isBlank() || bounds.isEmpty) return false
        val matches = parseFreeformTasks().filter { it.packageName == packageName }
        if (matches.isEmpty()) return false
        var ok = false
        for (entry in matches) {
            val cmd = "am task resize ${entry.taskId} ${bounds.left} ${bounds.top} ${bounds.right} ${bounds.bottom}"
            if (execCommand(cmd) != null) {
                ok = true
                AppLog.i("Freeform/$backendName", "Resized task ${entry.taskId} ($packageName) to $bounds")
            }
        }
        return ok
    }

    private data class FreeformTaskEntry(val stackId: Int, val taskId: Int, val packageName: String)

    private fun parseFreeformTasks(): List<FreeformTaskEntry> {
        val output = execCommand("am stack list") ?: return emptyList()
        val result = mutableListOf<FreeformTaskEntry>()
        var currentStackId = -1
        var isFreeform = false
        for (line in output.lineSequence()) {
            STACK_HEADER.find(line)?.let {
                currentStackId = it.groupValues[1].toIntOrNull() ?: -1
                isFreeform = false
                return@let
            }
            if (line.contains("mWindowingMode=freeform")) {
                isFreeform = true
            }
            if (isFreeform && currentStackId >= 0) {
                TASK_LINE.find(line)?.let {
                    val taskId = it.groupValues[1].toIntOrNull() ?: return@let
                    val pkg = it.groupValues[2]
                    result.add(FreeformTaskEntry(currentStackId, taskId, pkg))
                }
            }
        }
        return result
    }
}

/**
 * Прямой Root (`su -c ...`) — основной режим на рутованной Teyes CC3 и Magisk-эмуляторе
 * (переживает cold boot без Shizuku).
 */
class RootFreeformTaskController : ShellCommandFreeformController() {
    override val backendName: String = "Root"

    @Volatile
    private var verifiedRoot = false

    override val isPrivileged: Boolean
        get() {
            if (verifiedRoot) return true
            val ok = runCatching {
                val proc = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
                val out = proc.inputStream.bufferedReader().readText()
                proc.waitFor(4, TimeUnit.SECONDS) && proc.exitValue() == 0 && out.contains("uid=0")
            }.getOrDefault(false)
            if (ok) verifiedRoot = true
            return ok
        }

    override fun execCommand(command: String): String? = runCatching {
        val proc = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
        val out = proc.inputStream.bufferedReader().readText()
        if (proc.waitFor(4, TimeUnit.SECONDS) && proc.exitValue() == 0) out else null
    }.getOrNull()
}

/**
 * Реализация через Shizuku (работает на эмуляторе API 29 и на стоковой Teyes CC3 без root).
 */
class ShizukuFreeformTaskController : ShellCommandFreeformController() {
    private companion object {
        const val REQUEST_CODE = 7401
    }

    override val backendName: String = "Shizuku"

    private val newProcessMethod: Method? by lazy {
        runCatching {
            Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java,
            ).apply { isAccessible = true }
        }.getOrNull()
    }

    override val isPrivileged: Boolean
        get() = runCatching {
            Shizuku.pingBinder() &&
                !Shizuku.isPreV11() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

    override fun requestPermissionIfNeeded() {
        runCatching {
            if (!Shizuku.pingBinder() || Shizuku.isPreV11()) return
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                if (!Shizuku.shouldShowRequestPermissionRationale()) {
                    Shizuku.requestPermission(REQUEST_CODE)
                }
            }
        }
    }

    override fun execCommand(command: String): String? = runCatching {
        val method = newProcessMethod ?: return null
        val proc = method.invoke(null, arrayOf("sh", "-c", command), null, null) as? ShizukuRemoteProcess
            ?: return null
        val out = proc.inputStream.bufferedReader().readText()
        proc.waitFor()
        if (proc.exitValue() == 0) out else null
    }.getOrNull()
}

/**
 * Автоматический выбор бэкенда: Root (`su`) -> Shizuku -> обычный Android API fallback.
 */
class AutoFreeformTaskController(
    private val root: FreeformTaskController = RootFreeformTaskController(),
    private val shizuku: FreeformTaskController = ShizukuFreeformTaskController(),
) : FreeformTaskController {
    private fun active(): FreeformTaskController? = when {
        root.isPrivileged -> root
        shizuku.isPrivileged -> shizuku
        else -> null
    }

    override val backendName: String
        get() = active()?.backendName ?: "Standard"

    override val isPrivileged: Boolean
        get() = active() != null

    override fun dismissTask(packageName: String): Boolean =
        active()?.dismissTask(packageName) ?: false

    override fun dismissAllExcept(keepPackage: String?): Boolean =
        active()?.dismissAllExcept(keepPackage) ?: false

    override fun resizeTask(packageName: String, bounds: Rect): Boolean =
        active()?.resizeTask(packageName, bounds) ?: false

    override fun requestPermissionIfNeeded() {
        if (!root.isPrivileged) {
            shizuku.requestPermissionIfNeeded()
        }
    }
}

class MapHostController(
    private val context: Context,
    private val taskController: FreeformTaskController? = null,
) {
    private companion object {
        const val TAG = "MapHost"
        const val WINDOWING_MODE_FULLSCREEN = 1
        const val WINDOWING_MODE_FREEFORM = 5
    }

    private val worker = Executors.newSingleThreadScheduledExecutor()
    private val launchEpoch = AtomicInteger(0)

    var lastTargetBounds: Rect? = null
        private set

    var lastLaunchedPackage: String? = null
        private set

    fun isFreeformEnabled(): Boolean =
        runCatching {
            Settings.Global.getInt(context.contentResolver, "enable_freeform_support", 0) == 1
        }.getOrDefault(false)

    val hasPrivilegedTaskControl: Boolean
        get() = taskController?.isPrivileged == true

    fun dismissCurrent(): Boolean {
        val prev = lastLaunchedPackage ?: return false
        return dismissPackage(prev)
    }

    fun dismissPackage(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        if (taskController?.isPrivileged == true) {
            worker.execute { taskController.dismissTask(packageName) }
            return true
        }
        return runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.killBackgroundProcesses(packageName)
            false
        }.getOrDefault(false)
    }

    fun resizeActiveIfSupported(bounds: Rect): Boolean {
        val pkg = lastLaunchedPackage ?: return false
        if (bounds.isEmpty || bounds.width() <= 64 || bounds.height() <= 64) return false
        lastTargetBounds = Rect(bounds)
        if (taskController?.isPrivileged != true) return false
        val copy = Rect(bounds)
        worker.execute { taskController.resizeTask(pkg, copy) }
        return true
    }

    fun dismissAllFreeform(keepPackage: String? = null): Boolean {
        if (taskController?.isPrivileged == true) {
            worker.execute { taskController.dismissAllExcept(keepPackage) }
            return true
        }
        return false
    }

    fun hideActiveMap() {
        val gen = launchEpoch.incrementAndGet()
        if (taskController?.isPrivileged == true) {
            worker.execute {
                if (launchEpoch.get() == gen) {
                    taskController.dismissAllExcept(null)
                }
            }
        }
    }

    fun launchInBounds(packageName: String, bounds: Rect?): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent == null) {
            AppLog.w(TAG, "App package not installed: $packageName")
            return false
        }
        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                Intent.FLAG_ACTIVITY_NO_ANIMATION
        )

        val options = ActivityOptions.makeCustomAnimation(context, 0, 0)
        if (bounds != null && !bounds.isEmpty && bounds.width() > 64 && bounds.height() > 64 && isFreeformEnabled()) {
            val gen = launchEpoch.incrementAndGet()
            val prev = lastLaunchedPackage
            val targetBounds = Rect(bounds)
            lastTargetBounds = targetBounds
            options.setLaunchBounds(targetBounds)
            val freeformBundle = options.toBundle()
            freeformBundle.putInt("android.activity.windowingMode", WINDOWING_MODE_FREEFORM)
            freeformBundle.putParcelable("android:activity.launchBounds", Rect(targetBounds))
            lastLaunchedPackage = packageName

            if (taskController?.isPrivileged == true) {
                worker.execute {
                    if (launchEpoch.get() != gen) return@execute
                    // Убираем ВСЕ чужие freeform-стеки разом, чтобы Android 10 не давал каскадный сдвиг +80px.
                    taskController.dismissAllExcept(packageName)
                    if (launchEpoch.get() != gen) return@execute
                    runCatching {
                        context.startActivity(launchIntent, freeformBundle)
                        AppLog.i(TAG, "Launched $packageName in Freeform bounds=$targetBounds")
                    }.onFailure {
                        AppLog.e(TAG, "Failed to launch Freeform $packageName", it)
                    }
                    // Принудительно выравниваем окно (учитывая и быстрый, и холодный старт приложения).
                    for (delayMs in longArrayOf(80L, 250L, 600L, 1050L)) {
                        worker.schedule({
                            if (launchEpoch.get() == gen) {
                                taskController.resizeTask(packageName, Rect(targetBounds))
                            }
                        }, delayMs, TimeUnit.MILLISECONDS)
                    }
                }
                return true
            }

            if (prev != null && prev != packageName) {
                dismissPackage(prev)
            }
            return runCatching {
                context.startActivity(launchIntent, freeformBundle)
                AppLog.i(TAG, "Launched $packageName in Freeform bounds=$targetBounds")
                true
            }.onFailure {
                AppLog.e(TAG, "Failed to launch Freeform $packageName", it)
            }.getOrDefault(false)
        }

        // Полноэкранный режим: явно указываем FULLSCREEN, чтобы окно не осталось в маленьком freeform-размере.
        lastLaunchedPackage = packageName
        val fullscreenBundle = options.toBundle().apply {
            putInt("android.activity.windowingMode", WINDOWING_MODE_FULLSCREEN)
        }
        return runCatching {
            context.startActivity(launchIntent, fullscreenBundle)
            AppLog.i(TAG, "Launched $packageName fullscreen")
            true
        }.onFailure {
            AppLog.e(TAG, "Failed to launch app $packageName", it)
        }.getOrDefault(false)
    }

    fun restoreLastIfNeeded(packageName: String, isCameraActive: Boolean) {
        if (isCameraActive) return
        val pkg = packageName.ifBlank { lastLaunchedPackage ?: return }
        val bounds = lastTargetBounds ?: return
        if (!isFreeformEnabled()) return
        launchInBounds(pkg, bounds)
    }
}
