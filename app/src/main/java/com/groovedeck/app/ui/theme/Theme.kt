package com.groovedeck.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object GrooveColors {
    val StudioVoid = Color(0xFF0E0B09)
    val WalnutPlinth = Color(0xFF1A1410)
    val WalnutHighlight = Color(0xFF2B2018)
    val PlinthTrim = Color(0xFF3E3026)
    val DeckPanel = Color(0xFF161312)
    val DeckCard = Color(0xFF211C19)
    val DeckCardElevated = Color(0xFF2A2420)
    val AluminumLight = Color(0xFFD5CFC7)
    val AluminumMuted = Color(0xFF8C857D)
    val ChampagneBrass = Color(0xFFE5A952)
    val TungstenGlow = Color(0xFFFFB84D)
    val StrobeRed = Color(0xFFFF4D32)
    val IvoryText = Color(0xFFF5EFE6)
    val MutedText = Color(0xFFA3988C)
    val SpotifyGreen = Color(0xFF1ED760)
    val VuBacklight = Color(0xFF292116)
}

private val GrooveDarkScheme = darkColorScheme(
    primary = GrooveColors.ChampagneBrass,
    onPrimary = Color(0xFF1A1208),
    secondary = GrooveColors.SpotifyGreen,
    onSecondary = Color(0xFF061B0D),
    background = GrooveColors.StudioVoid,
    onBackground = GrooveColors.IvoryText,
    surface = GrooveColors.DeckPanel,
    onSurface = GrooveColors.IvoryText,
    surfaceVariant = GrooveColors.DeckCard,
    onSurfaceVariant = GrooveColors.MutedText,
    outline = GrooveColors.PlinthTrim,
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
fun GrooveDeckTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GrooveDarkScheme,
        typography = GrooveTypography,
        content = content
    )
}
