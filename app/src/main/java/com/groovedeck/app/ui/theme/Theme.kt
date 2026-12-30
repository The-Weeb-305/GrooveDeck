package com.groovedeck.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

data class GroovePalette(
    val isDark: Boolean,
    val background: Color,
    val surfaceGlass: Color,
    val surfaceGlassStrong: Color,
    val surfacePill: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val chipSelectedBg: Color,
    val chipSelectedText: Color,
    val ambientAlphaPrimary: Float,
    val ambientAlphaSecondary: Float,
    val tonearmBaseDark: Color,
    val tonearmBaseLight: Color,
    val tonearmMetalLight: Color,
    val tonearmMetalMid: Color,
    val tonearmMetalDark: Color,
    val headshellBody: Color,
    val headshellBorder: Color
)

object GrooveColors {
    val ChampagneBrass = Color(0xFFE5A952)
    val StrobeRed = Color(0xFFFF4D32)
    val SpotifyGreen = Color(0xFF1ED760)
}

val DarkGroovePalette = GroovePalette(
    isDark = true,
    background = Color(0xFF09090B),
    surfaceGlass = Color(0xCC151418),
    surfaceGlassStrong = Color(0xF0121115),
    surfacePill = Color(0x14FFFFFF),
    borderSubtle = Color(0x22FFFFFF),
    borderStrong = Color(0x36FFFFFF),
    textPrimary = Color(0xFFF7F5F2),
    textSecondary = Color(0xB8FFFFFF),
    textMuted = Color(0x78FFFFFF),
    chipSelectedBg = Color(0xFFF7F5F2),
    chipSelectedText = Color(0xFF0A0A0C),
    ambientAlphaPrimary = 0.26f,
    ambientAlphaSecondary = 0.14f,
    tonearmBaseDark = Color(0xFF161519),
    tonearmBaseLight = Color(0xFF3A3840),
    tonearmMetalLight = Color(0xFFECEAE6),
    tonearmMetalMid = Color(0xFF9C99A0),
    tonearmMetalDark = Color(0xFF47454C),
    headshellBody = Color(0xFF1C1B20),
    headshellBorder = Color(0x66FFFFFF)
)

val LightGroovePalette = GroovePalette(
    isDark = false,
    background = Color(0xFFF4F1EC),
    surfaceGlass = Color(0xDCFBF9F5),
    surfaceGlassStrong = Color(0xF5FBF9F5),
    surfacePill = Color(0x12141316),
    borderSubtle = Color(0x1F141316),
    borderStrong = Color(0x33141316),
    textPrimary = Color(0xFF141316),
    textSecondary = Color(0xB3141316),
    textMuted = Color(0x75141316),
    chipSelectedBg = Color(0xFF141316),
    chipSelectedText = Color(0xFFF8F6F2),
    ambientAlphaPrimary = 0.22f,
    ambientAlphaSecondary = 0.11f,
    tonearmBaseDark = Color(0xFF2B292E),
    tonearmBaseLight = Color(0xFF6B6870),
    tonearmMetalLight = Color(0xFFFDFCFA),
    tonearmMetalMid = Color(0xFFB5B2B8),
    tonearmMetalDark = Color(0xFF5A5860),
    headshellBody = Color(0xFF232227),
    headshellBorder = Color(0x55FFFFFF)
)

val LocalGroovePalette = staticCompositionLocalOf { DarkGroovePalette }

private val GrooveDarkScheme = darkColorScheme(
    primary = GrooveColors.ChampagneBrass,
    onPrimary = Color(0xFF1A1208),
    secondary = GrooveColors.SpotifyGreen,
    onSecondary = Color(0xFF061B0D),
    background = DarkGroovePalette.background,
    onBackground = DarkGroovePalette.textPrimary,
    surface = Color(0xFF141317),
    onSurface = DarkGroovePalette.textPrimary,
    surfaceVariant = Color(0xFF1E1D22),
    onSurfaceVariant = DarkGroovePalette.textMuted,
    outline = DarkGroovePalette.borderSubtle,
    error = GrooveColors.StrobeRed
)

private val GrooveLightScheme = lightColorScheme(
    primary = Color(0xFF1A191D),
    onPrimary = Color(0xFFF7F5F2),
    secondary = Color(0xFF14A84B),
    onSecondary = Color.White,
    background = LightGroovePalette.background,
    onBackground = LightGroovePalette.textPrimary,
    surface = Color(0xFFFBF9F5),
    onSurface = LightGroovePalette.textPrimary,
    surfaceVariant = Color(0xFFECE8E0),
    onSurfaceVariant = LightGroovePalette.textMuted,
    outline = LightGroovePalette.borderSubtle,
    error = GrooveColors.StrobeRed
)

private val GrooveTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.8.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        letterSpacing = 0.6.sp
    )
)

@Composable
fun GrooveDeckTheme(
    isDarkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (isDarkTheme) DarkGroovePalette else LightGroovePalette
    CompositionLocalProvider(LocalGroovePalette provides palette) {
        MaterialTheme(
            colorScheme = if (isDarkTheme) GrooveDarkScheme else GrooveLightScheme,
            typography = GrooveTypography,
            content = content
        )
    }
}
