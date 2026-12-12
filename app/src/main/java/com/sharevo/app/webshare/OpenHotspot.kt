package com.sharevo.app.webshare

import android.net.wifi.SoftApConfiguration
import android.net.wifi.WifiManager
import android.util.Log
import androidx.annotation.RequiresApi
import java.util.concurrent.Executor

/**
 * Starts a local-only hotspot with NO password.
 *
 * The public API always creates a WPA2 network. Android 13+ has a hidden overload that takes a
 * custom configuration and is allowed with the NEARBY_WIFI_DEVICES permission; we reach it by
 * reflection. Some phones block it: then [start] returns false (or the callback's onFailed fires)
 * and the caller falls back to the normal password hotspot.
 */
object OpenHotspot {
    private const val TAG = "SharevoHotspot"
    private const val SECURITY_TYPE_OPEN = 0

    @RequiresApi(33)
    fun start(wifi: WifiManager, executor: Executor, callback: WifiManager.LocalOnlyHotspotCallback): Boolean =
        try {
            val builderClass = Class.forName("android.net.wifi.SoftApConfiguration\$Builder")
            val builder = builderClass.getConstructor().newInstance()
            builderClass.getMethod("setSsid", String::class.java)
                .invoke(builder, "Sharevo-${(1000..9999).random()}")
            builderClass.getMethod("setPassphrase", String::class.java, Int::class.javaPrimitiveType)
                .invoke(builder, null, SECURITY_TYPE_OPEN)
            val config = builderClass.getMethod("build").invoke(builder)
            WifiManager::class.java.getMethod(
                "startLocalOnlyHotspot",
                SoftApConfiguration::class.java,
                Executor::class.java,
                WifiManager.LocalOnlyHotspotCallback::class.java,
            ).invoke(wifi, config, executor, callback)
            true
        } catch (e: Throwable) {
            Log.i(TAG, "Open hotspot not available on this phone: $e")
            false
        }
}
