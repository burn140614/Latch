package com.burn140614.latch.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = Color(0xFF0670E8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCEBFF),
    onPrimaryContainer = Color(0xFF00315F),
    secondary = Color(0xFF4F6076),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3E8F0),
    onSecondaryContainer = Color(0xFF1B2738),
    tertiary = Color(0xFF0C8A4C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDDF5E7),
    onTertiaryContainer = Color(0xFF075C33),
    background = Color(0xFFF2F4F7),
    onBackground = Color(0xFF111214),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111214),
    surfaceVariant = Color(0xFFEEF0F4),
    onSurfaceVariant = Color(0xFF5F6570),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F8FA),
    surfaceContainer = Color(0xFFF2F4F7),
    surfaceContainerHigh = Color(0xFFE9ECF1),
    surfaceContainerHighest = Color(0xFFE1E5EB),
    outline = Color(0xFF8A909A),
    outlineVariant = Color(0xFFE3E6EB),
    error = Color(0xFFD93036),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFE0E0),
    onErrorContainer = Color(0xFF5F0A0E),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF2B2C30),
    inverseOnSurface = Color(0xFFF5F5F5),
    inversePrimary = Color(0xFF9CC7FF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF3B8CFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF17335A),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = Color(0xFFA9BAD0),
    onSecondary = Color(0xFF172536),
    secondaryContainer = Color(0xFF2A3442),
    onSecondaryContainer = Color(0xFFDCE5F2),
    tertiary = Color(0xFF52CF8E),
    onTertiary = Color(0xFF00391F),
    tertiaryContainer = Color(0xFF123C26),
    onTertiaryContainer = Color(0xFFA6EDC4),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF4F4F5),
    surface = Color(0xFF1C1C1E),
    onSurface = Color(0xFFF4F4F5),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFFAEAEB2),
    surfaceContainerLowest = Color(0xFF0B0B0C),
    surfaceContainerLow = Color(0xFF171719),
    surfaceContainer = Color(0xFF1C1C1E),
    surfaceContainerHigh = Color(0xFF252528),
    surfaceContainerHighest = Color(0xFF303033),
    outline = Color(0xFF8E8E93),
    outlineVariant = Color(0xFF38383A),
    error = Color(0xFFFF6B6E),
    onError = Color(0xFF3B0909),
    errorContainer = Color(0xFF4A1416),
    onErrorContainer = Color(0xFFFFDADA),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFE6E6E9),
    inverseOnSurface = Color(0xFF1A1A1C),
    inversePrimary = Color(0xFF0670E8)
)

val LatchTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

val androidx.compose.material3.ColorScheme.isNight: Boolean
    get() = background.luminance() < 0.5f

val androidx.compose.material3.ColorScheme.latchSuccess: Color
    get() = if (isNight) Color(0xFF52CF8E) else Color(0xFF0C8A4C)

val androidx.compose.material3.ColorScheme.latchSuccessContainer: Color
    get() = if (isNight) Color(0xFF123C26) else Color(0xFFDDF5E7)

val androidx.compose.material3.ColorScheme.latchOnSuccessContainer: Color
    get() = if (isNight) Color(0xFFA6EDC4) else Color(0xFF075C33)

val androidx.compose.material3.ColorScheme.latchSwitchTrackOff: Color
    get() = if (isNight) Color(0xFF3A3A3C) else Color(0xFFD5D8DE)

val androidx.compose.material3.ColorScheme.latchSwitchThumbOff: Color
    get() = if (isNight) Color(0xFFE5E5EA) else Color(0xFFFFFFFF)

@Composable
fun LatchTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = if (dark) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(
        colorScheme = colors,
        typography = LatchTypography,
        content = content
    )
}
