package com.burn140614.latch.ui

import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Ink = Color(0xFF0C1514)
val InkDeep = Color(0xFF08110F)
val InkLift = Color(0xFF10201D)
val Card = Color(0xFF152623)
val CardHi = Color(0xFF1B302B)
val CardStroke = Color(0xFF29413A)
val Cream = Color(0xFFF4ECDF)
val CreamDim = Color(0xFFD7DCD3)
val Muted = Color(0xFF93A49D)
val MutedDim = Color(0xFF6F827A)
val Amber = Color(0xFFFF7A3D)
val AmberLight = Color(0xFFFFA06F)
val AmberDeep = Color(0xFFB6411C)
val AmberWash = Color(0xFF3B251A)
val Mint = Color(0xFF8FD8C0)
val MintDeep = Color(0xFF1E5D4E)
val Coral = Color(0xFFFF8C66)
val CoralDeep = Color(0xFFD24E2B)
val Paper = Color(0xFFF6EFE3)
val PaperInk = Color(0xFF16201D)
val PaperMuted = Color(0xFF66736D)

private val LatchColors = darkColorScheme(
    primary = Amber,
    onPrimary = Ink,
    primaryContainer = AmberWash,
    onPrimaryContainer = Cream,
    secondary = Mint,
    onSecondary = Ink,
    background = Ink,
    onBackground = Cream,
    surface = Card,
    onSurface = Cream,
    surfaceVariant = CardHi,
    onSurfaceVariant = CreamDim,
    outline = CardStroke,
    error = Coral,
    onError = Ink
)

val LatchTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 37.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 29.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 17.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 1.3.sp
    )
)

@Composable
fun LatchTheme(content: @Composable () -> Unit) {
    val configuration = LocalConfiguration.current
    // Latch is always dark. Tell Compose so Material's modal sheets pick dark system bars too.
    val darkConfiguration = remember(configuration) {
        Configuration(configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
        }
    }
    CompositionLocalProvider(LocalConfiguration provides darkConfiguration) {
        MaterialTheme(
            colorScheme = LatchColors,
            typography = LatchTypography,
            content = content
        )
    }
}
