package com.sharevo.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import javax.jmdns.JmDNS
import javax.jmdns.ServiceEvent
import javax.jmdns.ServiceListener
import kotlin.concurrent.thread

/** A phone (or PC) in Receive mode on the same network. */
data class Peer(val name: String, val host: InetAddress, val port: Int)

/** Finds receivers over mDNS on every LAN adapter. */
class Discovery {
    private val _peers = MutableStateFlow<List<Peer>>(emptyList())
    val peers: StateFlow<List<Peer>> = _peers
    private val dns = mutableListOf<JmDNS>()

    private val listener = object : ServiceListener {
        override fun serviceAdded(event: ServiceEvent) {
            event.dns.requestServiceInfo(event.type, event.name, 3_000)
        }

        override fun serviceRemoved(event: ServiceEvent) {
            _peers.update { list -> list.filterNot { it.name == event.name } }
        }

        override fun serviceResolved(event: ServiceEvent) {
            val info = event.info
            val host = info.inet4Addresses.firstOrNull() ?: info.inetAddresses.firstOrNull { it is Inet4Address } ?: return
            if (info.name == Network.deviceName) return // ourselves
            val peer = Peer(info.name, host, info.port)
            _peers.update { list -> list.filterNot { it.name == peer.name } + peer }
        }
    }

    fun start() {
        thread(name = "sharevo-discovery", isDaemon = true) {
            Network.lanAddresses().forEach { address ->
                runCatching {
                    val j = JmDNS.create(address, "${Network.deviceName}-scan")
                    j.addServiceListener(Protocol.SERVICE_TYPE, listener)
                    synchronized(dns) { dns += j }
                }
            }
        }
    }

    fun stop() {
        synchronized(dns) {
            dns.forEach { runCatching { it.removeServiceListener(Protocol.SERVICE_TYPE, listener); it.close() } }
            dns.clear()
        }
    }
}

class Sender {
    private val _status = MutableStateFlow<Status>(Status.Idle)
    val status: StateFlow<Status> = _status

    @Volatile
    private var socket: Socket? = null

    private class HandshakeRejected : IOException("Receiver refused the transfer")

    suspend fun send(peer: Peer, files: List<File>) {
        try {
            try {
                session(peer, files, Protocol.VERSION)
            } catch (e: HandshakeRejected) {
                session(peer, files, Protocol.VERSION_LEGACY)
            }
            _status.value = Status.Completed(peer.name, files.map { it.name })
            History.add(History.Entry(sent = true, peer = peer.name, files = files.map { it.name }, bytes = files.sumOf { it.length() }))
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) {
                _status.value = Status.Idle
                throw e
            }
            _status.value = Status.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    fun abort() {
        runCatching { socket?.close() }
    }

    fun reset() {
        _status.value = Status.Idle
    }

    private suspend fun session(peer: Peer, files: List<File>, version: Int) = withContext(Dispatchers.IO) {
        connect(peer).also { socket = it }.use { s ->
            s.soTimeout = Protocol.READ_TIMEOUT_MS
            val out = DataOutputStream(BufferedOutputStream(s.getOutputStream(), 1024 * 1024))
            val input = DataInputStream(BufferedInputStream(s.getInputStream()))
            val total = files.sumOf { it.length() }

            out.writeInt(Protocol.MAGIC)
            out.writeInt(version)
            if (version >= 2) out.writeInt(Protocol.APP_VERSION)
            out.writeUTF(Network.deviceName)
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
            if (version >= 2) input.readInt() // receiver's app version; PCs don't exchange updates

            val buffer = ByteArray(Protocol.CHUNK_SIZE)
            var done = 0L
            var lastReported = 0L
            files.forEachIndexed { index, file ->
                fun report() {
                    _status.value = Status.Running(Progress(peer.name, file.name, index, files.size, done, total))
                }
                report()
                out.writeUTF(Protocol.sanitizeFileName(file.name))
                out.writeLong(file.length())
                file.inputStream().buffered(1024 * 1024).use { src ->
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
            // A phone with a newer app may try to send its APK next (only to phones, which
            // announce a version > 0). We announced 0, so nothing follows; just close.
        }
        socket = null
    }

    private suspend fun connect(peer: Peer): Socket {
        var last: IOException? = null
        repeat(3) { attempt ->
            val s = Socket()
            runCatching {
                s.tcpNoDelay = true
                s.sendBufferSize = 2 * 1024 * 1024
                s.receiveBufferSize = 2 * 1024 * 1024
            }
            try {
                s.connect(InetSocketAddress(peer.host, peer.port), Protocol.CONNECT_TIMEOUT_MS)
                return s
            } catch (e: IOException) {
                runCatching { s.close() }
                last = e
                if (attempt < 2) delay(1_000)
            }
        }
        throw last ?: IOException("Cannot connect")
    }
}
