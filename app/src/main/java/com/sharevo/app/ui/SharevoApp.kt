package com.sharevo.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sharevo.app.R
import com.sharevo.app.ui.components.AppBackground
import com.sharevo.app.ui.components.BottomItem
import com.sharevo.app.ui.components.GlassBottomBar
import com.sharevo.app.ui.home.HomeScreen
import com.sharevo.app.ui.home.QuickAction
import com.sharevo.app.ui.screens.ReceiveScreen
import com.sharevo.app.ui.send.AppsPickerScreen
import com.sharevo.app.ui.send.SendScreen
import com.sharevo.app.ui.send.SendViewModel
import com.sharevo.app.ui.tabs.FilesTab
import com.sharevo.app.ui.tabs.HistoryTab
import com.sharevo.app.ui.tabs.ProfileTab
import com.sharevo.app.update.UpdateViewModel

/** Full-screen flows shown on top of the tabs. */
enum class Overlay { None, Send, Receive, Apps }

private const val TAB_HOME = 0
private const val TAB_HISTORY = 1
private const val TAB_FILES = 2
private const val TAB_PROFILE = 3

@Composable
fun SharevoApp(initialFiles: List<Uri> = emptyList()) {
    val sendVm: SendViewModel = viewModel()
    val updates: UpdateViewModel = viewModel()

    var tab by rememberSaveable { mutableIntStateOf(TAB_HOME) }
    var overlay by rememberSaveable {
        mutableStateOf(if (initialFiles.isNotEmpty()) Overlay.Send else Overlay.None)
    }

    LaunchedEffect(Unit) {
        sendVm.addInitialFiles(initialFiles)
        updates.checkOnce()
    }

    // Quick-action pickers: whatever the user picks goes straight into the send list.
    val openSend: (List<Uri>) -> Unit = { uris ->
        if (uris.isNotEmpty()) {
            sendVm.addFiles(uris)
            overlay = Overlay.Send
        }
    }
    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(), openSend)
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), openSend)

    when (overlay) {
        Overlay.Send -> SendScreen(sendVm, onExit = { overlay = Overlay.None })
        Overlay.Receive -> ReceiveScreen(onExit = { overlay = Overlay.None })
        Overlay.Apps -> AppsPickerScreen(
            onBack = { overlay = Overlay.None },
            onPicked = { apps ->
                sendVm.addPicked(apps.map { it.toPickedFile() })
                overlay = Overlay.Send
            },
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
                            onQuickAction = { action ->
                                when (action) {
                                    QuickAction.Photos -> mediaPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                    QuickAction.Videos -> mediaPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                    QuickAction.Apps -> overlay = Overlay.Apps
                                    QuickAction.Files -> filePicker.launch(arrayOf("*/*"))
                                }
                            },
                            onOpenFiles = { tab = TAB_FILES },
                            onSettings = { tab = TAB_PROFILE },
                        )
                        TAB_HISTORY -> HistoryTab()
                        TAB_FILES -> FilesTab()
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
                        BottomItem(Icons.Rounded.History, stringResource(R.string.tab_history)),
                        BottomItem(Icons.Rounded.Folder, stringResource(R.string.tab_files)),
                        BottomItem(Icons.Rounded.Person, stringResource(R.string.tab_profile)),
                    ),
                    selected = tab,
                    onSelect = { tab = it },
                )
            }
        }
    }
}
