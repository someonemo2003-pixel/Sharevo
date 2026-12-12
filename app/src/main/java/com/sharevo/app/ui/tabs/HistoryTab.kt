package com.sharevo.app.ui.tabs

import android.text.format.DateUtils
import android.text.format.Formatter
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sharevo.app.R
import com.sharevo.app.data.HistoryEntry
import com.sharevo.app.data.HistoryStore
import com.sharevo.app.ui.components.GlassCard
import com.sharevo.app.ui.components.IconBubble
import com.sharevo.app.ui.theme.SharevoColors

@Composable
fun HistoryTab(onOpenReceived: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val entries by remember { HistoryStore.entries(context) }.collectAsState()
    val list = entries.orEmpty()

    androidx.activity.compose.BackHandler(onBack = onBack)

    TabPage(
        title = stringResource(R.string.tab_history),
        modifier = modifier,
        onBack = onBack,
        action = {
            IconButton(onClick = onOpenReceived) {
                Icon(Icons.Rounded.FolderOpen, stringResource(R.string.received_files), tint = SharevoColors.Primary)
            }
            if (list.isNotEmpty()) {
                TextButton(onClick = { HistoryStore.clear(context) }) { Text(stringResource(R.string.history_clear)) }
            }
        },
    ) {
        if (list.isEmpty()) {
            EmptyState(Icons.Rounded.History, stringResource(R.string.history_empty))
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                items(list) { entry ->
                    HistoryRow(entry)
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(entry: HistoryEntry) {
    val context = LocalContext.current
    GlassCard(Modifier.fillMaxWidth(), contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(
                if (entry.sent) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                size = 44.dp,
                brush = if (entry.sent) SharevoColors.SendGradient else null,
                tint = if (entry.sent) Color.White else SharevoColors.Primary,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(
                        if (entry.sent) R.string.history_sent_to else R.string.history_received_from,
                        entry.peerName,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = SharevoColors.Navy,
                )
                Text(
                    entry.fileNames.joinToString("، "),
                    style = MaterialTheme.typography.bodySmall,
                    color = SharevoColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    buildString {
                        append(stringResource(R.string.history_files_count, entry.fileNames.size))
                        if (entry.totalBytes > 0) append(" • ").append(Formatter.formatShortFileSize(context, entry.totalBytes))
                        append(" • ")
                        append(DateUtils.getRelativeTimeSpanString(entry.timeMillis))
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SharevoColors.Muted,
                )
            }
        }
    }
}
