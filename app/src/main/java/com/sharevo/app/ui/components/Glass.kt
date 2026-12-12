package com.sharevo.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sharevo.app.R
import com.sharevo.app.ui.theme.SharevoColors

/** Sky gradient with a soft moon and misty hills, drawn behind every screen. */
@Composable
fun AppBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(SharevoColors.SkyTop, SharevoColors.SkyMid, SharevoColors.SkyBottom)
                )
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Moon
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.0f)),
                    center = Offset(w * 0.82f, h * 0.20f),
                    radius = w * 0.22f,
                ),
                radius = w * 0.22f,
                center = Offset(w * 0.82f, h * 0.20f),
            )
            // Far hills
            val far = Path().apply {
                moveTo(0f, h * 0.30f)
                quadraticTo(w * 0.18f, h * 0.22f, w * 0.35f, h * 0.29f)
                quadraticTo(w * 0.55f, h * 0.20f, w * 0.75f, h * 0.28f)
                quadraticTo(w * 0.90f, h * 0.24f, w, h * 0.29f)
                lineTo(w, h); lineTo(0f, h); close()
            }
            drawPath(far, SharevoColors.Hill.copy(alpha = 0.25f))
            // Near hills
            val near = Path().apply {
                moveTo(0f, h * 0.86f)
                quadraticTo(w * 0.25f, h * 0.78f, w * 0.5f, h * 0.88f)
                quadraticTo(w * 0.78f, h * 0.80f, w, h * 0.86f)
                lineTo(w, h); lineTo(0f, h); close()
            }
            drawPath(near, Color.White.copy(alpha = 0.35f))
        }
        content()
    }
}

/** Frosted-glass container. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .clip(shape)
            .background(SharevoColors.GlassFill)
            .border(1.dp, SharevoColors.GlassBorder, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}

/** Round icon "bubble", optionally filled with a gradient. */
@Composable
fun IconBubble(
    icon: ImageVector,
    size: Dp,
    modifier: Modifier = Modifier,
    brush: Brush? = null,
    tint: Color = SharevoColors.Primary,
    iconSize: Dp = size * 0.45f,
    shape: Shape = CircleShape,
) {
    Box(
        modifier
            .size(size)
            .clip(shape)
            .then(
                if (brush != null) Modifier.background(brush)
                else Modifier.background(Color.White.copy(alpha = 0.65f))
            )
            .border(1.dp, Color.White.copy(alpha = 0.9f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Small green "online" dot. */
@Composable
fun OnlineDot(modifier: Modifier = Modifier, size: Dp = 10.dp) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(SharevoColors.Online)
            .border(1.5.dp, Color.White, CircleShape)
    )
}

/** Centered title bar with a back arrow and an optional action. */
@Composable
fun GlassTopBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = SharevoColors.Navy,
                )
            }
        } else {
            Spacer(Modifier.width(48.dp))
        }
        Text(
            title,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleLarge,
            color = SharevoColors.Navy,
        )
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { action() }
    }
}

/** Screen frame: background + top bar + content. */
@Composable
fun GlassScreen(
    title: String,
    onBack: (() -> Unit)?,
    action: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    AppBackground {
        Column(Modifier.fillMaxSize()) {
            GlassTopBar(title, onBack, action = action)
            content()
        }
    }
}
