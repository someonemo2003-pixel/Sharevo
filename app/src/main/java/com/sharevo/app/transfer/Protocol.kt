package com.sharevo.app.transfer

/**
 * Sharevo wire protocol, over one TCP connection per transfer session.
 *
 * Sender -> receiver:  int MAGIC, int VERSION, [v2: int appVersion], UTF senderName, int fileCount,
 *                      long totalBytes (-1 = unknown)
 * Receiver -> sender:  byte ACCEPT, [v2: int appVersion]
 * For each file:
 *   Sender -> receiver: UTF fileName, long size (-1 = unknown),
 *                       then chunks of [int length (1..CHUNK_SIZE)][bytes], ended by int 0
 * Receiver -> sender:  byte DONE once every file is saved.
 * v2 only: the side with the newer app then sends its APK (see PeerUpdate).
 *
 * Chunked framing lets us send files whose size the content provider does not report.
 */
object Protocol {
    const val SERVICE_TYPE = "_sharevo._tcp."
    const val MAGIC = 0x53485256 // "SHRV"
    const val VERSION = 2
    /** Older apps only understand v1; senders fall back to it when a receiver rejects v2. */
    const val VERSION_LEGACY = 1
    const val ACCEPT: Byte = 1
    const val DONE: Byte = 2
    const val CHUNK_SIZE = 64 * 1024
    const val MAX_FILES = 10_000
    const val MAX_NAME_LENGTH = 200
    const val CONNECT_TIMEOUT_MS = 5_000
    const val READ_TIMEOUT_MS = 30_000

    /** Strips any path and characters that are unsafe in file names. Never trust the sender's name. */
    fun sanitizeFileName(raw: String): String =
        raw.substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[\\u0000-\\u001f:*?\"<>|]"), "_")
            .trim()
            .trimStart('.')
            .take(MAX_NAME_LENGTH)
            .ifBlank { "file" }
}
