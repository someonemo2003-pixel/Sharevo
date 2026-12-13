package com.sharevo.app.transfer

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WpsInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pGroup
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.net.wifi.p2p.nsd.WifiP2pDnsSdServiceInfo
import android.net.wifi.p2p.nsd.WifiP2pDnsSdServiceRequest
import android.os.Build
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.net.InetAddress
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "SharevoP2p"

/** Wi-Fi Direct service name and record keys shared by receiver and sender. */
private const val P2P_INSTANCE = "sharevo"
private const val P2P_SERVICE_TYPE = "_sharevo._tcp"
private const val KEY_NAME = "n"
private const val KEY_PORT = "p"
private const val KEY_SSID = "s"
private const val KEY_PASS = "k"

class P2pException(val reason: Int) : IOException("Wi-Fi Direct error $reason")

object WifiDirectPermissions {
    /** Runtime permissions Wi-Fi Direct needs on this Android version. */
    val required: Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

    fun granted(context: Context): Boolean = required.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    fun supported(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT)
}

/** Shared plumbing: a manager + channel, and suspend wrappers around the callback API. */
private class P2pClient(context: Context) {
    val manager: WifiP2pManager = context.getSystemService(WifiP2pManager::class.java)
    val channel: WifiP2pManager.Channel = manager.initialize(context, Looper.getMainLooper(), null)

    suspend fun call(block: (WifiP2pManager.ActionListener) -> Unit): Unit =
        suspendCancellableCoroutine<Unit> { cont ->
            block(object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    if (cont.isActive) cont.resume(Unit)
                }

                override fun onFailure(reason: Int) {
                    if (cont.isActive) cont.resumeWithException(P2pException(reason))
                }
            })
        }

    @SuppressLint("MissingPermission")
    suspend fun groupInfo(): WifiP2pGroup? = suspendCancellableCoroutine<WifiP2pGroup?> { cont ->
        manager.requestGroupInfo(channel) { if (cont.isActive) cont.resume(it) }
    }

    suspend fun connectionInfo(): WifiP2pInfo? = suspendCancellableCoroutine<WifiP2pInfo?> { cont ->
        manager.requestConnectionInfo(channel) { if (cont.isActive) cont.resume(it) }
    }

    fun close() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) runCatching { channel.close() }
    }
}

/**
 * Receiver side: creates a Wi-Fi Direct group (this phone becomes the access point) and
 * advertises it with the group's name and password, so senders can join without a router.
 */
@SuppressLint("MissingPermission")
class P2pHost(private val context: Context) {
    private val p2p = P2pClient(context)

    /** The group senders can join, once [start] succeeded (shown in the receive QR code). */
    @Volatile var target: P2pTarget? = null
        private set

    /** Returns true when the group is up and advertised. */
    suspend fun start(deviceName: String, port: Int): Boolean {
        if (!WifiDirectPermissions.supported(context) || !WifiDirectPermissions.granted(context)) return false
        return try {
            runCatching { p2p.call { p2p.manager.removeGroup(p2p.channel, it) } }
            createFastGroup()

            var group: WifiP2pGroup? = null
            for (i in 0 until 20) {
                group = p2p.groupInfo()
                if (group?.networkName != null && group.passphrase != null) break
                delay(500)
            }
            val g = group ?: return false
            target = P2pTarget(g.owner?.deviceAddress.orEmpty(), g.networkName, g.passphrase)
            val record = mapOf(
                KEY_NAME to deviceName.take(40),
                KEY_PORT to port.toString(),
                KEY_SSID to g.networkName,
                KEY_PASS to g.passphrase,
            )
            runCatching { p2p.call { p2p.manager.clearLocalServices(p2p.channel, it) } }
            p2p.call {
                p2p.manager.addLocalService(
                    p2p.channel,
                    WifiP2pDnsSdServiceInfo.newInstance(P2P_INSTANCE, P2P_SERVICE_TYPE, record),
                    it,
                )
            }
            keepVisible()
            Log.d(TAG, "Group ${g.networkName} advertised")
            true
        } catch (e: Exception) {
            Log.w(TAG, "Cannot start Wi-Fi Direct group", e)
            false
        }
    }

    /**
     * Prefer a 5 GHz group: several times faster than 2.4 GHz and less crowded. Not every phone
     * supports choosing the band, so fall back to the system's default group.
     */
    private suspend fun createFastGroup() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val suffix = (1..6).map { "abcdefghijkmnpqrstuvwxyz23456789".random() }.joinToString("")
            val config = runCatching {
                WifiP2pConfig.Builder()
                    .setNetworkName("DIRECT-sv-Sharevo-$suffix")
                    .setPassphrase((1..10).map { "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789".random() }.joinToString(""))
                    .setGroupOperatingBand(WifiP2pConfig.GROUP_OWNER_BAND_5GHZ)
                    .build()
            }.getOrNull()
            if (config != null) {
                val ok = runCatching { p2p.call { p2p.manager.createGroup(p2p.channel, config, it) } }.isSuccess
                if (ok) return
                Log.d(TAG, "5 GHz group not supported, using the default band")
            }
        }
        p2p.call { p2p.manager.createGroup(p2p.channel, it) }
    }

    /** Service discovery only answers while the device is itself discovering, so poke it regularly. */
    suspend fun keepVisible() {
        runCatching { p2p.call { p2p.manager.discoverPeers(p2p.channel, it) } }
    }

    fun stop() {
        p2p.manager.clearLocalServices(p2p.channel, null)
        p2p.manager.removeGroup(p2p.channel, null)
        p2p.close()
    }
}

/** Sender side: finds Sharevo receivers that advertise over Wi-Fi Direct. */
@SuppressLint("MissingPermission")
class P2pDiscovery(private val context: Context) {
    private val p2p = P2pClient(context)
    private val _peers = MutableStateFlow<List<PeerDevice>>(emptyList())
    val peers: StateFlow<List<PeerDevice>> = _peers.asStateFlow()
    private var job: Job? = null

    fun start(scope: CoroutineScope) {
        if (job != null) return
        if (!WifiDirectPermissions.supported(context) || !WifiDirectPermissions.granted(context)) return
        _peers.value = emptyList()

        p2p.manager.setDnsSdResponseListeners(
            p2p.channel,
            { _, _, _ -> },
            txt@{ fullDomainName, record, device ->
                if (!fullDomainName.contains(P2P_SERVICE_TYPE)) return@txt
                val port = record[KEY_PORT]?.toIntOrNull() ?: return@txt
                val ssid = record[KEY_SSID] ?: return@txt
                val pass = record[KEY_PASS] ?: return@txt
                val peer = PeerDevice(
                    name = record[KEY_NAME] ?: device.deviceName,
                    host = null,
                    port = port,
                    p2p = P2pTarget(device.deviceAddress, ssid, pass),
                )
                _peers.update { list -> list.filterNot { it.id == peer.id } + peer }
            },
        )

        job = scope.launch(Dispatchers.Main) {
            runCatching { p2p.call { p2p.manager.clearServiceRequests(p2p.channel, it) } }
            runCatching {
                p2p.call { p2p.manager.addServiceRequest(p2p.channel, WifiP2pDnsSdServiceRequest.newInstance(), it) }
            }
            // A discovery round only lasts a short while, so keep repeating it.
            while (isActive) {
                runCatching { p2p.call { p2p.manager.discoverServices(p2p.channel, it) } }
                    .onFailure { Log.w(TAG, "discoverServices failed", it) }
                delay(12_000)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        p2p.manager.clearServiceRequests(p2p.channel, null)
        p2p.manager.stopPeerDiscovery(p2p.channel, null)
    }

    fun close() {
        stop()
        p2p.close()
    }
}

/** Sender side: joins a receiver's group and returns the receiver's address. */
@SuppressLint("MissingPermission")
class P2pConnector(context: Context) {
    private val p2p = P2pClient(context)

    suspend fun connect(target: P2pTarget): InetAddress {
        // Android 10+ can join with the group name and password directly, with no prompt on the receiver.
        val config = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            WifiP2pConfig.Builder()
                .setNetworkName(target.networkName)
                .setPassphrase(target.passphrase)
                .build()
        } else {
            WifiP2pConfig().apply {
                deviceAddress = target.deviceAddress
                wps.setup = WpsInfo.PBC
            }
        }
        p2p.call { p2p.manager.connect(p2p.channel, config, it) }

        return withTimeout(45_000) {
            var address: InetAddress? = null
            while (address == null) {
                val info = p2p.connectionInfo()
                if (info != null && info.groupFormed && !info.isGroupOwner) address = info.groupOwnerAddress
                if (address == null) delay(700)
            }
            address!!
        }
    }

    /** Leaves the group so the phone goes back to its normal Wi-Fi. */
    fun disconnect() {
        p2p.manager.removeGroup(p2p.channel, null)
    }

    fun close() = p2p.close()
}
