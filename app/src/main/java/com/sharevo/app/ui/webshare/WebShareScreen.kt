package com.sharevo.app.ui.webshare

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sharevo.app.R
import com.sharevo.app.transfer.WifiDirectPermissions
import com.sharevo.app.ui.components.GlassCard
import com.sharevo.app.ui.components.GlassScreen
import com.sharevo.app.ui.components.QrCode
import com.sharevo.app.ui.components.wifiQrText
import com.sharevo.app.ui.send.SendViewModel
import com.sharevo.app.ui.theme.SharevoColors
import com.sharevo.app.webshare.WebShareService

/**
 * WebShare: any phone or computer with a browser can download the selected files (and the
 * Sharevo app) or upload files to this phone, by scanning the QR code or typing the address.
 */
@Composable
fun WebShareScreen(vm: SendViewModel, onPickFiles: () -> Unit, onExit: () -> Unit) {
    val context = LocalContext.current
    val state by WebShareService.state.collectAsState()

    // Offer the files currently selected in the send picker.
    LaunchedEffect(Unit) {
        snapshotFlow { vm.files.toList() }.collect { WebShareService.sharedFiles.value = it }
    }
    LaunchedEffect(Unit) { WebShareService.start(context) }

    val hotspotPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        WebShareService.hotspotOn(context)
    }

    val leave = {
        WebShareService.stop(context)
        onExit()
    }
    BackHandler(onBack = leave)

    GlassScreen(stringResource(R.string.webshare_title), onBack = leave) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Address + QR
            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.webshare_step_open), style = MaterialTheme.typography.titleMedium, color = SharevoColors.Navy)
                Spacer(Modifier.height(12.dp))
                val url = state.urls.firstOrNull()
                if (url == null) {
                    Text(stringResource(R.string.webshare_no_network), color = SharevoColors.Muted)
                } else {
                    QrCode(url, Modifier.align(Alignment.CenterHorizontally))
                    Spacer(Modifier.height(12.dp))
                    SelectionContainer {
                        Text(
                            url,
                            style = MaterialTheme.typography.titleSmall,
                            color = SharevoColors.Primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.webshare_same_network),
                    style = MaterialTheme.typography.bodySmall,
                    color = SharevoColors.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // 2. Hotspot for devices that are not on the same network
            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.webshare_hotspot_title), style = MaterialTheme.typography.titleMedium, color = SharevoColors.Navy)
                val hs = state.hotspot
                if (hs == null) {
                    Text(stringResource(R.string.webshare_hotspot_hint), style = MaterialTheme.typography.bodySmall, color = SharevoColors.Muted)
                    if (state.hotspotError) {
                        Text(stringResource(R.string.webshare_hotspot_error), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            if (WifiDirectPermissions.granted(context)) WebShareService.hotspotOn(context)
                            else hotspotPermission.launch(WifiDirectPermissions.required)
                        },
                        shape = CircleShape,
                    ) { Text(stringResource(R.string.webshare_hotspot_on)) }
                } else {
                    Text(stringResource(R.string.webshare_hotspot_scan), style = MaterialTheme.typography.bodySmall, color = SharevoColors.Muted)
                    Spacer(Modifier.height(10.dp))
                    QrCode(wifiQrText(hs.ssid, hs.password), Modifier.align(Alignment.CenterHorizontally), size = 170.dp)
                    Spacer(Modifier.height(8.dp))
                    SelectionContainer {
                        Text(
                            if (hs.password.isEmpty()) stringResource(R.string.webshare_hotspot_open, hs.ssid)
                            else stringResource(R.string.webshare_hotspot_creds, hs.ssid, hs.password),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SharevoColors.Navy,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    TextButton(onClick = { WebShareService.hotspotOff(context) }) {
                        Text(stringResource(R.string.webshare_hotspot_off))
                    }
                }
            }

            // 3. Shared files
            GlassCard(Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.webshare_shared_files, vm.files.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = SharevoColors.Navy,
                )
                vm.files.take(5).forEach {
                    Text("• ${it.name}", style = MaterialTheme.typography.bodySmall, color = SharevoColors.Muted, maxLines = 1)
                }
                if (vm.files.size > 5) Text("…", color = SharevoColors.Muted)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onPickFiles, shape = CircleShape) { Text(stringResource(R.string.webshare_choose_files)) }
                    if (vm.files.isNotEmpty()) {
                        TextButton(onClick = vm::clearSelection) { Text(stringResource(R.string.picker_clear)) }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.webshare_uploads_hint), style = MaterialTheme.typography.bodySmall, color = SharevoColors.Muted)
                if (state.uploads > 0) {
                    Text(
                        stringResource(R.string.webshare_uploads_count, state.uploads),
                        style = MaterialTheme.typography.bodySmall,
                        color = SharevoColors.Online,
                    )
                }
            }
        }
        OutlinedButton(
            onClick = leave,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp).height(52.dp),
        ) { Text(stringResource(R.string.webshare_stop)) }
    }
}
