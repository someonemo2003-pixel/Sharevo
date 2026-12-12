package com.sharevo.app.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import com.sharevo.app.BuildConfig
import com.sharevo.app.R
import com.sharevo.app.transfer.Protocol
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.net.ProtocolException

/** A newer Sharevo APK that arrived from the other phone, checked and ready to install. */
data class PeerUpdateOffer(val apk: File, val versionName: String, val fromName: String)

/**
 * Phone-to-phone update. During a transfer both apps tell each other their version; after the
 * files, the newer app sends its own APK to the older one. The older app keeps it only if it is
 * really Sharevo, newer, and signed with the same key, then asks its user before installing.
 *
 * Wire format (after DONE), written by the newer side: byte 0 (nothing) or 1 followed by the APK
 * in the same chunk framing as files.
 */
object PeerUpdate {
    private const val MAX_APK_BYTES = 300L * 1024 * 1024
    private const val NOTHING: Byte = 0
    private const val APK: Byte = 1

    private val _available = MutableStateFlow<PeerUpdateOffer?>(null)
    val available: StateFlow<PeerUpdateOffer?> = _available

    /** Version we announce. Debug builds are signed differently, so they opt out with 0. */
    val ownVersion: Int get() = if (BuildConfig.DEBUG) 0 else BuildConfig.VERSION_CODE

    /** Who sends after the files: 1 = this side sends, -1 = this side receives, 0 = nothing. */
    fun direction(peerVersion: Int): Int = when {
        ownVersion <= 0 || peerVersion <= 0 -> 0
        ownVersion > peerVersion -> 1
        ownVersion < peerVersion -> -1
        else -> 0
    }

    /** Sends our own installed APK (the newer side). */
    fun send(context: Context, rawOut: java.io.OutputStream) {
        val out = DataOutputStream(BufferedOutputStream(rawOut, Protocol.CHUNK_SIZE))
        val apk = File(context.applicationInfo.sourceDir)
        if (!apk.canRead()) {
            out.writeByte(NOTHING.toInt()); out.flush(); return
        }
        out.writeByte(APK.toInt())
        val buffer = ByteArray(Protocol.CHUNK_SIZE)
        apk.inputStream().use { src ->
            while (true) {
                val n = src.read(buffer)
                if (n < 0) break
                if (n == 0) continue
                out.writeInt(n)
                out.write(buffer, 0, n)
            }
        }
        out.writeInt(0)
        out.flush()
    }

    /** Reads the peer's APK (the older side), verifies it and offers it to the user. */
    fun receive(context: Context, input: DataInputStream, peerName: String) {
        if (input.readByte() != APK) return
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "sharevo-peer.apk")
        val buffer = ByteArray(Protocol.CHUNK_SIZE)
        var total = 0L
        try {
            target.outputStream().use { dst ->
                while (true) {
                    val n = input.readInt()
                    if (n == 0) break
                    if (n !in 1..Protocol.CHUNK_SIZE) throw ProtocolException("Bad chunk length $n")
                    input.readFully(buffer, 0, n)
                    total += n
                    if (total > MAX_APK_BYTES) throw ProtocolException("Update too large")
                    dst.write(buffer, 0, n)
                }
            }
        } catch (e: Exception) {
            target.delete()
            throw e
        }
        val info = verify(context, target)
        if (info == null) {
            target.delete()
            return
        }
        _available.value = PeerUpdateOffer(target, info.versionName ?: "", peerName)
    }

    fun dismiss() {
        _available.value = null
    }

    /** The APK's info if it is Sharevo, newer than us, and signed with our key; else null. */
    private fun verify(context: Context, apk: File): PackageInfo? {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val archive = pm.getPackageArchiveInfo(apk.path, flags) ?: return null
        if (archive.packageName != context.packageName) return null
        if (PackageInfoCompat.getLongVersionCode(archive) <= BuildConfig.VERSION_CODE) return null
        val mine = runCatching { pm.getPackageInfo(context.packageName, flags) }.getOrNull() ?: return null
        val theirs = signers(archive)
        if (theirs.isNullOrEmpty() || theirs != signers(mine)) return null
        return archive
    }

    @Suppress("DEPRECATION")
    private fun signers(info: PackageInfo): Set<Signature>? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners?.toSet()
        } else {
            info.signatures?.toSet()
        }
}

/** Asks the user whether to install the newer Sharevo received from the other phone. */
@Composable
fun PeerUpdateDialog(offer: PeerUpdateOffer) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = PeerUpdate::dismiss,
        icon = { Icon(Icons.Rounded.SystemUpdate, null) },
        title = { Text(stringResource(R.string.peer_update_title)) },
        text = {
            Column {
                Text(stringResource(R.string.peer_update_text, offer.fromName, offer.versionName))
                if (!AppUpdater.canInstall(context)) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.update_allow_hint))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (AppUpdater.canInstall(context)) {
                    AppUpdater.install(context, offer.apk)
                    PeerUpdate.dismiss()
                } else {
                    AppUpdater.openInstallPermissionSettings(context)
                }
            }) { Text(stringResource(R.string.update_now)) }
        },
        dismissButton = { TextButton(onClick = PeerUpdate::dismiss) { Text(stringResource(R.string.update_later)) } },
    )
}
