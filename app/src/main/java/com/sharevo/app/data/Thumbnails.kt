package com.sharevo.app.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.core.graphics.drawable.toBitmap
import coil3.ComponentRegistry
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Fast thumbnails for the send picker, loaded through Coil so they are cached in memory.
 *  - [MediaThumb]: the system's ready-made MediaStore thumbnail (Android 10+), much faster than
 *    decoding a video frame or a full photo.
 *  - [AppIcon]: an installed app's icon, loaded only when its tile is on screen.
 *  - [ApkIcon]: the icon inside an APK file.
 */
data class MediaThumb(val uri: Uri)
data class AppIcon(val packageName: String)
data class ApkIcon(val path: String)

private const val THUMB_PX = 256
private const val ICON_PX = 144

object Thumbnails {
    /** For photos and videos: the cached system thumbnail where available, else the file itself. */
    fun model(uri: Uri): Any = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaThumb(uri) else uri

    fun register(registry: ComponentRegistry.Builder) {
        registry.add(Fetcher.Factory<MediaThumb> { data, options, _ -> BitmapFetcher { loadMedia(options.context, data) } }, MediaThumb::class)
        registry.add(Fetcher.Factory<AppIcon> { data, options, _ -> BitmapFetcher { loadApp(options.context, data) } }, AppIcon::class)
        registry.add(Fetcher.Factory<ApkIcon> { data, options, _ -> BitmapFetcher { loadApk(options.context, data) } }, ApkIcon::class)
        registry.add(Keyer<MediaThumb> { data, _ -> "thumb:${data.uri}" }, MediaThumb::class)
        registry.add(Keyer<AppIcon> { data, _ -> "app:${data.packageName}" }, AppIcon::class)
        registry.add(Keyer<ApkIcon> { data, _ -> "apk:${data.path}" }, ApkIcon::class)
    }

    private fun loadMedia(context: Context, data: MediaThumb): Bitmap {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) throw IOException("No thumbnail")
        return context.contentResolver.loadThumbnail(data.uri, Size(THUMB_PX, THUMB_PX), null)
    }

    private fun loadApp(context: Context, data: AppIcon): Bitmap =
        context.packageManager.getApplicationIcon(data.packageName).toBitmap(ICON_PX, ICON_PX)

    private fun loadApk(context: Context, data: ApkIcon): Bitmap {
        val pm = context.packageManager
        val info = pm.getPackageArchiveInfo(data.path, 0)?.applicationInfo
            ?: throw IOException("Not an APK")
        // The archive's paths must point at the file for the icon resources to load.
        info.sourceDir = data.path
        info.publicSourceDir = data.path
        return info.loadIcon(pm).toBitmap(ICON_PX, ICON_PX)
    }
}

private class BitmapFetcher(private val load: () -> Bitmap) : Fetcher {
    override suspend fun fetch(): FetchResult = withContext(Dispatchers.IO) {
        ImageFetchResult(image = load().asImage(), isSampled = true, dataSource = DataSource.DISK)
    }
}
