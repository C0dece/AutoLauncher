package com.autolauncher.core.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.autolauncher.core.model.LauncherSettings
import com.autolauncher.core.model.ThemeTone

@Immutable
data class AutoLauncherStyle(
    val tone: ThemeTone = ThemeTone.GRAPHITE,
    val accent: Color = Color(0xFF38BDF8),
    val background: Color = Color(0xFF0F1115),
    val backgroundBottom: Color = Color(0xFF141820),
    val surface: Color = Color(0xFF181C24),
    val elevated: Color = Color(0xFF1B1F27),
    val subTile: Color = Color(0x0DFFFFFF),
    val border: Color = Color(0x17FFFFFF),
    val borderSubtle: Color = Color(0x12FFFFFF),
    val textPrimary: Color = Color(0xFFF8FAFC),
    val textSecondary: Color = Color(0xFF94A3B8),
    val textMuted: Color = Color(0xFF64748B),
    val success: Color = Color(0xFF34D399),
    val warning: Color = Color(0xFFFBBF24),
    val error: Color = Color(0xFFF87171),
    val pillBg: Color = Color(0x17FFFFFF),
    val glowPrimary: Color = Color(0xFF38BDF8),
    val glowSecondary: Color = Color(0xFF141820),
    val cardAlpha: Float = 0.72f,
    val cardRadius: Dp = 20.dp,
    val cardPadding: Dp = 12.dp,
    val cardDensity: Float = 1.0f,
    val glowEnabled: Boolean = true,
    val glowIntensity: Float = 0.14f,
    val borderAlpha: Float = 0.20f,
    val borderWidthDp: Float = 1.0f,
    val shadeAlpha: Float = 0.90f,
    val dockAlpha: Float = 0.84f,
    val statusBarAlpha: Float = 0.80f,
    val playButtonWhite: Boolean = true,
    val brightnessWhiteSlider: Boolean = false,
    val shadeHighlightAllTiles: Boolean = false,
    val wallpaperPath: String = "",
    val wallpaperDim: Float = 0.35f,
    val bgGlowStyle: Int = 0,
    val cardGap: Dp = 10.dp,
) {
    val isLight: Boolean
        get() = tone == ThemeTone.LIGHT

    /** Универсальная полупрозрачная стеклянная пластина (Smoky Frosted Glass). */
    val glassSurface: Color
        get() = surface.copy(alpha = if (isLight) cardAlpha.coerceAtLeast(0.76f) else (cardAlpha * 0.84f).coerceIn(0.40f, 0.92f))

    val glassTop: Color
        get() = if (isLight) {
            Color.White.copy(alpha = cardAlpha.coerceAtLeast(0.84f))
        } else {
            elevated.copy(alpha = (cardAlpha * 0.90f).coerceIn(0.38f, 0.92f))
        }

    val glassBottom: Color
        get() = if (isLight) {
            surface.copy(alpha = cardAlpha.coerceAtLeast(0.70f))
        } else {
            surface.copy(alpha = (cardAlpha * 0.84f).coerceIn(0.34f, 0.88f))
        }

    val shadeBgBrush: Brush
        get() = if (isLight) {
            Brush.verticalGradient(
                0.0f to Color(0xFFF8FAFC),
                0.18f to Color(0xFFF8FAFC).copy(alpha = shadeAlpha.coerceIn(0.75f, 1f)),
                1.0f to Color(0xFFE2E8F0).copy(alpha = (shadeAlpha * 0.96f).coerceIn(0.70f, 1f)),
            )
        } else {
            // Верхняя кромка плотная, чтобы системный StatusBar никогда не просвечивал сквозь шторку
            Brush.verticalGradient(
                0.0f to elevated.copy(alpha = 0.99f),
                0.16f to elevated.copy(alpha = shadeAlpha.coerceIn(0.58f, 1f)),
                1.0f to background.copy(alpha = (shadeAlpha * 0.96f).coerceIn(0.55f, 1f)),
            )
        }

    val dockBgBrush: Brush
        get() = if (isLight) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFF1F5F9).copy(alpha = dockAlpha.coerceIn(0.55f, 1f)),
                    Color(0xFFE2E8F0).copy(alpha = dockAlpha.coerceIn(0.55f, 1f)),
                ),
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    surface.copy(alpha = dockAlpha.coerceIn(0.50f, 1f)),
                    background.copy(alpha = dockAlpha.coerceIn(0.50f, 1f)),
                ),
            )
        }

    val statusBarBgColor: Color
        get() = if (isLight) {
            Color(0xFFF1F5F9).copy(alpha = statusBarAlpha.coerceIn(0.45f, 1f))
        } else {
            background.copy(alpha = statusBarAlpha.coerceIn(0.40f, 1f))
        }

    val playButtonBg: Color
        get() = when {
            playButtonWhite && !isLight -> Color.White
            playButtonWhite && isLight -> Color(0xFF0F172A)
            else -> accent
        }

    val playButtonTint: Color
        get() = when {
            playButtonWhite && !isLight -> Color(0xFF0F172A)
            playButtonWhite && isLight -> Color.White
            else -> onAccent
        }

    /**
     * Контрастный цвет текста/иконок поверх [accent] (например, тёмный для «Матового белого» акцента).
     */
    val onAccent: Color
        get() {
            val lum = 0.2126f * accent.red + 0.7152f * accent.green + 0.0722f * accent.blue
            return if (lum > 0.55f) Color(0xFF0F172A) else Color.White
        }

    val isLightAccent: Boolean
        get() = (0.2126f * accent.red + 0.7152f * accent.green + 0.0722f * accent.blue) > 0.55f

    val glassBorderBrush: Brush
        get() = if (isLight) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = (borderAlpha * 2.5f).coerceIn(0f, 0.95f)),
                    Color(0xFF64748B).copy(alpha = borderAlpha.coerceIn(0f, 0.45f)),
                ),
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = borderAlpha.coerceIn(0f, 0.55f)),
                    Color.White.copy(alpha = (borderAlpha * 0.70f).coerceIn(0f, 0.40f)),
                ),
            )
        }
}

/**
 * Android 10+ совместимый модификатор дымчатого матового стекла (Smoky Frosted Glass):
 * единая настраиваемая прозрачность, рамка (borderAlpha/borderWidthDp) и цветной tint.
 */
fun Modifier.autoLauncherGlass(
    style: AutoLauncherStyle,
    radius: Dp = style.cardRadius,
    elevated: Boolean = false,
    tint: Color? = null,
    borderWidth: Dp = style.borderWidthDp.dp,
    alphaScale: Float = 1f,
): Modifier {
    val shape = RoundedCornerShape(radius)
    val baseTop = when {
        tint != null -> tint.copy(alpha = if (style.isLight) 0.24f else 0.92f)
        elevated && !style.isLight -> Color.White.copy(alpha = (0.09f * alphaScale).coerceIn(0.05f, 0.16f))
        elevated && style.isLight -> Color.White.copy(alpha = 0.92f)
        else -> style.glassTop.copy(alpha = (style.glassTop.alpha * alphaScale).coerceIn(0.25f, 0.96f))
    }
    val baseBottom = when {
        tint != null -> tint.copy(alpha = if (style.isLight) 0.16f else 0.82f)
        elevated && !style.isLight -> Color.White.copy(alpha = (0.06f * alphaScale).coerceIn(0.03f, 0.12f))
        elevated && style.isLight -> Color(0xFFF1F5F9).copy(alpha = 0.78f)
        else -> style.glassBottom.copy(alpha = (style.glassBottom.alpha * alphaScale).coerceIn(0.22f, 0.94f))
    }
    val drawBorder = borderWidth.value > 0.05f && (tint != null || style.borderAlpha > 0.01f)
    val borderBrush = if (tint != null) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.28f),
                tint.copy(alpha = 0.65f),
            ),
        )
    } else {
        style.glassBorderBrush
    }
    return this
        .clip(shape)
        .background(Brush.verticalGradient(colors = listOf(baseTop, baseBottom)))
        .then(if (drawBorder) Modifier.border(borderWidth, borderBrush, shape) else Modifier)
}

val LocalAutoLauncherStyle = staticCompositionLocalOf { AutoLauncherStyle() }

private fun styleFor(settings: LauncherSettings): AutoLauncherStyle {
    val accent = Color(settings.accentColorHex)
    val alpha = settings.cardAlpha.coerceIn(0.45f, 1.0f)
    val base = when (settings.themeTone) {
        ThemeTone.GRAPHITE -> AutoLauncherStyle(
            tone = ThemeTone.GRAPHITE,
            accent = accent,
            background = Color(0xFF131A24),
            backgroundBottom = Color(0xFF1B232F),
            surface = Color(0xFF202834),
            elevated = Color(0xFF2B3544),
            subTile = Color(0x14FFFFFF),
            border = Color(0x28FFFFFF),
            borderSubtle = Color(0x1FFFFFFF),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFFA6B2C3),
            textMuted = Color(0xFF728095),
            success = Color(0xFF34D399),
            warning = Color(0xFFFBBF24),
            error = Color(0xFFF87171),
            pillBg = Color(0x1CFFFFFF),
            glowPrimary = Color(0xFF38BDF8),
            glowSecondary = Color(0xFF475569),
            cardAlpha = alpha,
            cardRadius = settings.cardRadiusDp.dp,
            cardPadding = settings.cardPaddingDp.dp,
            cardDensity = settings.cardDensity,
            glowEnabled = settings.glowEnabled,
            glowIntensity = settings.glowIntensity,
        )

        ThemeTone.AURORA -> AutoLauncherStyle(
            tone = ThemeTone.AURORA,
            accent = Color(0xFF2DD4BF),
            background = Color(0xFF060E14),
            surface = Color(0xFF121C26),
            elevated = Color(0xFF1A2835),
            border = Color(0x1A99F6E4),
            textPrimary = Color(0xFFF0FDFA),
            textSecondary = Color(0xFF8AB5B0),
            glowPrimary = Color(0xFF0D9488),
            glowSecondary = Color(0xFF2563EB),
            cardAlpha = alpha,
            cardRadius = settings.cardRadiusDp.dp,
            cardPadding = settings.cardPaddingDp.dp,
            cardDensity = settings.cardDensity,
            glowEnabled = settings.glowEnabled,
            glowIntensity = settings.glowIntensity,
        )

        ThemeTone.TITANIUM -> AutoLauncherStyle(
            tone = ThemeTone.TITANIUM,
            accent = Color(0xFFF59E0B),
            background = Color(0xFF0C0D10),
            surface = Color(0xFF1C1E23),
            elevated = Color(0xFF272A31),
            border = Color(0x1AFFFFFF),
            textPrimary = Color(0xFFF6F7F9),
            textSecondary = Color(0xFFA0A5B0),
            glowPrimary = Color(0xFFB45309),
            glowSecondary = Color(0xFF334155),
            cardAlpha = alpha,
            cardRadius = settings.cardRadiusDp.dp,
            cardPadding = settings.cardPaddingDp.dp,
            cardDensity = settings.cardDensity,
            glowEnabled = settings.glowEnabled,
            glowIntensity = settings.glowIntensity,
        )

        ThemeTone.DARK -> AutoLauncherStyle(
            tone = ThemeTone.DARK,
            accent = accent,
            background = Color(0xFF050608),
            surface = Color(0xFF111318),
            elevated = Color(0xFF1B1F27),
            border = Color(0x14FFFFFF),
            textPrimary = Color(0xFFF3F5F8),
            textSecondary = Color(0xFF8B95A7),
            glowPrimary = Color(0xFF1E293B),
            glowSecondary = Color(0xFF0F172A),
            cardAlpha = alpha,
            cardRadius = settings.cardRadiusDp.dp,
            cardPadding = settings.cardPaddingDp.dp,
            cardDensity = settings.cardDensity,
            glowEnabled = settings.glowEnabled,
            glowIntensity = settings.glowIntensity,
        )

        ThemeTone.MIDNIGHT -> AutoLauncherStyle(
            tone = ThemeTone.MIDNIGHT,
            accent = accent,
            background = Color(0xFF0A0F1E),
            backgroundBottom = Color(0xFF111A33),
            surface = Color(0xFF16203B),
            elevated = Color(0xFF1F2C4D),
            border = Color(0x2493C5FD),
            textPrimary = Color(0xFFF1F5FF),
            textSecondary = Color(0xFF9FB4D6),
            glowPrimary = Color(0xFF3B82F6),
            glowSecondary = Color(0xFF1E3A8A),
            cardAlpha = alpha,
            cardRadius = settings.cardRadiusDp.dp,
            cardPadding = settings.cardPaddingDp.dp,
            cardDensity = settings.cardDensity,
            glowEnabled = settings.glowEnabled,
            glowIntensity = settings.glowIntensity,
        )

        ThemeTone.FOREST -> AutoLauncherStyle(
            tone = ThemeTone.FOREST,
            accent = accent,
            background = Color(0xFF0A1412),
            backgroundBottom = Color(0xFF11211D),
            surface = Color(0xFF162A25),
            elevated = Color(0xFF1F3831),
            border = Color(0x246EE7B7),
            textPrimary = Color(0xFFF0FDF4),
            textSecondary = Color(0xFF98BEB2),
            glowPrimary = Color(0xFF10B981),
            glowSecondary = Color(0xFF065F46),
            cardAlpha = alpha,
            cardRadius = settings.cardRadiusDp.dp,
            cardPadding = settings.cardPaddingDp.dp,
            cardDensity = settings.cardDensity,
            glowEnabled = settings.glowEnabled,
            glowIntensity = settings.glowIntensity,
        )

        ThemeTone.BURGUNDY -> AutoLauncherStyle(
            tone = ThemeTone.BURGUNDY,
            accent = accent,
            background = Color(0xFF160B10),
            backgroundBottom = Color(0xFF24111A),
            surface = Color(0xFF2B1620),
            elevated = Color(0xFF381D2A),
            border = Color(0x24FDA4AF),
            textPrimary = Color(0xFFFFF1F2),
            textSecondary = Color(0xFFC9A0AD),
            glowPrimary = Color(0xFFE11D48),
            glowSecondary = Color(0xFF881337),
            cardAlpha = alpha,
            cardRadius = settings.cardRadiusDp.dp,
            cardPadding = settings.cardPaddingDp.dp,
            cardDensity = settings.cardDensity,
            glowEnabled = settings.glowEnabled,
            glowIntensity = settings.glowIntensity,
        )

        ThemeTone.AMOLED -> AutoLauncherStyle(
            tone = ThemeTone.AMOLED,
            accent = accent,
            background = Color(0xFF000000),
            backgroundBottom = Color(0xFF050608),
            surface = Color(0xFF0B0D11),
            elevated = Color(0xFF14181F),
            border = Color(0x1EFFFFFF),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFF94A3B8),
            glowPrimary = Color(0xFF1E293B),
            glowSecondary = Color(0xFF0F172A),
            cardAlpha = alpha,
            cardRadius = settings.cardRadiusDp.dp,
            cardPadding = settings.cardPaddingDp.dp,
            cardDensity = settings.cardDensity,
            glowEnabled = settings.glowEnabled,
            glowIntensity = settings.glowIntensity,
        )

        ThemeTone.LIGHT -> AutoLauncherStyle(
            tone = ThemeTone.LIGHT,
            accent = accent,
            background = Color(0xFFE6EAF1),
            backgroundBottom = Color(0xFFDDE3EC),
            surface = Color(0xFFF8FAFC),
            elevated = Color(0xFFFFFFFF),
            subTile = Color(0x0D0F172A),
            border = Color(0xFFD0D7E2),
            borderSubtle = Color(0x180F172A),
            textPrimary = Color(0xFF111827),
            textSecondary = Color(0xFF556070),
            textMuted = Color(0xFF6B7280),
            pillBg = Color(0x120F172A),
            glowPrimary = Color(0xFFBFDBFE),
            glowSecondary = Color(0xFFCBD5E1),
            cardAlpha = alpha,
            cardRadius = settings.cardRadiusDp.dp,
            cardPadding = settings.cardPaddingDp.dp,
            cardDensity = settings.cardDensity,
            glowEnabled = settings.glowEnabled,
            glowIntensity = settings.glowIntensity,
        )
    }
    return base.copy(
        borderAlpha = settings.borderAlpha.coerceIn(0f, 0.50f),
        borderWidthDp = settings.borderWidthDp.coerceIn(0f, 2f),
        shadeAlpha = settings.shadeAlpha.coerceIn(0.55f, 1f),
        dockAlpha = settings.dockAlpha.coerceIn(0.50f, 1f),
        statusBarAlpha = settings.statusBarAlpha.coerceIn(0.40f, 1f),
        playButtonWhite = settings.playButtonWhite,
        brightnessWhiteSlider = settings.brightnessWhiteSlider,
        shadeHighlightAllTiles = settings.shadeHighlightAllTiles,
        wallpaperPath = settings.wallpaperPath,
        wallpaperDim = settings.wallpaperDim.coerceIn(0f, 0.85f),
        bgGlowStyle = settings.bgGlowStyle.coerceIn(0, 2),
        cardGap = settings.cardGapDp.coerceIn(4f, 20f).dp,
    )
}

private fun colorSchemeFor(style: AutoLauncherStyle): ColorScheme =
    if (style.tone == ThemeTone.LIGHT) {
        lightColorScheme(
            primary = style.accent,
            onPrimary = style.onAccent,
            background = style.background,
            onBackground = style.textPrimary,
            surface = style.surface,
            onSurface = style.textPrimary,
            surfaceVariant = style.elevated,
            onSurfaceVariant = style.textSecondary,
            outline = style.border,
        )
    } else {
        darkColorScheme(
            primary = style.accent,
            onPrimary = style.onAccent,
            background = style.background,
            onBackground = style.textPrimary,
            surface = style.surface,
            onSurface = style.textPrimary,
            surfaceVariant = style.elevated,
            onSurfaceVariant = style.textSecondary,
            outline = style.border,
        )
    }

private val TightPlatformStyle = PlatformTextStyle(includeFontPadding = false)

private fun Typography.withTightMetrics(): Typography = copy(
    displayLarge = displayLarge.merge(TextStyle(platformStyle = TightPlatformStyle)),
    displayMedium = displayMedium.merge(TextStyle(platformStyle = TightPlatformStyle)),
    displaySmall = displaySmall.merge(TextStyle(platformStyle = TightPlatformStyle)),
    headlineLarge = headlineLarge.merge(TextStyle(platformStyle = TightPlatformStyle)),
    headlineMedium = headlineMedium.merge(TextStyle(platformStyle = TightPlatformStyle)),
    headlineSmall = headlineSmall.merge(TextStyle(platformStyle = TightPlatformStyle)),
    titleLarge = titleLarge.merge(TextStyle(platformStyle = TightPlatformStyle)),
    titleMedium = titleMedium.merge(TextStyle(platformStyle = TightPlatformStyle)),
    titleSmall = titleSmall.merge(TextStyle(platformStyle = TightPlatformStyle)),
    bodyLarge = bodyLarge.merge(TextStyle(platformStyle = TightPlatformStyle)),
    bodyMedium = bodyMedium.merge(TextStyle(platformStyle = TightPlatformStyle)),
    bodySmall = bodySmall.merge(TextStyle(platformStyle = TightPlatformStyle)),
    labelLarge = labelLarge.merge(TextStyle(platformStyle = TightPlatformStyle)),
    labelMedium = labelMedium.merge(TextStyle(platformStyle = TightPlatformStyle)),
    labelSmall = labelSmall.merge(TextStyle(platformStyle = TightPlatformStyle)),
)

private val AutoLauncherTypography = Typography().withTightMetrics()

@Composable
fun AutoLauncherTheme(
    settings: LauncherSettings,
    content: @Composable () -> Unit,
) {
    val style = styleFor(settings)
    CompositionLocalProvider(LocalAutoLauncherStyle provides style) {
        MaterialTheme(
            colorScheme = colorSchemeFor(style),
            typography = AutoLauncherTypography,
            content = content,
        )
    }
}
