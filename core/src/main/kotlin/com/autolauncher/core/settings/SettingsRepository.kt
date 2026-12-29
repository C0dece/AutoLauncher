package com.autolauncher.core.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.autolauncher.core.model.DockPosition
import com.autolauncher.core.model.GridPreset
import com.autolauncher.core.model.LauncherSettings
import com.autolauncher.core.model.ShadeTileItem
import com.autolauncher.core.model.StatusBarItem
import com.autolauncher.core.model.ThemeTone
import com.autolauncher.core.model.WidgetPlacement
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.autolauncherDataStore: DataStore<Preferences> by preferencesDataStore(name = "autolauncher_settings")

class SettingsRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val THEME_TONE = stringPreferencesKey("theme_tone")
        val ACCENT_COLOR = longPreferencesKey("accent_color")
        val GLOW_ENABLED = booleanPreferencesKey("glow_enabled")
        val GLOW_INTENSITY = floatPreferencesKey("glow_intensity")
        val CARD_RADIUS = floatPreferencesKey("card_radius")
        val CARD_PADDING = floatPreferencesKey("card_padding")
        val CARD_ALPHA = floatPreferencesKey("card_alpha")
        val CARD_DENSITY = floatPreferencesKey("card_density")
        val BORDER_ALPHA = floatPreferencesKey("border_alpha")
        val BORDER_WIDTH_DP = floatPreferencesKey("border_width_dp")
        val SHADE_ALPHA = floatPreferencesKey("shade_alpha")
        val DOCK_ALPHA = floatPreferencesKey("dock_alpha")
        val STATUS_BAR_ALPHA = floatPreferencesKey("status_bar_alpha")
        val PLAY_BUTTON_WHITE = booleanPreferencesKey("play_button_white")
        val BRIGHTNESS_WHITE_SLIDER = booleanPreferencesKey("white_controls_style")
        val SHADE_HIGHLIGHT_ALL_TILES = booleanPreferencesKey("shade_highlight_all_tiles")
        val WALLPAPER_PATH = stringPreferencesKey("wallpaper_path")
        val WALLPAPER_DIM = floatPreferencesKey("wallpaper_dim")
        val BG_GLOW_STYLE = intPreferencesKey("bg_glow_style")
        val CARD_GAP_DP = floatPreferencesKey("card_gap_dp")
        val DOCK_POSITION = stringPreferencesKey("dock_position")
        val DOCK_PACKAGES = stringPreferencesKey("dock_packages")
        val GRID_PRESET = stringPreferencesKey("grid_preset")
        val STATUS_ITEMS = stringSetPreferencesKey("status_items")
        val STATUS_ORDER = stringPreferencesKey("status_order")
        val STATUS_LEFT_ORDER = stringPreferencesKey("status_left_order")
        val STATUS_RIGHT_ORDER = stringPreferencesKey("status_right_order")
        val SHADE_TILES_ENABLED = stringSetPreferencesKey("shade_tiles_enabled")
        val SHADE_TILES_ORDER = stringPreferencesKey("shade_tiles_order")
        val DEFAULT_NAV_PACKAGE = stringPreferencesKey("default_nav_package")
        val DEFAULT_MEDIA_PACKAGE = stringPreferencesKey("default_media_package")
        val OBD_ENABLED = booleanPreferencesKey("obd_enabled")
        val OBD_EMULATION_ENABLED = booleanPreferencesKey("obd_emulation_enabled")
        val DEV_SIMULATE_PHONE_BATTERY = booleanPreferencesKey("dev_simulate_phone_battery")
        val VOICE_WAKE_ENABLED = booleanPreferencesKey("voice_wake_enabled")
        val VOICE_WAKE_PHRASE = stringPreferencesKey("voice_wake_phrase")
        val OBD_BAUD_RATE = intPreferencesKey("obd_baud_rate")
        val OBD_POLL_INTERVAL = intPreferencesKey("obd_poll_interval")
        val OBD_USE_BT_FALLBACK = booleanPreferencesKey("obd_use_bt_fallback")
        val OBD_BT_MAC = stringPreferencesKey("obd_bt_mac")
        val GITHUB_OWNER = stringPreferencesKey("github_owner")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
        val GIST_TOKEN = stringPreferencesKey("gist_token")
        val IMMERSIVE_STATUS = booleanPreferencesKey("immersive_status")
        val SHADE_OVERLAY = booleanPreferencesKey("shade_overlay")
        val STATUS_BAR_TRANSPARENT_HOME = booleanPreferencesKey("status_bar_transparent_home")
        val CAMERA_PACKAGES = stringSetPreferencesKey("camera_packages")
        val WIDGET_PLACEMENTS = stringPreferencesKey("widget_placements")
        val CUSTOM_GRID_ENABLED = booleanPreferencesKey("custom_grid_enabled")
        val PAGE_COUNT = intPreferencesKey("page_count")
        val FIRST_RUN_COMPLETED = booleanPreferencesKey("first_run_completed")
    }

    val settings: Flow<LauncherSettings> = context.autolauncherDataStore.data.map(::mapPrefs)

    suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        context.autolauncherDataStore.edit { prefs ->
            val current = mapPrefs(prefs)
            val updated = transform(current)
            prefs[Keys.THEME_TONE] = updated.themeTone.name
            prefs[Keys.ACCENT_COLOR] = updated.accentColorHex
            prefs[Keys.GLOW_ENABLED] = updated.glowEnabled
            prefs[Keys.GLOW_INTENSITY] = updated.glowIntensity.coerceIn(0f, 0.5f)
            prefs[Keys.CARD_RADIUS] = updated.cardRadiusDp.coerceIn(4f, 32f)
            prefs[Keys.CARD_PADDING] = updated.cardPaddingDp.coerceIn(4f, 24f)
            prefs[Keys.CARD_ALPHA] = updated.cardAlpha.coerceIn(0.45f, 1.0f)
            prefs[Keys.CARD_DENSITY] = updated.cardDensity.coerceIn(0.75f, 1.25f)
            prefs[Keys.BORDER_ALPHA] = updated.borderAlpha.coerceIn(0.0f, 0.50f)
            prefs[Keys.BORDER_WIDTH_DP] = updated.borderWidthDp.coerceIn(0.0f, 2.0f)
            prefs[Keys.SHADE_ALPHA] = updated.shadeAlpha.coerceIn(0.55f, 1.0f)
            prefs[Keys.DOCK_ALPHA] = updated.dockAlpha.coerceIn(0.50f, 1.0f)
            prefs[Keys.STATUS_BAR_ALPHA] = updated.statusBarAlpha.coerceIn(0.40f, 1.0f)
            prefs[Keys.PLAY_BUTTON_WHITE] = updated.playButtonWhite
            prefs[Keys.BRIGHTNESS_WHITE_SLIDER] = updated.brightnessWhiteSlider
            prefs[Keys.SHADE_HIGHLIGHT_ALL_TILES] = updated.shadeHighlightAllTiles
            prefs[Keys.WALLPAPER_PATH] = updated.wallpaperPath
            prefs[Keys.WALLPAPER_DIM] = updated.wallpaperDim.coerceIn(0.0f, 0.85f)
            prefs[Keys.BG_GLOW_STYLE] = updated.bgGlowStyle.coerceIn(0, 2)
            prefs[Keys.CARD_GAP_DP] = updated.cardGapDp.coerceIn(4f, 20f)
            prefs[Keys.DOCK_POSITION] = updated.dockPosition.name
            prefs[Keys.DOCK_PACKAGES] = json.encodeToString(updated.dockPackages.distinct().take(6))
            prefs[Keys.GRID_PRESET] = updated.gridPreset.name
            prefs[Keys.STATUS_ITEMS] = updated.statusBarItems.map { it.name }.toSet()
            prefs[Keys.STATUS_ORDER] = json.encodeToString(updated.statusBarOrder.map { it.name })
            prefs[Keys.STATUS_LEFT_ORDER] = json.encodeToString(updated.statusBarLeftOrder.map { it.name })
            prefs[Keys.STATUS_RIGHT_ORDER] = json.encodeToString(updated.statusBarRightOrder.map { it.name })
            prefs[Keys.SHADE_TILES_ENABLED] = updated.shadeTilesEnabled.map { it.name }.toSet()
            prefs[Keys.SHADE_TILES_ORDER] = json.encodeToString(updated.shadeTilesOrder.map { it.name })
            prefs[Keys.DEFAULT_NAV_PACKAGE] = updated.defaultNavPackage
            prefs[Keys.DEFAULT_MEDIA_PACKAGE] = updated.defaultMediaPackage
            prefs[Keys.OBD_ENABLED] = updated.obdEnabled
            prefs[Keys.OBD_EMULATION_ENABLED] = updated.obdEmulationEnabled
            prefs[Keys.DEV_SIMULATE_PHONE_BATTERY] = updated.devSimulatePhoneBattery
            prefs[Keys.VOICE_WAKE_ENABLED] = updated.voiceWakeEnabled
            prefs[Keys.VOICE_WAKE_PHRASE] = updated.voiceWakePhrase.trim().ifEmpty { "автолаунчер" }
            prefs[Keys.OBD_BAUD_RATE] = updated.obdBaudRate
            prefs[Keys.OBD_POLL_INTERVAL] = updated.obdPollIntervalMs.coerceIn(500, 1000)
            prefs[Keys.OBD_USE_BT_FALLBACK] = updated.obdUseBtFallback
            prefs[Keys.OBD_BT_MAC] = updated.obdBtMacAddress.trim()
            prefs[Keys.GITHUB_OWNER] = updated.githubOwner.trim()
            prefs[Keys.GITHUB_REPO] = updated.githubRepo.trim()
            prefs[Keys.GIST_TOKEN] = updated.gistToken.trim()
            prefs[Keys.IMMERSIVE_STATUS] = updated.immersiveStatusEnabled
            prefs[Keys.SHADE_OVERLAY] = updated.shadeOverlayEnabled
            prefs[Keys.STATUS_BAR_TRANSPARENT_HOME] = updated.statusBarTransparentOnHome
            prefs[Keys.CAMERA_PACKAGES] = updated.cameraPackages
            prefs[Keys.WIDGET_PLACEMENTS] = json.encodeToString(updated.widgetPlacements)
            prefs[Keys.CUSTOM_GRID_ENABLED] = updated.customGridEnabled
            prefs[Keys.PAGE_COUNT] = updated.pageCount.coerceIn(1, 8)
            prefs[Keys.FIRST_RUN_COMPLETED] = updated.firstRunCompleted
        }
    }

    private fun mapPrefs(prefs: Preferences): LauncherSettings {
        val default = LauncherSettings()
        val tone = prefs[Keys.THEME_TONE]?.let { runCatching { ThemeTone.valueOf(it) }.getOrNull() } ?: default.themeTone
        val dock = prefs[Keys.DOCK_POSITION]?.let { runCatching { DockPosition.valueOf(it) }.getOrNull() } ?: default.dockPosition
        val dockPkgs = prefs[Keys.DOCK_PACKAGES]?.let { raw ->
            runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()
        } ?: default.dockPackages
        val grid = prefs[Keys.GRID_PRESET]?.let { runCatching { GridPreset.valueOf(it) }.getOrNull() } ?: default.gridPreset
        val statusItems = prefs[Keys.STATUS_ITEMS]
            ?.mapNotNull { runCatching { StatusBarItem.valueOf(it) }.getOrNull() }
            ?.toSet()
            ?: default.statusBarItems
        val statusOrder = prefs[Keys.STATUS_ORDER]
            ?.let { raw -> runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull() }
            ?.mapNotNull { runCatching { StatusBarItem.valueOf(it) }.getOrNull() }
            ?.distinct()
            ?.let { parsed -> parsed + LauncherSettings.DEFAULT_STATUS_BAR_ORDER.filterNot { it in parsed } }
            ?: default.statusBarOrder
        val rawLeft = prefs[Keys.STATUS_LEFT_ORDER]
            ?.let { raw -> runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull() }
            ?.mapNotNull { runCatching { StatusBarItem.valueOf(it) }.getOrNull() }
            ?.distinct()
        val rawRight = prefs[Keys.STATUS_RIGHT_ORDER]
            ?.let { raw -> runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull() }
            ?.mapNotNull { runCatching { StatusBarItem.valueOf(it) }.getOrNull() }
            ?.distinct()
        val statusLeftOrder: List<StatusBarItem>
        val statusRightOrder: List<StatusBarItem>
        if (rawLeft != null || rawRight != null) {
            val leftBase = rawLeft ?: emptyList()
            val rightBase = (rawRight ?: emptyList()).filterNot { it in leftBase }
            val assigned = (leftBase + rightBase).toSet()
            statusLeftOrder = leftBase + LauncherSettings.DEFAULT_STATUS_BAR_LEFT_ORDER.filterNot { it in assigned }
            statusRightOrder = rightBase + LauncherSettings.DEFAULT_STATUS_BAR_RIGHT_ORDER.filterNot { it in assigned }
        } else {
            statusLeftOrder = default.statusBarLeftOrder
            statusRightOrder = default.statusBarRightOrder
        }
        val shadeTilesEnabled = prefs[Keys.SHADE_TILES_ENABLED]
            ?.mapNotNull { runCatching { ShadeTileItem.valueOf(it) }.getOrNull() }
            ?.toSet()
            ?: default.shadeTilesEnabled
        val shadeTilesOrder = prefs[Keys.SHADE_TILES_ORDER]
            ?.let { raw -> runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull() }
            ?.mapNotNull { runCatching { ShadeTileItem.valueOf(it) }.getOrNull() }
            ?.distinct()
            ?.let { parsed -> parsed + LauncherSettings.DEFAULT_SHADE_TILES_ORDER.filterNot { it in parsed } }
            ?: default.shadeTilesOrder
        val placements = prefs[Keys.WIDGET_PLACEMENTS]?.let { raw ->
            runCatching { json.decodeFromString<List<WidgetPlacement>>(raw) }.getOrNull()
        }?.filterNot { it.type == com.autolauncher.core.model.WidgetType.QUICK_ACTIONS }
            ?: default.widgetPlacements

        return LauncherSettings(
            themeTone = tone,
            accentColorHex = prefs[Keys.ACCENT_COLOR] ?: default.accentColorHex,
            glowEnabled = prefs[Keys.GLOW_ENABLED] ?: default.glowEnabled,
            glowIntensity = prefs[Keys.GLOW_INTENSITY] ?: default.glowIntensity,
            cardRadiusDp = prefs[Keys.CARD_RADIUS] ?: default.cardRadiusDp,
            cardPaddingDp = prefs[Keys.CARD_PADDING] ?: default.cardPaddingDp,
            cardAlpha = prefs[Keys.CARD_ALPHA] ?: default.cardAlpha,
            cardDensity = prefs[Keys.CARD_DENSITY] ?: default.cardDensity,
            borderAlpha = prefs[Keys.BORDER_ALPHA] ?: default.borderAlpha,
            borderWidthDp = prefs[Keys.BORDER_WIDTH_DP] ?: default.borderWidthDp,
            shadeAlpha = prefs[Keys.SHADE_ALPHA] ?: default.shadeAlpha,
            dockAlpha = prefs[Keys.DOCK_ALPHA] ?: default.dockAlpha,
            statusBarAlpha = prefs[Keys.STATUS_BAR_ALPHA] ?: default.statusBarAlpha,
            playButtonWhite = prefs[Keys.PLAY_BUTTON_WHITE] ?: default.playButtonWhite,
            brightnessWhiteSlider = prefs[Keys.BRIGHTNESS_WHITE_SLIDER] ?: default.brightnessWhiteSlider,
            shadeHighlightAllTiles = prefs[Keys.SHADE_HIGHLIGHT_ALL_TILES] ?: default.shadeHighlightAllTiles,
            wallpaperPath = prefs[Keys.WALLPAPER_PATH] ?: default.wallpaperPath,
            wallpaperDim = prefs[Keys.WALLPAPER_DIM] ?: default.wallpaperDim,
            bgGlowStyle = prefs[Keys.BG_GLOW_STYLE] ?: default.bgGlowStyle,
            cardGapDp = prefs[Keys.CARD_GAP_DP] ?: default.cardGapDp,
            dockPosition = dock,
            dockPackages = dockPkgs,
            gridPreset = grid,
            statusBarItems = statusItems,
            statusBarOrder = statusOrder,
            statusBarLeftOrder = statusLeftOrder,
            statusBarRightOrder = statusRightOrder,
            shadeTilesEnabled = shadeTilesEnabled,
            shadeTilesOrder = shadeTilesOrder,
            defaultNavPackage = prefs[Keys.DEFAULT_NAV_PACKAGE] ?: default.defaultNavPackage,
            defaultMediaPackage = prefs[Keys.DEFAULT_MEDIA_PACKAGE] ?: default.defaultMediaPackage,
            obdEnabled = prefs[Keys.OBD_ENABLED] ?: default.obdEnabled,
            obdEmulationEnabled = prefs[Keys.OBD_EMULATION_ENABLED] ?: default.obdEmulationEnabled,
            devSimulatePhoneBattery = prefs[Keys.DEV_SIMULATE_PHONE_BATTERY] ?: default.devSimulatePhoneBattery,
            voiceWakeEnabled = prefs[Keys.VOICE_WAKE_ENABLED] ?: default.voiceWakeEnabled,
            voiceWakePhrase = prefs[Keys.VOICE_WAKE_PHRASE] ?: default.voiceWakePhrase,
            obdBaudRate = prefs[Keys.OBD_BAUD_RATE] ?: default.obdBaudRate,
            obdPollIntervalMs = prefs[Keys.OBD_POLL_INTERVAL] ?: default.obdPollIntervalMs,
            obdUseBtFallback = prefs[Keys.OBD_USE_BT_FALLBACK] ?: default.obdUseBtFallback,
            obdBtMacAddress = prefs[Keys.OBD_BT_MAC] ?: default.obdBtMacAddress,
            githubOwner = prefs[Keys.GITHUB_OWNER] ?: default.githubOwner,
            githubRepo = prefs[Keys.GITHUB_REPO] ?: default.githubRepo,
            gistToken = prefs[Keys.GIST_TOKEN] ?: default.gistToken,
            immersiveStatusEnabled = prefs[Keys.IMMERSIVE_STATUS] ?: default.immersiveStatusEnabled,
            shadeOverlayEnabled = prefs[Keys.SHADE_OVERLAY] ?: default.shadeOverlayEnabled,
            statusBarTransparentOnHome = prefs[Keys.STATUS_BAR_TRANSPARENT_HOME] ?: default.statusBarTransparentOnHome,
            cameraPackages = prefs[Keys.CAMERA_PACKAGES] ?: default.cameraPackages,
            widgetPlacements = placements,
            customGridEnabled = prefs[Keys.CUSTOM_GRID_ENABLED] ?: default.customGridEnabled,
            pageCount = (prefs[Keys.PAGE_COUNT] ?: default.pageCount).coerceIn(1, 8),
            firstRunCompleted = prefs[Keys.FIRST_RUN_COMPLETED] ?: default.firstRunCompleted,
        )
    }
}
