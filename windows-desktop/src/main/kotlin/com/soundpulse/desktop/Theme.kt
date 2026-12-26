package com.soundpulse.desktop

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val SoundPulseDarkColors = darkColorScheme(
    primary = Color(0xFF7C8CFF),
    onPrimary = Color(0xFF0A1033),
    primaryContainer = Color(0xFF283061),
    onPrimaryContainer = Color(0xFFE1E5FF),
    secondary = Color(0xFF38D6B4),
    onSecondary = Color(0xFF00241C),
    secondaryContainer = Color(0xFF0F4C3F),
    onSecondaryContainer = Color(0xFFC5FFF1),
    tertiary = Color(0xFFFF7AA2),
    onTertiary = Color(0xFF3B0018),
    background = Color(0xFF0D0F16),
    onBackground = Color(0xFFE9ECF5),
    surface = Color(0xFF141824),
    onSurface = Color(0xFFE9ECF5),
    surfaceVariant = Color(0xFF1F2536),
    onSurfaceVariant = Color(0xFFA9B2CC),
    outline = Color(0xFF353E59),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2D0000),
)

private val SoundPulseTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

@Composable
fun SoundPulseDesktopTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SoundPulseDarkColors,
        typography = SoundPulseTypography,
        content = content,
    )
}
