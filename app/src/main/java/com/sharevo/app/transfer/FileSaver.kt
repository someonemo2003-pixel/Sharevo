package com.sharevo.app.transfer

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import com.sharevo.app.data.ReceiveFolder
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream

/** A file being written. Call [commit] after closing [stream], or [abort] on failure. */
class SaveTarget(
    val displayName: String,
    val stream: OutputStream,
    private val onCommit: () -> Unit,
    private val onAbort: () -> Unit,
) {
    fun commit() = onCommit()
    fun abort() {
        runCatching { stream.close() }
        runCatching { onAbort() }
    }
}

/**
 * Saves received files to the folder chosen in settings, or by default to Download/Sharevo.
 * Android 10+ uses MediaStore (no permission needed). Android 8-9 uses the app's own
 * Download folder so no storage permission is needed either.
 */
class FileSaver(private val context: Context) {

    fun create(name: String): SaveTarget {
        ReceiveFolder.get(context)?.let { tree ->
            runCatching { return createInTree(tree, name) }
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) createInMediaStore(name) else createLegacy(name)
    }

    /** Saves into the folder the user chose in settings. The provider picks a unique name. */
    private fun createInTree(tree: Uri, name: String): SaveTarget {
        val resolver = context.contentResolver
        val doc = DocumentsContract.createDocument(resolver, ReceiveFolder.documentUri(tree), mimeTypeOf(name), name)
            ?: throw IOException("Cannot create $name")
        val stream = resolver.openOutputStream(doc) ?: run {
            DocumentsContract.deleteDocument(resolver, doc)
            throw IOException("Cannot write $name")
        }
        return SaveTarget(
            displayName = name,
            stream = stream,
            onCommit = {},
            onAbort = { DocumentsContract.deleteDocument(resolver, doc) },
        )
    }

    private fun createInMediaStore(name: String): SaveTarget {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mimeTypeOf(name))
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Cannot create $name")
        val stream = resolver.openOutputStream(uri) ?: run {
            resolver.delete(uri, null, null)
            throw IOException("Cannot write $name")
        }
        return SaveTarget(
            displayName = name,
            stream = stream,
            onCommit = {
                resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
            },
            onAbort = { resolver.delete(uri, null, null) },
        )
    }

    private fun createLegacy(name: String): SaveTarget {
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), FOLDER).apply { mkdirs() }
        val file = uniqueFile(dir, name)
        return SaveTarget(
            displayName = file.name,
            stream = FileOutputStream(file),
            onCommit = {},
            onAbort = { file.delete() },
        )
    }

    private fun uniqueFile(dir: File, name: String): File {
        var file = File(dir, name)
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
        var i = 1
        while (file.exists()) file = File(dir, "$base ($i)$ext").also { i++ }
        return file
    }

    private fun mimeTypeOf(name: String): String =
        MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
            ?: "application/octet-stream"

    companion object {
        const val FOLDER = "Sharevo"
    }
}
