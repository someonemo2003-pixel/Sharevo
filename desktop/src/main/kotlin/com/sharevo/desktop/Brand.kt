package com.sharevo.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The app icon picture, bundled in resources (same as the installer icon). */
val appIconBitmap: ImageBitmap by lazy {
    val bytes = Thread.currentThread().contextClassLoader.getResourceAsStream("sharevo_icon.png")!!.use { it.readBytes() }
    org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
}

val appIconPainter: BitmapPainter by lazy { BitmapPainter(appIconBitmap) }

@Composable
fun Logo(size: Dp = 64.dp) {
    Image(appIconBitmap, contentDescription = null, modifier = Modifier.size(size))
}

/** "Sharevo" in the app colours: "Share" in the blue gradient, "vo" in orange. */
@Composable
fun Wordmark(style: TextStyle, modifier: Modifier = Modifier) {
    val blue = Brush.linearGradient(listOf(Color(0xFF8CCBFF), Color(0xFF4FA3F0), Color(0xFF2382E1)))
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(brush = blue, fontWeight = FontWeight.ExtraBold)) { append("Share") }
            withStyle(SpanStyle(color = Color(0xFFF5A623), fontWeight = FontWeight.ExtraBold)) { append("vo") }
        },
        style = style,
        modifier = modifier,
    )
}
