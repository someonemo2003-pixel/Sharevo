package com.sharevo.app.webshare

import android.content.Context
import android.util.Log
import com.sharevo.app.transfer.FileSaver
import com.sharevo.app.transfer.PickedFile
import com.sharevo.app.transfer.Protocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.BindException
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder

private const val TAG = "SharevoWeb"
private const val MAX_HEADER_BYTES = 16 * 1024

/**
 * Minimal HTTP server for WebShare. Every page lives under a random token path, so only
 * people who got the address (or scanned the QR code) can reach it.
 *
 *   GET  /<token>/           page listing shared files, with an upload form
 *   GET  /<token>/f/<n>      download shared file n
 *   GET  /<token>/app.apk    download the Sharevo app itself
 *   PUT  /<token>/upload?name=<file name>   raw body = file content, saved to Download/Sharevo
 */
class WebShareServer(
    private val context: Context,
    private val token: String,
    private val files: () -> List<PickedFile>,
    private val onUploaded: (name: String, bytes: Long) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var server: ServerSocket? = null

    val port: Int get() = server?.localPort ?: -1

    fun start() {
        val socket = try {
            ServerSocket(8080)
        } catch (e: BindException) {
            ServerSocket(0)
        }
        server = socket
        scope.launch {
            while (isActive) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                launch { client.use { handle(it) } }
            }
        }
    }

    fun stop() {
        runCatching { server?.close() }
        server = null
        scope.cancel()
    }

    private fun handle(socket: Socket) {
        socket.soTimeout = 60_000
        val input = BufferedInputStream(socket.getInputStream())
        val out = socket.getOutputStream()
        try {
            val head = readHead(input) ?: return
            val lines = head.split("\r\n")
            val parts = lines.first().split(" ")
            if (parts.size < 2) return respondText(out, 400, "Bad request")
            val method = parts[0]
            val target = parts[1]
            val headers = lines.drop(1).mapNotNull { line ->
                val i = line.indexOf(':')
                if (i <= 0) null else line.substring(0, i).trim().lowercase() to line.substring(i + 1).trim()
            }.toMap()

            val path = target.substringBefore('?')
            val query = target.substringAfter('?', "")
            val prefix = "/$token"
            if (path != prefix && !path.startsWith("$prefix/")) return respondText(out, 404, "Not found")
            val route = path.removePrefix(prefix).ifEmpty { "/" }

            when {
                method == "GET" && route == "/" -> respondHtml(out, WebSharePage.render(context, token, files()))
                method == "GET" && route.startsWith("/f/") -> {
                    val index = route.removePrefix("/f/").toIntOrNull()
                    val file = index?.let { files().getOrNull(it) } ?: return respondText(out, 404, "Not found")
                    serveFile(out, file)
                }
                method == "GET" && route == "/app.apk" -> {
                    val apk = File(context.applicationInfo.sourceDir)
                    sendStream(out, "Sharevo.apk", apk.length(), "application/vnd.android.package-archive") {
                        FileInputStream(apk)
                    }
                }
                (method == "PUT" || method == "POST") && route == "/upload" -> {
                    val name = query.split('&')
                        .firstOrNull { it.startsWith("name=") }
                        ?.removePrefix("name=")
                        ?.let { URLDecoder.decode(it, "UTF-8") }
                        ?: "upload"
                    val length = headers["content-length"]?.toLongOrNull()
                        ?: return respondText(out, 411, "Length required")
                    receiveUpload(input, Protocol.sanitizeFileName(name), length)
                    respondText(out, 200, "OK")
                }
                else -> respondText(out, 404, "Not found")
            }
        } catch (e: IOException) {
            Log.d(TAG, "Connection ended: ${e.message}")
        }
    }

    /** Reads the request line and headers, up to the blank line. */
    private fun readHead(input: InputStream): String? {
        val buf = StringBuilder()
        var matched = 0
        val end = "\r\n\r\n"
        while (buf.length < MAX_HEADER_BYTES) {
            val b = input.read()
            if (b < 0) return null
            val c = b.toChar()
            buf.append(c)
            matched = if (c == end[matched]) matched + 1 else if (c == '\r') 1 else 0
            if (matched == 4) return buf.substring(0, buf.length - 4)
        }
        return null
    }

    private fun serveFile(out: OutputStream, file: PickedFile) {
        sendStream(out, file.name, file.size, "application/octet-stream") {
            context.contentResolver.openInputStream(file.uri) ?: throw IOException("Cannot open")
        }
    }

    private fun sendStream(out: OutputStream, name: String, size: Long, mime: String, open: () -> InputStream) {
        val encoded = URLEncoder.encode(name, "UTF-8").replace("+", "%20")
        val header = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: $mime\r\n")
            if (size >= 0) append("Content-Length: $size\r\n")
            append("Content-Disposition: attachment; filename*=UTF-8''$encoded\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(header.toByteArray())
        open().use { it.copyTo(out, 64 * 1024) }
        out.flush()
    }

    private fun receiveUpload(input: InputStream, name: String, length: Long) {
        val target = FileSaver(context).create(name)
        try {
            target.stream.use { dst ->
                val buffer = ByteArray(64 * 1024)
                var remaining = length
                while (remaining > 0) {
                    val n = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    if (n < 0) throw IOException("Upload cut off")
                    dst.write(buffer, 0, n)
                    remaining -= n
                }
            }
            target.commit()
            onUploaded(target.displayName, length)
        } catch (e: Exception) {
            target.abort()
            throw e
        }
    }

    private fun respondHtml(out: OutputStream, html: String) = respond(out, 200, "text/html; charset=utf-8", html)

    private fun respondText(out: OutputStream, code: Int, text: String) = respond(out, code, "text/plain; charset=utf-8", text)

    private fun respond(out: OutputStream, code: Int, type: String, body: String) {
        val bytes = body.toByteArray()
        val reason = when (code) {
            200 -> "OK"; 400 -> "Bad Request"; 404 -> "Not Found"; 411 -> "Length Required"; else -> "Error"
        }
        out.write("HTTP/1.1 $code $reason\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
        out.write(bytes)
        out.flush()
    }
}
