package com.sharevo.app.ui

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sharevo.app.R
import com.sharevo.app.ui.components.AboutDialog
import com.sharevo.app.ui.components.AppBackground
import com.sharevo.app.ui.components.BottomItem
import com.sharevo.app.ui.components.GlassBottomBar
import com.sharevo.app.ui.home.HomeScreen
import com.sharevo.app.ui.screens.ReceiveScreen
import com.sharevo.app.ui.send.SendScreen
import com.sharevo.app.ui.send.SendViewModel
import com.sharevo.app.ui.send.picker.PickerViewModel
import com.sharevo.app.ui.send.picker.SendPickerScreen
import com.sharevo.app.ui.webshare.InviteScreen
import com.sharevo.app.ui.webshare.WebShareScreen
import com.sharevo.app.ui.tabs.FilesTab
import com.sharevo.app.ui.tabs.HistoryTab
import com.sharevo.app.ui.tabs.ProfileTab
import com.sharevo.app.update.PeerUpdate
import com.sharevo.app.update.PeerUpdateDialog
import com.sharevo.app.update.UpdateViewModel

/** Full-screen flows shown on top of the tabs. */
enum class Overlay { None, Send, Receive, WebShare, WebSharePick, Invite, ReceivedFiles, History }

private const val TAB_HOME = 0
private const val TAB_PROFILE = 1

@Composable
fun SharevoApp(initialFiles: List<Uri> = emptyList()) {
    val sendVm: SendViewModel = viewModel()
    val updates: UpdateViewModel = viewModel()
    val picker: PickerViewModel = viewModel()

    var tab by rememberSaveable { mutableIntStateOf(TAB_HOME) }
    var overlay by rememberSaveable {
        mutableStateOf(if (initialFiles.isNotEmpty()) Overlay.Send else Overlay.None)
    }

    var showAbout by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        sendVm.addInitialFiles(initialFiles)
        updates.checkOnce()
    }

    if (showAbout) AboutDialog(onDismiss = { showAbout = false })
    // A newer Sharevo received from the other phone during a transfer.
    val peerUpdate by PeerUpdate.available.collectAsState()
    peerUpdate?.let { offer -> PeerUpdateDialog(offer) }

    when (overlay) {
        Overlay.Send -> SendScreen(sendVm, picker, onExit = { overlay = Overlay.None })
        Overlay.Receive -> ReceiveScreen(onExit = { overlay = Overlay.None })
        Overlay.WebShare -> WebShareScreen(
            vm = sendVm,
            onPickFiles = { overlay = Overlay.WebSharePick },
            onExit = { overlay = Overlay.None },
        )
        // The same picker as Send; its button brings the chosen files back to WebShare.
        Overlay.WebSharePick -> SendPickerScreen(
            vm = sendVm,
            picker = picker,
            onBack = { overlay = Overlay.WebShare },
            onSend = { overlay = Overlay.WebShare },
            actionLabel = stringResource(R.string.action_done),
        )
        Overlay.History -> AppBackground {
            HistoryTab(
                onOpenReceived = { overlay = Overlay.ReceivedFiles },
                onBack = { overlay = Overlay.None },
            )
        }
        Overlay.ReceivedFiles -> AppBackground {
            FilesTab(onBack = { overlay = Overlay.None })
        }
        Overlay.Invite -> InviteScreen(
            onOpenWebShare = { overlay = Overlay.WebShare },
            onExit = { overlay = Overlay.None },
        )
        Overlay.None -> AppBackground {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    when (tab) {
                        TAB_HOME -> HomeScreen(
                            updateState = updates.state,
                            onUpdate = updates::startUpdate,
                            onInstallUpdate = updates::install,
                            onDismissUpdate = updates::dismiss,
                            onSend = { overlay = Overlay.Send },
                            onReceive = { overlay = Overlay.Receive },
                            onInvite = { overlay = Overlay.Invite },
                            onWebShare = { overlay = Overlay.WebShare },
                            onHistory = { overlay = Overlay.History },
                            onAbout = { showAbout = true },
                        )
                        else -> ProfileTab(
                            updateState = updates.state,
                            onCheckUpdate = updates::checkNow,
                            onUpdate = updates::startUpdate,
                            onInstallUpdate = updates::install,
                            onDismissUpdate = updates::dismiss,
                        )
                    }
                }
                GlassBottomBar(
                    items = listOf(
                        BottomItem(Icons.Rounded.Home, stringResource(R.string.tab_home)),
                        BottomItem(Icons.Rounded.Settings, stringResource(R.string.tab_settings)),
                    ),
                    selected = tab,
                    onSelect = { tab = it },
                )
            }
        }
    }
}
