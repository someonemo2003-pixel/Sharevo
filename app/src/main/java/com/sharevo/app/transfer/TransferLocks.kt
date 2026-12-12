package com.sharevo.app.transfer

import android.content.Context
import android.net.wifi.WifiManager
import android.os.PowerManager
import java.net.Socket

/**
 * Keeps Wi-Fi at full speed and the CPU awake for the length of a transfer. Without this, Wi-Fi
 * power saving kicks in (especially with the screen off) and throughput drops sharply.
 */
class TransferLocks private constructor(
    private val wifi: WifiManager.WifiLock?,
    private val wake: PowerManager.WakeLock?,
) {
    fun release() {
        runCatching { if (wifi?.isHeld == true) wifi.release() }
        runCatching { if (wake?.isHeld == true) wake.release() }
    }

    companion object {
        private const val TAG = "Sharevo:transfer"

        fun acquire(context: Context): TransferLocks {
            val app = context.applicationContext
            @Suppress("DEPRECATION") // HIGH_PERF still disables Wi-Fi power save; it works in the background too.
            val wifi = runCatching {
                app.getSystemService(WifiManager::class.java)
                    .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, TAG)
                    .apply { setReferenceCounted(false); acquire() }
            }.getOrNull()
            val wake = runCatching {
                app.getSystemService(PowerManager::class.java)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, TAG)
                    .apply { setReferenceCounted(false); acquire(6 * 60 * 60 * 1000L) }
            }.getOrNull()
            return TransferLocks(wifi, wake)
        }

        /** Big socket buffers and no Nagle delay: fewer stalls on fast Wi-Fi Direct links. */
        fun tune(socket: Socket) {
            runCatching { socket.tcpNoDelay = true }
            runCatching { socket.sendBufferSize = SOCKET_BUFFER }
            runCatching { socket.receiveBufferSize = SOCKET_BUFFER }
        }

        const val SOCKET_BUFFER = 2 * 1024 * 1024
        /** Stream buffer for disk and network I/O; wire chunks stay 64 KB for compatibility. */
        const val IO_BUFFER = 1024 * 1024
    }
}
