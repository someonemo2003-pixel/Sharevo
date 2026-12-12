package com.sharevo.app.transfer

import android.net.Uri
import java.net.InetAddress

/** A file the user picked to send. [size] is -1 when the provider does not report it. */
data class PickedFile(val uri: Uri, val name: String, val size: Long)

/** How to join a receiver's Wi-Fi Direct group. */
data class P2pTarget(val deviceAddress: String, val networkName: String, val passphrase: String)

/**
 * A receiver the sender can reach. Found either on the shared Wi-Fi network ([host] known),
 * or over Wi-Fi Direct ([p2p] set; the address is known only after joining its group).
 */
data class PeerDevice(
    val name: String,
    val host: InetAddress?,
    val port: Int,
    val p2p: P2pTarget? = null,
) {
    val viaWifiDirect: Boolean get() = p2p != null
    val id: String get() = if (p2p != null) "p2p:${p2p.deviceAddress}" else "lan:$name"
}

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
