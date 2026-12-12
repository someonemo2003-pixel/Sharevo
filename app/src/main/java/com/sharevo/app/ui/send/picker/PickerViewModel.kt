package com.sharevo.app.ui.send.picker

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sharevo.app.data.ApkFile
import com.sharevo.app.data.InstalledApp
import com.sharevo.app.data.InstalledApps
import com.sharevo.app.data.MediaItem
import com.sharevo.app.data.MediaKind
import com.sharevo.app.data.MediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Loading state of one list in the picker. null = not loaded yet. */
class Loadable<T> {
    var value by mutableStateOf<T?>(null)
    var loading by mutableStateOf(false)
}

enum class PickerTab { Apps, Photos, Videos, Music, Files }

/** Caches what the send picker has read from the phone, so switching tabs is instant. */
class PickerViewModel(app: Application) : AndroidViewModel(app) {

    var tab by mutableStateOf(PickerTab.Photos)

    /** Search text; blank = show everything. */
    var query by mutableStateOf("")
    var searching by mutableStateOf(false)

    fun matches(name: String) = query.isBlank() || name.contains(query.trim(), ignoreCase = true)

    val photos = Loadable<List<MediaItem>>()
    val videos = Loadable<List<MediaItem>>()
    val music = Loadable<List<MediaItem>>()
    val apps = Loadable<List<InstalledApp>>()
    val apkFiles = Loadable<List<ApkFile>>()

    fun media(kind: MediaKind) = when (kind) {
        MediaKind.Images -> photos
        MediaKind.Videos -> videos
        MediaKind.Audio -> music
    }

    fun loadMedia(kind: MediaKind, force: Boolean = false) =
        load(media(kind), force) { MediaRepository.load(getApplication(), kind) }

    fun loadApps(force: Boolean = false) = load(apps, force) { InstalledApps.load(getApplication()) }

    fun loadApkFiles(force: Boolean = false) = load(apkFiles, force) { MediaRepository.loadApkFiles(getApplication()) }

    private fun <T> load(target: Loadable<T>, force: Boolean, block: () -> T) {
        if (target.loading || (target.value != null && !force)) return
        target.loading = true
        viewModelScope.launch {
            target.value = withContext(Dispatchers.IO) { runCatching(block).getOrNull() }
                ?: target.value
            target.loading = false
        }
    }
}
