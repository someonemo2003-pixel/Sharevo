package com.sharevo.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** One finished transfer session. */
data class HistoryEntry(
    val sent: Boolean,
    val peerName: String,
    val fileNames: List<String>,
    val totalBytes: Long,
    val timeMillis: Long,
)

/** Keeps the last [MAX] transfers in SharedPreferences and exposes them as a flow. */
object HistoryStore {
    private const val PREFS = "history"
    private const val KEY = "entries"
    private const val MAX = 200

    private val _entries = MutableStateFlow<List<HistoryEntry>?>(null)

    fun entries(context: Context): StateFlow<List<HistoryEntry>?> {
        if (_entries.value == null) _entries.value = load(context)
        return _entries.asStateFlow()
    }

    @Synchronized
    fun add(context: Context, entry: HistoryEntry) {
        val list = (listOf(entry) + (_entries.value ?: load(context))).take(MAX)
        _entries.value = list
        save(context, list)
    }

    @Synchronized
    fun clear(context: Context) {
        _entries.value = emptyList()
        save(context, emptyList())
    }

    private fun load(context: Context): List<HistoryEntry> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val files = o.getJSONArray("files")
                HistoryEntry(
                    sent = o.getBoolean("sent"),
                    peerName = o.getString("peer"),
                    fileNames = (0 until files.length()).map { files.getString(it) },
                    totalBytes = o.optLong("bytes", -1),
                    timeMillis = o.getLong("time"),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun save(context: Context, list: List<HistoryEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject()
                    .put("sent", e.sent)
                    .put("peer", e.peerName)
                    .put("files", JSONArray(e.fileNames))
                    .put("bytes", e.totalBytes)
                    .put("time", e.timeMillis)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}
