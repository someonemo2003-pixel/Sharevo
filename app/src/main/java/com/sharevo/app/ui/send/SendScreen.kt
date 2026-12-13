package com.sharevo.app.ui.send

import android.content.Context
import android.widget.Toast
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.sharevo.app.transfer.ConnectCode
import com.sharevo.app.transfer.PeerDevice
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
import com.sharevo.app.ui.send.picker.PickerViewModel
import com.sharevo.app.ui.send.picker.SendPickerScreen
import com.sharevo.app.ui.theme.SharevoColors

/** The whole send flow: pick files -> nearby devices -> transfer. */
@Composable
fun SendScreen(vm: SendViewModel, picker: PickerViewModel, onExit: () -> Unit) {
    val leave = {
        if (vm.stage == SendStage.PickFiles) onExit() else vm.back()
    }
    BackHandler(onBack = leave)

    when (vm.stage) {
        SendStage.PickFiles -> SendPickerScreen(vm, picker, onBack = leave, onSend = vm::findReceivers)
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
            val invalidCode = stringResource(R.string.scan_invalid)
            val scannerMissing = stringResource(R.string.scan_unavailable)
            NearbyDevicesScreen(
                peers = peers,
                onBack = leave,
                onRefresh = vm::refreshDevices,
                onConnect = vm::sendTo,
                onScan = {
                    scanConnectCode(
                        context,
                        onPeer = vm::sendTo,
                        onError = { invalid ->
                            Toast.makeText(context, if (invalid) invalidCode else scannerMissing, Toast.LENGTH_LONG).show()
                        },
                    )
                },
            )
        }
        SendStage.Transfer -> GlassScreen(stringResource(R.string.send_title), onBack = leave) {
            TransferStage(vm)
        }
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

/** Opens Google's QR scanner (no camera permission needed) and turns a receiver's code into a device. */
private fun scanConnectCode(context: Context, onPeer: (PeerDevice) -> Unit, onError: (invalid: Boolean) -> Unit) {
    val options = GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .build()
    GmsBarcodeScanning.getClient(context, options).startScan()
        .addOnSuccessListener { barcode ->
            val peer = barcode.rawValue?.let(ConnectCode::parse)?.let(ConnectCode::toPeer)
            if (peer != null) onPeer(peer) else onError(true)
        }
        .addOnFailureListener { onError(false) }
}
