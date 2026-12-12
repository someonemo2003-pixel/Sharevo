package com.sharevo.desktop

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.Locale
import java.util.prefs.Preferences

/** App folder for small data files: %USERPROFILE%\.sharevo */
val dataDir: File by lazy { File(System.getProperty("user.home"), ".sharevo").apply { mkdirs() } }

/** User settings: device name and where received files go. */
object Settings {
    private val prefs = Preferences.userRoot().node("com/sharevo/desktop")
    private const val KEY_FOLDER = "receive_folder"
    private const val KEY_NAME = "device_name"

    val defaultFolder: File = File(File(System.getProperty("user.home"), "Downloads"), "Sharevo")

    private val _folder = MutableStateFlow(prefs.get(KEY_FOLDER, null)?.let(::File) ?: defaultFolder)
    val folder: StateFlow<File> = _folder

    fun setFolder(dir: File?) {
        if (dir == null) prefs.remove(KEY_FOLDER) else prefs.put(KEY_FOLDER, dir.absolutePath)
        _folder.value = dir ?: defaultFolder
    }

    val defaultName: String by lazy {
        (System.getenv("COMPUTERNAME") ?: runCatching { java.net.InetAddress.getLocalHost().hostName }.getOrNull())
            ?.takeIf { it.isNotBlank() }?.take(60) ?: "Sharevo PC"
    }

    private val _name = MutableStateFlow(prefs.get(KEY_NAME, null)?.takeIf { it.isNotBlank() } ?: defaultName)
    val name: StateFlow<String> = _name

    fun setName(value: String) {
        val clean = value.trim().take(60)
        if (clean.isEmpty() || clean == defaultName) prefs.remove(KEY_NAME) else prefs.put(KEY_NAME, clean)
        _name.value = clean.ifEmpty { defaultName }
    }
}

/** Transfer history, kept in a small text file so it survives restarts. */
object History {
    data class Entry(
        val sent: Boolean,
        val peer: String,
        val files: List<String>,
        val bytes: Long,
        val time: Long = System.currentTimeMillis(),
    )

    private val file = File(dataDir, "history.tsv")
    private val _entries = MutableStateFlow(load())
    val entries: StateFlow<List<Entry>> = _entries

    fun add(entry: Entry) {
        _entries.update { (listOf(entry) + it).take(200) }
        save()
    }

    fun clear() {
        _entries.value = emptyList()
        save()
    }

    private fun esc(s: String) = s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("|", "\\p")
    private fun unesc(s: String) = buildString {
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                append(when (s[i + 1]) { 't' -> '\t'; 'n' -> '\n'; 'p' -> '|'; else -> s[i + 1] })
                i += 2
            } else {
                append(c); i++
            }
        }
    }

    private fun save() = runCatching {
        file.writeText(_entries.value.joinToString("\n") { e ->
            listOf(if (e.sent) "S" else "R", esc(e.peer), e.files.joinToString("|") { esc(it) }, e.bytes.toString(), e.time.toString())
                .joinToString("\t")
        })
    }

    private fun load(): List<Entry> = runCatching {
        if (!file.exists()) return emptyList()
        file.readLines().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size < 5) return@mapNotNull null
            Entry(
                sent = p[0] == "S",
                peer = unesc(p[1]),
                files = if (p[2].isEmpty()) emptyList() else splitFiles(p[2]).map(::unesc),
                bytes = p[3].toLongOrNull() ?: 0,
                time = p[4].toLongOrNull() ?: 0,
            )
        }
    }.getOrDefault(emptyList())

    /** Splits on '|' that is not escaped. */
    private fun splitFiles(s: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) { cur.append(c).append(s[i + 1]); i += 2; continue }
            if (c == '|') { out += cur.toString(); cur.clear() } else cur.append(c)
            i++
        }
        out += cur.toString()
        return out
    }
}

fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes / 1024.0
    var i = 0
    while (value >= 1024 && i < units.lastIndex) {
        value /= 1024; i++
    }
    return String.format(Locale.US, "%.1f %s", value, units[i])
}

/** "الآن", "منذ 5 دقائق", ... */
fun relativeTime(time: Long, now: Long = System.currentTimeMillis()): String {
    val minutes = (now - time) / 60_000
    return when {
        minutes < 1 -> "الآن"
        minutes < 60 -> "منذ $minutes دقيقة"
        minutes < 24 * 60 -> "منذ ${minutes / 60} ساعة"
        else -> "منذ ${minutes / (24 * 60)} يوم"
    }
}
