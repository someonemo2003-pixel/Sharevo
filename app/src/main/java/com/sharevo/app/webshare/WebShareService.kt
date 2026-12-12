package com.sharevo.app.webshare

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.sharevo.app.MainActivity
import com.sharevo.app.R
import com.sharevo.app.data.HistoryEntry
import com.sharevo.app.data.HistoryStore
import com.sharevo.app.transfer.PickedFile
import com.sharevo.app.transfer.WifiDirectPermissions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.SecureRandom

/** Credentials of the phone's own hotspot, shown as a Wi-Fi QR code. */
data class HotspotInfo(val ssid: String, val password: String)

data class WebShareState(
    val running: Boolean = false,
    val urls: List<String> = emptyList(),
    val hotspot: HotspotInfo? = null,
    val hotspotError: Boolean = false,
    val uploads: Int = 0,
)

/** Keeps the WebShare web server (and optional hotspot) alive while the user shares. */
class WebShareService : Service() {

    private var server: WebShareServer? = null
    private var hotspot: WifiManager.LocalOnlyHotspotReservation? = null
    private var token = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.webshare_title), NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, notification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
        )
        if (server == null) startServer()
        when (intent?.action) {
            ACTION_HOTSPOT_ON -> startHotspot()
            ACTION_HOTSPOT_OFF -> stopHotspot()
        }
        return START_NOT_STICKY
    }

    private fun startServer() {
        token = randomToken()
        val s = WebShareServer(
            context = this,
            token = token,
            files = { sharedFiles.value },
            onUploaded = { name, bytes ->
                HistoryStore.add(
                    this,
                    HistoryEntry(false, getString(R.string.webshare_browser), listOf(name), bytes, System.currentTimeMillis()),
                )
                _state.value = _state.value.copy(uploads = _state.value.uploads + 1)
            },
        )
        s.start()
        server = s
        refreshUrls()
        pollHandler.removeCallbacks(poller)
        pollHandler.postDelayed(poller, 3_000)
    }

    /**
     * The one address the other device can open. Only Wi-Fi, hotspot, Wi-Fi Direct and tethering
     * interfaces count: mobile-data interfaces (rmnet, ccmni, IMS for VoLTE...) have carrier-private
     * addresses that no nearby device can reach, so they are never shown.
     */
    private fun refreshUrls() {
        val port = server?.port ?: return
        val hotspotOn = hotspot != null
        val address = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback && isLocalInterface(it.name) }
                // With our hotspot on, the hotspot interface (not the Wi-Fi client wlan0) is what others join.
                .sortedBy { nif ->
                    val client = nif.name == "wlan0"
                    when {
                        hotspotOn && !client -> 0
                        client -> 1
                        else -> 2
                    }
                }
                .flatMap { nif -> nif.inetAddresses.toList().filterIsInstance<Inet4Address>() }
                .mapNotNull { it.hostAddress?.takeIf(String::isNotBlank) }
                .firstOrNull()
        }.getOrNull()
        val urls = listOfNotNull(address?.let { "http://$it:$port/$token" })
        if (_state.value.urls != urls || !_state.value.running) {
            _state.value = _state.value.copy(running = true, urls = urls)
        }
    }

    private fun isLocalInterface(name: String): Boolean =
        LOCAL_PREFIXES.any { name.startsWith(it) }

    /** Wi-Fi can be turned on or joined while WebShare is open, so re-check the address now and then. */
    private val poller = object : Runnable {
        override fun run() {
            refreshUrls()
            if (server != null) pollHandler.postDelayed(this, 3_000)
        }
    }
    private val pollHandler = Handler(Looper.getMainLooper())

    @SuppressLint("MissingPermission")
    private fun startHotspot() {
        if (hotspot != null) return
        if (!WifiDirectPermissions.granted(this)) {
            _state.value = _state.value.copy(hotspotError = true)
            return
        }
        val wifi = applicationContext.getSystemService(WifiManager::class.java)
        // First try an open network (no password). If this phone does not allow it,
        // fall back to the standard password-protected hotspot (joined by scanning a QR code).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            OpenHotspot.start(wifi, mainExecutor, hotspotCallback(wifi, fallback = true))
        ) return
        startStandardHotspot(wifi)
    }

    @SuppressLint("MissingPermission")
    private fun startStandardHotspot(wifi: WifiManager) {
        try {
            wifi.startLocalOnlyHotspot(hotspotCallback(wifi, fallback = false), Handler(Looper.getMainLooper()))
        } catch (e: Exception) {
            _state.value = _state.value.copy(hotspotError = true)
        }
    }

    private fun hotspotCallback(wifi: WifiManager, fallback: Boolean) =
        object : WifiManager.LocalOnlyHotspotCallback() {
            override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
                hotspot = reservation
                _state.value = _state.value.copy(hotspot = reservation.info(), hotspotError = false)
                // The hotspot interface gets its address a moment later.
                Handler(Looper.getMainLooper()).postDelayed({ refreshUrls() }, 1500)
            }

            override fun onFailed(reason: Int) {
                if (fallback) startStandardHotspot(wifi)
                else _state.value = _state.value.copy(hotspotError = true)
            }

            override fun onStopped() {
                hotspot = null
                _state.value = _state.value.copy(hotspot = null)
                refreshUrls()
            }
        }

    private fun stopHotspot() {
        hotspot?.close()
        hotspot = null
        _state.value = _state.value.copy(hotspot = null)
        refreshUrls()
    }

    private fun WifiManager.LocalOnlyHotspotReservation.info(): HotspotInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val c = softApConfiguration
            val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                c.wifiSsid?.toString()?.trim('"')
            } else {
                @Suppress("DEPRECATION") c.ssid
            }
            ssid?.let { HotspotInfo(it, c.passphrase ?: "") }
        } else {
            @Suppress("DEPRECATION")
            wifiConfiguration?.let { HotspotInfo(it.SSID?.trim('"') ?: "", it.preSharedKey?.trim('"') ?: "") }
        }

    private fun notification(): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.webshare_title))
            .setContentText(getString(R.string.webshare_running))
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        pollHandler.removeCallbacks(poller)
        hotspot?.close()
        hotspot = null
        server?.stop()
        server = null
        _state.value = WebShareState()
        super.onDestroy()
    }

    private fun randomToken(): String {
        val chars = "abcdefghijkmnpqrstuvwxyz23456789"
        val rnd = SecureRandom()
        return (1..6).map { chars[rnd.nextInt(chars.length)] }.joinToString("")
    }

    companion object {
        private const val CHANNEL_ID = "webshare"
        private const val NOTIFICATION_ID = 2
        private const val ACTION_HOTSPOT_ON = "hotspot_on"
        private const val ACTION_HOTSPOT_OFF = "hotspot_off"

        private val _state = MutableStateFlow(WebShareState())

        /** Interface names of Wi-Fi, hotspot, Wi-Fi Direct, USB / Bluetooth / Ethernet tethering. */
        private val LOCAL_PREFIXES = listOf(
            "wlan", "swlan", "ap", "softap", "wifi", "p2p", "eth", "rndis", "usb", "ncm", "bt-pan", "bnep",
        )
        val state: StateFlow<WebShareState> = _state.asStateFlow()

        /** Files offered for download; set by the WebShare screen. */
        val sharedFiles = MutableStateFlow<List<PickedFile>>(emptyList())

        fun start(context: Context) = send(context, null)
        fun hotspotOn(context: Context) = send(context, ACTION_HOTSPOT_ON)
        fun hotspotOff(context: Context) = send(context, ACTION_HOTSPOT_OFF)

        fun stop(context: Context) {
            context.stopService(Intent(context, WebShareService::class.java))
        }

        private fun send(context: Context, action: String?) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, WebShareService::class.java).setAction(action),
            )
        }
    }
}
