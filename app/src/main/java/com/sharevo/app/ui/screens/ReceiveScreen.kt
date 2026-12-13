package com.sharevo.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sharevo.app.R
import com.sharevo.app.transfer.DeviceName
import com.sharevo.app.transfer.ReceiveService
import com.sharevo.app.transfer.TransferStatus
import com.sharevo.app.transfer.WifiDirectPermissions
import com.sharevo.app.transfer.WifiDirectState
import com.sharevo.app.ui.components.GlassCard
import com.sharevo.app.ui.components.GlassScreen
import com.sharevo.app.ui.components.IconBubble
import com.sharevo.app.ui.components.QrCode
import com.sharevo.app.ui.components.TransferStatusView
import com.sharevo.app.ui.theme.SharevoColors

@Composable
fun ReceiveScreen(onExit: () -> Unit) {
    val context = LocalContext.current
    val deviceName = remember { DeviceName.get(context) }
    val status by ReceiveService.status.collectAsState()

    val wifiDirect by ReceiveService.wifiDirect.collectAsState()
    val connectCode by ReceiveService.connectCode.collectAsState()

    // Ask for the progress-notification permission (Android 13+) and the Wi-Fi Direct permission,
    // then start listening whatever the answers are: same-Wi-Fi transfers work without them.
    val permissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { ReceiveService.start(context) }

    LaunchedEffect(Unit) {
        val needed = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
            if (WifiDirectPermissions.supported(context)) addAll(WifiDirectPermissions.required)
        }
        if (needed.isEmpty()) ReceiveService.start(context) else permissions.launch(needed.toTypedArray())
    }

    val leave = {
        ReceiveService.stop(context)
        onExit()
    }
    BackHandler(onBack = leave)

    GlassScreen(stringResource(R.string.receive_title), onBack = leave) {
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val code = connectCode
            if (code != null && status !is TransferStatus.Running) {
                QrCode(code, size = 180.dp)
            } else {
                IconBubble(
                    Icons.Rounded.PhoneAndroid,
                    size = 96.dp,
                    brush = SharevoColors.LogoGradient,
                    tint = Color.White,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(deviceName, style = MaterialTheme.typography.titleLarge, color = SharevoColors.Navy)
            Text(
                stringResource(R.string.receive_visible_as),
                style = MaterialTheme.typography.bodyMedium,
                color = SharevoColors.Muted,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(
                    when (wifiDirect) {
                        WifiDirectState.Ready -> R.string.receive_direct_ready
                        WifiDirectState.Unavailable -> R.string.receive_direct_unavailable
                        else -> R.string.receive_direct_starting
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = if (wifiDirect == WifiDirectState.Ready) SharevoColors.Online else SharevoColors.Muted,
                textAlign = TextAlign.Center,
            )
            if (code != null && status !is TransferStatus.Running) {
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.receive_qr_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = SharevoColors.Muted,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(20.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                TransferStatusView(status = status, sending = false)
            }
            if (status !is TransferStatus.Running) {
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.receive_hint),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SharevoColors.Muted,
                )
            }
        }
    }
}
