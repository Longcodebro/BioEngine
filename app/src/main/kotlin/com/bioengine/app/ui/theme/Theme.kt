package com.bioengine.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Scandinavian Organic Wellness Palette from BioEngine Stitch Design System
 * (Project 4373387041187504913 / Asset d909b8efb6d74bb095f3d82b84fb2bd4).
 */
object BioPalette {
    val Canvas = Color(0xFFF8F7F4)
    val Card = Color(0xFFFFFFFF)
    val Hairline = Color(0xFFEAE7E1)
    val SoftTrack = Color(0xFFF1EFEA)

    val InkPrimary = Color(0xFF181C20)
    val InkSecondary = Color(0xFF66707A)

    // Brand — Deep Botanical Teal
    val Teal = Color(0xFF0F766E)
    val TealSoft = Color(0xFFD6F4EE)
    val TealTint = Color(0xFFE8F7F4)
    val TealNavPill = Color(0xFFA7F3E5)

    // Sleep — Soft Periwinkle Indigo
    val Indigo = Color(0xFF4351B8)
    val IndigoSoft = Color(0xFFEEF0FC)
    val IndigoBorder = Color(0xFFD7DDFB)

    // Circadian & Caffeine — Warm Apricot Amber
    val Amber = Color(0xFF9A4D09)
    val AmberAccent = Color(0xFFD97724)
    val AmberSoft = Color(0xFFFEF3E7)
    val AmberBorder = Color(0xFFF6DEC2)

    // Movement — Fresh Sage Emerald
    val Sage = Color(0xFF147A5E)
    val SageSoft = Color(0xFFE4F6EF)
    val SageBorder = Color(0xFFC5E9DC)

    // Digital Hygiene & Alerts — Muted Coral Terracotta
    val Coral = Color(0xFFB83B3B)
    val CoralSoft = Color(0xFFFCECEC)
    val CoralBorder = Color(0xFFF5D0D0)
}

private val BioLightColors = lightColorScheme(
    primary = BioPalette.Teal,
    onPrimary = Color.White,
    primaryContainer = BioPalette.TealSoft,
    onPrimaryContainer = Color(0xFF073B37),
    secondary = BioPalette.Indigo,
    onSecondary = Color.White,
    secondaryContainer = BioPalette.IndigoSoft,
    onSecondaryContainer = Color(0xFF1E2666),
    tertiary = BioPalette.AmberAccent,
    onTertiary = Color.White,
    tertiaryContainer = BioPalette.AmberSoft,
    onTertiaryContainer = BioPalette.Amber,
    background = BioPalette.Canvas,
    onBackground = BioPalette.InkPrimary,
    surface = BioPalette.Card,
    onSurface = BioPalette.InkPrimary,
    surfaceVariant = BioPalette.SoftTrack,
    onSurfaceVariant = BioPalette.InkSecondary,
    outline = BioPalette.Hairline,
    outlineVariant = BioPalette.Hairline,
    error = BioPalette.Coral,
    onError = Color.White,
    errorContainer = BioPalette.CoralSoft,
    onErrorContainer = Color(0xFF6B1A1A)
)

private val BioTypography = Typography(
    displaySmall = TextStyle(fontSize = 36.sp, fontWeight = FontWeight.Bold, lineHeight = 42.sp, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp, letterSpacing = (-0.4).sp),
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, lineHeight = 14.sp)
)

@Composable
fun BioEngineTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BioLightColors,
        typography = BioTypography,
        content = content
    )
}
