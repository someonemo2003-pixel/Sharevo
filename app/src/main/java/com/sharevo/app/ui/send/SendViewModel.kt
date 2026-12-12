package com.sharevo.app.ui.send

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sharevo.app.data.HistoryEntry
import com.sharevo.app.data.HistoryStore
import com.sharevo.app.transfer.FileSender
import com.sharevo.app.transfer.PeerDevice
import com.sharevo.app.transfer.PeerDiscovery
import com.sharevo.app.transfer.PickedFile
import com.sharevo.app.transfer.TransferStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SendStage { PickFiles, ChooseDevice, Transfer }

class SendViewModel(app: Application) : AndroidViewModel(app) {

    val files = mutableStateListOf<PickedFile>()
    var stage by mutableStateOf(SendStage.PickFiles)
        private set

    private val discovery = PeerDiscovery(app)
    val peers: StateFlow<List<PeerDevice>> = discovery.peers

    private val _status = MutableStateFlow<TransferStatus>(TransferStatus.Idle)
    val status: StateFlow<TransferStatus> = _status.asStateFlow()

    private val sender = FileSender(app)
    private var sendJob: Job? = null
    private var initialFilesAdded = false

    fun addInitialFiles(uris: List<Uri>) {
        if (initialFilesAdded) return
        initialFilesAdded = true
        addFiles(uris)
    }

    fun addFiles(uris: List<Uri>) {
        val context = getApplication<Application>()
        uris.filter { uri -> files.none { it.uri == uri } }
            .forEach { files += context.describe(it) }
    }

    fun addPicked(picked: List<PickedFile>) {
        picked.filter { p -> files.none { it.uri == p.uri } }.forEach { files += it }
    }

    fun removeFile(file: PickedFile) {
        files.remove(file)
    }

    fun findReceivers() {
        stage = SendStage.ChooseDevice
        discovery.start()
    }

    fun sendTo(peer: PeerDevice) {
        discovery.stop()
        stage = SendStage.Transfer
        val toSend = files.toList()
        _status.value = TransferStatus.Waiting
        sendJob = viewModelScope.launch {
            try {
                sender.send(peer, toSend) { _status.value = TransferStatus.Running(it) }
                _status.value = TransferStatus.Completed(peer.name, toSend.map { it.name })
                HistoryStore.add(
                    getApplication(),
                    HistoryEntry(
                        sent = true,
                        peerName = peer.name,
                        fileNames = toSend.map { it.name },
                        totalBytes = toSend.sumOf { maxOf(it.size, 0L) },
                        timeMillis = System.currentTimeMillis(),
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _status.value = TransferStatus.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    /** Restarts the device search (refresh button on the radar screen). */
    fun refreshDevices() {
        discovery.stop()
        discovery.start()
    }

    /** Back button: steps back one stage, cancelling whatever is running. */
    fun back() {
        when (stage) {
            SendStage.PickFiles -> Unit
            SendStage.ChooseDevice -> {
                discovery.stop()
                stage = SendStage.PickFiles
            }
            SendStage.Transfer -> {
                cancelSend()
                findReceivers()
            }
        }
    }

    /** After a successful send: start over with an empty list. */
    fun finish() {
        cancelSend()
        files.clear()
        stage = SendStage.PickFiles
    }

    private fun cancelSend() {
        sendJob?.cancel()
        sender.abort()
        sendJob = null
        _status.value = TransferStatus.Idle
    }

    override fun onCleared() {
        discovery.stop()
        sender.abort()
    }
}

/** Reads the display name and size of a content Uri. */
private fun Context.describe(uri: Uri): PickedFile {
    var name = uri.lastPathSegment ?: uri.toString()
    var size = -1L
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) name = cursor.getString(nameIdx)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }
    return PickedFile(uri, name, size)
}
