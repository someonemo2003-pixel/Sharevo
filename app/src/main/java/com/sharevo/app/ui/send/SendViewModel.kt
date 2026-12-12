package com.sharevo.app.ui.send

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sharevo.app.data.HistoryEntry
import com.sharevo.app.data.HistoryStore
import com.sharevo.app.transfer.FileSender
import com.sharevo.app.transfer.P2pConnector
import com.sharevo.app.transfer.P2pDiscovery
import com.sharevo.app.transfer.PeerDevice
import com.sharevo.app.transfer.PeerDiscovery
import com.sharevo.app.transfer.PickedFile
import com.sharevo.app.transfer.TransferStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SendStage { PickFiles, ChooseDevice, Transfer }

class SendViewModel(app: Application) : AndroidViewModel(app) {

    val files = mutableStateListOf<PickedFile>()
    var stage by mutableStateOf(SendStage.PickFiles)
        private set

    private val discovery = PeerDiscovery(app)
    private val p2pDiscovery = P2pDiscovery(app)
    private val p2pConnector = P2pConnector(app)
    private var joinedGroup = false

    /** Receivers on the same Wi-Fi first; Wi-Fi Direct ones added unless the same device is already listed. */
    val peers: StateFlow<List<PeerDevice>> =
        combine(discovery.peers, p2pDiscovery.peers) { lan, direct ->
            lan + direct.filter { d -> lan.none { it.name == d.name } }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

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
        val keys = selectedKeys
        files.addAll(picked.filter { it.uri.toString() !in keys }.distinctBy { it.uri.toString() })
    }

    fun removeFile(file: PickedFile) {
        files.remove(file)
    }

    /** Uris of the chosen files, for quick "is it selected?" checks in the picker. */
    val selectedKeys: Set<String> by derivedStateOf { files.mapTo(HashSet()) { it.uri.toString() } }

    val selectedBytes: Long by derivedStateOf { files.sumOf { maxOf(it.size, 0L) } }

    fun isSelected(file: PickedFile) = file.uri.toString() in selectedKeys

    fun toggle(file: PickedFile) {
        val key = file.uri.toString()
        if (key in selectedKeys) files.removeAll { it.uri.toString() == key } else files += file
    }

    /** Selects all of [group], or clears it if it is already fully selected. */
    fun toggleAll(group: List<PickedFile>) {
        if (group.isNotEmpty() && group.all { isSelected(it) }) {
            val keys = group.mapTo(HashSet()) { it.uri.toString() }
            files.removeAll { it.uri.toString() in keys }
        } else {
            addPicked(group)
        }
    }

    fun clearSelection() = files.clear()

    fun findReceivers() {
        stage = SendStage.ChooseDevice
        startDiscovery()
    }

    /** Called again once the Wi-Fi Direct permission is granted. */
    fun startDiscovery() {
        discovery.start()
        p2pDiscovery.start(viewModelScope)
    }

    private fun stopDiscovery() {
        discovery.stop()
        p2pDiscovery.stop()
    }

    fun sendTo(peer: PeerDevice) {
        stopDiscovery()
        stage = SendStage.Transfer
        val toSend = files.toList()
        _status.value = TransferStatus.Waiting
        sendJob = viewModelScope.launch {
            try {
                val target = peer.p2p?.let { direct ->
                    joinedGroup = true
                    peer.copy(host = p2pConnector.connect(direct))
                } ?: peer
                sender.send(target, toSend) { _status.value = TransferStatus.Running(it) }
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
            } finally {
                leaveGroup()
            }
        }
    }

    private fun leaveGroup() {
        if (joinedGroup) {
            joinedGroup = false
            p2pConnector.disconnect()
        }
    }

    /** Restarts the device search (refresh button on the radar screen). */
    fun refreshDevices() {
        stopDiscovery()
        startDiscovery()
    }

    /** Back button: steps back one stage, cancelling whatever is running. */
    fun back() {
        when (stage) {
            SendStage.PickFiles -> Unit
            SendStage.ChooseDevice -> {
                stopDiscovery()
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
        p2pDiscovery.close()
        leaveGroup()
        p2pConnector.close()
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
