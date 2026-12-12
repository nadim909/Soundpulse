package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.compose.ui.graphics.toArgb

enum class AppThemeStyle(
    val displayName: String,
    val subtitle: String,
    val isDark: Boolean,
    val previewBg: Color,
    val previewSurface: Color,
    val previewPrimary: Color,
    val previewSecondary: Color,
    val glowStart: Color,
    val glowEnd: Color
) {
    AUTO_ARTWORK(
        displayName = "Auto (Song Art)",
        subtitle = "Adapts to active track art",
        isDark = true,
        previewBg = ObsidianBg,
        previewSurface = Color(0xFF1A1530),
        previewPrimary = Color(0xFFFF4D8D),
        previewSecondary = Color(0xFF22D3EE),
        glowStart = Color(0xFFFF4D8D),
        glowEnd = Color(0xFF22D3EE)
    ),
    CRIMSON_PULSE(
        displayName = "Crimson Noir",
        subtitle = "Obsidian & neon crimson",
        isDark = true,
        previewBg = ObsidianBg,
        previewSurface = ObsidianContainer,
        previewPrimary = PulseCrimson,
        previewSecondary = PulseCyan,
        glowStart = PulseCrimson,
        glowEnd = PulseCyan
    ),
    ACID_LIME(
        displayName = "Acid Lime",
        subtitle = "Pitch noir & electric lime",
        isDark = true,
        previewBg = AcidBg,
        previewSurface = AcidContainer,
        previewPrimary = AcidPrimary,
        previewSecondary = AcidSecondary,
        glowStart = AcidGlowStart,
        glowEnd = AcidGlowEnd
    ),
    WARM_EMBER(
        displayName = "Warm Ember",
        subtitle = "Deep teal & amber glow",
        isDark = true,
        previewBg = EmberBg,
        previewSurface = EmberContainer,
        previewPrimary = EmberPrimary,
        previewSecondary = EmberSecondary,
        glowStart = EmberGlowStart,
        glowEnd = EmberGlowEnd
    ),
    FROST_GLASS(
        displayName = "Frost Glass",
        subtitle = "Frosted cloud & sky blue",
        isDark = false,
        previewBg = FrostBg,
        previewSurface = FrostContainer,
        previewPrimary = FrostPrimary,
        previewSecondary = FrostSecondary,
        glowStart = FrostGlowStart,
        glowEnd = FrostGlowEnd
    ),
    CLEAN_LIGHT(
        displayName = "Daylight",
        subtitle = "Crisp white & studio red",
        isDark = false,
        previewBg = LightBg,
        previewSurface = LightSurface,
        previewPrimary = LightCrimson,
        previewSecondary = LightTeal,
        glowStart = LightCrimson,
        glowEnd = LightTeal
    );

    companion object {
        fun fromRaw(raw: String?, darkFallback: Boolean = true): AppThemeStyle {
            if (!raw.isNullOrBlank()) {
                entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let { return it }
            }
            return if (darkFallback) CRIMSON_PULSE else FROST_GLASS
        }
    }
}

val LocalPulseThemeStyle = staticCompositionLocalOf { AppThemeStyle.CRIMSON_PULSE }
val LocalPlayerGlowEnabled = staticCompositionLocalOf { true }
val LocalPulseGlowColors = staticCompositionLocalOf { PulseCrimson to PulseCyan }

private val SoundPulseDarkScheme = darkColorScheme(
    primary = PulseCrimson,
    onPrimary = PulseOnCrimson,
    primaryContainer = PulseCrimsonContainer,
    onPrimaryContainer = PulseOnDark,
    secondary = PulseCyan,
    onSecondary = PulseOnCyan,
    secondaryContainer = PulseCyanContainer,
    onSecondaryContainer = PulseCyan,
    tertiary = PulseAmber,
    onTertiary = ObsidianBg,
    tertiaryContainer = PulseAmberContainer,
    onTertiaryContainer = PulseAmber,
    background = ObsidianBg,
    onBackground = PulseOnDark,
    surface = ObsidianSurface,
    onSurface = PulseOnDark,
    surfaceVariant = ObsidianContainer,
    onSurfaceVariant = PulseMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurfaceLow,
    surfaceContainer = ObsidianContainer,
    surfaceContainerHigh = ObsidianContainerHigh,
    surfaceContainerHighest = ObsidianContainerHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianContainerHigh,
    error = PulseError,
    onError = ObsidianBg,
    errorContainer = Color(0xFF541822),
    onErrorContainer = Color(0xFFFFDAD9)
)

private val AcidLimeDarkScheme = darkColorScheme(
    primary = AcidPrimary,
    onPrimary = AcidOnPrimary,
    primaryContainer = AcidPrimaryContainer,
    onPrimaryContainer = AcidOnPrimaryContainer,
    secondary = AcidSecondary,
    onSecondary = AcidBg,
    secondaryContainer = AcidSecondaryContainer,
    onSecondaryContainer = Color(0xFFDCE4FF),
    tertiary = AcidTertiary,
    onTertiary = AcidBg,
    tertiaryContainer = AcidTertiaryContainer,
    onTertiaryContainer = Color(0xFFBBF7D0),
    background = AcidBg,
    onBackground = PulseOnDark,
    surface = AcidSurface,
    onSurface = PulseOnDark,
    surfaceVariant = AcidContainer,
    onSurfaceVariant = AcidMuted,
    surfaceContainerLowest = AcidBg,
    surfaceContainerLow = AcidSurfaceLow,
    surfaceContainer = AcidContainer,
    surfaceContainerHigh = AcidContainerHigh,
    surfaceContainerHighest = AcidContainerHighest,
    outline = AcidOutline,
    outlineVariant = AcidContainerHigh,
    error = PulseError,
    onError = AcidBg,
    errorContainer = Color(0xFF4D1A1F),
    onErrorContainer = Color(0xFFFFDAD9)
)

private val WarmEmberDarkScheme = darkColorScheme(
    primary = EmberPrimary,
    onPrimary = EmberOnPrimary,
    primaryContainer = EmberPrimaryContainer,
    onPrimaryContainer = EmberOnPrimaryContainer,
    secondary = EmberSecondary,
    onSecondary = EmberBg,
    secondaryContainer = EmberSecondaryContainer,
    onSecondaryContainer = Color(0xFFB5ECF5),
    tertiary = EmberTertiary,
    onTertiary = EmberBg,
    tertiaryContainer = EmberTertiaryContainer,
    onTertiaryContainer = Color(0xFFFFE0B8),
    background = EmberBg,
    onBackground = Color(0xFFF1F6F8),
    surface = EmberSurface,
    onSurface = Color(0xFFF1F6F8),
    surfaceVariant = EmberContainer,
    onSurfaceVariant = EmberMuted,
    surfaceContainerLowest = EmberBg,
    surfaceContainerLow = EmberSurfaceLow,
    surfaceContainer = EmberContainer,
    surfaceContainerHigh = EmberContainerHigh,
    surfaceContainerHighest = EmberContainerHighest,
    outline = EmberOutline,
    outlineVariant = EmberContainerHigh,
    error = PulseError,
    onError = EmberBg,
    errorContainer = Color(0xFF4D1F1B),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val FrostGlassLightScheme = lightColorScheme(
    primary = FrostPrimary,
    onPrimary = FrostOnPrimary,
    primaryContainer = FrostPrimaryContainer,
    onPrimaryContainer = FrostOnPrimaryContainer,
    secondary = FrostSecondary,
    onSecondary = Color.White,
    secondaryContainer = FrostSecondaryContainer,
    onSecondaryContainer = Color(0xFF272473),
    tertiary = FrostTertiary,
    onTertiary = Color.White,
    tertiaryContainer = FrostTertiaryContainer,
    onTertiaryContainer = Color(0xFF084D47),
    background = FrostBg,
    onBackground = FrostOnLight,
    surface = FrostSurface,
    onSurface = FrostOnLight,
    surfaceVariant = FrostContainerHigh,
    onSurfaceVariant = FrostMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = FrostSurfaceLow,
    surfaceContainer = FrostContainer,
    surfaceContainerHigh = FrostContainerHigh,
    surfaceContainerHighest = FrostContainerHighest,
    outline = FrostOutline,
    outlineVariant = FrostContainerHighest,
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val SoundPulseLightScheme = lightColorScheme(
    primary = LightCrimson,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4E9),
    onPrimaryContainer = Color(0xFF881337),
    secondary = LightTeal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6F5EE),
    onSecondaryContainer = Color(0xFF004D41),
    tertiary = LightAmber,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = LightBg,
    onBackground = LightOnBg,
    surface = LightSurface,
    onSurface = LightOnBg,
    surfaceVariant = LightContainer,
    onSurfaceVariant = LightMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8F9FC),
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightContainer,
    surfaceContainerHighest = LightContainerHigh,
    outline = LightMuted.copy(alpha = 0.35f),
    outlineVariant = LightContainerHigh,
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private fun contrastingOnAccent(accent: Color): Color =
    if (accent.luminance() > 0.52f) Color(0xFF0B0E16) else Color.White

private fun tuneForLightAccent(color: Color): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    hsl[1] = hsl[1].coerceIn(0.60f, 0.88f)
    hsl[2] = hsl[2].coerceIn(0.36f, 0.48f)
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun dynamicArtworkDarkScheme(artwork: DynamicArtworkColors): ColorScheme {
    val primary = artwork.primary
    val secondary = artwork.secondary
    val tertiary = artwork.tertiary

    val bgBase = lerp(Color(0xFF090B12), primary, 0.08f)
    val surface = lerp(Color(0xFF10131E), primary, 0.10f)
    val surfaceLow = lerp(Color(0xFF141825), primary, 0.11f)
    val container = lerp(Color(0xFF181D2D), primary, 0.12f)
    val containerHigh = lerp(Color(0xFF21273B), primary, 0.14f)
    val containerHighest = lerp(Color(0xFF2A314A), primary, 0.16f)

    return darkColorScheme(
        primary = primary,
        onPrimary = contrastingOnAccent(primary),
        primaryContainer = lerp(Color(0xFF141824), primary, 0.34f),
        onPrimaryContainer = Color(0xFFF6F7FB),
        secondary = secondary,
        onSecondary = contrastingOnAccent(secondary),
        secondaryContainer = lerp(Color(0xFF111924), secondary, 0.30f),
        onSecondaryContainer = lerp(secondary, Color.White, 0.42f),
        tertiary = tertiary,
        onTertiary = contrastingOnAccent(tertiary),
        tertiaryContainer = lerp(Color(0xFF181624), tertiary, 0.30f),
        onTertiaryContainer = lerp(tertiary, Color.White, 0.42f),
        background = bgBase,
        onBackground = PulseOnDark,
        surface = surface,
        onSurface = PulseOnDark,
        surfaceVariant = container,
        onSurfaceVariant = lerp(PulseMuted, primary, 0.12f),
        surfaceContainerLowest = bgBase,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = container,
        surfaceContainerHigh = containerHigh,
        surfaceContainerHighest = containerHighest,
        outline = lerp(ObsidianOutline, primary, 0.25f),
        outlineVariant = containerHigh,
        error = PulseError,
        onError = ObsidianBg,
        errorContainer = Color(0xFF541822),
        onErrorContainer = Color(0xFFFFDAD9)
    )
}

private fun dynamicArtworkLightScheme(artwork: DynamicArtworkColors): ColorScheme {
    val primary = tuneForLightAccent(artwork.primary)
    val secondary = tuneForLightAccent(artwork.secondary)
    val tertiary = tuneForLightAccent(artwork.tertiary)

    val bgBase = lerp(Color(0xFFF4F6FB), primary, 0.06f)
    val surface = lerp(Color(0xFFFCFDFF), primary, 0.04f)
    val surfaceLow = lerp(Color(0xFFF6F8FC), primary, 0.06f)
    val container = lerp(Color(0xFFEEF2FA), primary, 0.08f)
    val containerHigh = lerp(Color(0xFFE4EAF6), primary, 0.10f)
    val containerHighest = lerp(Color(0xFFD9E1F2), primary, 0.12f)

    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = lerp(Color.White, primary, 0.18f),
        onPrimaryContainer = lerp(primary, Color.Black, 0.45f),
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = lerp(Color.White, secondary, 0.18f),
        onSecondaryContainer = lerp(secondary, Color.Black, 0.45f),
        tertiary = tertiary,
        onTertiary = Color.White,
        tertiaryContainer = lerp(Color.White, tertiary, 0.18f),
        onTertiaryContainer = lerp(tertiary, Color.Black, 0.45f),
        background = bgBase,
        onBackground = FrostOnLight,
        surface = surface,
        onSurface = FrostOnLight,
        surfaceVariant = containerHigh,
        onSurfaceVariant = FrostMuted,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = container,
        surfaceContainerHigh = containerHigh,
        surfaceContainerHighest = containerHighest,
        outline = lerp(FrostOutline, primary, 0.20f),
        outlineVariant = containerHighest,
        error = Color(0xFFDC2626),
        onError = Color.White,
        errorContainer = Color(0xFFFEE2E2),
        onErrorContainer = Color(0xFF7F1D1D)
    )
}

private fun colorSchemeFor(
    style: AppThemeStyle,
    darkBaseForAuto: Boolean,
    dynamicArtworkColors: DynamicArtworkColors?
): ColorScheme = when (style) {
    AppThemeStyle.AUTO_ARTWORK -> {
        if (dynamicArtworkColors != null) {
            if (darkBaseForAuto) {
                dynamicArtworkDarkScheme(dynamicArtworkColors)
            } else {
                dynamicArtworkLightScheme(dynamicArtworkColors)
            }
        } else {
            if (darkBaseForAuto) SoundPulseDarkScheme else FrostGlassLightScheme
        }
    }
    AppThemeStyle.CRIMSON_PULSE -> SoundPulseDarkScheme
    AppThemeStyle.ACID_LIME -> AcidLimeDarkScheme
    AppThemeStyle.WARM_EMBER -> WarmEmberDarkScheme
    AppThemeStyle.FROST_GLASS -> FrostGlassLightScheme
    AppThemeStyle.CLEAN_LIGHT -> SoundPulseLightScheme
}

val SoundPulseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SoundPulseTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.CRIMSON_PULSE,
    darkBaseForAuto: Boolean = true,
    dynamicArtworkColors: DynamicArtworkColors? = null,
    playerGlowEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val targetScheme = colorSchemeFor(
        style = themeStyle,
        darkBaseForAuto = darkBaseForAuto,
        dynamicArtworkColors = dynamicArtworkColors
    )
    val animSpec = tween<Color>(durationMillis = 650)

    val animatedScheme = targetScheme.copy(
        primary = animateColorAsState(targetScheme.primary, animSpec, label = "themePrimary").value,
        onPrimary = animateColorAsState(targetScheme.onPrimary, animSpec, label = "themeOnPrimary").value,
        primaryContainer = animateColorAsState(targetScheme.primaryContainer, animSpec, label = "themePrimaryContainer").value,
        onPrimaryContainer = animateColorAsState(targetScheme.onPrimaryContainer, animSpec, label = "themeOnPrimaryContainer").value,
        secondary = animateColorAsState(targetScheme.secondary, animSpec, label = "themeSecondary").value,
        onSecondary = animateColorAsState(targetScheme.onSecondary, animSpec, label = "themeOnSecondary").value,
        secondaryContainer = animateColorAsState(targetScheme.secondaryContainer, animSpec, label = "themeSecondaryContainer").value,
        onSecondaryContainer = animateColorAsState(targetScheme.onSecondaryContainer, animSpec, label = "themeOnSecondaryContainer").value,
        tertiary = animateColorAsState(targetScheme.tertiary, animSpec, label = "themeTertiary").value,
        tertiaryContainer = animateColorAsState(targetScheme.tertiaryContainer, animSpec, label = "themeTertiaryContainer").value,
        background = animateColorAsState(targetScheme.background, animSpec, label = "themeBackground").value,
        surface = animateColorAsState(targetScheme.surface, animSpec, label = "themeSurface").value,
        surfaceVariant = animateColorAsState(targetScheme.surfaceVariant, animSpec, label = "themeSurfaceVariant").value,
        surfaceContainerLowest = animateColorAsState(targetScheme.surfaceContainerLowest, animSpec, label = "themeContainerLowest").value,
        surfaceContainerLow = animateColorAsState(targetScheme.surfaceContainerLow, animSpec, label = "themeContainerLow").value,
        surfaceContainer = animateColorAsState(targetScheme.surfaceContainer, animSpec, label = "themeContainer").value,
        surfaceContainerHigh = animateColorAsState(targetScheme.surfaceContainerHigh, animSpec, label = "themeContainerHigh").value,
        surfaceContainerHighest = animateColorAsState(targetScheme.surfaceContainerHighest, animSpec, label = "themeContainerHighest").value,
        outline = animateColorAsState(targetScheme.outline, animSpec, label = "themeOutline").value
    )

    val rawGlowStart = if (themeStyle == AppThemeStyle.AUTO_ARTWORK && dynamicArtworkColors != null) {
        dynamicArtworkColors.glowStart
    } else {
        themeStyle.glowStart
    }
    val rawGlowEnd = if (themeStyle == AppThemeStyle.AUTO_ARTWORK && dynamicArtworkColors != null) {
        dynamicArtworkColors.glowEnd
    } else {
        themeStyle.glowEnd
    }
    val animGlowStart = animateColorAsState(rawGlowStart, animSpec, label = "themeGlowStart").value
    val animGlowEnd = animateColorAsState(rawGlowEnd, animSpec, label = "themeGlowEnd").value

    CompositionLocalProvider(
        LocalPulseThemeStyle provides themeStyle,
        LocalPlayerGlowEnabled provides playerGlowEnabled,
        LocalPulseGlowColors provides (animGlowStart to animGlowEnd)
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = SoundPulseTypography,
            shapes = SoundPulseShapes,
            content = content
        )
    }
}
