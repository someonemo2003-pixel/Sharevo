package com.sharevo.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import com.sharevo.app.R
import com.sharevo.app.ui.theme.SharevoColors

/** The app icon (same picture as the launcher icon). */
@Composable
fun AppIcon(size: Dp, modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.sharevo_icon), contentDescription = null, modifier = modifier.size(size))
}

/** "Sharevo" in the app colours: "Share" in the blue gradient, "vo" in orange. */
@Composable
fun Wordmark(style: TextStyle, modifier: Modifier = Modifier) {
    val blue = Brush.linearGradient(listOf(Color(0xFF8CCBFF), Color(0xFF4FA3F0), SharevoColors.Primary))
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(brush = blue, fontWeight = FontWeight.ExtraBold)) { append("Share") }
            withStyle(SpanStyle(color = SharevoColors.Orange, fontWeight = FontWeight.ExtraBold)) { append("vo") }
        },
        style = style,
        modifier = modifier,
    )
}
