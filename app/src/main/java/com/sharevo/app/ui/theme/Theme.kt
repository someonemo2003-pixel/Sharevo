package com.sharevo.app.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

/** Sharevo palette: slate-navy background, bright blue accent, orange and green highlights. */
object SharevoColors {
    val Primary = Color(0xFF2382E1)
    val PrimaryDeep = Color(0xFF1A6CC4)
    val Violet = Color(0xFFF5A623)
    /** Main text colour: white, on the dark background. */
    val Navy = Color.White
    /** Secondary text: still white, slightly softer so hierarchy stays readable. */
    val Muted = Color.White.copy(alpha = 0.72f)
    val Online = Color(0xFF71D21D)
    val SkyTop = Color(0xFF35456B)
    val SkyMid = Color(0xFF41537E)
    val SkyBottom = Color(0xFF5B6B94)
    val Glow = Color(0xFF7787AB)
    val GlassFill = Color.White.copy(alpha = 0.08f)
    val GlassStrong = Color.White.copy(alpha = 0.14f)
    val GlassBorder = Color.White.copy(alpha = 0.18f)
    val BarFill = Color(0xF02F3D60)

    /** Accent for "Receive" (kept the old name so existing code keeps working). */
    val Orange get() = Violet
    val Green get() = Online

    val SendGradient = Brush.linearGradient(listOf(Color(0xFF3F92E5), Color(0xFF1A6CC4)))
    val LogoGradient = Brush.linearGradient(listOf(Color(0xFF4FA3F0), Color(0xFF2382E1), Color(0xFF1A5FB4)))
}

private val ColorScheme = darkColorScheme(
    primary = SharevoColors.Primary,
    onPrimary = Color.White,
    secondary = SharevoColors.Violet,
    background = SharevoColors.SkyMid,
    surface = Color(0xFF3A4A72),
    surfaceContainer = Color(0xFF41537E),
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White,
    onSurfaceVariant = SharevoColors.Muted,
    onPrimaryContainer = Color.White,
    onSecondaryContainer = Color.White,
    onTertiaryContainer = Color.White,
    onError = Color.White,
    inverseSurface = Color(0xFF2F3D60),
    inverseOnSurface = Color.White,
    outline = Color(0xFF6D7CA1),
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
    MaterialTheme(colorScheme = ColorScheme, typography = AppTypography) {
        // Our screens draw their own background instead of using a Surface, so without this any
        // text or icon with no explicit colour would fall back to black (invisible on dark).
        CompositionLocalProvider(LocalContentColor provides Color.White, content = content)
    }
}
