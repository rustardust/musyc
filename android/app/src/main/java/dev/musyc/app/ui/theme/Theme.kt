package dev.musyc.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Visual language adapted from Sublaky (MIT License, Copyright (c) 2026 Sublaky contributors)
// https://github.com/pelikano3491/sublaky
val Ink = Color(0xFF0B0C0D)
val Paper = Color(0xFFE5DDCF)
val Amber = Color(0xFFFF903F)
val Muted = Color(0xFFA4A29C)
val Orange = Color(0xFFCF653B)
val PanelEdge = Color(0xFF4B4C48)
val ScreenTop = Color(0xFF1E2021)
val ScreenBottom = Color(0xFF090A0B)
val SurfaceDark = Color(0xFF191A1B)
val SurfaceVariantDark = Color(0xFF242526)

private val MusycColors = darkColorScheme(
    primary = Amber,
    onPrimary = Ink,
    secondary = Paper,
    onSecondary = Ink,
    tertiary = Orange,
    background = Ink,
    onBackground = Paper,
    surface = SurfaceDark,
    onSurface = Paper,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = Muted,
    outline = PanelEdge,
    error = Color(0xFFFF6B5E),
    onError = Ink,
    scrim = Color.Black,
)

private val MusycTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black),
    headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, fontSize = 30.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 24.sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 20.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 18.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    bodyLarge = TextStyle(fontSize = 15.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    bodySmall = TextStyle(fontSize = 12.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.5.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, letterSpacing = 0.8.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 9.sp, letterSpacing = 1.sp),
)

@Composable
fun MusycTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MusycColors,
        typography = MusycTypography,
        content = content,
    )
}
