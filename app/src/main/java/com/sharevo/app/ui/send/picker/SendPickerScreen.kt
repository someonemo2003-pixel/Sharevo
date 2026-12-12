package com.sharevo.app.ui.send.picker

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sharevo.app.R
import com.sharevo.app.data.MediaFolder
import com.sharevo.app.data.MediaKind
import com.sharevo.app.data.MediaPermissions
import com.sharevo.app.data.groupIntoFolders
import com.sharevo.app.ui.components.GlassScreen
import com.sharevo.app.ui.send.SendViewModel
import com.sharevo.app.ui.theme.SharevoColors

/**
 * Send picker: compact category tabs on top (Apps, Photos, Videos, Music, Files), small sub-tabs
 * under them, the content filling the rest, and a selection bar with the Send button at the bottom.
 */
@Composable
fun SendPickerScreen(
    vm: SendViewModel,
    picker: PickerViewModel,
    onBack: () -> Unit,
    onSend: () -> Unit,
    actionLabel: String? = null,
) {
    val context = LocalContext.current
    BackHandler(onBack = onBack)

    // Ask for media access once; reload the media lists when granted.
    val mediaPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        MediaKind.entries.forEach { kind -> picker.loadMedia(kind, force = true) }
    }
    // Always open with the search closed, so the keyboard never pops up by itself.
    // Search (and the keyboard) only opens when the user taps the search button.
    var focusSearch by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        picker.searching = false
        picker.query = ""
    }
    LaunchedEffect(Unit) {
        if (MediaKind.entries.any { !MediaPermissions.granted(context, it) }) {
            mediaPermission.launch(MediaPermissions.required)
        }
    }

    GlassScreen(
        stringResource(R.string.send_title),
        onBack = onBack,
        action = {
            IconButton(onClick = {
                picker.searching = !picker.searching
                focusSearch = picker.searching
                if (!picker.searching) picker.query = ""
            }) {
                Icon(
                    if (picker.searching) Icons.Rounded.SearchOff else Icons.Rounded.Search,
                    stringResource(R.string.picker_search),
                    tint = SharevoColors.Navy,
                )
            }
        },
    ) {
        if (picker.searching) SearchField(picker, focus = focusSearch) { focusSearch = false }
        CategoryBar(picker.tab) { picker.tab = it }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when (picker.tab) {
                PickerTab.Apps -> AppsSection(vm, picker)
                PickerTab.Photos -> VisualSection(vm, picker, MediaKind.Images)
                PickerTab.Videos -> VisualSection(vm, picker, MediaKind.Videos)
                PickerTab.Music -> MusicSection(vm, picker)
                PickerTab.Files -> FilesSection(vm, picker)
            }
        }
        SelectionBar(vm, onSend, actionLabel ?: stringResource(R.string.action_send))
    }
}

@Composable
private fun SearchField(picker: PickerViewModel, focus: Boolean, onFocused: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focus) {
        if (focus) {
            focusRequester.requestFocus()
            onFocused()
        }
    }
    OutlinedTextField(
        value = picker.query,
        onValueChange = { picker.query = it },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 8.dp).focusRequester(focusRequester),
        placeholder = { Text(stringResource(R.string.picker_search_hint)) },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = {
            if (picker.query.isNotEmpty()) {
                IconButton(onClick = { picker.query = "" }) { Icon(Icons.Rounded.Close, stringResource(R.string.picker_search_clear)) }
            }
        },
        singleLine = true,
        shape = CircleShape,
    )
}

@Composable
private fun CategoryBar(selected: PickerTab, onSelect: (PickerTab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CategoryChip(Icons.Rounded.Android, stringResource(R.string.picker_apps), selected == PickerTab.Apps) { onSelect(PickerTab.Apps) }
        CategoryChip(Icons.Rounded.Image, stringResource(R.string.quick_photos), selected == PickerTab.Photos) { onSelect(PickerTab.Photos) }
        CategoryChip(Icons.Rounded.Videocam, stringResource(R.string.quick_videos), selected == PickerTab.Videos) { onSelect(PickerTab.Videos) }
        CategoryChip(Icons.Rounded.MusicNote, stringResource(R.string.picker_music), selected == PickerTab.Music) { onSelect(PickerTab.Music) }
        CategoryChip(Icons.Rounded.Folder, stringResource(R.string.tab_files), selected == PickerTab.Files) { onSelect(PickerTab.Files) }
    }
}

@Composable
private fun AppsSection(vm: SendViewModel, picker: PickerViewModel) {
    var sub by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        SubTabs(listOf(stringResource(R.string.picker_installed), stringResource(R.string.picker_apk_files)), sub) { sub = it }
        if (sub == 0) {
            LaunchedEffect(Unit) { picker.loadApps() }
            val apps = picker.apps.value
            when {
                apps == null -> CenteredLoading()
                apps.isEmpty() -> CenteredMessage(stringResource(R.string.picker_nothing))
                else -> {
                    val shown = apps.filter { picker.matches(it.label) }
                    if (shown.isEmpty()) CenteredMessage(stringResource(R.string.picker_no_results))
                    else InstalledAppsGrid(shown, vm)
                }
            }
        } else {
            AllFilesAccessGate(onGranted = { picker.loadApkFiles(force = true) }) {
                LaunchedEffect(Unit) { picker.loadApkFiles() }
                val files = picker.apkFiles.value
                when {
                    files == null -> CenteredLoading()
                    files.isEmpty() -> CenteredMessage(stringResource(R.string.picker_no_apk))
                    else -> {
                        val shown = files.filter { picker.matches(it.picked.name) }
                        if (shown.isEmpty()) CenteredMessage(stringResource(R.string.picker_no_results))
                        else ApkFileList(shown, vm)
                    }
                }
            }
        }
    }
}

/** Photos (All / Albums) and videos (All / Folders). */
@Composable
private fun VisualSection(vm: SendViewModel, picker: PickerViewModel, kind: MediaKind) {
    var sub by rememberSaveable(kind) { mutableIntStateOf(0) }
    var openFolderId by rememberSaveable(kind) { mutableStateOf<String?>(null) }
    LaunchedEffect(kind) { picker.loadMedia(kind) }
    val all = picker.media(kind).value
    val items = remember(all, picker.query) { all?.filter { picker.matches(it.name) } }
    val folders = remember(items) { items?.groupIntoFolders().orEmpty() }

    Column(Modifier.fillMaxSize()) {
        SubTabs(
            listOf(
                stringResource(R.string.picker_all),
                stringResource(if (kind == MediaKind.Images) R.string.picker_albums else R.string.picker_folders),
            ),
            sub,
        ) { sub = it; openFolderId = null }

        val open = folders.firstOrNull { it.id == openFolderId }
        when {
            items == null -> if (picker.media(kind).loading) CenteredLoading() else NoMediaAccess()
            items.isEmpty() -> CenteredMessage(
                stringResource(if (picker.query.isBlank()) R.string.picker_nothing else R.string.picker_no_results)
            )
            sub == 0 -> MediaGrid(items, vm)
            open != null -> {
                BackHandler { openFolderId = null }
                OpenFolderHeader(open.name, open.items.map { it.toPickedFile() }, vm) { openFolderId = null }
                MediaGrid(open.items, vm)
            }
            else -> FolderGrid(folders, vm, onOpen = { openFolderId = it.id })
        }
    }
}

@Composable
private fun MusicSection(vm: SendViewModel, picker: PickerViewModel) {
    var sub by rememberSaveable { mutableIntStateOf(0) }
    var openFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { picker.loadMedia(MediaKind.Audio) }
    val all = picker.music.value
    val items = remember(all, picker.query) { all?.filter { picker.matches(it.name) } }
    val folders: List<MediaFolder> = remember(items) { items?.groupIntoFolders().orEmpty() }

    Column(Modifier.fillMaxSize()) {
        SubTabs(listOf(stringResource(R.string.picker_all), stringResource(R.string.picker_folders)), sub) {
            sub = it; openFolderId = null
        }
        val open = folders.firstOrNull { it.id == openFolderId }
        when {
            items == null -> if (picker.music.loading) CenteredLoading() else NoMediaAccess()
            items.isEmpty() -> CenteredMessage(
                stringResource(if (picker.query.isBlank()) R.string.picker_nothing else R.string.picker_no_results)
            )
            sub == 0 -> MusicList(items, vm)
            open != null -> {
                BackHandler { openFolderId = null }
                OpenFolderHeader(open.name, open.items.map { it.toPickedFile() }, vm) { openFolderId = null }
                MusicList(open.items, vm)
            }
            else -> FolderList(folders, vm, onOpen = { openFolderId = it.id })
        }
    }
}

@Composable
private fun FilesSection(vm: SendViewModel, picker: PickerViewModel) {
    val systemPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        vm.addFiles(uris)
    }
    Column(Modifier.fillMaxSize()) {
        TextButton(
            onClick = { systemPicker.launch(arrayOf("*/*")) },
            modifier = Modifier.padding(horizontal = 8.dp),
        ) { Text(stringResource(R.string.picker_other_apps)) }
        AllFilesAccessGate { StorageBrowser(vm, picker::matches) }
    }
}

@Composable
private fun NoMediaAccess() {
    CenteredMessage(stringResource(R.string.picker_media_needed))
}

@Composable
private fun SelectionBar(vm: SendViewModel, onSend: () -> Unit, label: String) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(28.dp)
    Row(
        Modifier
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(SharevoColors.BarFill)
            .border(1.dp, SharevoColors.GlassBorder, shape)
            .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (vm.files.isNotEmpty()) {
            IconButton(onClick = vm::clearSelection) {
                Icon(Icons.Rounded.Close, stringResource(R.string.picker_clear), tint = SharevoColors.Muted)
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.send_selected_count, vm.files.size),
                style = MaterialTheme.typography.titleSmall,
                color = SharevoColors.Navy,
            )
            if (vm.files.isNotEmpty()) {
                Text(
                    Formatter.formatShortFileSize(context, vm.selectedBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = SharevoColors.Muted,
                )
            }
        }
        Button(onClick = onSend, enabled = vm.files.isNotEmpty(), shape = CircleShape) {
            Icon(Icons.AutoMirrored.Rounded.Send, null, Modifier.padding(end = 6.dp))
            Text(label)
        }
    }
}
