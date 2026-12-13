package com.sharevo.app.ui.send

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sharevo.app.R
import com.sharevo.app.transfer.PeerDevice
import com.sharevo.app.ui.components.GlassScreen
import com.sharevo.app.ui.components.IconBubble
import com.sharevo.app.ui.components.OnlineDot
import com.sharevo.app.ui.theme.SharevoColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Radar-style search for receivers plus the list of devices found. */
@Composable
fun NearbyDevicesScreen(
    peers: List<PeerDevice>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onConnect: (PeerDevice) -> Unit,
    onScan: () -> Unit,
) {
    GlassScreen(
        title = stringResource(R.string.nearby_title),
        onBack = onBack,
        action = {
            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, stringResource(R.string.nearby_refresh), tint = SharevoColors.Navy)
            }
        },
    ) {
        Radar(peers, Modifier.fillMaxWidth().weight(1f))
        DevicesPanel(peers, onConnect, onScan)
    }
}

@Composable
private fun Radar(peers: List<PeerDevice>, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "radar")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        Box(Modifier.size(side), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2, size.height / 2)
                val maxR = size.minDimension / 2 * 0.92f
                listOf(0.38f, 0.62f, 0.86f).forEach { f ->
                    drawCircle(Color.White.copy(alpha = 0.55f), maxR * f, c, style = Stroke(1.5.dp.toPx()))
                }
                // Expanding pulse
                drawCircle(
                    Color.White.copy(alpha = 0.45f * (1f - pulse)),
                    radius = maxR * (0.3f + 0.7f * pulse),
                    center = c,
                    style = Stroke(3.dp.toPx()),
                )
                // A few twinkling dots on the rings
                listOf(200f, 320f, 40f, 130f).forEachIndexed { i, deg ->
                    val r = maxR * listOf(0.86f, 0.62f, 0.86f, 0.62f)[i]
                    val a = (deg * PI / 180).toFloat()
                    drawCircle(Color.White, 3.dp.toPx(), Offset(c.x + r * cos(a), c.y + r * sin(a)))
                }
            }

            // Centre "looking for devices" bubble
            Column(
                Modifier
                    .size(side * 0.34f)
                    .clip(CircleShape)
                    .background(SharevoColors.SendGradient)
                    .border(2.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Rounded.WifiTethering, null, tint = Color.White, modifier = Modifier.size(36.dp))
                Text(
                    stringResource(R.string.nearby_looking),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }

            // Found devices, spread evenly on the outer rings
            val ringPx = side.value * 0.46f * 0.80f
            peers.take(8).forEachIndexed { i, peer ->
                val angle = (-PI / 2 + i * 2 * PI / maxOf(peers.size.coerceAtMost(8), 1)).toFloat()
                val r = if (i % 2 == 0) ringPx else ringPx * 0.80f
                Column(
                    Modifier
                        .offset { IntOffset((r * cos(angle)).dp.roundToPx(), (r * sin(angle)).dp.roundToPx()) }
                        .widthIn(max = 96.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        IconBubble(Icons.Rounded.PhoneAndroid, size = 52.dp)
                        OnlineDot(Modifier.align(Alignment.BottomEnd))
                    }
                    Text(
                        peer.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun DevicesPanel(peers: List<PeerDevice>, onConnect: (PeerDevice) -> Unit, onScan: () -> Unit) {
    val shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SharevoColors.GlassFill)
            .border(1.dp, SharevoColors.GlassBorder, shape)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .size(width = 40.dp, height = 4.dp)
                .clip(CircleShape)
                .background(SharevoColors.Muted.copy(alpha = 0.4f))
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.nearby_available, peers.size),
                style = MaterialTheme.typography.titleMedium,
                color = SharevoColors.Navy,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = onScan,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = SharevoColors.Orange, contentColor = Color.White),
            ) {
                Icon(Icons.Rounded.QrCodeScanner, null, Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.nearby_scan))
            }
        }
        Spacer(Modifier.height(8.dp))
        if (peers.isEmpty()) {
            Text(
                stringResource(R.string.send_searching_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = SharevoColors.Muted,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        } else {
            LazyColumn(Modifier.fillMaxWidth().height((minOf(peers.size, 3) * 76).dp)) {
                items(peers, key = { it.id }) { peer ->
                    DeviceRow(peer, onConnect)
                    HorizontalDivider(color = SharevoColors.GlassBorder)
                }
            }
        }
    }
}

@Composable
private fun DeviceRow(peer: PeerDevice, onConnect: (PeerDevice) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(76.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(
            Icons.Rounded.PhoneAndroid,
            size = 52.dp,
            brush = SharevoColors.LogoGradient,
            tint = Color.White,
            shape = RoundedCornerShape(16.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                peer.name,
                style = MaterialTheme.typography.titleMedium,
                color = SharevoColors.Navy,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                OnlineDot(size = 8.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.nearby_device_available) + " • " + stringResource(
                        if (peer.viaWifiDirect) R.string.nearby_via_direct else R.string.nearby_via_lan
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = SharevoColors.Online,
                )
            }
        }
        Button(
            onClick = { onConnect(peer) },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = SharevoColors.Primary.copy(alpha = 0.18f),
                contentColor = Color.White,
            ),
        ) { Text(stringResource(R.string.nearby_connect)) }
    }
}
