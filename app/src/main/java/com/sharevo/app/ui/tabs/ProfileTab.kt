package com.sharevo.app.ui.tabs

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sharevo.app.BuildConfig
import com.sharevo.app.R
import com.sharevo.app.data.ReceiveFolder
import com.sharevo.app.transfer.DeviceName
import com.sharevo.app.ui.components.AboutDialog
import com.sharevo.app.ui.components.GlassCard
import com.sharevo.app.ui.components.IconBubble
import com.sharevo.app.ui.theme.SharevoColors
import com.sharevo.app.update.UpdateBanner
import com.sharevo.app.update.UpdateState

/** Settings and profile in one page: who you are, where files go, updates, about. */
@Composable
fun ProfileTab(
    updateState: UpdateState,
    onCheckUpdate: () -> Unit,
    onUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val deviceName = remember { DeviceName.get(context) }
    var folderLabel by remember { mutableStateOf(ReceiveFolder.label(context)) }
    var hasCustomFolder by remember { mutableStateOf(ReceiveFolder.get(context) != null) }
    var showAbout by remember { mutableStateOf(false) }

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) {
            runCatching { ReceiveFolder.set(context, tree) }
            folderLabel = ReceiveFolder.label(context)
            hasCustomFolder = ReceiveFolder.get(context) != null
        }
    }

    TabPage(stringResource(R.string.tab_settings), modifier) {
        Column(Modifier.padding(horizontal = 20.dp).verticalScroll(rememberScrollState())) {
            // Profile
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Rounded.Person, size = 60.dp, brush = SharevoColors.LogoGradient, tint = Color.White)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(deviceName, style = MaterialTheme.typography.titleLarge, color = SharevoColors.Navy)
                        Text(
                            stringResource(R.string.profile_name_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = SharevoColors.Muted,
                        )
                    }
                    IconButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }) { Icon(Icons.Rounded.Edit, stringResource(R.string.settings_edit_name), tint = SharevoColors.Muted) }
                }
            }
            UpdateBanner(updateState, onUpdate, onInstallUpdate, onDismissUpdate, Modifier.padding(top = 16.dp))
            Spacer(Modifier.height(16.dp))

            // Settings list
            GlassCard(Modifier.fillMaxWidth()) {
                SettingRow(
                    icon = Icons.Rounded.FolderOpen,
                    title = stringResource(R.string.settings_receive_folder),
                    subtitle = folderLabel,
                    onClick = { pickFolder.launch(null) },
                )
                if (hasCustomFolder) {
                    TextButton(onClick = {
                        ReceiveFolder.set(context, null)
                        folderLabel = ReceiveFolder.label(context)
                        hasCustomFolder = false
                    }, modifier = Modifier.padding(start = 48.dp)) {
                        Text(stringResource(R.string.settings_receive_folder_reset))
                    }
                }
                HorizontalDivider(color = SharevoColors.GlassBorder, modifier = Modifier.padding(vertical = 4.dp))
                SettingRow(
                    icon = Icons.Rounded.SystemUpdate,
                    title = stringResource(R.string.update_check),
                    subtitle = when (updateState) {
                        UpdateState.Checking -> stringResource(R.string.update_checking)
                        UpdateState.UpToDate -> stringResource(R.string.update_up_to_date)
                        else -> stringResource(R.string.app_version, BuildConfig.VERSION_NAME)
                    },
                    onClick = {
                        if (updateState !is UpdateState.Checking && updateState !is UpdateState.Downloading) onCheckUpdate()
                    },
                )
                HorizontalDivider(color = SharevoColors.GlassBorder, modifier = Modifier.padding(vertical = 4.dp))
                SettingRow(
                    icon = Icons.Rounded.Info,
                    title = stringResource(R.string.about_title),
                    subtitle = stringResource(R.string.app_name),
                    onClick = { showAbout = true },
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                stringResource(R.string.powered_by),
                style = MaterialTheme.typography.labelMedium,
                color = SharevoColors.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
    if (showAbout) AboutDialog(onDismiss = { showAbout = false })
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(icon, size = 40.dp, shape = RoundedCornerShape(12.dp), tint = SharevoColors.Primary)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = SharevoColors.Navy)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SharevoColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = SharevoColors.Muted)
    }
}
