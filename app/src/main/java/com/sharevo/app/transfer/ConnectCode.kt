package com.sharevo.app.transfer

import android.net.Uri
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

/**
 * The QR code shown on the receive screen. It holds everything a sender needs to connect
 * without searching: the receiver's name, port, local network addresses and, when it has one,
 * its Wi-Fi Direct group (name, password, address). Example:
 * sharevo://connect?n=Galaxy&p=40123&h=192.168.1.5&s=DIRECT-xy-Sharevo&k=pass1234&a=aa:bb:...
 */
object ConnectCode {
    private const val SCHEME = "sharevo"
    private const val HOST = "connect"

    fun build(name: String, port: Int, hosts: List<String>, p2p: P2pTarget?): String {
        val b = Uri.Builder().scheme(SCHEME).authority(HOST)
            .appendQueryParameter("n", name.take(40))
            .appendQueryParameter("p", port.toString())
        if (hosts.isNotEmpty()) b.appendQueryParameter("h", hosts.joinToString(","))
        if (p2p != null) {
            b.appendQueryParameter("s", p2p.networkName)
            b.appendQueryParameter("k", p2p.passphrase)
            b.appendQueryParameter("a", p2p.deviceAddress)
        }
        return b.build().toString()
    }

    /** What a scanned code points to, or null if it is not a Sharevo code. */
    data class Scanned(val name: String, val port: Int, val hosts: List<InetAddress>, val p2p: P2pTarget?)

    fun parse(text: String): Scanned? {
        val uri = runCatching { Uri.parse(text.trim()) }.getOrNull() ?: return null
        if (uri.scheme != SCHEME || uri.authority != HOST) return null
        val port = uri.getQueryParameter("p")?.toIntOrNull() ?: return null
        val name = uri.getQueryParameter("n").orEmpty().ifBlank { "Sharevo" }
        val hosts = uri.getQueryParameter("h").orEmpty().split(',')
            .mapNotNull { h -> h.trim().takeIf { it.isNotEmpty() }?.let { runCatching { InetAddress.getByName(it) }.getOrNull() } }
        val ssid = uri.getQueryParameter("s")
        val pass = uri.getQueryParameter("k")
        val p2p = if (!ssid.isNullOrBlank() && !pass.isNullOrBlank()) {
            P2pTarget(uri.getQueryParameter("a").orEmpty(), ssid, pass)
        } else null
        return Scanned(name, port, hosts, p2p)
    }

    /**
     * Turns a scanned code into a device to send to: a receiver address on a network this phone
     * is also on (same Wi-Fi or hotspot) is used directly, otherwise its Wi-Fi Direct group.
     */
    fun toPeer(code: Scanned): PeerDevice? {
        val mine = localInterfaces()
        val sameNet = code.hosts.firstOrNull { host ->
            host is Inet4Address && mine.any { (addr, prefix) -> sameSubnet(addr, host, prefix) }
        }
        return when {
            sameNet != null -> PeerDevice(code.name, sameNet, code.port)
            code.p2p != null -> PeerDevice(code.name, null, code.port, code.p2p)
            else -> code.hosts.firstOrNull()?.let { PeerDevice(code.name, it, code.port) }
        }
    }

    /** IPv4 addresses of this device on local networks (Wi-Fi, hotspot, Ethernet), not Wi-Fi Direct. */
    fun localAddresses(): List<String> =
        localInterfaces().map { it.first.hostAddress.orEmpty() }.filter { it.isNotEmpty() }

    private fun localInterfaces(): List<Pair<Inet4Address, Int>> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback && !it.name.startsWith("p2p") }
            .flatMap { nif ->
                nif.interfaceAddresses.mapNotNull { ia ->
                    val a = ia.address
                    if (a is Inet4Address && a.isSiteLocalAddress) a to ia.networkPrefixLength.toInt() else null
                }
            }
    }.getOrDefault(emptyList())

    private fun sameSubnet(a: Inet4Address, b: InetAddress, prefix: Int): Boolean {
        val p = prefix.coerceIn(8, 32)
        val x = a.address
        val y = b.address
        if (y.size != 4) return false
        val ia = ((x[0].toInt() and 255) shl 24) or ((x[1].toInt() and 255) shl 16) or ((x[2].toInt() and 255) shl 8) or (x[3].toInt() and 255)
        val ib = ((y[0].toInt() and 255) shl 24) or ((y[1].toInt() and 255) shl 16) or ((y[2].toInt() and 255) shl 8) or (y[3].toInt() and 255)
        val mask = if (p == 32) -1 else (-1 shl (32 - p))
        return (ia and mask) == (ib and mask)
    }
}
