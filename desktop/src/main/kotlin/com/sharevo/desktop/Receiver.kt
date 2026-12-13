package com.sharevo.desktop

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.net.ProtocolException
import java.net.ServerSocket
import java.net.Socket
import javax.jmdns.JmDNS
import javax.jmdns.ServiceInfo
import kotlin.concurrent.thread

/**
 * Always-on receiver: listens on a TCP port and announces itself over mDNS as "_sharevo._tcp",
 * exactly like a phone in Receive mode, so phones on the same Wi-Fi list this PC as a device.
 */
class Receiver(private val folder: () -> File) {

    private val _status = MutableStateFlow<Status>(Status.Idle)
    val status: StateFlow<Status> = _status

    private val _announced = MutableStateFlow(false)
    val announced: StateFlow<Boolean> = _announced

    private var server: ServerSocket? = null

    /** Text of the QR code a phone scans (Send > Scan) to connect straight to this computer. */
    fun connectCode(name: String): String? {
        val port = server?.localPort ?: return null
        val hosts = Network.lanAddresses().mapNotNull { it.hostAddress }
        if (hosts.isEmpty()) return null
        val n = java.net.URLEncoder.encode(name.take(40), "UTF-8").replace("+", "%20")
        return "sharevo://connect?n=$n&p=$port&h=${hosts.joinToString(",")}"
    }
    private val dns = mutableListOf<JmDNS>()

    fun start() {
        val s = ServerSocket().apply {
            runCatching { receiveBufferSize = 2 * 1024 * 1024 }
            bind(java.net.InetSocketAddress(0))
        }
        server = s
        thread(name = "sharevo-accept", isDaemon = true) {
            while (!s.isClosed) {
                val socket = runCatching { s.accept() }.getOrNull() ?: break
                // One transfer at a time keeps progress simple, as on the phone.
                runCatching { socket.use(::handle) }.onFailure { e ->
                    _status.value = Status.Failed(e.message ?: e.javaClass.simpleName)
                }
            }
        }
        thread(name = "sharevo-announce", isDaemon = true) { announce(s.localPort) }
    }

    /** Re-announces after the device name or the network changed. */
    fun reannounce() {
        val port = server?.localPort ?: return
        thread(name = "sharevo-announce", isDaemon = true) {
            closeDns()
            announce(port)
        }
    }

    private fun closeDns() = synchronized(dns) {
        dns.forEach { runCatching { it.unregisterAllServices(); it.close() } }
        dns.clear()
    }

    /** Registers the service on every LAN adapter (JmDNS works per address). */
    private fun announce(port: Int) {
        Network.lanAddresses().forEach { address ->
            runCatching {
                val j = JmDNS.create(address, Network.deviceName)
                j.registerService(ServiceInfo.create(Protocol.SERVICE_TYPE, Network.deviceName, port, ""))
                synchronized(dns) { dns += j }
            }
        }
        _announced.value = synchronized(dns) { dns.isNotEmpty() }
    }

    fun clearStatus() {
        if (_status.value !is Status.Running) _status.value = Status.Idle
    }

    fun stop() {
        runCatching { server?.close() }
        closeDns()
    }

    private fun handle(socket: Socket) {
        socket.soTimeout = Protocol.READ_TIMEOUT_MS
        runCatching { socket.tcpNoDelay = true }
        val input = DataInputStream(BufferedInputStream(socket.getInputStream(), 1024 * 1024))
        val out = DataOutputStream(socket.getOutputStream())

        if (input.readInt() != Protocol.MAGIC) throw ProtocolException("Not a Sharevo sender")
        val version = input.readInt()
        if (version != Protocol.VERSION && version != Protocol.VERSION_LEGACY) {
            throw ProtocolException("Unsupported version $version")
        }
        if (version >= 2) input.readInt() // sender's app version; the PC never exchanges updates
        val senderName = input.readUTF().take(60)
        val fileCount = input.readInt()
        if (fileCount !in 0..Protocol.MAX_FILES) throw ProtocolException("Bad file count")
        val total = input.readLong()

        out.writeByte(Protocol.ACCEPT.toInt())
        if (version >= 2) out.writeInt(Protocol.APP_VERSION)
        out.flush()

        val dir = folder().apply { mkdirs() }
        val saved = mutableListOf<String>()
        val buffer = ByteArray(Protocol.CHUNK_SIZE)
        var done = 0L
        var lastReported = 0L
        repeat(fileCount) { index ->
            val name = Protocol.sanitizeFileName(input.readUTF())
            input.readLong()
            fun report() {
                _status.value = Status.Running(Progress(senderName, name, index, fileCount, done, total))
            }
            report()
            val target = uniqueFile(dir, name)
            val part = File(dir, target.name + ".part")
            try {
                part.outputStream().buffered(1024 * 1024).use { dst ->
                    while (true) {
                        val n = input.readInt()
                        if (n == 0) break
                        if (n !in 1..Protocol.CHUNK_SIZE) throw ProtocolException("Bad chunk length $n")
                        input.readFully(buffer, 0, n)
                        dst.write(buffer, 0, n)
                        done += n
                        if (done - lastReported >= 256 * 1024) {
                            lastReported = done
                            report()
                        }
                    }
                }
                if (!part.renameTo(target)) throw ProtocolException("Cannot save $name")
                saved += target.name
            } catch (e: Exception) {
                part.delete()
                throw e
            }
            report()
        }
        out.writeByte(Protocol.DONE.toInt())
        out.flush()
        _status.value = Status.Completed(senderName, saved)
        History.add(History.Entry(sent = false, peer = senderName, files = saved, bytes = done))
    }

    private fun uniqueFile(dir: File, name: String): File {
        var file = File(dir, name)
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
        var i = 1
        while (file.exists() || File(dir, file.name + ".part").exists()) file = File(dir, "$base ($i)$ext").also { i++ }
        return file
    }
}
