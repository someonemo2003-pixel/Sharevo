package com.sharevo.desktop

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.prefs.Preferences

/** Where received files go. Default: Downloads\Sharevo. */
object Settings {
    private val prefs = Preferences.userRoot().node("com/sharevo/desktop")
    private const val KEY_FOLDER = "receive_folder"

    val defaultFolder: File = File(File(System.getProperty("user.home"), "Downloads"), "Sharevo")

    private val _folder = MutableStateFlow(prefs.get(KEY_FOLDER, null)?.let(::File) ?: defaultFolder)
    val folder: StateFlow<File> = _folder

    fun setFolder(dir: File?) {
        if (dir == null) prefs.remove(KEY_FOLDER) else prefs.put(KEY_FOLDER, dir.absolutePath)
        _folder.value = dir ?: defaultFolder
    }
}

/** Transfers made since the app started (newest first). */
object History {
    data class Entry(val sent: Boolean, val peer: String, val files: List<String>, val bytes: Long, val time: Long = System.currentTimeMillis())

    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries

    fun add(entry: Entry) = _entries.update { (listOf(entry) + it).take(50) }
}

fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes / 1024.0
    var i = 0
    while (value >= 1024 && i < units.lastIndex) {
        value /= 1024; i++
    }
    return String.format("%.1f %s", value, units[i])
}
