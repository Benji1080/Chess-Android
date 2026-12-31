package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.Language

object ChessColors {
    val Canvas = Color(0xFF302E2B)
    val Surface = Color(0xFF262421)
    val SurfaceInset = Color(0xFF1E1C1A)
    val SurfaceElevated = Color(0xFF363430)
    val Ivory = Color(0xFFF2F0EC)
    val IvoryMuted = Color(0xFFC4BFB6)
    val IvoryDim = Color(0xFF938E86)
    val ChessGreen = Color(0xFF81B64C)
    val ChessGreenHover = Color(0xFF95CB5C)
    val ChessGreenShadow = Color(0xFF537A2D)
    val ChessGreenInk = Color(0xFF16220C)
    val Gold = Color(0xFFE0B354)
    val Orange = Color(0xFFE07B39)
    val Danger = Color(0xFFD14B4B)
    val Teal = Color(0xFF26C2A3)
    val Blue = Color(0xFF5C8BB0)
    val Rose = Color(0xFFC26A8A)
    val Hairline = Color(0x14FFFFFF)
    val LineStrong = Color(0x24FFFFFF)
    val HighlightLight = Color(0xFFF5F682)
    val HighlightDark = Color(0xFFB9CA43)
}

val DmSansFamily = FontFamily(Font(R.font.dm_sans, FontWeight.Normal))
val FrauncesFamily = FontFamily(Font(R.font.fraunces, FontWeight.Bold))
val JetBrainsMonoFamily = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Medium))
val VazirmatnFamily = FontFamily(Font(R.font.vazirmatn, FontWeight.Normal))

private val ChessDarkColorScheme = darkColorScheme(
    primary = ChessColors.ChessGreen,
    onPrimary = ChessColors.ChessGreenInk,
    primaryContainer = Color(0xFF2D3C1E),
    onPrimaryContainer = Color(0xFFD7EEBE),
    secondary = ChessColors.Gold,
    onSecondary = Color(0xFF241A06),
    secondaryContainer = Color(0xFF3D3118),
    onSecondaryContainer = Color(0xFFFCE2A6),
    tertiary = ChessColors.Teal,
    onTertiary = Color(0xFF062620),
    background = ChessColors.Canvas,
    onBackground = ChessColors.Ivory,
    surface = ChessColors.Surface,
    onSurface = ChessColors.Ivory,
    surfaceVariant = ChessColors.SurfaceElevated,
    onSurfaceVariant = ChessColors.IvoryMuted,
    surfaceContainerLowest = ChessColors.SurfaceInset,
    surfaceContainerLow = ChessColors.Surface,
    surfaceContainer = ChessColors.Canvas,
    surfaceContainerHigh = ChessColors.SurfaceElevated,
    surfaceContainerHighest = Color(0xFF403D38),
    outline = ChessColors.LineStrong,
    outlineVariant = ChessColors.Hairline,
    error = ChessColors.Danger,
    onError = Color.White
)

private fun buildTypography(language: Language): Typography {
    val bodyFamily = if (language == Language.FA) VazirmatnFamily else DmSansFamily
    val displayFamily = if (language == Language.FA) VazirmatnFamily else FrauncesFamily
    return Typography(
        displaySmall = TextStyle(
            fontFamily = displayFamily, fontWeight = FontWeight.Bold,
            fontSize = 26.sp, lineHeight = 34.sp, color = ChessColors.Ivory
        ),
        headlineMedium = TextStyle(
            fontFamily = displayFamily, fontWeight = FontWeight.Bold,
            fontSize = 22.sp, lineHeight = 30.sp, color = ChessColors.Ivory
        ),
        titleLarge = TextStyle(
            fontFamily = bodyFamily, fontWeight = FontWeight.Bold,
            fontSize = 18.sp, lineHeight = 26.sp, color = ChessColors.Ivory
        ),
        titleMedium = TextStyle(
            fontFamily = bodyFamily, fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp, lineHeight = 22.sp, color = ChessColors.Ivory
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily, fontWeight = FontWeight.Normal,
            fontSize = 14.sp, lineHeight = 22.sp, color = ChessColors.Ivory
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily, fontWeight = FontWeight.Normal,
            fontSize = 13.sp, lineHeight = 19.sp, color = ChessColors.IvoryMuted
        ),
        bodySmall = TextStyle(
            fontFamily = bodyFamily, fontWeight = FontWeight.Normal,
            fontSize = 11.5.sp, lineHeight = 16.sp, color = ChessColors.IvoryDim
        ),
        labelLarge = TextStyle(
            fontFamily = bodyFamily, fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp, lineHeight = 18.sp
        ),
        labelMedium = TextStyle(
            fontFamily = bodyFamily, fontWeight = FontWeight.Medium,
            fontSize = 11.sp, lineHeight = 14.sp
        ),
        labelSmall = TextStyle(
            fontFamily = bodyFamily, fontWeight = FontWeight.Medium,
            fontSize = 10.sp, lineHeight = 13.sp
        )
    )
}

private val ChessShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

@Composable
fun ChessEvolutionTheme(
    language: Language = Language.FA,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ChessDarkColorScheme,
        typography = buildTypography(language),
        shapes = ChessShapes,
        content = content
    )
}
