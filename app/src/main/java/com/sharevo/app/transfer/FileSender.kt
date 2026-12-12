package com.sharevo.app.transfer

import android.content.Context
import com.sharevo.app.transfer.Protocol.CHUNK_SIZE
import com.sharevo.app.update.PeerUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

class FileSender(private val context: Context) {

    @Volatile
    private var socket: Socket? = null

    /** The receiver closed the connection before accepting: probably an older app that only knows v1. */
    private class HandshakeRejected : IOException("Receiver refused the transfer")

    /** Sends [files] to [peer]. Throws on failure; cancel the coroutine (or call [abort]) to stop. */
    suspend fun send(
        peer: PeerDevice,
        files: List<PickedFile>,
        onProgress: (TransferProgress) -> Unit,
    ) {
        val locks = TransferLocks.acquire(context)
        try {
            try {
                sendSession(peer, files, onProgress, Protocol.VERSION)
            } catch (e: HandshakeRejected) {
                sendSession(peer, files, onProgress, Protocol.VERSION_LEGACY)
            }
        } finally {
            locks.release()
        }
    }

    private suspend fun sendSession(
        peer: PeerDevice,
        files: List<PickedFile>,
        onProgress: (TransferProgress) -> Unit,
        version: Int,
    ) = withContext(Dispatchers.IO) {
        val host = requireNotNull(peer.host) { "Receiver address unknown" }
        connectWithRetry(host, peer.port).also { socket = it }.use { s ->
            s.soTimeout = Protocol.READ_TIMEOUT_MS
            val out = DataOutputStream(BufferedOutputStream(s.getOutputStream(), TransferLocks.IO_BUFFER))
            val input = DataInputStream(BufferedInputStream(s.getInputStream()))

            val total = if (files.any { it.size < 0 }) -1L else files.sumOf { it.size }
            out.writeInt(Protocol.MAGIC)
            out.writeInt(version)
            if (version >= 2) out.writeInt(PeerUpdate.ownVersion)
            out.writeUTF(DeviceName.get(context))
            out.writeInt(files.size)
            out.writeLong(total)
            out.flush()
            val accepted = try {
                input.readByte() == Protocol.ACCEPT
            } catch (e: IOException) {
                false
            }
            if (!accepted) {
                if (version >= 2) throw HandshakeRejected()
                throw IOException("Receiver refused the transfer")
            }
            val peerApp = if (version >= 2) input.readInt() else 0

            val buffer = ByteArray(CHUNK_SIZE)
            var done = 0L
            var lastReported = 0L
            files.forEachIndexed { index, file ->
                fun report() = onProgress(
                    TransferProgress(peer.name, file.name, index, files.size, done, total)
                )
                report()
                out.writeUTF(Protocol.sanitizeFileName(file.name))
                out.writeLong(file.size)
                val stream = context.contentResolver.openInputStream(file.uri)?.buffered(TransferLocks.IO_BUFFER)
                    ?: throw IOException("Cannot open ${file.name}")
                stream.use { src ->
                    while (true) {
                        ensureActive()
                        val n = src.read(buffer)
                        if (n < 0) break
                        if (n == 0) continue
                        out.writeInt(n)
                        out.write(buffer, 0, n)
                        done += n
                        if (done - lastReported >= 256 * 1024) {
                            lastReported = done
                            report()
                        }
                    }
                }
                out.writeInt(0)
                report()
            }
            out.flush()
            if (input.readByte() != Protocol.DONE) throw IOException("Receiver did not confirm")

            // Files are delivered; a failed update exchange must not fail the transfer.
            if (version >= 2) runCatching {
                when (PeerUpdate.direction(peerApp)) {
                    1 -> PeerUpdate.send(context, s.getOutputStream())
                    -1 -> PeerUpdate.receive(context, input, peer.name)
                }
            }
        }
        socket = null
    }

    /**
     * Right after joining a Wi-Fi Direct group the link can need a moment before it carries
     * traffic, so retry the connection a few times before giving up.
     */
    private suspend fun connectWithRetry(host: InetAddress, port: Int): Socket {
        var last: IOException? = null
        repeat(6) { attempt ->
            val s = Socket()
            TransferLocks.tune(s) // buffer sizes must be set before connecting
            try {
                s.connect(InetSocketAddress(host, port), Protocol.CONNECT_TIMEOUT_MS)
                return s
            } catch (e: IOException) {
                runCatching { s.close() }
                last = e
                if (attempt < 5) delay(1_000)
            }
        }
        throw last ?: IOException("Cannot connect")
    }

    /** Unblocks a send that is stuck on the network. */
    fun abort() {
        runCatching { socket?.close() }
    }
}
