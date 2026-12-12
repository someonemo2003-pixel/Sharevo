package com.sharevo.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import javax.swing.JFileChooser

private object C {
    val Primary = Color(0xFF4F86FF)
    val Violet = Color(0xFF9B7BFF)
    val Online = Color(0xFF2ECC71)
    val Muted = Color.White.copy(alpha = 0.72f)
    val Card = Color.White.copy(alpha = 0.06f)
    val Border = Color.White.copy(alpha = 0.12f)
    val Background = Brush.verticalGradient(listOf(Color(0xFF0B1022), Color(0xFF0A0F1E), Color(0xFF080C18)))
    val Logo = Brush.linearGradient(listOf(Color(0xFF2FA8FF), Color(0xFF3A6BF5), Color(0xFF8A5CF0)))
}

private val version: String = System.getProperty("sharevo.version") ?: "dev"

fun main() = application {
    val receiver = remember { Receiver { Settings.folder.value } }
    val discovery = remember { Discovery() }
    DisposableEffect(Unit) {
        receiver.start()
        discovery.start()
        onDispose {
            receiver.stop()
            discovery.stop()
        }
    }
    Window(
        onCloseRequest = ::exitApplication,
        title = "Sharevo",
        state = rememberWindowState(size = DpSize(980.dp, 680.dp)),
    ) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = C.Primary,
                onPrimary = Color.White,
                secondary = C.Violet,
                background = Color(0xFF0A0F1E),
                surface = Color(0xFF151B2E),
                onSurface = Color.White,
                onBackground = Color.White,
                onSurfaceVariant = C.Muted,
            ),
        ) {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalContentColor provides Color.White,
            ) {
                App(receiver, discovery, window)
            }
        }
    }
}

@Composable
private fun App(receiver: Receiver, discovery: Discovery, frame: Frame) {
    Box(Modifier.fillMaxSize().background(C.Background).padding(24.dp)) {
        Column(Modifier.fillMaxSize()) {
            Header()
            Spacer(Modifier.height(20.dp))
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                SendPanel(discovery, frame, Modifier.weight(1f).fillMaxSize())
                ReceivePanel(receiver, Modifier.weight(1f).fillMaxSize())
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Powered by Mohammed Ashraf",
                color = C.Muted,
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

@Composable
private fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(C.Logo),
            contentAlignment = Alignment.Center,
        ) { Text("⇄", fontSize = 28.sp, color = Color.White, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(14.dp))
        Column {
            Text("Sharevo", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("${Network.deviceName} · الإصدار $version", color = C.Muted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun Panel(title: String, accent: Color, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.16f), C.Card)))
            .border(1.dp, accent.copy(alpha = 0.35f), shape)
            .padding(20.dp),
    ) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun SendPanel(discovery: Discovery, frame: Frame, modifier: Modifier) {
    val sender = remember { Sender() }
    val scope = rememberCoroutineScope()
    val files = remember { mutableStateListOf<File>() }
    val peers by discovery.peers.collectAsState()
    val status by sender.status.collectAsState()
    var job by remember { mutableStateOf<Job?>(null) }
    val busy = status is Status.Running

    Panel("إرسال", C.Primary, modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { files.addAll(pickFiles(frame).filterNot { it in files }) }, enabled = !busy, shape = CircleShape) {
                Text("اختيار ملفات")
            }
            Spacer(Modifier.width(10.dp))
            if (files.isNotEmpty()) {
                Text("${files.size} ملف · ${formatSize(files.sumOf { it.length() })}", color = C.Muted)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { files.clear(); sender.reset() }, enabled = !busy) { Text("مسح") }
            }
        }
        if (files.isNotEmpty()) {
            LazyColumn(Modifier.fillMaxWidth().height(110.dp).padding(top = 6.dp)) {
                items(files, key = { it.absolutePath }) { f ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), fontSize = 14.sp)
                        Text(formatSize(f.length()), color = C.Muted, fontSize = 12.sp)
                        TextButton(onClick = { files.remove(f) }, enabled = !busy) { Text("✕") }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("الأجهزة القريبة", fontWeight = FontWeight.SemiBold)
        Text(
            "على الموبايل افتح Sharevo واضغط «استلام»، ولازم يكون على نفس الواي فاي بتاع اللابتوب.",
            color = C.Muted,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(8.dp))
        if (peers.isEmpty()) {
            Text("بندوّر على أجهزة…", color = C.Muted)
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(peers, key = { it.name }) { peer ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Card).padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(C.Online))
                        Spacer(Modifier.width(10.dp))
                        Text(peer.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Button(
                            onClick = { job = scope.launch { sender.send(peer, files.toList()) } },
                            enabled = files.isNotEmpty() && !busy,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = C.Primary.copy(alpha = 0.25f), contentColor = Color.White),
                        ) { Text("إرسال") }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        StatusView(status, sentence = { p -> "بيتبعت لـ ${p.peerName}" }, doneSentence = { "اتبعت لـ $it" })
        if (busy) {
            OutlinedButton(onClick = { job?.cancel(); sender.abort() }, shape = CircleShape) { Text("إلغاء") }
        }
    }
}

@Composable
private fun ReceivePanel(receiver: Receiver, modifier: Modifier) {
    val status by receiver.status.collectAsState()
    val announced by receiver.announced.collectAsState()
    val folder by Settings.folder.collectAsState()
    val history by History.entries.collectAsState()

    Panel("استلام", C.Violet, modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(if (announced) C.Online else Color(0xFFE5A50A)))
            Spacer(Modifier.width(10.dp))
            Text(
                if (announced) "اللابتوب جاهز للاستلام وظاهر للموبايلات باسم «${Network.deviceName}»"
                else "اللابتوب مش متصل بشبكة. وصّله بنفس الواي فاي بتاع الموبايل ثم افتح البرنامج تاني.",
                fontSize = 14.sp,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text("مكان حفظ الملفات", fontWeight = FontWeight.SemiBold)
        Text(folder.absolutePath, color = C.Muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row {
            TextButton(onClick = { openFolder(folder) }) { Text("فتح الفولدر") }
            TextButton(onClick = { pickFolder(folder)?.let(Settings::setFolder) }) { Text("تغيير") }
            if (folder != Settings.defaultFolder) {
                TextButton(onClick = { Settings.setFolder(null) }) { Text("الافتراضي") }
            }
        }
        Spacer(Modifier.height(10.dp))
        StatusView(status, sentence = { p -> "بيستلم من ${p.peerName}" }, doneSentence = { "اتستلم من $it" })
        Spacer(Modifier.height(10.dp))
        Text("آخر التحويلات", fontWeight = FontWeight.SemiBold)
        if (history.isEmpty()) {
            Text("لسه مفيش تحويلات.", color = C.Muted, fontSize = 13.sp)
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                items(history) { e ->
                    val extra = if (e.files.size > 1) " +${e.files.size - 1}" else ""
                    Text(
                        "${if (e.sent) "↑" else "↓"} ${e.files.firstOrNull().orEmpty()}$extra · ${e.peer} · ${formatSize(e.bytes)}",
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusView(status: Status, sentence: (Progress) -> String, doneSentence: (String) -> String) {
    val speed = remember { SpeedTracker() }
    when (status) {
        Status.Idle -> Unit
        is Status.Running -> {
            val p = status.progress
            speed.update(p.peerName + p.fileCount + p.totalBytes, p.bytesDone)
            Text("${sentence(p)} · ${p.fileName} (${p.fileIndex + 1}/${p.fileCount})", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            val f = p.fraction
            if (f != null) LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth())
            else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(4.dp))
            val sizes = if (p.totalBytes > 0) "${formatSize(p.bytesDone)} / ${formatSize(p.totalBytes)}" else formatSize(p.bytesDone)
            val left = speed.secondsLeft(p.bytesDone, p.totalBytes)
            val rate = if (speed.bytesPerSecond > 0) " · ${SpeedTracker.formatSpeed(speed.bytesPerSecond)}" else ""
            val eta = if (left != null) " · الوقت المتبقي ${SpeedTracker.formatDuration(left)}" else ""
            Text(sizes + rate + eta, fontSize = 13.sp, color = C.Primary)
        }
        is Status.Completed -> {
            val avg = remember(status) { speed.average() }
            val extra = if (avg > 0 && speed.doneBytes > 0) " · ${formatSize(speed.doneBytes)} بمتوسط ${SpeedTracker.formatSpeed(avg)}" else ""
            Text("✓ ${doneSentence(status.peerName)}: ${status.fileNames.size} ملف$extra", color = C.Online)
        }
        is Status.Failed -> Text("حصلت مشكلة: ${status.reason}", color = Color(0xFFFF6B6B), fontSize = 13.sp)
    }
}

private fun pickFiles(frame: Frame): List<File> {
    val dialog = FileDialog(frame, "اختيار ملفات", FileDialog.LOAD).apply {
        isMultipleMode = true
        isVisible = true
    }
    return dialog.files?.toList().orEmpty().filter { it.isFile }
}

private fun pickFolder(current: File): File? {
    val chooser = JFileChooser(current.takeIf { it.exists() } ?: File(System.getProperty("user.home"))).apply {
        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        dialogTitle = "مكان حفظ الملفات المستلمة"
    }
    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
}

private fun openFolder(dir: File) {
    runCatching {
        dir.mkdirs()
        Desktop.getDesktop().open(dir)
    }
}
