package com.sharevo.app.transfer

import android.content.Context
import com.sharevo.app.transfer.Protocol.CHUNK_SIZE
import com.sharevo.app.update.PeerUpdate
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.ProtocolException
import java.net.Socket

class FileReceiver(private val context: Context) {

    private val saver = FileSaver(context)

    /** Handles one incoming session on [socket] and returns the saved file names. Blocking. */
    fun receive(socket: Socket, onProgress: (TransferProgress) -> Unit): List<String> {
        socket.soTimeout = Protocol.READ_TIMEOUT_MS
        TransferLocks.tune(socket)
        val input = DataInputStream(BufferedInputStream(socket.getInputStream(), TransferLocks.IO_BUFFER))
        val out = DataOutputStream(socket.getOutputStream())

        if (input.readInt() != Protocol.MAGIC) throw ProtocolException("Not a Sharevo sender")
        val version = input.readInt()
        if (version != Protocol.VERSION && version != Protocol.VERSION_LEGACY) {
            throw ProtocolException("Unsupported version $version")
        }
        val peerApp = if (version >= 2) input.readInt() else 0
        val senderName = input.readUTF().take(60)
        val fileCount = input.readInt()
        if (fileCount !in 0..Protocol.MAX_FILES) throw ProtocolException("Bad file count")
        val total = input.readLong()

        out.writeByte(Protocol.ACCEPT.toInt())
        if (version >= 2) out.writeInt(PeerUpdate.ownVersion)
        out.flush()

        val saved = mutableListOf<String>()
        val buffer = ByteArray(CHUNK_SIZE)
        var done = 0L
        var lastReported = 0L
        repeat(fileCount) { index ->
            val name = Protocol.sanitizeFileName(input.readUTF())
            input.readLong() // declared size; informational only
            fun report() = onProgress(TransferProgress(senderName, name, index, fileCount, done, total))
            report()

            val target = saver.create(name)
            try {
                target.stream.buffered(TransferLocks.IO_BUFFER).use { dst ->
                    while (true) {
                        val n = input.readInt()
                        if (n == 0) break
                        if (n !in 1..CHUNK_SIZE) throw ProtocolException("Bad chunk length $n")
                        input.readFully(buffer, 0, n)
                        dst.write(buffer, 0, n)
                        done += n
                        if (done - lastReported >= 256 * 1024) {
                            lastReported = done
                            report()
                        }
                    }
                }
                target.commit()
                saved += target.displayName
            } catch (e: Exception) {
                target.abort()
                throw e
            }
            report()
        }

        out.writeByte(Protocol.DONE.toInt())
        out.flush()

        // Files are safe; a failed update exchange must not fail the transfer.
        if (version >= 2) runCatching {
            when (PeerUpdate.direction(peerApp)) {
                1 -> PeerUpdate.send(context, socket.getOutputStream())
                -1 -> PeerUpdate.receive(context, input, senderName)
            }
        }
        return saved
    }
}
