package com.autolauncher.core.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * Единый реестр системных приложений и защищённых пакетов оригинальной прошивки
 * Teyes CC3 (FYT7862 / UMS512, CC3 RU-2025.11.20, build 42109).
 */
object TeyesSystemApps {

    data class AppTarget(
        val id: String,
        val label: String,
        val packageName: String,
        val activityName: String = "",
        val fallbackAction: String? = null,
    )

    // --- Штатные лаунчеры ---
    val HOME_LAUNCHERS: List<String> = listOf(
        "com.android.launcher8",
        "com.android.launcher6",
        "com.android.launcher4",
        "com.syu.launcher",
        "com.fyt.launcher",
        "com.teyes.launcher",
    )

    // --- Системные ядра FYT/Teyes (elable/app/skipkillapp.prop), которые нельзя убивать ---
    val CORE_PROTECTED_PACKAGES: Set<String> = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.bluetooth",
        "com.android.inputmethod.latin",
        "com.google.android.inputmethod.latin",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.topjohnwu.magisk",
        "com.syu.ms",
        "com.syu.ps",
        "com.syu.ss",
        "com.syu.us",
        "com.syu.sha",
        "com.syu.canbus",
        "com.syu.settings",
        "com.syu.steer",
        "com.syu.radio",
        "com.syu.onlineradio",
        "com.syu.music",
        "com.syu.media",
        "com.syu.rearcamera",
        "com.syu.rightcamera",
        "com.syu.frontvideo",
        "com.syu.camera",
        "com.syu.dvr",
        "com.syu.carlink",
        "com.fyt.camera",
        "com.fyt.screenbutton",
        "com.lsec.gesture",
        "ru.teyes.update",
        "cn.teyes.online",
    ) + HOME_LAUNCHERS

    // --- Камеры и DVR ---
    val CAMERA_PACKAGES: Set<String> = setOf(
        "com.syu.rearcamera",
        "com.syu.rightcamera",
        "com.syu.frontvideo",
        "com.syu.camera",
        "com.fyt.camera",
        "com.syu.dvr",
        "com.teyes.carkit",
    )

    // --- Каталог системных приложений CC3 RU-2025.11.20 ---
    val SETTINGS = AppTarget("settings", "Настройки Teyes", "com.syu.settings", "com.syu.settings.MainActivity", android.provider.Settings.ACTION_SETTINGS)
    val ANDROID_SETTINGS = AppTarget("android_settings", "Настройки Android", "com.android.settings", "", android.provider.Settings.ACTION_SETTINGS)
    val CANBUS = AppTarget("canbus", "Настройки авто (CAN)", "com.syu.canbus", "com.syu.canbus.ActivityLauncher")
    val STEER = AppTarget("steer", "Кнопки руля", "com.syu.steer", "com.syu.steer.Launch")
    val RADIO = AppTarget("radio", "FM-Радио", "com.syu.radio", "com.syu.radio.Launch")
    val ONLINE_RADIO = AppTarget("online_radio", "Teyes Radio", "com.syu.onlineradio", "com.syu.onlineradio.MainActivity")
    val BLUETOOTH = AppTarget("bt", "Bluetooth", "com.syu.bt", "com.syu.bt.BtAct", android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)
    val EQUALIZER = AppTarget("eq", "Эквалайзер / DSP", "com.syu.eq", "com.syu.eq.activity.MainActivity")
    val MUSIC = AppTarget("music", "Музыка", "com.syu.music", "com.syu.app.Activity_All")
    val VIDEO = AppTarget("video", "Видео", "com.syu.video", "com.syu.video.main.VideoListActivity")
    val GALLERY = AppTarget("gallery", "Галерея", "com.syu.gallery", "com.syu.gallery.GalleryActivity")
    val FILE_MANAGER = AppTarget("files", "Файлы", "com.syu.filemanager", "com.syu.filemanager.FileManagerActivity")
    val REAR_CAMERA = AppTarget("rear_cam", "Камера / 4-cam", "com.syu.rearcamera", "com.syu.fourcamera.act.ActFourCamera")
    val FRONT_CAMERA = AppTarget("front_cam", "Передняя камера", "com.syu.frontvideo", "com.syu.exdvr.ActivityLaunch")
    val DVR = AppTarget("dvr", "Видеорегистратор", "com.teyes.carkit", "com.teyes.carkit.activity.MainActivity")
    val AUX = AppTarget("aux", "AUX", "com.syu.av", "com.syu.av.ActivityLaunch")
    val CARLINK = AppTarget("carlink", "CarLink 2.0", "com.syu.carlink", "com.syu.carlink.MainActivity")
    val TPMS = AppTarget("tpms", "TPMS", "com.tpms3", "com.tl.tpms.activity.MainActivity")
    val FAN = AppTarget("fan", "Вентилятор", "com.syu.fan", "com.syu.fan.MainActivity")
    val STANDBY = AppTarget("standby", "Заставка часов", "com.syu.standby", "com.syu.standby.MainActivity")
    val SPOTIFY = AppTarget("spotify", "Teyes Spotify", "com.yf.teyesspotify", "com.yf.teyesspotify.MainActivity")
    val TEYES_UPDATE = AppTarget("teyes_update", "Teyes Notice", "ru.teyes.update", "ru.teyes.update.MainActivity")

    val ALL: List<AppTarget> = listOf(
        SETTINGS, CANBUS, STEER, RADIO, ONLINE_RADIO, BLUETOOTH, EQUALIZER,
        MUSIC, VIDEO, GALLERY, FILE_MANAGER, REAR_CAMERA, FRONT_CAMERA, DVR,
        AUX, CARLINK, TPMS, FAN, STANDBY, SPOTIFY, TEYES_UPDATE,
    )

    fun isInstalled(context: Context, target: AppTarget): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(target.packageName, 0)
            true
        }.getOrDefault(false)
    }

    /**
     * Запускает системное приложение Teyes по точному ComponentName;
     * если не найдено — пробует getLaunchIntentForPackage, затем fallbackAction.
     */
    fun launch(context: Context, target: AppTarget): Boolean {
        val pm = context.packageManager
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED

        if (target.activityName.isNotBlank()) {
            val explicit = Intent(Intent.ACTION_MAIN).apply {
                component = ComponentName(target.packageName, target.activityName)
                addFlags(flags)
            }
            if (pm.resolveActivity(explicit, 0) != null) {
                val ok = runCatching {
                    context.startActivity(explicit)
                    true
                }.getOrDefault(false)
                if (ok) return true
            }
        }

        val launchIntent = pm.getLaunchIntentForPackage(target.packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(flags)
            val ok = runCatching {
                context.startActivity(launchIntent)
                true
            }.getOrDefault(false)
            if (ok) return true
        }

        val action = target.fallbackAction
        if (!action.isNullOrBlank()) {
            val fallback = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return runCatching {
                context.startActivity(fallback)
                true
            }.getOrDefault(false)
        }
        return false
    }
}
