package com.sharevo.app.ui.home

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sharevo.app.R
import com.sharevo.app.data.HistoryEntry
import com.sharevo.app.data.HistoryStore
import com.sharevo.app.ui.components.GlassCard
import com.sharevo.app.ui.components.IconBubble
import com.sharevo.app.ui.theme.SharevoColors
import com.sharevo.app.update.UpdateBanner
import com.sharevo.app.update.UpdateState

@Composable
fun HomeScreen(
    updateState: UpdateState,
    onUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    onSend: () -> Unit,
    onReceive: () -> Unit,
    onInvite: () -> Unit,
    onWebShare: () -> Unit,
    onHistory: () -> Unit,
    onAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Header(onInvite, onWebShare, onHistory, onAbout)
        Spacer(Modifier.height(36.dp))

        UpdateBanner(updateState, onUpdate, onInstallUpdate, onDismissUpdate)
        if (updateState !is UpdateState.None) Spacer(Modifier.height(16.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ActionCard(
                icon = Icons.AutoMirrored.Rounded.Send,
                title = stringResource(R.string.action_send),
                subtitle = stringResource(R.string.home_send_sub),
                accent = SharevoColors.Primary,
                onClick = onSend,
                modifier = Modifier.weight(1f),
            )
            ActionCard(
                icon = Icons.Rounded.Download,
                title = stringResource(R.string.action_receive),
                subtitle = stringResource(R.string.home_receive_sub),
                accent = SharevoColors.Orange,
                onClick = onReceive,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(32.dp))
        RecentTransfers(onSeeAll = onHistory)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Header(
    onInvite: () -> Unit,
    onWebShare: () -> Unit,
    onHistory: () -> Unit,
    onAbout: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBubble(
            Icons.Rounded.SwapHoriz,
            size = 76.dp,
            brush = SharevoColors.LogoGradient,
            tint = Color.White,
            shape = RoundedCornerShape(24.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = SharevoColors.Navy,
            )
            Text(
                stringResource(R.string.home_tagline_short),
                style = MaterialTheme.typography.bodyMedium,
                color = SharevoColors.Muted,
            )
        }
        Box {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(SharevoColors.GlassStrong)
                    .border(1.dp, SharevoColors.GlassBorder, CircleShape)
                    .clickable { menuOpen = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Menu, stringResource(R.string.home_menu), tint = SharevoColors.Navy)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                MenuItem(Icons.Rounded.PersonAdd, stringResource(R.string.invite_title)) { menuOpen = false; onInvite() }
                MenuItem(Icons.Rounded.Language, stringResource(R.string.webshare_title)) { menuOpen = false; onWebShare() }
                MenuItem(Icons.Rounded.History, stringResource(R.string.tab_history)) { menuOpen = false; onHistory() }
                MenuItem(Icons.Rounded.Info, stringResource(R.string.about_title)) { menuOpen = false; onAbout() }
            }
        }
    }
}

@Composable
private fun MenuItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, null, tint = SharevoColors.Primary) },
        onClick = onClick,
    )
}

/** Tall glass card with a coloured glow, for Send and Receive. */
/**
 * Big Send / Receive card with a 3D glass look: a coloured drop shadow lifts it off the page,
 * a frosted gradient body with a glossy highlight, a light rim on the top edge, and a raised
 * icon "button" that has its own shadow. It sinks slightly while pressed.
 */
@Composable
private fun ActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(32.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "press")
    val lift by animateDpAsState(if (pressed) 6.dp else 18.dp, label = "lift")

    Box(
        modifier
            .height(240.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(lift, shape, ambientColor = accent, spotColor = accent)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.95f), accent.copy(alpha = 0.55f), SharevoColors.SkyTop.copy(alpha = 0.9f)),
                    start = Offset(0f, 0f),
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                )
            )
            .border(
                1.5.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.08f), accent.copy(alpha = 0.4f))),
                shape,
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        // Glass: a soft glossy light from the top corner and a frosted lower half.
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(size.width * 0.2f, 0f),
                    radius = size.width * 0.9f,
                ),
                radius = size.width * 0.9f,
                center = Offset(size.width * 0.2f, 0f),
            )
            drawCircle(
                Color.White.copy(alpha = 0.10f),
                radius = size.width * 0.55f,
                center = Offset(size.width * 1.05f, size.height * 1.0f),
            )
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.18f))),
                topLeft = Offset(0f, size.height * 0.55f),
            )
        }
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Raised round "button" holding the icon.
            Box(
                Modifier
                    .size(84.dp)
                    .shadow(14.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.75f))))
                    .border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(42.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text(title, style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Spacer(Modifier.height(6.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RecentTransfers(onSeeAll: () -> Unit) {
    val context = LocalContext.current
    val entries by remember { HistoryStore.entries(context) }.collectAsState()
    val recent = entries.orEmpty().take(3)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.History, null, tint = SharevoColors.Muted)
        Spacer(Modifier.width(10.dp))
        Text(
            stringResource(R.string.home_recent),
            style = MaterialTheme.typography.titleLarge,
            color = SharevoColors.Navy,
            modifier = Modifier.weight(1f),
        )
        Row(
            Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onSeeAll).padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.home_see_all), color = SharevoColors.Muted, style = MaterialTheme.typography.bodyMedium)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = SharevoColors.Muted)
        }
    }
    Spacer(Modifier.height(12.dp))
    if (recent.isEmpty()) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.home_recent_empty), color = SharevoColors.Muted, style = MaterialTheme.typography.bodyMedium)
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            recent.forEach { RecentRow(it) }
        }
    }
}

@Composable
private fun RecentRow(entry: HistoryEntry) {
    val context = LocalContext.current
    val title = entry.fileNames.firstOrNull().orEmpty() +
        if (entry.fileNames.size > 1) "  +${entry.fileNames.size - 1}" else ""
    GlassCard(Modifier.fillMaxWidth(), contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(Icons.Rounded.Description, size = 52.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = SharevoColors.Navy,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    buildString {
                        if (entry.totalBytes > 0) append(Formatter.formatShortFileSize(context, entry.totalBytes)).append(" • ")
                        append(DateUtils.getRelativeTimeSpanString(entry.timeMillis))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SharevoColors.Muted,
                )
            }
            Icon(Icons.Rounded.CheckCircle, null, tint = SharevoColors.Online, modifier = Modifier.size(28.dp))
        }
    }
}
