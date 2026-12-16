package com.alireza.vdlpro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.alireza.vdlpro.R

val GoharFontFamily = FontFamily(
    Font(R.font.gohar_medium, FontWeight.Normal),
    Font(R.font.gohar_medium, FontWeight.Medium),
    Font(R.font.gohar_bold, FontWeight.SemiBold),
    Font(R.font.gohar_bold, FontWeight.Bold)
)

val LatinSerifFontFamily = FontFamily.Serif

@Immutable
data class SoftPalette(
    val isDark: Boolean,
    val canvasBg: Color,
    val cardBg: Color,
    val inputBg: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val accentGold: Color,
    val accentHover: Color,
    val borderHairline: Color,
    val borderStrong: Color,
    val success: Color,
    val error: Color,
    val warning: Color,
    val pillContainerBg: Color,
    val disabledBg: Color,
    val disabledContent: Color
)

val DaySoftPalette = SoftPalette(
    isDark = false,
    canvasBg = Color(0xFFF6F7FA),
    cardBg = Color(0xFFFFFFFF),
    inputBg = Color(0xFFFAF8F3),
    textPrimary = Color(0xFF101B2B),
    textMuted = Color(0xFF566070),
    accentGold = Color(0xFFC5A46D),
    accentHover = Color(0xFF8C6D3B),
    borderHairline = Color(0xFFD9DDE2),
    borderStrong = Color(0xFFB8BEC8),
    success = Color(0xFF15803D),
    error = Color(0xFFB91C1C),
    warning = Color(0xFFB45309),
    pillContainerBg = Color(0xFFEDEFF4),
    disabledBg = Color(0xFFE5E7EB),
    disabledContent = Color(0xFF9CA3AF)
)

val NightSoftPalette = SoftPalette(
    isDark = true,
    canvasBg = Color(0xFF0E1522),
    cardBg = Color(0xFF162033),
    inputBg = Color(0xFF1E2B44),
    textPrimary = Color(0xFFF4F1E9),
    textMuted = Color(0xFFA8B2C1),
    accentGold = Color(0xFFC5A46D),
    accentHover = Color(0xFFD6B987),
    borderHairline = Color(0xFF26354D),
    borderStrong = Color(0xFF334766),
    success = Color(0xFF22C55E),
    error = Color(0xFFF87171),
    warning = Color(0xFFFBBF24),
    pillContainerBg = Color(0xFF1A253B),
    disabledBg = Color(0xFF1F2B40),
    disabledContent = Color(0xFF6B778D)
)

val LocalSoftPalette = staticCompositionLocalOf { DaySoftPalette }

@Composable
fun VdlProTheme(
    darkTheme: Boolean,
    fontScale: Float = 1.0f,
    isPersian: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) NightSoftPalette else DaySoftPalette
    val activeFont = if (isPersian) GoharFontFamily else LatinSerifFontFamily

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accentGold,
            onPrimary = Color(0xFF0E1522),
            secondary = palette.accentHover,
            background = palette.canvasBg,
            onBackground = palette.textPrimary,
            surface = palette.cardBg,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.inputBg,
            onSurfaceVariant = palette.textMuted,
            outline = palette.borderHairline,
            error = palette.error
        )
    } else {
        lightColorScheme(
            primary = palette.accentGold,
            onPrimary = Color(0xFF101B2B),
            secondary = palette.accentHover,
            background = palette.canvasBg,
            onBackground = palette.textPrimary,
            surface = palette.cardBg,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.inputBg,
            onSurfaceVariant = palette.textMuted,
            outline = palette.borderHairline,
            error = palette.error
        )
    }

    val typography = Typography(
        headlineMedium = TextStyle(
            fontFamily = activeFont,
            fontWeight = FontWeight.Bold,
            fontSize = (22f * fontScale).sp,
            lineHeight = (30f * fontScale).sp
        ),
        titleMedium = TextStyle(
            fontFamily = activeFont,
            fontWeight = FontWeight.Bold,
            fontSize = (16f * fontScale).sp,
            lineHeight = (24f * fontScale).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = activeFont,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * fontScale).sp,
            lineHeight = (22f * fontScale).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = activeFont,
            fontWeight = FontWeight.Normal,
            fontSize = (14f * fontScale).sp,
            lineHeight = (20f * fontScale).sp
        ),
        labelLarge = TextStyle(
            fontFamily = activeFont,
            fontWeight = FontWeight.Bold,
            fontSize = (14f * fontScale).sp
        ),
        labelMedium = TextStyle(
            fontFamily = activeFont,
            fontWeight = FontWeight.Medium,
            fontSize = (12f * fontScale).sp
        )
    )

    CompositionLocalProvider(LocalSoftPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
