package com.sharevo.app.update

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sharevo.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

sealed interface UpdateState {
    data object None : UpdateState
    data object Checking : UpdateState
    /** A manual check found nothing newer. */
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val progress: Float?) : UpdateState
    /** Downloaded; waiting for the user to allow installs or confirm the installer. */
    data class Ready(val info: UpdateInfo, val apk: File) : UpdateState
    data class Failed(val info: UpdateInfo, val reason: String) : UpdateState
}

class UpdateViewModel(app: Application) : AndroidViewModel(app) {

    var state by mutableStateOf<UpdateState>(UpdateState.None)
        private set

    private var checked = false

    /** Checks once per app launch. Debug builds are signed differently and cannot update, so they skip it. */
    fun checkOnce() {
        if (checked || BuildConfig.DEBUG) return
        checked = true
        viewModelScope.launch {
            val info = runCatching { AppUpdater.check() }.getOrNull()
            if (info != null) state = UpdateState.Available(info)
        }
    }

    /** Manual check from the profile screen. */
    fun checkNow() {
        if (state is UpdateState.Downloading || state is UpdateState.Checking) return
        state = UpdateState.Checking
        viewModelScope.launch {
            val info = runCatching { AppUpdater.check() }.getOrNull()
            state = if (info != null) UpdateState.Available(info) else UpdateState.UpToDate
        }
    }

    fun startUpdate() {
        val info = when (val s = state) {
            is UpdateState.Available -> s.info
            is UpdateState.Failed -> s.info
            else -> return
        }
        val context = getApplication<Application>()
        state = UpdateState.Downloading(info, null)
        viewModelScope.launch {
            try {
                val apk = AppUpdater.download(context, info) { p ->
                    // Avoid flooding recomposition: only report whole-percent changes.
                    val current = state
                    if (current is UpdateState.Downloading &&
                        (p == null || current.progress == null || (p * 100).toInt() != (current.progress * 100).toInt())
                    ) {
                        state = UpdateState.Downloading(info, p)
                    }
                }
                state = UpdateState.Ready(info, apk)
                install()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state = UpdateState.Failed(info, e.message ?: e.javaClass.simpleName)
            }
        }
    }

    /** Opens the installer, or first the "allow installs" screen if Sharevo is not allowed yet. */
    fun install() {
        val ready = state as? UpdateState.Ready ?: return
        val context = getApplication<Application>()
        if (AppUpdater.canInstall(context)) {
            AppUpdater.install(context, ready.apk)
        } else {
            AppUpdater.openInstallPermissionSettings(context)
        }
    }

    fun dismiss() {
        state = UpdateState.None
    }
}
