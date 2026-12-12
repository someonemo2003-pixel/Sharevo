package com.sharevo.app.ui.home

import android.os.Environment
import android.os.StatFs
import android.text.format.Formatter
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sharevo.app.R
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
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            TopPill(Icons.Rounded.PersonAdd, stringResource(R.string.invite_title), onInvite)
            TopPill(Icons.Rounded.Language, stringResource(R.string.webshare_title), onWebShare)
        }
        Header()
        Spacer(Modifier.height(20.dp))

        UpdateBanner(updateState, onUpdate, onInstallUpdate, onDismissUpdate)
        if (updateState !is UpdateState.None) Spacer(Modifier.height(16.dp))

        SendReceiveCard(onSend, onReceive)
        Spacer(Modifier.height(24.dp))
    }
}

/** Small glass pill button used for the Invite / WebShare shortcuts. */
@Composable
private fun TopPill(icon: ImageVector, label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.6f))
            .border(1.dp, SharevoColors.GlassBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = SharevoColors.Primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = SharevoColors.Navy)
    }
}

@Composable
private fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBubble(
            Icons.Rounded.SwapHoriz,
            size = 76.dp,
            brush = SharevoColors.LogoGradient,
            tint = Color.White,
            shape = RoundedCornerShape(24.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = SharevoColors.Navy,
            )
            Text(
                stringResource(R.string.home_tagline_short),
                style = MaterialTheme.typography.bodyLarge,
                color = SharevoColors.Muted,
            )
        }
    }
}

@Composable
private fun SendReceiveCard(onSend: () -> Unit, onReceive: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), contentPadding = 12.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BigAction(
                icon = Icons.AutoMirrored.Rounded.Send,
                title = stringResource(R.string.action_send),
                subtitle = stringResource(R.string.home_send_sub),
                filled = true,
                onClick = onSend,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.width(1.dp).height(120.dp).background(Color.White.copy(alpha = 0.8f)))
            BigAction(
                icon = Icons.Rounded.Download,
                title = stringResource(R.string.action_receive),
                subtitle = stringResource(R.string.home_receive_sub),
                filled = false,
                onClick = onReceive,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BigAction(
    icon: ImageVector,
    title: String,
    subtitle: String,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBubble(
            icon,
            size = 96.dp,
            brush = if (filled) SharevoColors.SendGradient else null,
            tint = if (filled) Color.White else SharevoColors.Primary,
        )
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = SharevoColors.Navy)
        Spacer(Modifier.height(4.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = SharevoColors.Muted,
            textAlign = TextAlign.Center,
        )
    }
}

