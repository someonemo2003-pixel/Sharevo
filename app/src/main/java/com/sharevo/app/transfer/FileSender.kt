package com.sharevo.app.transfer

import android.content.Context
import com.sharevo.app.transfer.Protocol.CHUNK_SIZE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

class FileSender(private val context: Context) {

    @Volatile
    private var socket: Socket? = null

    /** Sends [files] to [peer]. Throws on failure; cancel the coroutine (or call [abort]) to stop. */
    suspend fun send(
        peer: PeerDevice,
        files: List<PickedFile>,
        onProgress: (TransferProgress) -> Unit,
    ) = withContext(Dispatchers.IO) {
        Socket().also { socket = it }.use { s ->
            s.connect(InetSocketAddress(peer.host, peer.port), Protocol.CONNECT_TIMEOUT_MS)
            s.soTimeout = Protocol.READ_TIMEOUT_MS
            val out = DataOutputStream(BufferedOutputStream(s.getOutputStream(), CHUNK_SIZE))
            val input = DataInputStream(BufferedInputStream(s.getInputStream()))

            val total = if (files.any { it.size < 0 }) -1L else files.sumOf { it.size }
            out.writeInt(Protocol.MAGIC)
            out.writeInt(Protocol.VERSION)
            out.writeUTF(DeviceName.get(context))
            out.writeInt(files.size)
            out.writeLong(total)
            out.flush()
            if (input.readByte() != Protocol.ACCEPT) throw IOException("Receiver refused the transfer")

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
                val stream = context.contentResolver.openInputStream(file.uri)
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
        }
        socket = null
    }

    /** Unblocks a send that is stuck on the network. */
    fun abort() {
        runCatching { socket?.close() }
    }
}
