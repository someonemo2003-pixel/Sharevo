package com.sharevo.desktop

/** Same wire protocol as the Android app (see app/.../transfer/Protocol.kt). */
object Protocol {
    /** JmDNS spells the Android type "_sharevo._tcp." with the ".local." domain. */
    const val SERVICE_TYPE = "_sharevo._tcp.local."
    const val MAGIC = 0x53485256 // "SHRV"
    const val VERSION = 2
    const val VERSION_LEGACY = 1
    const val ACCEPT: Byte = 1
    const val DONE: Byte = 2
    const val CHUNK_SIZE = 64 * 1024
    const val MAX_FILES = 10_000
    const val MAX_NAME_LENGTH = 200
    const val CONNECT_TIMEOUT_MS = 5_000
    const val READ_TIMEOUT_MS = 30_000

    /**
     * App version we announce in v2. 0 means "no phone-to-phone update": the desktop app
     * never sends or accepts Android APKs.
     */
    const val APP_VERSION = 0

    fun sanitizeFileName(raw: String): String =
        raw.substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[\\u0000-\\u001f:*?\"<>|]"), "_")
            .trim()
            .trimStart('.')
            .take(MAX_NAME_LENGTH)
            .ifBlank { "file" }
}

data class Progress(
    val peerName: String,
    val fileName: String,
    val fileIndex: Int,
    val fileCount: Int,
    val bytesDone: Long,
    val totalBytes: Long,
) {
    val fraction: Float? get() = if (totalBytes > 0) (bytesDone.toFloat() / totalBytes).coerceIn(0f, 1f) else null
}

sealed interface Status {
    data object Idle : Status
    data class Running(val progress: Progress) : Status
    data class Completed(val peerName: String, val fileNames: List<String>) : Status
    data class Failed(val reason: String) : Status
}
