package com.sharevo.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import com.sharevo.app.transfer.PickedFile
import java.io.File

/** An installed app whose APK can be shared. */
data class InstalledApp(
    val packageName: String,
    val label: String,
    val apk: File,
    val icon: Drawable?,
) {
    fun toPickedFile(): PickedFile {
        val safeLabel = label.replace(Regex("[^\\p{L}\\p{N} ._-]"), "_").ifBlank { packageName }
        return PickedFile(Uri.fromFile(apk), "$safeLabel.apk", apk.length())
    }
}

object InstalledApps {
    /** Apps that show in the launcher, except Sharevo itself, sorted by name. Slow: call off the main thread. */
    fun load(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(launcher, PackageManager.MATCH_ALL)
            .asSequence()
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName }
            .mapNotNull { info ->
                val apk = File(info.sourceDir ?: return@mapNotNull null)
                if (!apk.canRead()) return@mapNotNull null
                InstalledApp(
                    packageName = info.packageName,
                    label = info.loadLabel(pm).toString(),
                    apk = apk,
                    icon = runCatching { info.loadIcon(pm) }.getOrNull(),
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }
}
