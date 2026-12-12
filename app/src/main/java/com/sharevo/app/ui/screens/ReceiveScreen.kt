package com.sharevo.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sharevo.app.R
import com.sharevo.app.transfer.DeviceName
import com.sharevo.app.transfer.ReceiveService
import com.sharevo.app.transfer.TransferStatus
import com.sharevo.app.ui.components.TransferStatusView

@Composable
fun ReceiveScreen(onExit: () -> Unit) {
    val context = LocalContext.current
    val deviceName = remember { DeviceName.get(context) }
    val status by ReceiveService.status.collectAsState()

    // Ask for notification permission (Android 13+) for the progress notification,
    // then start listening whatever the answer is.
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { ReceiveService.start(context) }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            ReceiveService.start(context)
        }
    }

    val leave = {
        ReceiveService.stop(context)
        onExit()
    }
    BackHandler(onBack = leave)

    ScreenScaffold(title = stringResource(R.string.receive_title), onBack = leave) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TransferStatusView(status = status, sending = false)
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.receive_device_name, deviceName))
            if (status !is TransferStatus.Running) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.receive_hint),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
