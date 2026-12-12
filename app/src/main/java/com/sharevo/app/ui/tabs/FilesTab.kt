package com.sharevo.app.ui.tabs

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sharevo.app.R
import com.sharevo.app.data.ReceivedFile
import com.sharevo.app.data.ReceivedFiles
import com.sharevo.app.transfer.ReceiveService
import com.sharevo.app.ui.components.GlassCard
import com.sharevo.app.ui.components.IconBubble
import com.sharevo.app.ui.theme.SharevoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Files received with Sharevo (Download/Sharevo). */
@Composable
fun FilesTab(modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    var files by remember { mutableStateOf<List<ReceivedFile>>(emptyList()) }
    var reloadKey by remember { mutableIntStateOf(0) }
    val receiveStatus by ReceiveService.status.collectAsState()

    LaunchedEffect(reloadKey, receiveStatus) {
        files = withContext(Dispatchers.IO) { runCatching { ReceivedFiles.list(context) }.getOrDefault(emptyList()) }
    }

    if (onBack != null) androidx.activity.compose.BackHandler(onBack = onBack)

    TabPage(
        title = stringResource(R.string.received_files),
        modifier = modifier,
        onBack = onBack,
        action = {
            IconButton(onClick = { reloadKey++ }) {
                Icon(Icons.Rounded.Refresh, stringResource(R.string.nearby_refresh), tint = SharevoColors.Navy)
            }
        },
    ) {
        Text(
            stringResource(R.string.receive_saved_in),
            style = MaterialTheme.typography.bodyMedium,
            color = SharevoColors.Muted,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(12.dp))
        if (files.isEmpty()) {
            EmptyState(Icons.Rounded.FolderOpen, stringResource(R.string.files_empty))
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                items(files, key = { it.uri.toString() }) { file ->
                    GlassCard(
                        Modifier.fillMaxWidth(),
                        onClick = { ReceivedFiles.open(context, file) },
                        contentPadding = 12.dp,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBubble(Icons.Rounded.Description, size = 44.dp, shape = RoundedCornerShape(12.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    file.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = SharevoColors.Navy,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${Formatter.formatShortFileSize(context, file.size)} • " +
                                        DateUtils.getRelativeTimeSpanString(file.modifiedMillis),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SharevoColors.Muted,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}
