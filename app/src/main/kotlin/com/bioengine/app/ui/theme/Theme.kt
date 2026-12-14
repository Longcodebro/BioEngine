package com.bioengine.app.ui.theme

import android.app.Activity
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.bioengine.core.model.ThemeMode

@Immutable
data class BioColorTokens(
    val canvas: Color,
    val card: Color,
    val hairline: Color,
    val softTrack: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val teal: Color,
    val tealSoft: Color,
    val tealTint: Color,
    val tealNavPill: Color,
    val indigo: Color,
    val indigoSoft: Color,
    val indigoBorder: Color,
    val amber: Color,
    val amberAccent: Color,
    val amberSoft: Color,
    val amberBorder: Color,
    val sage: Color,
    val sageSoft: Color,
    val sageBorder: Color,
    val coral: Color,
    val coralSoft: Color,
    val coralBorder: Color,
    val onAccent: Color,
    val badgeSurface: Color
)

/** Scandinavian Organic Wellness Light Palette (Stitch Design System). */
val LightBioColors = BioColorTokens(
    canvas = Color(0xFFF8F7F4),
    card = Color(0xFFFFFFFF),
    hairline = Color(0xFFEAE7E1),
    softTrack = Color(0xFFF1EFEA),
    inkPrimary = Color(0xFF181C20),
    inkSecondary = Color(0xFF66707A),
    teal = Color(0xFF0F766E),
    tealSoft = Color(0xFFD6F4EE),
    tealTint = Color(0xFFE8F7F4),
    tealNavPill = Color(0xFFA7F3E5),
    indigo = Color(0xFF4351B8),
    indigoSoft = Color(0xFFEEF0FC),
    indigoBorder = Color(0xFFD7DDFB),
    amber = Color(0xFF9A4D09),
    amberAccent = Color(0xFFD97724),
    amberSoft = Color(0xFFFEF3E7),
    amberBorder = Color(0xFFF6DEC2),
    sage = Color(0xFF147A5E),
    sageSoft = Color(0xFFE4F6EF),
    sageBorder = Color(0xFFC5E9DC),
    coral = Color(0xFFB83B3B),
    coralSoft = Color(0xFFFCECEC),
    coralBorder = Color(0xFFF5D0D0),
    onAccent = Color.White,
    badgeSurface = Color.White
)

/** Warm Night Charcoal Dark Palette (low blue-light glare for bedtime usage). */
val DarkBioColors = BioColorTokens(
    canvas = Color(0xFF111417),
    card = Color(0xFF1A1F24),
    hairline = Color(0xFF2B323A),
    softTrack = Color(0xFF232930),
    inkPrimary = Color(0xFFF0EDE8),
    inkSecondary = Color(0xFF9EA7B0),
    teal = Color(0xFF2DD4BF),
    tealSoft = Color(0xFF153634),
    tealTint = Color(0xFF142A2A),
    tealNavPill = Color(0xFF1A4744),
    indigo = Color(0xFF95A4FF),
    indigoSoft = Color(0xFF1E223D),
    indigoBorder = Color(0xFF303763),
    amber = Color(0xFFF4B166),
    amberAccent = Color(0xFFE89B42),
    amberSoft = Color(0xFF332517),
    amberBorder = Color(0xFF523B22),
    sage = Color(0xFF4ADEA8),
    sageSoft = Color(0xFF163329),
    sageBorder = Color(0xFF255040),
    coral = Color(0xFFF88B8B),
    coralSoft = Color(0xFF3A1D1E),
    coralBorder = Color(0xFF5C2E30),
    onAccent = Color(0xFF0E1414),
    badgeSurface = Color(0xFF232930)
)

val LocalBioColors = staticCompositionLocalOf { LightBioColors }

/**
 * Dynamic theme-aware palette facade keeping all call-sites clean across Light and Dark modes.
 * Inside non-@Composable DrawScope lambdas, capture `val colors = BioPalette.current` outside Canvas.
 */
object BioPalette {
    val current: BioColorTokens
        @Composable @ReadOnlyComposable get() = LocalBioColors.current

    val Canvas: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.canvas
    val Card: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.card
    val Hairline: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.hairline
    val SoftTrack: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.softTrack

    val InkPrimary: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.inkPrimary
    val InkSecondary: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.inkSecondary

    val Teal: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.teal
    val TealSoft: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.tealSoft
    val TealTint: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.tealTint
    val TealNavPill: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.tealNavPill

    val Indigo: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.indigo
    val IndigoSoft: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.indigoSoft
    val IndigoBorder: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.indigoBorder

    val Amber: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.amber
    val AmberAccent: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.amberAccent
    val AmberSoft: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.amberSoft
    val AmberBorder: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.amberBorder

    val Sage: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.sage
    val SageSoft: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.sageSoft
    val SageBorder: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.sageBorder

    val Coral: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.coral
    val CoralSoft: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.coralSoft
    val CoralBorder: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.coralBorder

    val OnAccent: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.onAccent
    val BadgeSurface: Color @Composable @ReadOnlyComposable get() = LocalBioColors.current.badgeSurface
}

private val BioLightColors = lightColorScheme(
    primary = LightBioColors.teal,
    onPrimary = Color.White,
    primaryContainer = LightBioColors.tealSoft,
    onPrimaryContainer = Color(0xFF073B37),
    secondary = LightBioColors.indigo,
    onSecondary = Color.White,
    secondaryContainer = LightBioColors.indigoSoft,
    onSecondaryContainer = Color(0xFF1E2666),
    tertiary = LightBioColors.amberAccent,
    onTertiary = Color.White,
    tertiaryContainer = LightBioColors.amberSoft,
    onTertiaryContainer = LightBioColors.amber,
    background = LightBioColors.canvas,
    onBackground = LightBioColors.inkPrimary,
    surface = LightBioColors.card,
    onSurface = LightBioColors.inkPrimary,
    surfaceVariant = LightBioColors.softTrack,
    onSurfaceVariant = LightBioColors.inkSecondary,
    surfaceContainerLowest = LightBioColors.card,
    surfaceContainerLow = LightBioColors.canvas,
    surfaceContainer = LightBioColors.softTrack,
    surfaceContainerHigh = LightBioColors.softTrack,
    surfaceContainerHighest = Color(0xFFE7E4DD),
    outline = Color(0xFF7B858E),
    outlineVariant = LightBioColors.hairline,
    error = LightBioColors.coral,
    onError = Color.White,
    errorContainer = LightBioColors.coralSoft,
    onErrorContainer = Color(0xFF6B1A1A)
)

private val BioDarkColors = darkColorScheme(
    primary = DarkBioColors.teal,
    onPrimary = DarkBioColors.onAccent,
    primaryContainer = DarkBioColors.tealSoft,
    onPrimaryContainer = DarkBioColors.teal,
    secondary = DarkBioColors.indigo,
    onSecondary = DarkBioColors.onAccent,
    secondaryContainer = DarkBioColors.indigoSoft,
    onSecondaryContainer = DarkBioColors.indigo,
    tertiary = DarkBioColors.amberAccent,
    onTertiary = DarkBioColors.onAccent,
    tertiaryContainer = DarkBioColors.amberSoft,
    onTertiaryContainer = DarkBioColors.amber,
    background = DarkBioColors.canvas,
    onBackground = DarkBioColors.inkPrimary,
    surface = DarkBioColors.card,
    onSurface = DarkBioColors.inkPrimary,
    surfaceVariant = DarkBioColors.softTrack,
    onSurfaceVariant = DarkBioColors.inkSecondary,
    surfaceContainerLowest = DarkBioColors.canvas,
    surfaceContainerLow = DarkBioColors.card,
    surfaceContainer = DarkBioColors.card,
    surfaceContainerHigh = DarkBioColors.softTrack,
    surfaceContainerHighest = Color(0xFF2F3740),
    outline = Color(0xFF838F9B),
    outlineVariant = DarkBioColors.hairline,
    error = DarkBioColors.coral,
    onError = DarkBioColors.onAccent,
    errorContainer = DarkBioColors.coralSoft,
    onErrorContainer = DarkBioColors.coral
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
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val tokens = if (isDark) DarkBioColors else LightBioColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? ComponentActivity
            val window = (view.context as? Activity)?.window
            if (activity != null) {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                activity.enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }
            if (window != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    CompositionLocalProvider(LocalBioColors provides tokens) {
        MaterialTheme(
            colorScheme = if (isDark) BioDarkColors else BioLightColors,
            typography = BioTypography,
            content = content
        )
    }
}
