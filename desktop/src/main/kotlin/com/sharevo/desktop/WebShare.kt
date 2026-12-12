package com.sharevo.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.awt.image.BufferedImage
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.BindException
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder

fun qrImage(text: String, size: Int = 512): ImageBitmap {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 1))
    val img = BufferedImage(size, size, BufferedImage.TYPE_INT_RGB)
    for (y in 0 until size) for (x in 0 until size) {
        img.setRGB(x, y, if (matrix.get(x, y)) 0x16204A else 0xFFFFFF)
    }
    return img.toComposeImageBitmap()
}

data class WebShareState(val running: Boolean = false, val url: String? = null, val uploads: Int = 0)

/**
 * WebShare on the PC: a small web server any phone or computer on the same network can open in
 * a browser, to download the files shared here or upload files to this PC. Same page and rules
 * as the phone app (random token in the address, so only people with the link can open it).
 */
object WebShare {
    private const val MAX_HEADER_BYTES = 16 * 1024
    private var scope: CoroutineScope? = null
    private var server: ServerSocket? = null
    private var token = ""

    val files = MutableStateFlow<List<File>>(emptyList())
    private val _state = MutableStateFlow(WebShareState())
    val state: StateFlow<WebShareState> = _state

    fun start() {
        if (server != null) return
        token = (1..6).map { "abcdefghijkmnpqrstuvwxyz23456789".random() }.joinToString("")
        val socket = try {
            ServerSocket(8080)
        } catch (e: BindException) {
            ServerSocket(0)
        }
        server = socket
        val s = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = s
        s.launch {
            while (isActive) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                launch { client.use { runCatching { handle(it) } } }
            }
        }
        refreshUrl()
    }

    fun refreshUrl() {
        val port = server?.localPort ?: return
        val address = Network.lanAddresses().firstOrNull()?.hostAddress
        _state.update { it.copy(running = true, url = address?.let { a -> "http://$a:$port/$token" }) }
    }

    fun stop() {
        runCatching { server?.close() }
        server = null
        scope?.cancel()
        scope = null
        _state.value = WebShareState()
    }

    private fun handle(socket: Socket) {
        socket.soTimeout = 60_000
        val input = BufferedInputStream(socket.getInputStream())
        val out = socket.getOutputStream()
        val head = readHead(input) ?: return
        val lines = head.split("\r\n")
        val parts = lines.first().split(" ")
        if (parts.size < 2) return respond(out, 400, "text/plain", "Bad request")
        val method = parts[0]
        val target = parts[1]
        val headers = lines.drop(1).mapNotNull { line ->
            val i = line.indexOf(':')
            if (i <= 0) null else line.substring(0, i).trim().lowercase() to line.substring(i + 1).trim()
        }.toMap()
        val path = target.substringBefore('?')
        val query = target.substringAfter('?', "")
        val prefix = "/$token"
        if (path != prefix && !path.startsWith("$prefix/")) return respond(out, 404, "text/plain", "Not found")
        val route = path.removePrefix(prefix).ifEmpty { "/" }
        val shared = files.value
        when {
            method == "GET" && route == "/" -> respond(out, 200, "text/html; charset=utf-8", page(shared))
            method == "GET" && route.startsWith("/f/") -> {
                val f = route.removePrefix("/f/").toIntOrNull()?.let { shared.getOrNull(it) }
                    ?: return respond(out, 404, "text/plain", "Not found")
                sendFile(out, f)
            }
            method == "GET" && route == "/app.apk" && ApkCache.file.exists() -> sendFile(out, ApkCache.file, "Sharevo.apk")
            method == "GET" && route == "/app.apk" -> {
                // No saved copy yet: send the browser to the latest release.
                out.write("HTTP/1.1 302 Found\r\nLocation: $APK_URL\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                out.flush()
            }
            (method == "PUT" || method == "POST") && route == "/upload" -> {
                val name = query.split('&').firstOrNull { it.startsWith("name=") }?.removePrefix("name=")
                    ?.let { URLDecoder.decode(it, "UTF-8") } ?: "upload"
                val length = headers["content-length"]?.toLongOrNull() ?: return respond(out, 411, "text/plain", "Length required")
                receive(input, Protocol.sanitizeFileName(name), length)
                respond(out, 200, "text/plain", "OK")
            }
            else -> respond(out, 404, "text/plain", "Not found")
        }
    }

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

    private fun sendFile(out: OutputStream, file: File, name: String = file.name) {
        val encoded = URLEncoder.encode(name, "UTF-8").replace("+", "%20")
        out.write(
            ("HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\nContent-Length: ${file.length()}\r\n" +
                "Content-Disposition: attachment; filename*=UTF-8''$encoded\r\nConnection: close\r\n\r\n").toByteArray()
        )
        file.inputStream().buffered(1024 * 1024).use { it.copyTo(out, 256 * 1024) }
        out.flush()
    }

    private fun receive(input: InputStream, name: String, length: Long) {
        val dir = Settings.folder.value.apply { mkdirs() }
        var target = File(dir, name)
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
        var i = 1
        while (target.exists()) target = File(dir, "$base ($i)$ext").also { i++ }
        try {
            target.outputStream().buffered(1024 * 1024).use { dst ->
                val buffer = ByteArray(256 * 1024)
                var remaining = length
                while (remaining > 0) {
                    val n = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    if (n < 0) throw IOException("Upload cut off")
                    dst.write(buffer, 0, n)
                    remaining -= n
                }
            }
        } catch (e: Exception) {
            target.delete()
            throw e
        }
        _state.update { it.copy(uploads = it.uploads + 1) }
        History.add(History.Entry(sent = false, peer = "متصفح", files = listOf(target.name), bytes = length))
    }

    private fun respond(out: OutputStream, code: Int, type: String, body: String) {
        val bytes = body.toByteArray()
        val reason = when (code) { 200 -> "OK"; 400 -> "Bad Request"; 404 -> "Not Found"; 411 -> "Length Required"; else -> "Error" }
        out.write("HTTP/1.1 $code $reason\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
        out.write(bytes)
        out.flush()
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")

    private fun page(files: List<File>): String {
        val rows = if (files.isEmpty()) {
            "<p class=\"muted\">لا توجد ملفات مشاركة حالياً • No shared files yet</p>"
        } else {
            files.mapIndexed { i, f ->
                """<a class="file" href="/$token/f/$i" download><span class="name">${esc(f.name)}</span><span class="size">${formatSize(f.length())}</span></a>"""
            }.joinToString("\n")
        }
        return """<!DOCTYPE html>
<html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>Sharevo WebShare</title>
<style>
  body{margin:0;font-family:system-ui,-apple-system,"Segoe UI",Tahoma,sans-serif;color:#fff;background:linear-gradient(180deg,#0B1022,#080C18);min-height:100vh}
  .wrap{max-width:720px;margin:0 auto;padding:20px} h1{margin:8px 0 0;font-size:28px} .muted{color:rgba(255,255,255,.72)}
  .card{background:rgba(255,255,255,.06);border:1px solid rgba(255,255,255,.12);border-radius:24px;padding:18px;margin-top:16px}
  .file{display:flex;justify-content:space-between;gap:12px;padding:12px 14px;border-radius:14px;color:#fff;text-decoration:none;background:rgba(255,255,255,.08);margin-top:8px}
  .file:hover{background:rgba(255,255,255,.14)} .name{word-break:break-all} .size{color:rgba(255,255,255,.72);white-space:nowrap}
  .btn{display:inline-block;background:linear-gradient(135deg,#4F86FF,#2B4FE0);color:#fff;border:0;border-radius:999px;padding:12px 22px;font-size:16px;text-decoration:none;cursor:pointer}
  progress{width:100%;height:10px;margin-top:10px} #log div{margin-top:6px}
</style></head>
<body><div class="wrap">
  <h1>Sharevo</h1><div class="muted">${esc(Network.deviceName)}</div>
  <div class="card"><h3>📥 تنزيل الملفات • Download</h3>$rows</div>
  <div class="card"><h3>📤 إرسال ملفات إلى الكمبيوتر • Upload to PC</h3>
    <input type="file" id="pick" multiple> <button class="btn" onclick="upload()">إرسال • Send</button>
    <progress id="bar" value="0" max="100" hidden></progress><div id="log" class="muted"></div></div>
  <div class="card"><h3>📱 تطبيق Sharevo</h3><a class="btn" href="/$token/app.apk">تنزيل التطبيق • Get the app</a></div>
</div>
<script>
async function upload(){
  const files=[...document.getElementById('pick').files]; const bar=document.getElementById('bar'), log=document.getElementById('log');
  if(!files.length) return; bar.hidden=false;
  for(const f of files){
    await new Promise((ok)=>{ const x=new XMLHttpRequest(); x.open('PUT','/$token/upload?name='+encodeURIComponent(f.name));
      x.upload.onprogress=e=>{ if(e.lengthComputable) bar.value=e.loaded*100/e.total; };
      x.onload=()=>{ log.insertAdjacentHTML('beforeend','<div>✅ '+f.name.replace(/</g,'&lt;')+'</div>'); ok(); };
      x.onerror=()=>{ log.insertAdjacentHTML('beforeend','<div>❌ '+f.name.replace(/</g,'&lt;')+'</div>'); ok(); };
      x.send(f); });
  }
  bar.value=100;
}
</script></body></html>"""
    }
}
