package com.sharevo.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import java.io.File
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

enum class Kind { Photos, Videos, Music, Docs, Apk }

data class MediaFile(val file: File, val size: Long, val modified: Long) {
    val name: String get() = file.name
    val folder: String get() = file.parentFile?.name ?: ""
    val folderPath: String get() = file.parent ?: ""
}

data class MediaFolder(val path: String, val name: String, val items: List<MediaFile>)

fun List<MediaFile>.groupIntoFolders(): List<MediaFolder> =
    groupBy { it.folderPath }
        .map { (path, items) -> MediaFolder(path, items.first().folder, items) }
        .sortedByDescending { f -> f.items.maxOf { it.modified } }

/**
 * Finds the user's photos, videos, music, documents and APK files in the usual folders
 * (Pictures, Videos, Music, Downloads, Documents, Desktop, OneDrive). Windows has no media
 * database like Android's MediaStore, so we walk the folders once and cache the result.
 */
object MediaLibrary {
    private val extensions = mapOf(
        Kind.Photos to setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif"),
        Kind.Videos to setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v", "wmv", "flv"),
        Kind.Music to setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "wma", "amr"),
        Kind.Docs to setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "rtf", "odt", "zip", "rar", "7z", "epub"),
        Kind.Apk to setOf("apk", "xapk", "apks"),
    )
    private val kindByExt = extensions.flatMap { (k, exts) -> exts.map { it to k } }.toMap()
    private val skipDirs = setOf("appdata", "node_modules", ".git", "\$recycle.bin", "windows", "program files", "program files (x86)", ".gradle", ".sharevo")
    private const val MAX_FILES = 40_000

    private val _items = MutableStateFlow<Map<Kind, List<MediaFile>>?>(null)
    val items: StateFlow<Map<Kind, List<MediaFile>>?> = _items

    @Volatile
    private var loading = false

    fun roots(): List<File> {
        val home = File(System.getProperty("user.home"))
        val names = listOf("Pictures", "Videos", "Music", "Downloads", "Documents", "Desktop")
        val oneDrive = System.getenv("OneDrive")?.let(::File)
        return (names.map { File(home, it) } + listOfNotNull(oneDrive))
            .filter { it.isDirectory }
            .distinctBy { it.canonicalPath }
    }

    suspend fun load(force: Boolean = false) {
        if (loading || (_items.value != null && !force)) return
        loading = true
        try {
            _items.value = withContext(Dispatchers.IO) { scan() }
        } finally {
            loading = false
        }
    }

    private fun scan(): Map<Kind, List<MediaFile>> {
        val found = mutableMapOf<Kind, MutableList<MediaFile>>()
        val seen = HashSet<String>()
        var count = 0
        for (root in roots()) {
            runCatching {
                Files.walkFileTree(root.toPath(), emptySet(), 10, object : SimpleFileVisitor<Path>() {
                    override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                        val name = dir.fileName?.toString()?.lowercase() ?: return FileVisitResult.CONTINUE
                        return if (name in skipDirs || (name.startsWith(".") && dir != root.toPath())) FileVisitResult.SKIP_SUBTREE
                        else FileVisitResult.CONTINUE
                    }

                    override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                        if (count >= MAX_FILES) return FileVisitResult.TERMINATE
                        val ext = file.fileName.toString().substringAfterLast('.', "").lowercase()
                        val kind = kindByExt[ext] ?: return FileVisitResult.CONTINUE
                        val f = file.toFile()
                        if (!seen.add(f.absolutePath.lowercase())) return FileVisitResult.CONTINUE
                        found.getOrPut(kind) { mutableListOf() } += MediaFile(f, attrs.size(), attrs.lastModifiedTime().toMillis())
                        count++
                        return FileVisitResult.CONTINUE
                    }

                    override fun visitFileFailed(file: Path, exc: java.io.IOException): FileVisitResult = FileVisitResult.CONTINUE
                })
            }
        }
        return Kind.entries.associateWith { k -> found[k].orEmpty().sortedByDescending { it.modified } }
    }
}

/** Small cached thumbnails for photos, decoded off the UI thread a few at a time. */
object Thumbnails {
    private const val SIZE = 240
    private const val MAX_BYTES = 40L * 1024 * 1024
    private val gate = Semaphore(4)
    private val cache = object : LinkedHashMap<String, ImageBitmap>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 400
    }

    fun cached(file: File): ImageBitmap? = synchronized(cache) { cache[file.absolutePath] }

    suspend fun load(file: File): ImageBitmap? {
        cached(file)?.let { return it }
        return gate.withPermit {
            withContext(Dispatchers.IO) {
                runCatching {
                    if (file.length() > MAX_BYTES) return@runCatching null
                    val image = Image.makeFromEncoded(file.readBytes())
                    val scale = SIZE.toFloat() / minOf(image.width, image.height).coerceAtLeast(1)
                    val w = (image.width * scale).toInt().coerceAtLeast(1)
                    val h = (image.height * scale).toInt().coerceAtLeast(1)
                    val surface = Surface.makeRasterN32Premul(w, h)
                    surface.canvas.drawImageRect(image, Rect.makeWH(w.toFloat(), h.toFloat()))
                    surface.makeImageSnapshot().toComposeImageBitmap()
                }.getOrNull()?.also { bmp -> synchronized(cache) { cache[file.absolutePath] = bmp } }
            }
        }
    }
}
