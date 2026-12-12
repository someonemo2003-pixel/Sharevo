package com.sharevo.app.ui.webshare

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.sharevo.app.BuildConfig
import com.sharevo.app.R
import com.sharevo.app.ui.components.GlassCard
import com.sharevo.app.ui.components.GlassScreen
import com.sharevo.app.ui.components.QrCode
import com.sharevo.app.ui.theme.SharevoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Always points at the newest signed release. */
val DOWNLOAD_URL = "https://github.com/${BuildConfig.UPDATE_REPO}/releases/latest/download/sharevo.apk"

/** Invite: share Sharevo itself as a link, a QR code, or the APK file. */
@Composable
fun InviteScreen(onOpenWebShare: () -> Unit, onExit: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var preparing by remember { mutableStateOf(false) }
    BackHandler(onBack = onExit)

    GlassScreen(stringResource(R.string.invite_title), onBack = onExit) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.invite_scan), style = MaterialTheme.typography.titleMedium, color = SharevoColors.Navy)
                Spacer(Modifier.height(12.dp))
                QrCode(DOWNLOAD_URL, Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { shareLink(context) },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.invite_share_link)) }
            }

            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.invite_apk_title), style = MaterialTheme.typography.titleMedium, color = SharevoColors.Navy)
                Text(stringResource(R.string.invite_apk_hint), style = MaterialTheme.typography.bodySmall, color = SharevoColors.Muted)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        preparing = true
                        scope.launch {
                            runCatching { shareApk(context) }
                            preparing = false
                        }
                    },
                    enabled = !preparing,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.invite_share_apk)) }
            }

            GlassCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.invite_offline_title), style = MaterialTheme.typography.titleMedium, color = SharevoColors.Navy)
                Text(stringResource(R.string.invite_offline_hint), style = MaterialTheme.typography.bodySmall, color = SharevoColors.Muted)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onOpenWebShare, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.webshare_title))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun shareLink(context: Context) {
    val text = context.getString(R.string.invite_message, DOWNLOAD_URL)
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** Copies the installed APK to the cache (Android cannot share it from its install folder) and shares it. */
private suspend fun shareApk(context: Context) {
    val copy = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "invite").apply { mkdirs() }
        val out = File(dir, "Sharevo.apk")
        File(context.applicationInfo.sourceDir).copyTo(out, overwrite = true)
        out
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", copy)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/vnd.android.package-archive")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
