package com.sharevo.app.transfer

import android.net.Uri
import java.net.InetAddress

/** A file the user picked to send. [size] is -1 when the provider does not report it. */
data class PickedFile(val uri: Uri, val name: String, val size: Long)

/** A receiver found on the local network. */
data class PeerDevice(val name: String, val host: InetAddress, val port: Int)

data class TransferProgress(
    val peerName: String,
    val fileName: String,
    val fileIndex: Int,
    val fileCount: Int,
    val bytesDone: Long,
    /** Sum of all file sizes, or -1 when at least one size is unknown. */
    val totalBytes: Long,
) {
    /** 0..1, or null when the total size is unknown. */
    val fraction: Float?
        get() = if (totalBytes > 0) (bytesDone.toFloat() / totalBytes).coerceIn(0f, 1f) else null
}

sealed interface TransferStatus {
    data object Idle : TransferStatus
    data object Waiting : TransferStatus
    data class Running(val progress: TransferProgress) : TransferStatus
    data class Completed(val peerName: String, val fileNames: List<String>) : TransferStatus
    data class Failed(val reason: String) : TransferStatus
}
