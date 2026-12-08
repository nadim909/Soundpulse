package com.example.ui.theme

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
import androidx.compose.ui.unit.dp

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

private fun colorSchemeFor(style: AppThemeStyle): ColorScheme = when (style) {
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
    content: @Composable () -> Unit
) {
    val colorScheme = colorSchemeFor(themeStyle)

    CompositionLocalProvider(LocalPulseThemeStyle provides themeStyle) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SoundPulseTypography,
            shapes = SoundPulseShapes,
            content = content
        )
    }
}
