package com.sharevo.desktop

import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

object Network {
    /** This PC's name, shown on the phones. */
    val deviceName: String by lazy {
        (System.getenv("COMPUTERNAME") ?: runCatching { InetAddress.getLocalHost().hostName }.getOrNull())
            ?.takeIf { it.isNotBlank() }
            ?.take(60)
            ?: "Sharevo PC"
    }

    private val virtualHints = listOf("virtual", "vmware", "vbox", "hyper-v", "vethernet", "docker", "wsl", "loopback", "bluetooth", "tap", "tun")

    /** IPv4 addresses of real LAN adapters (Wi-Fi / Ethernet), where phones can find us. */
    fun lanAddresses(): List<InetAddress> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual }
            .filterNot { nif ->
                val label = "${nif.name} ${nif.displayName}".lowercase()
                virtualHints.any { it in label }
            }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .filter { it.isSiteLocalAddress }
    }.getOrDefault(emptyList())
}
