package com.sharevo.app.ui.send

import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sharevo.app.R
import com.sharevo.app.transfer.TransferStatus
import com.sharevo.app.ui.components.TransferStatusView
import com.sharevo.app.ui.screens.ScreenScaffold

@Composable
fun SendScreen(
    initialFiles: List<Uri>,
    onExit: () -> Unit,
    vm: SendViewModel = viewModel(),
) {
    LaunchedEffect(Unit) { vm.addInitialFiles(initialFiles) }

    val leave = {
        if (vm.stage == SendStage.PickFiles) onExit() else vm.back()
    }
    BackHandler(onBack = leave)

    ScreenScaffold(title = stringResource(R.string.send_title), onBack = leave) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            when (vm.stage) {
                SendStage.PickFiles -> PickFilesStage(vm)
                SendStage.ChooseDevice -> ChooseDeviceStage(vm)
                SendStage.Transfer -> TransferStage(vm)
            }
        }
    }
}

@Composable
private fun ColumnScope.PickFilesStage(vm: SendViewModel) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        vm.addFiles(uris)
    }

    OutlinedButton(
        onClick = { picker.launch(arrayOf("*/*")) },
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(R.string.send_pick_files)) }

    Spacer(Modifier.height(12.dp))
    Text(
        if (vm.files.isEmpty()) stringResource(R.string.send_no_files)
        else stringResource(R.string.send_selected_count, vm.files.size)
    )

    LazyColumn(Modifier.weight(1f)) {
        items(vm.files, key = { it.uri.toString() }) { file ->
            ListItem(
                headlineContent = { Text(file.name) },
                supportingContent = {
                    if (file.size >= 0) Text(Formatter.formatShortFileSize(context, file.size))
                },
                trailingContent = {
                    TextButton(onClick = { vm.removeFile(file) }) { Text(stringResource(R.string.action_remove)) }
                },
            )
        }
    }

    Button(
        onClick = vm::findReceivers,
        enabled = vm.files.isNotEmpty(),
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) { Text(stringResource(R.string.send_next)) }
}

@Composable
private fun ColumnScope.ChooseDeviceStage(vm: SendViewModel) {
    val peers by vm.peers.collectAsState()

    Text(stringResource(R.string.send_choose_device), style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))

    if (peers.isEmpty()) {
        Column(
            Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator()
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.send_searching), textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.send_searching_hint),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    } else {
        LazyColumn(Modifier.weight(1f)) {
            items(peers, key = { it.name }) { peer ->
                ListItem(
                    headlineContent = { Text(peer.name) },
                    supportingContent = { Text(peer.host.hostAddress ?: "") },
                    modifier = Modifier.clickable { vm.sendTo(peer) },
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.TransferStage(vm: SendViewModel) {
    val status by vm.status.collectAsState()

    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center) {
        TransferStatusView(status = status, sending = true)
    }

    when (status) {
        is TransferStatus.Completed -> Button(
            onClick = vm::finish,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text(stringResource(R.string.action_done)) }

        is TransferStatus.Failed -> Button(
            onClick = vm::back,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text(stringResource(R.string.action_retry)) }

        else -> OutlinedButton(
            onClick = vm::back,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text(stringResource(R.string.action_cancel)) }
    }
}
