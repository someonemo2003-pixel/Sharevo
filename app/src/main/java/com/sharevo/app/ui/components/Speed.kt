package com.sharevo.app.ui.components

/**
 * Turns progress samples into a transfer speed. The live speed is smoothed so the number does not
 * jump with every chunk; the average covers the whole transfer and is shown when it finishes.
 */
class SpeedTracker {
    private var startMs = 0L
    private var lastMs = 0L
    private var lastBytes = 0L
    private var lastTotalBytes = 0L
    private var key: String? = null

    /** Bytes per second, smoothed. 0 until there is enough data. */
    var bytesPerSecond = 0.0
        private set

    /** Bytes done in the most recent transfer. */
    val doneBytes: Long get() = lastTotalBytes

    fun update(transferKey: String, bytesDone: Long, nowMs: Long = System.currentTimeMillis()) {
        if (transferKey != key || bytesDone < lastBytes) {
            key = transferKey
            startMs = nowMs
            lastMs = nowMs
            lastBytes = bytesDone
            lastTotalBytes = bytesDone
            bytesPerSecond = 0.0
            return
        }
        lastTotalBytes = bytesDone
        val dt = nowMs - lastMs
        if (dt < 400) return
        val instant = (bytesDone - lastBytes) * 1000.0 / dt
        bytesPerSecond = if (bytesPerSecond == 0.0) instant else bytesPerSecond * 0.6 + instant * 0.4
        lastMs = nowMs
        lastBytes = bytesDone
    }

    /** Average bytes per second since the transfer started. */
    fun average(nowMs: Long = System.currentTimeMillis()): Double {
        val elapsed = nowMs - startMs
        return if (startMs == 0L || elapsed <= 0) 0.0 else lastTotalBytes * 1000.0 / elapsed
    }

    /** Seconds left at the current speed, or null when unknown. */
    fun secondsLeft(bytesDone: Long, totalBytes: Long): Long? {
        if (totalBytes <= 0 || bytesPerSecond < 1) return null
        return ((totalBytes - bytesDone).coerceAtLeast(0) / bytesPerSecond).toLong()
    }

    companion object {
        /** "12.4 MB/s", or KB/s when slow. */
        fun formatSpeed(bytesPerSecond: Double): String {
            val mb = bytesPerSecond / (1024 * 1024)
            return if (mb >= 1) String.format(java.util.Locale.US, "%.1f MB/s", mb)
            else String.format(java.util.Locale.US, "%.0f KB/s", bytesPerSecond / 1024)
        }

        /** "1:05" or "12:30" or "1:02:03". */
        fun formatDuration(seconds: Long): String {
            val h = seconds / 3600
            val m = (seconds % 3600) / 60
            val s = seconds % 60
            return if (h > 0) String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
            else String.format(java.util.Locale.US, "%d:%02d", m, s)
        }
    }
}
