package com.sharevo.app.ui.send.picker

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import com.sharevo.app.data.ApkFile
import com.sharevo.app.data.ApkIcon
import com.sharevo.app.data.AppIcon
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sharevo.app.R
import com.sharevo.app.data.InstalledApp
import com.sharevo.app.data.StorageAccess
import com.sharevo.app.transfer.PickedFile
import com.sharevo.app.ui.components.IconBubble
import com.sharevo.app.ui.send.SendViewModel
import com.sharevo.app.ui.theme.SharevoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val listPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)

/** Installed apps, five per row: icon with a small name under it. */
@Composable
fun InstalledAppsGrid(apps: List<InstalledApp>, vm: SendViewModel) {
    AppTileGrid {
        items(apps, key = { it.packageName }) { app ->
            val picked = remember(app.packageName) { app.toPickedFile() }
            AppTile(
                label = app.label,
                selected = vm.isSelected(picked),
                onClick = { vm.toggle(picked) },
            ) {
                AsyncImage(model = AppIcon(app.packageName), contentDescription = app.label, modifier = Modifier.size(44.dp))
            }
        }
    }
}

/** APK files on storage, five per row like installed apps, with the icon of the app inside each. */
@Composable
fun ApkFileList(files: List<ApkFile>, vm: SendViewModel) {
    AppTileGrid {
        items(files, key = { it.picked.uri.toString() }) { apk ->
            val file = apk.picked
            AppTile(
                label = file.name.removeSuffix(".apk").removeSuffix(".APK"),
                selected = vm.isSelected(file),
                onClick = { vm.toggle(file) },
            ) {
                val fallback = @Composable { IconBubble(Icons.Rounded.Android, 44.dp, tint = Color(0xFF3DBE55)) }
                if (apk.path != null) {
                    SubcomposeAsyncImage(
                        model = ApkIcon(apk.path),
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                        error = { fallback() },
                    )
                } else {
                    fallback()
                }
            }
        }
    }
}

@Composable
private fun AppTileGrid(content: androidx.compose.foundation.lazy.grid.LazyGridScope.() -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(5),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        // A clear gap on both axes so neighbouring selected tiles never merge into one block.
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

/** One app tile: icon, check mark when selected, small name under it. */
@Composable
private fun AppTile(label: String, selected: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .clip(shape)
            .background(if (selected) SharevoColors.Primary.copy(alpha = 0.22f) else Color.Transparent)
            .border(1.dp, if (selected) SharevoColors.Primary.copy(alpha = 0.7f) else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            icon()
            if (selected) SelectMark(true, Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp), size = 18.dp)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
            color = SharevoColors.Navy,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun PlainFileList(files: List<PickedFile>, vm: SendViewModel, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    val context = LocalContext.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding) {
        items(files, key = { it.uri.toString() }) { file ->
            PickerRow(
                selected = vm.isSelected(file),
                onClick = { vm.toggle(file) },
                leading = { IconBubble(icon, 44.dp, shape = RoundedCornerShape(12.dp), tint = Color(0xFF3DBE55)) },
                title = file.name,
                subtitle = Formatter.formatShortFileSize(context, maxOf(file.size, 0L)),
            )
        }
    }
}

/** Card asking for "All files access", needed to browse storage and find APK files on Android 11+. */
@Composable
fun AllFilesAccessGate(onGranted: () -> Unit = {}, content: @Composable () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(StorageAccess.hasAllFiles(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val now = StorageAccess.hasAllFiles(context)
        if (now && !granted) onGranted()
        granted = now
    }
    if (granted) {
        content()
    } else {
        CenteredMessage(
            text = stringResource(R.string.picker_all_files_needed),
            action = stringResource(R.string.picker_allow),
        ) {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            }
            runCatching { context.startActivity(intent) }
        }
    }
}

/** Internal-storage browser: open folders, pick files, or select a whole folder. */
@Composable
fun StorageBrowser(vm: SendViewModel, matches: (String) -> Boolean = { true }) {
    val context = LocalContext.current
    val root = remember { StorageAccess.root }
    var dir by remember { mutableStateOf(root) }
    var entries by remember { mutableStateOf<List<File>?>(null) }
    var busyFolder by remember { mutableStateOf<String?>(null) }
    var folderToSelect by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(dir) {
        entries = null
        entries = withContext(Dispatchers.IO) { StorageAccess.list(dir) }
    }
    // Selecting a whole folder walks it on a background thread.
    LaunchedEffect(folderToSelect) {
        val folder = folderToSelect ?: return@LaunchedEffect
        busyFolder = folder.path
        val files = withContext(Dispatchers.IO) { StorageAccess.allFilesIn(folder).map(StorageAccess::toPickedFile) }
        vm.toggleAll(files)
        busyFolder = null
        folderToSelect = null
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (dir != root) {
                IconButton(onClick = { dir.parentFile?.let { dir = it } }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), tint = SharevoColors.Navy)
                }
            }
            Text(
                if (dir == root) stringResource(R.string.picker_internal_storage)
                else dir.path.removePrefix(root.path).trimStart('/'),
                style = MaterialTheme.typography.titleSmall,
                color = SharevoColors.Navy,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        val list = entries?.filter { matches(it.name) }
        when {
            list == null -> CenteredLoading()
            list.isEmpty() -> CenteredMessage(stringResource(R.string.picker_empty_folder))
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding) {
                items(list, key = { it.path }) { file ->
                    if (file.isDirectory) {
                        PickerRow(
                            selected = false,
                            onClick = { dir = file },
                            onSelect = { folderToSelect = file },
                            leading = {
                                Box {
                                    IconBubble(Icons.Rounded.Folder, 44.dp, shape = RoundedCornerShape(12.dp), tint = Color(0xFFF5B324))
                                }
                            },
                            title = file.name,
                            subtitle = if (busyFolder == file.path) stringResource(R.string.picker_selecting) else "",
                        )
                    } else {
                        val picked = remember(file.path) { StorageAccess.toPickedFile(file) }
                        PickerRow(
                            selected = vm.isSelected(picked),
                            onClick = { vm.toggle(picked) },
                            leading = { IconBubble(Icons.Rounded.Description, 44.dp, shape = RoundedCornerShape(12.dp)) },
                            title = file.name,
                            subtitle = Formatter.formatShortFileSize(context, file.length()),
                        )
                    }
                }
            }
        }
    }
}
