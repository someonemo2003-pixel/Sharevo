package com.sharevo.app.transfer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.sharevo.app.MainActivity
import com.sharevo.app.R
import com.sharevo.app.data.HistoryEntry
import com.sharevo.app.data.HistoryStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.ServerSocket

enum class WifiDirectState { Off, Starting, Ready, Unavailable }

/**
 * Foreground service that listens for senders while the user is in receive mode,
 * so a transfer keeps going if the screen turns off or the user switches apps.
 */
class ReceiveService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var server: ServerSocket? = null
    private lateinit var advertiser: ReceiverAdvertiser
    private var p2pHost: P2pHost? = null
    private var lastNotify = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        advertiser = ReceiverAdvertiser(this)
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(getString(R.string.receive_waiting), null),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
        )
        if (server == null) startServer()
        return START_NOT_STICKY
    }

    private fun startServer() {
        // Set the receive buffer before binding so large TCP windows are negotiated.
        val socket = ServerSocket().apply {
            runCatching { receiveBufferSize = TransferLocks.SOCKET_BUFFER }
            bind(java.net.InetSocketAddress(0))
        }
        server = socket
        val name = DeviceName.get(this)
        advertiser.register(name, socket.localPort)
        _status.value = TransferStatus.Waiting

        // Keep the QR code up to date: networks can change while the screen is open.
        scope.launch {
            while (isActive) {
                _connectCode.value = ConnectCode.build(name, socket.localPort, ConnectCode.localAddresses(), p2pHost?.target)
                delay(3_000)
            }
        }

        // Also open a Wi-Fi Direct group so senders can connect without a shared router.
        val host = P2pHost(this).also { p2pHost = it }
        _wifiDirect.value = WifiDirectState.Starting
        scope.launch(Dispatchers.Main) {
            val ok = host.start(name, socket.localPort)
            _wifiDirect.value = if (ok) WifiDirectState.Ready else WifiDirectState.Unavailable
            while (ok && isActive) {
                delay(25_000)
                host.keepVisible()
            }
        }

        scope.launch {
            val receiver = FileReceiver(this@ReceiveService)
            while (isActive) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                client.use {
                    val locks = TransferLocks.acquire(this@ReceiveService)
                    try {
                        var peer = ""
                        var bytes = 0L
                        val names = receiver.receive(it) { p ->
                            peer = p.peerName
                            bytes = p.bytesDone
                            _status.value = TransferStatus.Running(p)
                            notifyProgress(p)
                        }
                        _status.value = TransferStatus.Completed(peer, names)
                        HistoryStore.add(
                            this@ReceiveService,
                            HistoryEntry(false, peer, names, bytes, System.currentTimeMillis()),
                        )
                        notify(buildNotification(getString(R.string.receive_done_count, names.size), null))
                    } catch (e: Exception) {
                        _status.value = TransferStatus.Failed(e.message ?: e.javaClass.simpleName)
                        notify(buildNotification(getString(R.string.transfer_failed), null))
                    } finally {
                        locks.release()
                    }
                }
            }
        }
    }

    private fun notifyProgress(p: TransferProgress) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastNotify < 500) return
        lastNotify = now
        val text = getString(R.string.progress_file, p.fileIndex + 1, p.fileCount, p.fileName)
        notify(buildNotification(text, p.fraction))
    }

    private fun notify(notification: Notification) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(text: String, fraction: Float?): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.receive_title))
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .apply { if (fraction != null) setProgress(100, (fraction * 100).toInt(), false) }
            .build()
    }

    override fun onDestroy() {
        advertiser.unregister()
        p2pHost?.let { runCatching { it.stop() } }
        p2pHost = null
        _wifiDirect.value = WifiDirectState.Off
        _connectCode.value = null
        runCatching { server?.close() }
        server = null
        scope.cancel()
        _status.value = TransferStatus.Idle
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "receive"
        private const val NOTIFICATION_ID = 1

        private val _status = MutableStateFlow<TransferStatus>(TransferStatus.Idle)
        val status: StateFlow<TransferStatus> = _status.asStateFlow()

        private val _wifiDirect = MutableStateFlow(WifiDirectState.Off)
        val wifiDirect: StateFlow<WifiDirectState> = _wifiDirect.asStateFlow()

        private val _connectCode = MutableStateFlow<String?>(null)
        /** Text of the QR code a sender scans to connect straight to this receiver. */
        val connectCode: StateFlow<String?> = _connectCode.asStateFlow()

        fun start(context: Context) =
            ContextCompat.startForegroundService(context, Intent(context, ReceiveService::class.java))

        fun stop(context: Context) {
            context.stopService(Intent(context, ReceiveService::class.java))
        }
    }
}
