package com.sharevo.app.ui.send.picker

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sharevo.app.data.Thumbnails
import com.sharevo.app.R
import com.sharevo.app.data.MediaFolder
import com.sharevo.app.data.MediaItem
import com.sharevo.app.ui.components.IconBubble
import com.sharevo.app.ui.send.SendViewModel
import com.sharevo.app.ui.theme.SharevoColors

private val gridPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp)

/** Grid of photo / video thumbnails; tap toggles selection. */
@Composable
fun MediaGrid(items: List<MediaItem>, vm: SendViewModel, modifier: Modifier = Modifier) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(104.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = gridPadding,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(items, key = { it.uri.toString() }) { item ->
            val picked = item.toPickedFile()
            val selected = vm.isSelected(picked)
            Box(
                Modifier
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SharevoColors.GlassFill)
                    .clickable { vm.toggle(picked) }
            ) {
                AsyncImage(
                    model = Thumbnails.model(item.uri),
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (selected) Box(Modifier.fillMaxSize().background(SharevoColors.Primary.copy(alpha = 0.25f)))
                SelectMark(selected, Modifier.align(Alignment.TopEnd).padding(6.dp), size = 22.dp)
                if (item.durationMs > 0) {
                    Row(
                        Modifier.align(Alignment.BottomStart).padding(6.dp)
                            .clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.5f))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(12.dp))
                        Text(formatDuration(item.durationMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

/** Grid of albums / folders with a cover image. Tap opens, the check mark selects the whole folder. */
@Composable
fun FolderGrid(
    folders: List<MediaFolder>,
    vm: SendViewModel,
    onOpen: (MediaFolder) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = gridPadding,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(folders, key = { it.id }) { folder ->
            val files = folder.items.map { it.toPickedFile() }
            val allSelected = files.all { vm.isSelected(it) }
            Column(
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(SharevoColors.GlassFill)
                    .clickable { onOpen(folder) }
            ) {
                Box(Modifier.fillMaxWidth().aspectRatio(1.2f)) {
                    AsyncImage(
                        model = folder.cover?.uri?.let(Thumbnails::model),
                        contentDescription = folder.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    SelectMark(
                        allSelected,
                        Modifier.align(Alignment.TopEnd).padding(8.dp).clickable { vm.toggleAll(files) },
                        size = 28.dp,
                    )
                }
                Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text(
                        folder.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = SharevoColors.Navy,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(R.string.picker_items_count, folder.items.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = SharevoColors.Muted,
                    )
                }
            }
        }
    }
}

/** Header shown inside an opened folder: back, name and "select all". */
@Composable
fun OpenFolderHeader(title: String, files: List<com.sharevo.app.transfer.PickedFile>, vm: SendViewModel, onClose: () -> Unit) {
    val allSelected = files.isNotEmpty() && files.all { vm.isSelected(it) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), tint = SharevoColors.Navy)
        }
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = SharevoColors.Navy,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        TextButton(onClick = { vm.toggleAll(files) }) {
            Text(stringResource(if (allSelected) R.string.picker_unselect_all else R.string.picker_select_all))
        }
    }
}

/** List of songs with name, length and size. */
@Composable
fun MusicList(items: List<MediaItem>, vm: SendViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
        items(items, key = { it.uri.toString() }) { item ->
            val picked = item.toPickedFile()
            val selected = vm.isSelected(picked)
            PickerRow(
                selected = selected,
                onClick = { vm.toggle(picked) },
                leading = { IconBubble(Icons.Rounded.MusicNote, 44.dp, shape = RoundedCornerShape(12.dp)) },
                title = item.name,
                subtitle = listOfNotNull(
                    item.durationMs.takeIf { it > 0 }?.let { formatDuration(it) },
                    Formatter.formatShortFileSize(context, item.size),
                ).joinToString(" • "),
            )
        }
    }
}

/** List of folders (music / videos): tap opens, the check mark selects the whole folder. */
@Composable
fun FolderList(folders: List<MediaFolder>, vm: SendViewModel, onOpen: (MediaFolder) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
        items(folders, key = { it.id }) { folder ->
            val files = folder.items.map { it.toPickedFile() }
            PickerRow(
                selected = files.all { vm.isSelected(it) },
                onClick = { onOpen(folder) },
                onSelect = { vm.toggleAll(files) },
                leading = { IconBubble(Icons.Rounded.Folder, 44.dp, shape = RoundedCornerShape(12.dp), tint = Color(0xFFF5B324)) },
                title = folder.name,
                subtitle = stringResource(R.string.picker_items_count, folder.items.size),
            )
        }
    }
}

/**
 * Generic picker row. [onClick] is the row tap; [onSelect] (defaults to [onClick]) is the check mark.
 */
@Composable
fun PickerRow(
    selected: Boolean,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onSelect: () -> Unit = onClick,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) SharevoColors.Primary.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = SharevoColors.Navy,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SharevoColors.Muted)
            }
        }
        Box(Modifier.clickable(onClick = onSelect).padding(6.dp)) { SelectMark(selected) }
    }
}
