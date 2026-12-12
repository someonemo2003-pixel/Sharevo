package com.sharevo.app.ui.send

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.sharevo.app.R
import com.sharevo.app.data.InstalledApp
import com.sharevo.app.data.InstalledApps
import com.sharevo.app.ui.components.GlassCard
import com.sharevo.app.ui.components.GlassScreen
import com.sharevo.app.ui.theme.SharevoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class AppRow(val app: InstalledApp, val icon: ImageBitmap?)

/** Lets the user pick installed apps to send as APK files. */
@Composable
fun AppsPickerScreen(onBack: () -> Unit, onPicked: (List<InstalledApp>) -> Unit) {
    val context = LocalContext.current
    var rows by remember { mutableStateOf<List<AppRow>?>(null) }
    val selected = remember { mutableStateListOf<String>() }

    LaunchedEffect(Unit) {
        rows = withContext(Dispatchers.IO) {
            InstalledApps.load(context).map { app ->
                AppRow(app, runCatching { app.icon?.toBitmap(96, 96)?.asImageBitmap() }.getOrNull())
            }
        }
    }
    BackHandler(onBack = onBack)

    GlassScreen(stringResource(R.string.quick_apps), onBack = onBack) {
        val list = rows
        if (list == null) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 20.dp)) {
                items(list, key = { it.app.packageName }) { row ->
                    val checked = row.app.packageName in selected
                    val toggle = {
                        if (checked) selected.remove(row.app.packageName) else selected.add(row.app.packageName)
                        Unit
                    }
                    GlassCard(Modifier.fillMaxWidth(), onClick = toggle, contentPadding = 10.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val icon = row.icon
                            if (icon != null) {
                                Image(icon, null, Modifier.size(44.dp))
                            } else {
                                Spacer(Modifier.size(44.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    row.app.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = SharevoColors.Navy,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    Formatter.formatShortFileSize(context, row.app.apk.length()),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SharevoColors.Muted,
                                )
                            }
                            Checkbox(checked = checked, onCheckedChange = { toggle() })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        Button(
            onClick = { onPicked(rows.orEmpty().map { it.app }.filter { it.packageName in selected }) },
            enabled = selected.isNotEmpty(),
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(20.dp).height(56.dp),
        ) { Text(stringResource(R.string.apps_add, selected.size)) }
    }
}
