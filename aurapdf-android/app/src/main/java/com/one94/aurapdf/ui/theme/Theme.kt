package com.one94.aurapdf.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object AuraColors {
    val Background = Color(0xFF0B0E14)
    val Surface = Color(0xFF131822)
    val SurfaceElevated = Color(0xFF1A2130)
    val NavBarSurface = Color(0xFF111620)
    val Divider = Color(0xFF232B3B)
    val BorderSubtle = Color(0xFF283246)

    // Accents
    val Primary = Color(0xFF38BDF8)
    val PrimaryMuted = Color(0x2638BDF8)
    val PdfCoral = Color(0xFFE5484D)
    val PdfCoralBg = Color(0x26E5484D)
    val Indigo = Color(0xFF818CF8)
    val IndigoBg = Color(0x26818CF8)
    val Amber = Color(0xFFF59E0B)
    val AmberBg = Color(0x26F59E0B)
    val Emerald = Color(0xFF10B981)
    val EmeraldBg = Color(0x2410B981)
    val Error = Color(0xFFF87171)

    // Text hierarchy
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFCBD5E1)
    val TextMuted = Color(0xFF8B9AB0)
}

private val AuraDarkScheme = darkColorScheme(
    primary = AuraColors.Primary,
    onPrimary = AuraColors.Background,
    secondary = AuraColors.Indigo,
    onSecondary = AuraColors.Background,
    background = AuraColors.Background,
    onBackground = AuraColors.TextPrimary,
    surface = AuraColors.Surface,
    onSurface = AuraColors.TextPrimary,
    surfaceVariant = AuraColors.SurfaceElevated,
    onSurfaceVariant = AuraColors.TextSecondary,
    error = AuraColors.Error,
    outline = AuraColors.BorderSubtle,
)

private val AuraTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        letterSpacing = (-0.3).sp,
        color = AuraColors.TextPrimary,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        letterSpacing = (-0.1).sp,
        color = AuraColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        color = AuraColors.TextPrimary,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = AuraColors.TextSecondary,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.2.sp,
        color = AuraColors.TextSecondary,
    ),
)

@Composable
fun AuraPDFTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AuraDarkScheme,
        typography = AuraTypography,
        content = content,
    )
}
