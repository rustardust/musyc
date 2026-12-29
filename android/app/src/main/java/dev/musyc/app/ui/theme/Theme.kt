package dev.musyc.app.ui.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.musyc.app.R

// Visual language adapted from Sublaky (MIT License, Copyright (c) 2026 Sublaky contributors)
// https://github.com/pelikano3491/sublaky
val Ink = Color(0xFF111213)
val Paper = Color(0xFFEEE6D8)
val Amber = Color(0xFFFF9A4D)
val Muted = Color(0xFFB5B2AB)
val Orange = Color(0xFFD9774A)
val PanelEdge = Color(0xFF5D5F5A)
val PanelFill = Color(0xFF252728)
val ScreenTop = Color(0xFF252728)
val ScreenBottom = Color(0xFF121314)
val SurfaceDark = Color(0xFF1D1F20)
val SurfaceVariantDark = Color(0xFF2A2C2D)

/** 内置像素字体：寒蝉点阵体 ChillBitmap 16px（OFL-1.1，基于 Unifont 的繁简/CJK 全覆盖）。 */
val PixelFontFamily = FontFamily(Font(R.font.chill_bitmap))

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
    displayLarge = TextStyle(fontFamily = PixelFontFamily, fontWeight = FontWeight.Black, lineHeight = 1.4.em),
    displayMedium = TextStyle(fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold, lineHeight = 1.4.em),
    displaySmall = TextStyle(fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold, lineHeight = 1.4.em),
    headlineLarge = TextStyle(fontFamily = PixelFontFamily, fontWeight = FontWeight.Black, fontSize = 30.sp, lineHeight = 1.4.em),
    headlineMedium = TextStyle(fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 1.4.em),
    headlineSmall = TextStyle(fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 1.4.em),
    titleLarge = TextStyle(fontFamily = PixelFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 1.4.em),
    titleMedium = TextStyle(fontFamily = PixelFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 1.4.em),
    titleSmall = TextStyle(fontFamily = PixelFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 1.4.em),
    bodyLarge = TextStyle(fontFamily = PixelFontFamily, fontSize = 15.sp, lineHeight = 1.4.em),
    bodyMedium = TextStyle(fontFamily = PixelFontFamily, fontSize = 14.sp, lineHeight = 1.4.em),
    bodySmall = TextStyle(fontFamily = PixelFontFamily, fontSize = 12.sp, lineHeight = 1.4.em),
    labelLarge = TextStyle(fontFamily = PixelFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.5.sp, lineHeight = 1.4.em),
    labelMedium = TextStyle(fontFamily = PixelFontFamily, fontSize = 11.sp, letterSpacing = 0.8.sp, lineHeight = 1.4.em),
    labelSmall = TextStyle(fontFamily = PixelFontFamily, fontSize = 9.sp, letterSpacing = 1.sp, lineHeight = 1.4.em),
)

@Composable
fun MusycTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MusycColors,
        typography = MusycTypography,
    ) {
        // 寒蝉点阵体的字形占满 1em，行高需要额外留白，避免上下行贴在一起。
        ProvideTextStyle(LocalTextStyle.current.copy(lineHeight = 1.4.em)) {
            content()
        }
    }
}
