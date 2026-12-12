package com.sharevo.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract

/**
 * Where received files are saved. Default: Download/Sharevo. The user can pick any folder
 * (Storage Access Framework tree); we keep a persistent permission for it.
 */
object ReceiveFolder {
    private const val PREFS = "settings"
    private const val KEY_TREE = "receive_tree"

    /** The chosen folder, or null for the default (or if its permission was lost). */
    fun get(context: Context): Uri? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TREE, null) ?: return null
        val uri = Uri.parse(raw)
        val held = context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isWritePermission }
        return if (held) uri else null
    }

    fun set(context: Context, tree: Uri?) {
        val resolver = context.contentResolver
        get(context)?.let { old ->
            if (old != tree) runCatching {
                resolver.releasePersistableUriPermission(
                    old, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        if (tree != null) {
            resolver.takePersistableUriPermission(
                tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .apply { if (tree == null) remove(KEY_TREE) else putString(KEY_TREE, tree.toString()) }
            .apply()
    }

    /** Readable name of the folder, e.g. "Download/Sharevo" or "Movies". */
    fun label(context: Context): String {
        val tree = get(context) ?: return "Download/Sharevo"
        val id = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull() ?: return tree.toString()
        // Ids look like "primary:Movies/Clips".
        return id.substringAfter(':').ifBlank { id }
    }

    /** Document uri of the chosen folder itself, for creating and listing files. */
    fun documentUri(tree: Uri): Uri =
        DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
}
