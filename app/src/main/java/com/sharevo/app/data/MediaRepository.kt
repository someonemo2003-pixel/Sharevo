package com.sharevo.app.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.sharevo.app.transfer.PickedFile
import java.io.File

enum class MediaKind { Images, Videos, Audio }

/** A photo, video or song from the phone's media library. */
data class MediaItem(
    val uri: Uri,
    val name: String,
    val size: Long,
    val folderId: String,
    val folderName: String,
    val durationMs: Long,
    val dateAddedSec: Long,
) {
    fun toPickedFile() = PickedFile(uri, name, size)
}

/** An APK file on storage; [path] lets us read its icon. */
data class ApkFile(val picked: PickedFile, val path: String?)

/** A folder (album) of media items. */
data class MediaFolder(val id: String, val name: String, val items: List<MediaItem>) {
    val cover: MediaItem? get() = items.firstOrNull()
}

fun List<MediaItem>.groupIntoFolders(): List<MediaFolder> =
    groupBy { it.folderId }
        .map { (id, items) -> MediaFolder(id, items.first().folderName, items) }
        .sortedByDescending { it.items.size }

object MediaPermissions {
    /** Permissions to ask for before reading photos, videos and music. */
    val required: Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    fun granted(context: Context, kind: MediaKind): Boolean {
        fun has(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            when (kind) {
                MediaKind.Images -> has(Manifest.permission.READ_MEDIA_IMAGES) || partial(context)
                MediaKind.Videos -> has(Manifest.permission.READ_MEDIA_VIDEO) || partial(context)
                MediaKind.Audio -> has(Manifest.permission.READ_MEDIA_AUDIO)
            }
        } else {
            has(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    /** Android 14 "selected photos only" access. */
    private fun partial(context: Context) =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) ==
            PackageManager.PERMISSION_GRANTED
}

/** Reads photos, videos, songs and APK files through MediaStore. Call off the main thread. */
object MediaRepository {

    fun load(context: Context, kind: MediaKind): List<MediaItem> {
        val collection = when (kind) {
            MediaKind.Images -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            MediaKind.Videos -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            MediaKind.Audio -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val hasDuration = kind != MediaKind.Images
        val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.DATE_ADDED)
            if (modern) {
                add(MediaStore.MediaColumns.BUCKET_ID)
                add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            } else {
                @Suppress("DEPRECATION") add(MediaStore.MediaColumns.DATA)
            }
            if (hasDuration) add(MediaStore.MediaColumns.DURATION)
        }.toTypedArray()
        val selection = if (kind == MediaKind.Audio) "${MediaStore.Audio.Media.IS_MUSIC} != 0" else null

        val items = mutableListOf<MediaItem>()
        context.contentResolver.query(
            collection, projection, selection, null, "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val sizeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val dateCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
            val durCol = if (hasDuration) c.getColumnIndex(MediaStore.MediaColumns.DURATION) else -1
            val bucketIdCol = if (modern) c.getColumnIndex(MediaStore.MediaColumns.BUCKET_ID) else -1
            val bucketNameCol = if (modern) c.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME) else -1
            @Suppress("DEPRECATION")
            val dataCol = if (!modern) c.getColumnIndex(MediaStore.MediaColumns.DATA) else -1

            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val (folderId, folderName) = if (modern) {
                    (c.getString(bucketIdCol) ?: "0") to (c.getString(bucketNameCol) ?: "")
                } else {
                    val parent = c.getString(dataCol)?.let { File(it).parentFile }
                    (parent?.path ?: "0") to (parent?.name ?: "")
                }
                items += MediaItem(
                    uri = ContentUris.withAppendedId(collection, id),
                    name = c.getString(nameCol) ?: "file",
                    size = c.getLong(sizeCol),
                    folderId = folderId,
                    folderName = folderName.ifBlank { "—" },
                    durationMs = if (durCol >= 0) c.getLong(durCol) else 0L,
                    dateAddedSec = c.getLong(dateCol),
                )
            }
        }
        return items
    }

    /** APK files stored on the phone (needs "All files access" on Android 11+). */
    fun loadApkFiles(context: Context): List<ApkFile> {
        val collection = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            @Suppress("DEPRECATION") MediaStore.Files.FileColumns.DATA,
        )
        val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
        val result = mutableListOf<ApkFile>()
        context.contentResolver.query(
            collection, projection, selection, arrayOf("%.apk"), "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC",
        )?.use { c ->
            while (c.moveToNext()) {
                result += ApkFile(
                    PickedFile(
                        ContentUris.withAppendedId(collection, c.getLong(0)),
                        c.getString(1) ?: "app.apk",
                        c.getLong(2),
                    ),
                    path = c.getString(3),
                )
            }
        }
        return result
    }
}

object StorageAccess {
    /** Whether we can list every file on internal storage. */
    fun hasAllFiles(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
        else ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED

    val root: File get() = Environment.getExternalStorageDirectory()

    /** Folders first, then files, both by name; hidden entries left out. */
    fun list(dir: File): List<File> =
        (dir.listFiles() ?: emptyArray())
            .filterNot { it.name.startsWith(".") }
            .sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))

    /** Every file under [dir], for "send the whole folder". Capped to stay responsive. */
    fun allFilesIn(dir: File, limit: Int = 2_000): List<File> =
        dir.walkTopDown()
            .onEnter { !it.name.startsWith(".") }
            .filter { it.isFile && !it.name.startsWith(".") }
            .take(limit)
            .toList()

    fun toPickedFile(file: File) = PickedFile(Uri.fromFile(file), file.name, file.length())
}
