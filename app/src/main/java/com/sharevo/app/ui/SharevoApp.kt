package com.sharevo.app.ui

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.sharevo.app.ui.screens.HomeScreen
import com.sharevo.app.ui.screens.ReceiveScreen
import com.sharevo.app.ui.send.SendScreen

enum class Screen { Home, Send, Receive }

/** Top-level navigation. Kept as simple state until the app has more screens. */
@Composable
fun SharevoApp(initialFiles: List<Uri> = emptyList()) {
    var screen by rememberSaveable {
        mutableStateOf(if (initialFiles.isNotEmpty()) Screen.Send else Screen.Home)
    }
    val goHome = { screen = Screen.Home }

    // Each inner screen handles the system Back button itself.
    when (screen) {
        Screen.Home -> HomeScreen(
            onSend = { screen = Screen.Send },
            onReceive = { screen = Screen.Receive },
        )
        Screen.Send -> SendScreen(initialFiles = initialFiles, onExit = goHome)
        Screen.Receive -> ReceiveScreen(onExit = goHome)
    }
}
