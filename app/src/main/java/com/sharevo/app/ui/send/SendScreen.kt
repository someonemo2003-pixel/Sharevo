package com.sharevo.app.ui.send

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sharevo.app.R
import com.sharevo.app.transfer.TransferStatus
import com.sharevo.app.transfer.WifiDirectPermissions
import com.sharevo.app.ui.components.GlassCard
import com.sharevo.app.ui.components.GlassScreen
import com.sharevo.app.ui.components.IconBubble
import com.sharevo.app.ui.components.TransferStatusView
import com.sharevo.app.ui.theme.SharevoColors

/** The whole send flow: chosen files -> nearby devices -> transfer. */
@Composable
fun SendScreen(vm: SendViewModel, onExit: () -> Unit) {
    val leave = {
        if (vm.stage == SendStage.PickFiles) onExit() else vm.back()
    }
    BackHandler(onBack = leave)

    when (vm.stage) {
        SendStage.PickFiles -> GlassScreen(stringResource(R.string.send_title), onBack = leave) {
            PickFilesStage(vm)
        }
        SendStage.ChooseDevice -> {
            // Wi-Fi Direct search needs a runtime permission; ask once, then (re)start the search.
            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { vm.startDiscovery() }
            val context = LocalContext.current
            LaunchedEffect(Unit) {
                if (WifiDirectPermissions.supported(context) && !WifiDirectPermissions.granted(context)) {
                    permissionLauncher.launch(WifiDirectPermissions.required)
                }
            }
            val peers by vm.peers.collectAsState()
            NearbyDevicesScreen(
                peers = peers,
                onBack = leave,
                onRefresh = vm::refreshDevices,
                onConnect = vm::sendTo,
            )
        }
        SendStage.Transfer -> GlassScreen(stringResource(R.string.send_title), onBack = leave) {
            TransferStage(vm)
        }
    }
}

@Composable
private fun ColumnScope.PickFilesStage(vm: SendViewModel) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        vm.addFiles(uris)
    }

    Column(Modifier.weight(1f).padding(horizontal = 20.dp)) {
        Text(
            if (vm.files.isEmpty()) stringResource(R.string.send_no_files)
            else stringResource(R.string.send_selected_count, vm.files.size),
            style = MaterialTheme.typography.titleMedium,
            color = SharevoColors.Navy,
        )
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth().weight(1f), contentPadding = 8.dp) {
            LazyColumn(Modifier.fillMaxSize()) {
                items(vm.files, key = { it.uri.toString() }) { file ->
                    Row(
                        Modifier.fillMaxWidth().padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconBubble(
                            Icons.Rounded.Description,
                            size = 44.dp,
                            shape = RoundedCornerShape(12.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                file.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = SharevoColors.Navy,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (file.size >= 0) {
                                Text(
                                    Formatter.formatShortFileSize(context, file.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SharevoColors.Muted,
                                )
                            }
                        }
                        IconButton(onClick = { vm.removeFile(file) }) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.action_remove), tint = SharevoColors.Muted)
                        }
                    }
                }
            }
        }
    }

    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedButton(
            onClick = { picker.launch(arrayOf("*/*")) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = CircleShape,
        ) {
            Icon(Icons.Rounded.Add, null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.send_pick_files))
        }
        Button(
            onClick = vm::findReceivers,
            enabled = vm.files.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = CircleShape,
        ) { Text(stringResource(R.string.send_next), style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
private fun ColumnScope.TransferStage(vm: SendViewModel) {
    val status by vm.status.collectAsState()

    Column(
        Modifier.weight(1f).fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        GlassCard(Modifier.fillMaxWidth()) {
            TransferStatusView(status = status, sending = true)
        }
    }

    val buttonModifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp).height(56.dp)
    when (status) {
        is TransferStatus.Completed -> Button(onClick = vm::finish, modifier = buttonModifier, shape = CircleShape) {
            Text(stringResource(R.string.action_done))
        }
        is TransferStatus.Failed -> Button(onClick = vm::back, modifier = buttonModifier, shape = CircleShape) {
            Text(stringResource(R.string.action_retry))
        }
        else -> OutlinedButton(onClick = vm::back, modifier = buttonModifier, shape = CircleShape) {
            Text(stringResource(R.string.action_cancel))
        }
    }
}
