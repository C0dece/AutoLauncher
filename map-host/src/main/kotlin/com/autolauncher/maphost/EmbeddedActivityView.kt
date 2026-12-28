package com.autolauncher.maphost

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.autolauncher.core.log.AppLog
import java.lang.reflect.Proxy

/**
 * Нативный хост встроенного окна (`android.app.ActivityView`, @SystemApi) —
 * ровно тот же механизм, что в Teyes CC4 Pro / Android Automotive.
 *
 * Работает, когда лаунчер установлен как `priv-app` с правами
 * `INTERNAL_SYSTEM_WINDOW` + `ACTIVITY_EMBEDDING` + `MANAGE_ACTIVITY_STACKS`.
 */
object EmbeddedActivityHost {
    private const val TAG = "ActivityViewHost"

    fun isSupported(context: Context): Boolean =
        runCatching {
            val hasInternal = ContextCompat.checkSelfPermission(
                context,
                "android.permission.INTERNAL_SYSTEM_WINDOW",
            ) == PackageManager.PERMISSION_GRANTED
            val hasEmbedding = ContextCompat.checkSelfPermission(
                context,
                "android.permission.ACTIVITY_EMBEDDING",
            ) == PackageManager.PERMISSION_GRANTED
            val hasStacks = ContextCompat.checkSelfPermission(
                context,
                "android.permission.MANAGE_ACTIVITY_STACKS",
            ) == PackageManager.PERMISSION_GRANTED
            val clsExists = Class.forName("android.app.ActivityView") != null
            clsExists && hasInternal && hasEmbedding && hasStacks
        }.onFailure {
            AppLog.w(TAG, "ActivityView unavailable: ${it.message}")
        }.getOrDefault(false)
}

@Composable
fun EmbeddedActivitySlot(
    packageName: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var activityViewReady by remember { mutableStateOf(false) }
    var lastStartedPkg by remember { mutableStateOf<String?>(null) }
    var holder by remember { mutableStateOf<ActivityViewWrapper?>(null) }

    LaunchedEffect(activityViewReady, packageName, holder) {
        val w = holder ?: return@LaunchedEffect
        if (!activityViewReady || packageName.isBlank()) return@LaunchedEffect
        if (lastStartedPkg == packageName) return@LaunchedEffect
        if (w.startPackage(context, packageName)) {
            lastStartedPkg = packageName
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            holder?.release()
            holder = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val wrapper = ActivityViewWrapper.create(
                context = ctx,
                onReady = {
                    activityViewReady = true
                },
                onDestroyed = {
                    activityViewReady = false
                    lastStartedPkg = null
                },
            )
            holder = wrapper
            wrapper?.view ?: View(ctx)
        },
        update = {
            val w = holder
            if (w != null && activityViewReady && packageName.isNotBlank() && lastStartedPkg != packageName) {
                if (w.startPackage(context, packageName)) {
                    lastStartedPkg = packageName
                }
            }
        },
    )
}

private class ActivityViewWrapper(
    val view: View,
    private val activityViewClass: Class<*>,
) {
    fun startPackage(context: Context, packageName: String): Boolean = runCatching {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        val pendingIntent = PendingIntent.getActivity(
            context,
            packageName.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // Android 10 ActivityView.startActivity(PendingIntent)
        val method = activityViewClass.methods.firstOrNull {
            it.name == "startActivity" && it.parameterTypes.size == 1 && it.parameterTypes[0] == PendingIntent::class.java
        } ?: activityViewClass.methods.firstOrNull {
            it.name == "startActivity" && it.parameterTypes.size == 1 && it.parameterTypes[0] == Intent::class.java
        }
        if (method != null) {
            if (method.parameterTypes[0] == PendingIntent::class.java) {
                method.invoke(view, pendingIntent)
            } else {
                method.invoke(view, launchIntent)
            }
            AppLog.i("ActivityViewHost", "Started $packageName inside ActivityView")
            true
        } else {
            AppLog.w("ActivityViewHost", "No compatible startActivity method on ActivityView")
            false
        }
    }.onFailure {
        AppLog.e("ActivityViewHost", "Failed to start $packageName in ActivityView", it)
    }.getOrDefault(false)

    fun release() {
        runCatching {
            activityViewClass.getMethod("release").invoke(view)
            AppLog.i("ActivityViewHost", "Released ActivityView")
        }
    }

    companion object {
        fun create(
            context: Context,
            onReady: () -> Unit,
            onDestroyed: () -> Unit,
        ): ActivityViewWrapper? = runCatching {
            val avClass = Class.forName("android.app.ActivityView")
            val ctor = avClass.getConstructor(Context::class.java)
            val instance = ctor.newInstance(context) as View

            // Регистрируем StateCallback (если доступен)
            val callbackClass = runCatching { Class.forName("android.app.ActivityView\$StateCallback") }.getOrNull()
            if (callbackClass != null && callbackClass.isInterface) {
                val proxy = Proxy.newProxyInstance(
                    callbackClass.classLoader,
                    arrayOf(callbackClass),
                ) { _, method, _ ->
                    when (method.name) {
                        "onActivityViewReady" -> onReady()
                        "onActivityViewDestroyed" -> onDestroyed()
                    }
                    null
                }
                avClass.getMethod("setCallback", callbackClass).invoke(instance, proxy)
            } else if (callbackClass != null) {
                // На Android 10 StateCallback — абстрактный класс! Подпишемся через проверку isInitialized / post.
                instance.post { onReady() }
            } else {
                instance.post { onReady() }
            }

            ActivityViewWrapper(instance, avClass)
        }.onFailure {
            AppLog.e("ActivityViewHost", "Failed to construct ActivityView", it)
        }.getOrNull()
    }
}
