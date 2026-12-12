package com.sharevo.app.ui.tabs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sharevo.app.BuildConfig
import com.sharevo.app.R
import com.sharevo.app.transfer.DeviceName
import com.sharevo.app.ui.components.GlassCard
import com.sharevo.app.ui.components.IconBubble
import com.sharevo.app.ui.theme.SharevoColors
import com.sharevo.app.update.UpdateBanner
import com.sharevo.app.update.UpdateState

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

    TabPage(stringResource(R.string.tab_profile), modifier) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Rounded.Person, size = 64.dp, brush = SharevoColors.LogoGradient, tint = Color.White)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(deviceName, style = MaterialTheme.typography.titleLarge, color = SharevoColors.Navy)
                        Text(
                            stringResource(R.string.profile_name_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = SharevoColors.Muted,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.app_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.titleMedium,
                    color = SharevoColors.Navy,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    when (updateState) {
                        UpdateState.Checking -> stringResource(R.string.update_checking)
                        UpdateState.UpToDate -> stringResource(R.string.update_up_to_date)
                        else -> stringResource(R.string.update_auto_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SharevoColors.Muted,
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onCheckUpdate,
                    enabled = updateState !is UpdateState.Checking && updateState !is UpdateState.Downloading,
                    shape = CircleShape,
                ) {
                    Icon(Icons.Rounded.SystemUpdate, null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.update_check))
                }
            }
            Spacer(Modifier.height(16.dp))
            UpdateBanner(updateState, onUpdate, onInstallUpdate, onDismissUpdate)
        }
    }
}
