package com.sharevo.app.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sharevo.app.R
import com.sharevo.app.ui.components.GlassCard
import com.sharevo.app.ui.theme.SharevoColors

/** Glass card shown while an update is available, downloading, ready or failed. */
@Composable
fun UpdateBanner(
    state: UpdateState,
    onUpdate: () -> Unit,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state is UpdateState.None || state is UpdateState.UpToDate || state is UpdateState.Checking) return
    GlassCard(modifier.fillMaxWidth(), contentPadding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.SystemUpdate, null, tint = SharevoColors.Primary)
            Spacer(Modifier.width(8.dp))
            Text(
                when (state) {
                    is UpdateState.Available -> stringResource(R.string.update_available, state.info.versionName)
                    is UpdateState.Downloading -> stringResource(R.string.update_downloading)
                    is UpdateState.Ready -> stringResource(R.string.update_ready)
                    is UpdateState.Failed -> stringResource(R.string.update_failed)
                    else -> ""
                },
                style = MaterialTheme.typography.titleMedium,
                color = SharevoColors.Navy,
            )
        }
        when (state) {
            is UpdateState.Downloading -> {
                Spacer(Modifier.height(10.dp))
                val p = state.progress
                if (p != null) {
                    LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
            is UpdateState.Ready -> {
                Text(
                    stringResource(R.string.update_allow_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = SharevoColors.Muted,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(onClick = onInstall) { Text(stringResource(R.string.update_install)) }
                }
            }
            is UpdateState.Available, is UpdateState.Failed -> {
                if (state is UpdateState.Failed) {
                    Text(state.reason, style = MaterialTheme.typography.bodySmall, color = SharevoColors.Muted)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.update_later)) }
                    Button(onClick = onUpdate) {
                        Text(
                            stringResource(
                                if (state is UpdateState.Failed) R.string.action_retry else R.string.update_now
                            )
                        )
                    }
                }
            }
            else -> Unit
        }
    }
}
