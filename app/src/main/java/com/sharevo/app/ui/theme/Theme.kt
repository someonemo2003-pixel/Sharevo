package com.sharevo.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

/** Sharevo's soft-blue "glass" palette. */
object SharevoColors {
    val Primary = Color(0xFF3A6BF5)
    val PrimaryDeep = Color(0xFF2448D8)
    val Violet = Color(0xFF7B5CF0)
    val Navy = Color(0xFF16204A)
    val Muted = Color(0xFF5A6690)
    val Online = Color(0xFF22B35E)
    val SkyTop = Color(0xFFE3EBFC)
    val SkyMid = Color(0xFFC9D6F6)
    val SkyBottom = Color(0xFFAFC0EE)
    val Hill = Color(0xFF9DB0E6)
    val GlassFill = Color.White.copy(alpha = 0.50f)
    val GlassBorder = Color.White.copy(alpha = 0.80f)

    val SendGradient = Brush.linearGradient(listOf(Color(0xFF4F86FF), Color(0xFF2B4FE0)))
    val LogoGradient = Brush.linearGradient(listOf(Color(0xFF2FA8FF), Color(0xFF3A6BF5), Color(0xFF8A5CF0)))
}

private val ColorScheme = lightColorScheme(
    primary = SharevoColors.Primary,
    onPrimary = Color.White,
    secondary = SharevoColors.Violet,
    background = SharevoColors.SkyTop,
    surface = Color.White,
    onBackground = SharevoColors.Navy,
    onSurface = SharevoColors.Navy,
    onSurfaceVariant = SharevoColors.Muted,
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
