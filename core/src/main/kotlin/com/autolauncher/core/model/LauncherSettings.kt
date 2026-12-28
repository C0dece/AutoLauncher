package com.autolauncher.core.model

import kotlinx.serialization.Serializable

enum class ThemeTone(val label: String) {
    GRAPHITE("Матовый графит"),
    AURORA("Горизонт CC4"),
    TITANIUM("Титаниум"),
    DARK("Carbon"),
    MIDNIGHT("Полуночный"),
    FOREST("Хвойный"),
    BURGUNDY("Бордо"),
    AMOLED("OLED Чёрный"),
    LIGHT("Светлый"),
}

enum class GlassPreset(val label: String) {
    SLATE("Сланец"),
    AIR("Воздух"),
    MATTE("Матовый"),
    MINIMAL("Минимал"),
}

fun LauncherSettings.applyGlassPreset(preset: GlassPreset): LauncherSettings = when (preset) {
    GlassPreset.SLATE -> copy(
        cardAlpha = 0.72f,
        shadeAlpha = 0.90f,
        dockAlpha = 0.86f,
        statusBarAlpha = 0.82f,
        borderAlpha = 0.20f,
        borderWidthDp = 1.0f,
        cardRadiusDp = 20f,
        glowEnabled = true,
        glowIntensity = 0.14f,
    )
    GlassPreset.AIR -> copy(
        cardAlpha = 0.56f,
        shadeAlpha = 0.78f,
        dockAlpha = 0.72f,
        statusBarAlpha = 0.64f,
        borderAlpha = 0.24f,
        borderWidthDp = 1.0f,
        cardRadiusDp = 26f,
        glowEnabled = true,
        glowIntensity = 0.22f,
    )
    GlassPreset.MATTE -> copy(
        cardAlpha = 0.90f,
        shadeAlpha = 0.96f,
        dockAlpha = 0.94f,
        statusBarAlpha = 0.92f,
        borderAlpha = 0.16f,
        borderWidthDp = 1.0f,
        cardRadiusDp = 12f,
        glowEnabled = false,
        glowIntensity = 0.05f,
    )
    GlassPreset.MINIMAL -> copy(
        cardAlpha = 0.80f,
        shadeAlpha = 0.92f,
        dockAlpha = 0.88f,
        statusBarAlpha = 0.84f,
        borderAlpha = 0.0f,
        borderWidthDp = 0.0f,
        cardRadiusDp = 12f,
        glowEnabled = false,
        glowIntensity = 0.0f,
    )
}

enum class DockPosition(val label: String) {
    RIGHT("Справа (RHD)"),
    LEFT("Слева"),
    BOTTOM("Снизу"),
    HIDDEN("Скрыт"),
}

enum class GridPreset(val cols: Int, val rows: Int, val label: String) {
    G6X4(6, 4, "6×4"),
    G8X4(8, 4, "8×4"),
    G10X5(10, 5, "10×5"),
    G12X6(12, 6, "12×6"),
}

enum class StatusBarItem(val label: String) {
    NOTIFICATIONS("Уведомления"),
    PHONE_BATTERY("Заряд телефона"),
    WEATHER("Погода"),
    OBD_STATE("OBD2: статус"),
    VOLTAGE("OBD2: напряжение"),
    COOLANT("OBD2: темп. ОЖ"),
    RPM("OBD2: обороты"),
    SPEED("OBD2: скорость"),
    BLUETOOTH("Bluetooth"),
    CELLULAR("Сеть 4G"),
    WIFI("Wi-Fi"),
    VOLUME("Громкость / Без звука"),
    DATE("Дата"),
    CLOCK("Часы"),
}

enum class ShadeTileItem(val label: String) {
    WIFI("Wi-Fi"),
    BLUETOOTH("Bluetooth"),
    HOTSPOT("Модем / 4G"),
    MUTE("Без звука"),
    THEME("Тема"),
    SCREEN_OFF("Экран выкл."),
    OBD("OBD2"),
    CLEAN_RAM("Очистить ОЗУ"),
}

@Serializable
enum class WidgetCategory(val label: String) {
    GENERAL("Обычные"),
    OBD2("OBD2"),
}

@Serializable
enum class WidgetType {
    MAP_HOST,
    MEDIA,
    CLOCK,
    WEATHER,
    QUICK_ACTIONS,
    APP_GRID,
    APP_SHORTCUT,
    CONTACT_SHORTCUT,
    TELEMETRY,
    OBD_RPM,
    OBD_COOLANT,
    OBD_VOLTAGE,
    OBD_SPEED,
    OBD_FUEL,
    BRIGHTNESS,
    VOLUME,
}

data class WidgetCatalogItem(
    val type: WidgetType,
    val category: WidgetCategory,
    val title: String,
    val subtitle: String,
    val defaultColSpan: Int,
    val defaultRowSpan: Int,
)

@Serializable
data class WidgetPlacement(
    val id: String,
    val type: WidgetType,
    val page: Int = 0,
    val col: Int = 0,
    val row: Int = 0,
    val colSpan: Int = 2,
    val rowSpan: Int = 2,
    val appPackage: String? = null,
    val appLabel: String? = null,
    val activePackage: String? = null,
    val pinnedPackages: List<String> = emptyList(),
    val barPosition: String = "bottom",
)

data class LauncherSettings(
    val themeTone: ThemeTone = ThemeTone.GRAPHITE,
    val accentColorHex: Long = 0xFF0A84FF,
    val glowEnabled: Boolean = true,
    val glowIntensity: Float = 0.14f,
    val cardRadiusDp: Float = 20f,
    val cardPaddingDp: Float = 12f,
    val cardAlpha: Float = 0.72f,
    val cardDensity: Float = 1.0f,
    val borderAlpha: Float = 0.20f,
    val borderWidthDp: Float = 1.0f,
    val shadeAlpha: Float = 0.90f,
    val dockAlpha: Float = 0.86f,
    val statusBarAlpha: Float = 0.82f,
    val playButtonWhite: Boolean = true,
    val brightnessWhiteSlider: Boolean = false,
    val shadeHighlightAllTiles: Boolean = false,
    val wallpaperPath: String = "",
    val wallpaperDim: Float = 0.35f,
    val bgGlowStyle: Int = 0, // 0=Сверху, 1=По центру, 2=По краям
    val cardGapDp: Float = 10f,
    val dockPosition: DockPosition = DockPosition.RIGHT,
    val dockPackages: List<String> = emptyList(),
    val gridPreset: GridPreset = GridPreset.G12X6,
    val statusBarItems: Set<StatusBarItem> = DEFAULT_STATUS_BAR_ITEMS,
    val statusBarOrder: List<StatusBarItem> = DEFAULT_STATUS_BAR_ORDER,
    val statusBarLeftOrder: List<StatusBarItem> = DEFAULT_STATUS_BAR_LEFT_ORDER,
    val statusBarRightOrder: List<StatusBarItem> = DEFAULT_STATUS_BAR_RIGHT_ORDER,
    val shadeTilesEnabled: Set<ShadeTileItem> = DEFAULT_SHADE_TILES_ENABLED,
    val shadeTilesOrder: List<ShadeTileItem> = DEFAULT_SHADE_TILES_ORDER,
    val defaultNavPackage: String = "",
    val obdEnabled: Boolean = true,
    val obdEmulationEnabled: Boolean = false,
    val devSimulatePhoneBattery: Boolean = false,
    val voiceWakeEnabled: Boolean = false,
    val voiceWakePhrase: String = "автолаунчер",
    val obdBaudRate: Int = 38400,
    val obdPollIntervalMs: Int = 700,
    val obdUseBtFallback: Boolean = false,
    val obdBtMacAddress: String = "",
    val githubOwner: String = "C0dece",
    val githubRepo: String = "AutoLauncher",
    val gistToken: String = "",
    val immersiveStatusEnabled: Boolean = false,
    val shadeOverlayEnabled: Boolean = true,
    val statusBarTransparentOnHome: Boolean = true,
    val cameraPackages: Set<String> = DEFAULT_CAMERA_PACKAGES,
    val widgetPlacements: List<WidgetPlacement> = defaultPlacements(),
    val customGridEnabled: Boolean = false,
    val pageCount: Int = 2,
    val firstRunCompleted: Boolean = false,
) {
    companion object {
        val DEFAULT_STATUS_BAR_LEFT_ORDER = listOf(
            StatusBarItem.NOTIFICATIONS,
            StatusBarItem.OBD_STATE,
            StatusBarItem.VOLTAGE,
            StatusBarItem.COOLANT,
            StatusBarItem.RPM,
            StatusBarItem.SPEED,
        )
        val DEFAULT_STATUS_BAR_RIGHT_ORDER = listOf(
            StatusBarItem.WEATHER,
            StatusBarItem.PHONE_BATTERY,
            StatusBarItem.BLUETOOTH,
            StatusBarItem.CELLULAR,
            StatusBarItem.WIFI,
            StatusBarItem.VOLUME,
            StatusBarItem.DATE,
            StatusBarItem.CLOCK,
        )
        val DEFAULT_STATUS_BAR_ORDER = DEFAULT_STATUS_BAR_LEFT_ORDER + DEFAULT_STATUS_BAR_RIGHT_ORDER
        val DEFAULT_STATUS_BAR_ITEMS = setOf(
            StatusBarItem.NOTIFICATIONS,
            StatusBarItem.WEATHER,
            StatusBarItem.PHONE_BATTERY,
            StatusBarItem.BLUETOOTH,
            StatusBarItem.CELLULAR,
            StatusBarItem.WIFI,
            StatusBarItem.CLOCK,
        )
        val DEFAULT_SHADE_TILES_ORDER = listOf(
            ShadeTileItem.WIFI,
            ShadeTileItem.BLUETOOTH,
            ShadeTileItem.HOTSPOT,
            ShadeTileItem.MUTE,
            ShadeTileItem.THEME,
            ShadeTileItem.SCREEN_OFF,
            ShadeTileItem.OBD,
            ShadeTileItem.CLEAN_RAM,
        )
        val DEFAULT_SHADE_TILES_ENABLED = DEFAULT_SHADE_TILES_ORDER.toSet()

        val DEFAULT_CAMERA_PACKAGES = setOf(
            "com.syu.rearcamera",
            "com.syu.camera",
            "com.fyt.camera",
            "com.syu.dvr",
        )

        // Оставлены только рабочие, понятные виджеты (остальное удалено из каталога по запросу)
        val WIDGET_CATALOG = listOf(
            WidgetCatalogItem(WidgetType.MAP_HOST, WidgetCategory.GENERAL, "Окно приложения / Карта", "Одно или несколько приложений с панелью", 5, 6),
            WidgetCatalogItem(WidgetType.MEDIA, WidgetCategory.GENERAL, "Музыка и радио", "Адаптивный плеер с выбором источника", 3, 6),
            WidgetCatalogItem(WidgetType.BRIGHTNESS, WidgetCategory.GENERAL, "Яркость", "Анимированный ползунок экрана", 4, 2),
            WidgetCatalogItem(WidgetType.VOLUME, WidgetCategory.GENERAL, "Громкость", "Анимированный ползунок звука", 4, 2),
            WidgetCatalogItem(WidgetType.CONTACT_SHORTCUT, WidgetCategory.GENERAL, "Контакт", "Быстрый звонок в 1 тап", 1, 1),
        )

        fun defaultPlacements(): List<WidgetPlacement> = listOf(
            WidgetPlacement(
                id = "w_map",
                type = WidgetType.MAP_HOST,
                page = 0,
                col = 0,
                row = 0,
                colSpan = 5,
                rowSpan = 6,
            ),
            WidgetPlacement(
                id = "w_media",
                type = WidgetType.MEDIA,
                page = 0,
                col = 5,
                row = 0,
                colSpan = 3,
                rowSpan = 6,
            ),
            WidgetPlacement(
                id = "w_clock",
                type = WidgetType.CLOCK,
                page = 0,
                col = 8,
                row = 0,
                colSpan = 2,
                rowSpan = 2,
            ),
            WidgetPlacement(
                id = "w_weather",
                type = WidgetType.WEATHER,
                page = 0,
                col = 10,
                row = 0,
                colSpan = 2,
                rowSpan = 2,
            ),
            WidgetPlacement(
                id = "w_quick",
                type = WidgetType.QUICK_ACTIONS,
                page = 0,
                col = 8,
                row = 2,
                colSpan = 4,
                rowSpan = 1,
            ),
            WidgetPlacement(
                id = "w_apps_grid",
                type = WidgetType.APP_GRID,
                page = 0,
                col = 8,
                row = 3,
                colSpan = 4,
                rowSpan = 3,
            ),
            // Страница 2 — полноценный экран телеметрии OBD2 (HR15DE)
            WidgetPlacement(
                id = "w_telemetry",
                type = WidgetType.TELEMETRY,
                page = 1,
                col = 0,
                row = 0,
                colSpan = 6,
                rowSpan = 4,
            ),
            WidgetPlacement(
                id = "w_rpm",
                type = WidgetType.OBD_RPM,
                page = 1,
                col = 6,
                row = 0,
                colSpan = 3,
                rowSpan = 2,
            ),
            WidgetPlacement(
                id = "w_coolant",
                type = WidgetType.OBD_COOLANT,
                page = 1,
                col = 9,
                row = 0,
                colSpan = 3,
                rowSpan = 2,
            ),
            WidgetPlacement(
                id = "w_voltage",
                type = WidgetType.OBD_VOLTAGE,
                page = 1,
                col = 6,
                row = 2,
                colSpan = 3,
                rowSpan = 2,
            ),
            WidgetPlacement(
                id = "w_fuel",
                type = WidgetType.OBD_FUEL,
                page = 1,
                col = 9,
                row = 2,
                colSpan = 3,
                rowSpan = 2,
            ),
        )
    }
}
