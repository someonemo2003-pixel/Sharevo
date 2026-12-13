package com.sharevo.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Same palette as the phone app (app/.../ui/theme/Theme.kt). */
object C {
    val Primary = Color(0xFF4F86FF)
    val Violet = Color(0xFF9B7BFF)
    val Online = Color(0xFF2ECC71)
    val Navy = Color.White
    val Muted = Color.White.copy(alpha = 0.72f)
    val GlassFill = Color.White.copy(alpha = 0.06f)
    val GlassStrong = Color.White.copy(alpha = 0.10f)
    val GlassBorder = Color.White.copy(alpha = 0.12f)
    val BarFill = Color(0xF0141A2E)
    val Error = Color(0xFFFF6B6B)
    val Glow = Color(0xFF2B4AB8)
    val Logo = Brush.linearGradient(listOf(Color(0xFF2FA8FF), Color(0xFF3A6BF5), Color(0xFF8A5CF0)))
}

private val Base = Typography()
private val AppTypography = Base.copy(
    headlineLarge = Base.headlineLarge.copy(fontWeight = FontWeight.Bold),
    headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
)

@Composable
fun SharevoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.Primary,
            onPrimary = Color.White,
            secondary = C.Violet,
            onSecondary = Color.White,
            background = Color(0xFF0A0F1E),
            surface = Color(0xFF151B2E),
            surfaceContainer = Color(0xFF1A2136),
            onBackground = Color.White,
            onSurface = Color.White,
            onSurfaceVariant = C.Muted,
            outline = Color(0xFF3A4566),
        ),
        typography = AppTypography,
    ) {
        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl,
            LocalContentColor provides Color.White,
            content = content,
        )
    }
}

/** Dark night background with two soft blue glows, like the phone. */
@Composable
fun AppBackground(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF0B1022), Color(0xFF0A0F1E), Color(0xFF080C18))))
            drawCircle(
                Brush.radialGradient(listOf(C.Glow.copy(alpha = 0.55f), Color.Transparent), center = Offset(size.width * 0.85f, 0f), radius = size.minDimension * 0.9f),
                radius = size.minDimension * 0.9f,
                center = Offset(size.width * 0.85f, 0f),
            )
            drawCircle(
                Brush.radialGradient(listOf(C.Glow.copy(alpha = 0.30f), Color.Transparent), center = Offset(0f, size.height), radius = size.minDimension * 0.8f),
                radius = size.minDimension * 0.8f,
                center = Offset(0f, size.height),
            )
        }
        content()
    }
}

/** Centers content and caps its width so it reads well on a wide laptop screen. */
@Composable
fun Page(maxWidth: Dp = 980.dp, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = maxWidth).fillMaxSize(), content = content)
    }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, contentPadding: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.clip(shape).background(C.GlassFill).border(1.dp, C.GlassBorder, shape).padding(contentPadding),
        content = content,
    )
}

@Composable
fun IconBubble(
    icon: ImageVector,
    size: Dp,
    modifier: Modifier = Modifier,
    brush: Brush? = null,
    tint: Color = Color.White,
    shape: Shape = CircleShape,
) {
    Box(
        modifier
            .size(size)
            .clip(shape)
            .then(if (brush != null) Modifier.background(brush) else Modifier.background(C.GlassStrong).border(1.dp, C.GlassBorder, shape)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.45f)) }
}

@Composable
fun Logo(size: Dp = 64.dp) {
    IconBubble(Icons.Rounded.SwapHoriz, size, brush = C.Logo, tint = Color.White, shape = RoundedCornerShape(size * 0.3f))
}

/** Title bar of a full screen: back arrow, title, optional actions. */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "رجوع") }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
        actions()
    }
}

@Composable
fun Screen(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    AppBackground {
        Page {
            TopBar(title, onBack, actions)
            content()
        }
    }
}

@Composable
fun SelectMark(selected: Boolean, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(if (selected) C.Primary else Color.Black.copy(alpha = 0.18f))
            .border(1.5.dp, if (selected) C.Primary else Color.White.copy(alpha = 0.8f), CircleShape),
        contentAlignment = Alignment.Center,
    ) { if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(size * 0.7f)) }
}

@Composable
fun QrCode(text: String, modifier: Modifier = Modifier, size: Dp = 200.dp) {
    val bitmap = remember(text) { qrImage(text) }
    Image(
        bitmap,
        contentDescription = text,
        filterQuality = FilterQuality.None,
        modifier = modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp).size(size),
    )
}

@Composable
fun CenteredMessage(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = C.Muted, style = MaterialTheme.typography.bodyLarge)
        if (action != null) {
            Spacer(Modifier.height(12.dp))
            androidx.compose.material3.Button(onClick = onAction, shape = CircleShape) { Text(action) }
        }
    }
}

/** A tappable settings-style row. */
@Composable
fun SettingRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(icon, 40.dp, shape = RoundedCornerShape(12.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = C.Muted, maxLines = 1)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = C.Muted)
    }
}

fun copyToClipboard(text: String) {
    runCatching {
        java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(text), null)
    }
}

fun openInBrowser(url: String) {
    runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(url)) }
}

fun openFile(file: java.io.File) {
    runCatching { java.awt.Desktop.getDesktop().open(file) }
}
