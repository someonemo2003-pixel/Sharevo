package com.sharevo.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

/** Sharevo's soft-blue "glass" palette. */
object SharevoColors {
    val Primary = Color(0xFF4F86FF)
    val PrimaryDeep = Color(0xFF2448D8)
    val Violet = Color(0xFF9B7BFF)
    /** Main text colour (light, on the dark background). */
    val Navy = Color(0xFFF2F5FF)
    val Muted = Color(0xFF9AA6C8)
    val Online = Color(0xFF2ECC71)
    val SkyTop = Color(0xFF0B1022)
    val SkyMid = Color(0xFF0A0F1E)
    val SkyBottom = Color(0xFF080C18)
    val Glow = Color(0xFF2B4AB8)
    val GlassFill = Color.White.copy(alpha = 0.06f)
    val GlassStrong = Color.White.copy(alpha = 0.10f)
    val GlassBorder = Color.White.copy(alpha = 0.12f)
    val BarFill = Color(0xF0141A2E)

    val SendGradient = Brush.linearGradient(listOf(Color(0xFF4F86FF), Color(0xFF2B4FE0)))
    val LogoGradient = Brush.linearGradient(listOf(Color(0xFF2FA8FF), Color(0xFF3A6BF5), Color(0xFF8A5CF0)))
}

private val ColorScheme = darkColorScheme(
    primary = SharevoColors.Primary,
    onPrimary = Color.White,
    secondary = SharevoColors.Violet,
    background = SharevoColors.SkyMid,
    surface = Color(0xFF151B2E),
    surfaceContainer = Color(0xFF1A2136),
    onBackground = SharevoColors.Navy,
    onSurface = SharevoColors.Navy,
    onSurfaceVariant = SharevoColors.Muted,
    outline = Color(0xFF3A4566),
)

private val Base = Typography()
private val AppTypography = Base.copy(
    headlineLarge = Base.headlineLarge.copy(fontWeight = FontWeight.Bold),
    headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
)

@Composable
fun SharevoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ColorScheme, typography = AppTypography, content = content)
}
