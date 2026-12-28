package com.blockbot.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object GlassPalette {
    val Background = Color(0xFFF2F4F8)
    val BackgroundTop = Color(0xFFF6F8FC)
    val CardWhite = Color(0xFFFFFFFF)
    val CardSubtle = Color(0xFFF8FAFC)
    val AccentBlue = Color(0xFF007AFF)
    val AccentBlueSoft = Color(0x1A007AFF)
    val TextPrimary = Color(0xFF0F172A)
    val TextSecondary = Color(0xFF64748B)
    val TextMuted = Color(0xFF94A3B8)
    val Divider = Color(0xFFE2E8F0)
    val SuccessGreen = Color(0xFF10B981)
    val WarningAmber = Color(0xFFF59E0B)
    val ErrorRed = Color(0xFFEF4444)
    val IslandBlack = Color(0xFF0B0D12)
}

private val LightColors = lightColorScheme(
    primary = GlassPalette.AccentBlue,
    onPrimary = Color.White,
    background = GlassPalette.Background,
    onBackground = GlassPalette.TextPrimary,
    surface = GlassPalette.CardWhite,
    onSurface = GlassPalette.TextPrimary,
    surfaceVariant = Color(0xFFEBF0F7),
    onSurfaceVariant = GlassPalette.TextSecondary,
    error = GlassPalette.ErrorRed
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        color = GlassPalette.TextPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp,
        color = GlassPalette.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = GlassPalette.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp,
        color = GlassPalette.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = GlassPalette.TextSecondary
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.1.sp,
        color = GlassPalette.TextSecondary
    )
)

@Composable
fun BlockBlastBotTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = AppTypography,
        content = content
    )
}
