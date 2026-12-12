package com.sharevo.app.ui.components

import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sharevo.app.R
import com.sharevo.app.transfer.TransferStatus

/** Shows a transfer's progress or result. Used by both the send and receive screens. */
@Composable
fun TransferStatusView(status: TransferStatus, sending: Boolean) {
    val context = LocalContext.current
    val speed = remember { SpeedTracker() }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        when (status) {
            TransferStatus.Idle, TransferStatus.Waiting -> {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(if (sending) R.string.send_connecting else R.string.receive_waiting),
                    style = MaterialTheme.typography.titleLarge,
                )
            }

            is TransferStatus.Running -> {
                val p = status.progress
                speed.update(p.peerName + p.fileCount + p.totalBytes, p.bytesDone)
                Text(
                    stringResource(if (sending) R.string.send_sending_to else R.string.receive_receiving_from, p.peerName),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                val fraction = p.fraction
                if (fraction != null) {
                    LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.progress_file, p.fileIndex + 1, p.fileCount, p.fileName))
                Text(
                    if (p.totalBytes > 0) {
                        "${Formatter.formatShortFileSize(context, p.bytesDone)} / " +
                            Formatter.formatShortFileSize(context, p.totalBytes)
                    } else {
                        Formatter.formatShortFileSize(context, p.bytesDone)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (speed.bytesPerSecond > 0) {
                    Spacer(Modifier.height(4.dp))
                    val left = speed.secondsLeft(p.bytesDone, p.totalBytes)
                    Text(
                        if (left != null) {
                            stringResource(R.string.progress_speed_eta, SpeedTracker.formatSpeed(speed.bytesPerSecond), SpeedTracker.formatDuration(left))
                        } else {
                            SpeedTracker.formatSpeed(speed.bytesPerSecond)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            is TransferStatus.Completed -> {
                Text(
                    stringResource(
                        if (sending) R.string.send_done else R.string.receive_done,
                        status.fileNames.size,
                        status.peerName,
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
                val avg = remember(status) { speed.average() }
                if (avg > 0 && speed.doneBytes > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(
                            R.string.progress_avg_speed,
                            Formatter.formatShortFileSize(context, speed.doneBytes),
                            SpeedTracker.formatSpeed(avg),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (!sending) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.receive_saved_in), style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(8.dp))
                status.fileNames.take(10).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (status.fileNames.size > 10) Text("…")
            }

            is TransferStatus.Failed -> {
                Text(
                    stringResource(R.string.transfer_failed),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.height(8.dp))
                Text(status.reason, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
