package com.sharevo.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import kotlin.system.exitProcess

const val REPO = "someonemo2003-pixel/Sharevo"
const val APK_URL = "https://github.com/$REPO/releases/latest/download/sharevo.apk"
const val MSI_URL = "https://github.com/$REPO/releases/latest/download/sharevo-windows.msi"

/** "0.1.20" from the installer; "dev" when run from Gradle. */
val appVersion: String = System.getProperty("sharevo.version")?.takeIf { it.isNotBlank() } ?: "0.1.0"
val appVersionCode: Int = appVersion.substringAfterLast('.').toIntOrNull() ?: 0

data class UpdateInfo(val versionCode: Int, val versionName: String, val msiUrl: String)

sealed interface UpdateState {
    data object None : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val progress: Float?) : UpdateState
    data class Ready(val info: UpdateInfo, val msi: File) : UpdateState
    data class Failed(val info: UpdateInfo?, val reason: String) : UpdateState
}

/**
 * Auto-update from GitHub Releases, like the phone app: every release carries
 * sharevo-windows.msi; when its number is bigger than ours we offer it, download it and run the
 * installer, which upgrades in place (same upgrade code) and reopens Sharevo.
 */
object Updater {
    private const val TIMEOUT_MS = 15_000
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var state by mutableStateOf<UpdateState>(UpdateState.None)
        private set

    private var checked = false

    fun checkOnce() {
        if (checked || appVersionCode == 0) return
        checked = true
        scope.launch {
            val info = runCatching { check() }.getOrNull()
            if (info != null) state = UpdateState.Available(info)
        }
    }

    fun checkNow() {
        if (state is UpdateState.Checking || state is UpdateState.Downloading) return
        state = UpdateState.Checking
        scope.launch {
            state = runCatching { check() }.fold(
                onSuccess = { if (it != null) UpdateState.Available(it) else UpdateState.UpToDate },
                onFailure = { UpdateState.Failed(null, it.message ?: "No connection") },
            )
        }
    }

    fun dismiss() {
        state = UpdateState.None
    }

    fun start() {
        val info = when (val s = state) {
            is UpdateState.Available -> s.info
            is UpdateState.Failed -> s.info ?: return checkNow()
            else -> return
        }
        state = UpdateState.Downloading(info, null)
        scope.launch {
            state = try {
                val msi = download(info) { p ->
                    val cur = state
                    if (cur is UpdateState.Downloading && (p == null || cur.progress == null || (p * 100).toInt() != (cur.progress * 100).toInt())) {
                        state = UpdateState.Downloading(info, p)
                    }
                }
                UpdateState.Ready(info, msi)
            } catch (e: Exception) {
                UpdateState.Failed(info, e.message ?: e.javaClass.simpleName)
            }
            if (state is UpdateState.Ready) install()
        }
    }

    /** Runs the installer (no questions, progress bar only), then starts the new version. */
    fun install() {
        val ready = state as? UpdateState.Ready ?: return
        val launcher = System.getProperty("jpackage.app-path")
        val command = buildString {
            append("msiexec /i \"${ready.msi.absolutePath}\" /passive")
            if (launcher != null) append(" && start \"\" \"$launcher\"")
        }
        runCatching {
            ProcessBuilder("cmd", "/c", command).start()
            exitProcess(0)
        }.onFailure { state = UpdateState.Failed(ready.info, it.message ?: "Cannot start installer") }
    }

    private suspend fun check(): UpdateInfo? = withContext(Dispatchers.IO) {
        val conn = open("https://api.github.com/repos/$REPO/releases/latest").apply {
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${conn.responseCode}")
            val json = conn.inputStream.bufferedReader().use { it.readText() }
            val tag = Regex("\"tag_name\"\\s*:\\s*\"([^\"]+)\"").find(json)?.groupValues?.get(1) ?: return@withContext null
            val code = tag.substringAfterLast('.').toIntOrNull() ?: return@withContext null
            if (code <= appVersionCode) return@withContext null
            val msi = Regex("\"browser_download_url\"\\s*:\\s*\"([^\"]+\\.msi)\"").find(json)?.groupValues?.get(1)
                ?: return@withContext null
            UpdateInfo(code, tag.removePrefix("v"), msi)
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun download(info: UpdateInfo, onProgress: (Float?) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(dataDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "sharevo-${info.versionCode}.msi")
        val conn = open(info.msiUrl).apply { instanceFollowRedirects = true }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong
            var done = 0L
            conn.inputStream.use { input ->
                target.outputStream().buffered(1024 * 1024).use { out ->
                    val buffer = ByteArray(256 * 1024)
                    var lastReport = 0L
                    while (true) {
                        ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        if (done - lastReport > 512 * 1024) {
                            lastReport = done
                            withContext(Dispatchers.Main) { onProgress(if (total > 0) done.toFloat() / total else null) }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            target.delete()
            throw e
        } finally {
            conn.disconnect()
        }
        target
    }

    private fun open(url: String): HttpURLConnection =
        (URI(url).toURL().openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("User-Agent", "Sharevo-Desktop")
        }
}

/**
 * Keeps a copy of the latest phone APK on the PC (refreshed at most once a day when online),
 * so WebShare and Invite can hand the app to a phone without internet.
 */
object ApkCache {
    val file: File get() = File(dataDir, "sharevo.apk")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refresh() {
        val f = file
        if (f.exists() && System.currentTimeMillis() - f.lastModified() < 24 * 60 * 60 * 1000L) return
        scope.launch {
            runCatching {
                val tmp = File(dataDir, "sharevo.apk.tmp")
                val conn = (URI(APK_URL).toURL().openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Sharevo-Desktop")
                }
                try {
                    if (conn.responseCode != HttpURLConnection.HTTP_OK) return@runCatching
                    conn.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                } finally {
                    conn.disconnect()
                }
                if (tmp.length() > 100_000) {
                    f.delete()
                    tmp.renameTo(f)
                } else {
                    tmp.delete()
                }
            }
        }
    }
}
