package com.sharevo.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sharevo.app.BuildConfig
import com.sharevo.app.R
import com.sharevo.app.ui.theme.SharevoColors

@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
        title = null,
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                IconBubble(
                    Icons.Rounded.SwapHoriz,
                    size = 72.dp,
                    brush = SharevoColors.LogoGradient,
                    tint = Color.White,
                    shape = RoundedCornerShape(22.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, color = SharevoColors.Navy)
                Text(
                    stringResource(R.string.app_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SharevoColors.Muted,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.about_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SharevoColors.Navy,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.about_contact),
                    style = MaterialTheme.typography.bodySmall,
                    color = SharevoColors.Muted,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                val user = stringResource(R.string.whatsapp_user)
                val copied = stringResource(R.string.about_whatsapp_copied)
                Row(
                    Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF25D366))
                        .clickable { openWhatsApp(context, user, copied) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Chat, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(user, color = Color.White, style = MaterialTheme.typography.titleSmall)
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.powered_by),
                    style = MaterialTheme.typography.labelMedium,
                    color = SharevoColors.Muted,
                )
            }
        },
    )
}

/**
 * WhatsApp has no public link that opens a chat by username, so copy the username and open
 * WhatsApp; the user pastes it in the new-chat search.
 */
private fun openWhatsApp(context: Context, user: String, copiedMessage: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard?.setPrimaryClip(ClipData.newPlainText("WhatsApp", user))
    Toast.makeText(context, copiedMessage, Toast.LENGTH_LONG).show()
    val pm = context.packageManager
    val launch = pm.getLaunchIntentForPackage("com.whatsapp") ?: pm.getLaunchIntentForPackage("com.whatsapp.w4b")
    runCatching {
        context.startActivity(
            launch ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://www.whatsapp.com/")),
        )
    }
}
