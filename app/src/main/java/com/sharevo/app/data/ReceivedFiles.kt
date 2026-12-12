package com.sharevo.app.data

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.sharevo.app.transfer.FileSaver
import java.io.File

data class ReceivedFile(val uri: Uri, val name: String, val size: Long, val modifiedMillis: Long)

/** Lists and opens files saved by Sharevo (the chosen folder, or Download/Sharevo). */
object ReceivedFiles {

    fun list(context: Context): List<ReceivedFile> {
        ReceiveFolder.get(context)?.let { tree ->
            runCatching { return listTree(context, tree) }
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) listMediaStore(context) else listLegacy(context)
    }

    private fun listTree(context: Context, tree: Uri): List<ReceivedFile> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        val result = mutableListOf<ReceivedFile>()
        context.contentResolver.query(children, projection, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                if (c.getString(4) == DocumentsContract.Document.MIME_TYPE_DIR) continue
                result += ReceivedFile(
                    uri = DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)),
                    name = c.getString(1) ?: "",
                    size = c.getLong(2),
                    modifiedMillis = c.getLong(3),
                )
            }
        }
        return result.sortedByDescending { it.modifiedMillis }
    }

    private fun listMediaStore(context: Context): List<ReceivedFile> {
        val result = mutableListOf<ReceivedFile>()
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME,
            MediaStore.Downloads.SIZE,
            MediaStore.Downloads.DATE_MODIFIED,
        )
        val selection = "${MediaStore.Downloads.RELATIVE_PATH} LIKE ?"
        val args = arrayOf("${Environment.DIRECTORY_DOWNLOADS}/${FileSaver.FOLDER}%")
        context.contentResolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI, projection, selection, args,
            "${MediaStore.Downloads.DATE_MODIFIED} DESC",
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                result += ReceivedFile(
                    uri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id),
                    name = c.getString(1) ?: "",
                    size = c.getLong(2),
                    modifiedMillis = c.getLong(3) * 1000,
                )
            }
        }
        return result
    }

    private fun listLegacy(context: Context): List<ReceivedFile> {
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), FileSaver.FOLDER)
        return (dir.listFiles() ?: emptyArray())
            .filter { it.isFile }
            .sortedByDescending { it.lastModified() }
            .map {
                ReceivedFile(
                    FileProvider.getUriForFile(context, "${context.packageName}.files", it),
                    it.name, it.length(), it.lastModified(),
                )
            }
    }

    fun open(context: Context, file: ReceivedFile) {
        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(file.name.substringAfterLast('.', "").lowercase())
            ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(file.uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(Intent.createChooser(intent, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
