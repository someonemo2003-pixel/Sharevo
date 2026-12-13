package com.sharevo.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Frame
import java.io.File

// ---------------------------------------------------------------- Send

private enum class SendStage { Pick, Nearby, Transfer }

@Composable
fun SendFlow(selection: Selection, discovery: Discovery, sender: Sender, frame: Frame, onExit: () -> Unit) {
    var stage by remember { mutableStateOf(SendStage.Pick) }
    var target by remember { mutableStateOf<Peer?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    when (stage) {
        SendStage.Pick -> PickerScreen(selection, frame, onBack = onExit, onDone = { stage = SendStage.Nearby })
        SendStage.Nearby -> NearbyScreen(discovery, onBack = { stage = SendStage.Pick }) { peer ->
            target = peer
            sender.reset()
            stage = SendStage.Transfer
            job = scope.launch { sender.send(peer, selection.files.toList()) }
        }
        SendStage.Transfer -> {
            val status by sender.status.collectAsState()
            val finished = status is Status.Completed || status is Status.Failed
            Screen("إرسال", onBack = { job?.cancel(); sender.abort(); stage = SendStage.Nearby }) {
                Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    GlassCard(Modifier.fillMaxWidth()) {
                        TransferStatusView(status, sending = true, waitingText = "جارٍ الاتصال بـ ${target?.name.orEmpty()}…")
                    }
                    Spacer(Modifier.height(16.dp))
                    if (finished) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(onClick = { selection.clear(); sender.reset(); onExit() }, shape = CircleShape) { Text("تم") }
                            OutlinedButton(onClick = { sender.reset(); stage = SendStage.Pick }, shape = CircleShape) { Text("إرسال ملفات أخرى") }
                        }
                    } else {
                        OutlinedButton(onClick = { job?.cancel(); sender.abort(); stage = SendStage.Nearby }, shape = CircleShape) { Text("إلغاء") }
                    }
                }
            }
        }
    }
}

@Composable
private fun NearbyScreen(discovery: Discovery, onBack: () -> Unit, onConnect: (Peer) -> Unit) {
    val peers by discovery.peers.collectAsState()
    Screen("الأجهزة القريبة", onBack = onBack) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("بندوّر على أجهزة قريبة…", style = MaterialTheme.typography.titleMedium)
                        Text("على الموبايل افتح Sharevo واضغط «استلام». لازم يكون على نفس الواي فاي بتاع اللابتوب.", fontSize = 12.sp, color = C.Muted)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            if (peers.isEmpty()) {
                CenteredMessage("لسه مفيش أجهزة ظاهرة")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(peers, key = { it.name }) { peer ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.GlassFill).padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconBubble(Icons.Rounded.PhoneAndroid, 48.dp, brush = C.Logo, tint = Color.White)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(peer.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(C.Online))
                                    Spacer(Modifier.width(6.dp))
                                    Text("على نفس الشبكة", fontSize = 12.sp, color = C.Muted)
                                }
                            }
                            Button(
                                onClick = { onConnect(peer) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = C.Primary.copy(alpha = 0.18f), contentColor = Color.White),
                            ) { Text("إرسال") }
                        }
                    }
                }
            }
        }
    }
}

/** Progress or result of a transfer, with live speed, time left and average speed. */
@Composable
fun TransferStatusView(status: Status, sending: Boolean, waitingText: String) {
    val speed = remember { SpeedTracker() }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        when (status) {
            Status.Idle -> {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text(waitingText, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            }
            is Status.Running -> {
                val p = status.progress
                speed.update(p.peerName + p.fileCount + p.totalBytes, p.bytesDone)
                Text(
                    if (sending) "جارٍ الإرسال إلى ${p.peerName}" else "جارٍ الاستلام من ${p.peerName}",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                val f = p.fraction
                if (f != null) LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth())
                else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("ملف ${p.fileIndex + 1} من ${p.fileCount}: ${p.fileName}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (p.totalBytes > 0) "${formatSize(p.bytesDone)} / ${formatSize(p.totalBytes)}" else formatSize(p.bytesDone), color = C.Muted)
                if (speed.bytesPerSecond > 0) {
                    Spacer(Modifier.height(4.dp))
                    val left = speed.secondsLeft(p.bytesDone, p.totalBytes)
                    Text(
                        SpeedTracker.formatSpeed(speed.bytesPerSecond) + (left?.let { " · الوقت المتبقي ${SpeedTracker.formatDuration(it)}" } ?: ""),
                        style = MaterialTheme.typography.titleMedium,
                        color = C.Primary,
                    )
                }
            }
            is Status.Completed -> {
                Text(
                    if (sending) "تم إرسال ${status.fileNames.size} ملف إلى ${status.peerName}" else "تم استلام ${status.fileNames.size} ملف من ${status.peerName}",
                    style = MaterialTheme.typography.titleLarge,
                    color = C.Primary,
                    textAlign = TextAlign.Center,
                )
                val avg = remember(status) { speed.average() }
                if (avg > 0 && speed.doneBytes > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text("${formatSize(speed.doneBytes)} بمتوسط سرعة ${SpeedTracker.formatSpeed(avg)}")
                }
                Spacer(Modifier.height(8.dp))
                status.fileNames.take(10).forEach { Text(it, fontSize = 12.sp, color = C.Muted) }
                if (status.fileNames.size > 10) Text("…", color = C.Muted)
            }
            is Status.Failed -> {
                Text("تعذّر النقل", style = MaterialTheme.typography.titleLarge, color = C.Error)
                Spacer(Modifier.height(8.dp))
                Text(status.reason, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

// ---------------------------------------------------------------- Receive

@Composable
fun ReceiveScreen(receiver: Receiver, onExit: () -> Unit) {
    val status by receiver.status.collectAsState()
    val announced by receiver.announced.collectAsState()
    val name by Settings.name.collectAsState()
    val folder by Settings.folder.collectAsState()
    Screen("استلام", onBack = onExit) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            var code by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(name) {
                while (true) {
                    code = receiver.connectCode(name)
                    delay(3_000)
                }
            }
            val qr = code
            if (qr != null && status !is Status.Running) {
                QrCode(qr, size = 190.dp)
                Spacer(Modifier.height(6.dp))
                Text("امسح الكود ده من الموبايل: إرسال ← Scan", fontSize = 13.sp, color = C.Muted)
            } else {
                IconBubble(Icons.Rounded.Laptop, 96.dp, brush = C.Logo, tint = Color.White)
            }
            Spacer(Modifier.height(12.dp))
            Text(name, style = MaterialTheme.typography.headlineMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (announced) C.Online else Color(0xFFE5A50A)))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (announced) "ظاهر للأجهزة القريبة على نفس الشبكة" else "مش متصل بشبكة. وصّل اللابتوب بنفس الواي فاي بتاع الموبايل.",
                    color = C.Muted,
                )
            }
            Spacer(Modifier.height(24.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                TransferStatusView(
                    status,
                    sending = false,
                    waitingText = "في انتظار ملفات… على الموبايل اضغط «إرسال» واختار «$name»",
                )
            }
            Spacer(Modifier.height(16.dp))
            Text("الملفات بتتحفظ في: ${folder.absolutePath}", fontSize = 12.sp, color = C.Muted)
            Row {
                TextButton(onClick = { folder.mkdirs(); openFile(folder) }) { Text("فتح الفولدر") }
                if (status is Status.Completed || status is Status.Failed) TextButton(onClick = receiver::clearStatus) { Text("استلام ملفات أخرى") }
            }
        }
    }
}

// ---------------------------------------------------------------- History + received files

@Composable
fun HistoryScreen(onOpenReceived: () -> Unit, onBack: () -> Unit) {
    val history by History.entries.collectAsState()
    Screen("السجل", onBack = onBack, actions = {
        if (history.isNotEmpty()) IconButton(onClick = History::clear) { Icon(Icons.Rounded.Delete, "مسح السجل") }
    }) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            GlassCard(Modifier.fillMaxWidth(), contentPadding = 6.dp) {
                SettingRow(Icons.Rounded.FolderOpen, "الملفات المستلمة", Settings.folder.value.absolutePath, onOpenReceived)
            }
            Spacer(Modifier.height(12.dp))
            if (history.isEmpty()) CenteredMessage("لسه مفيش تحويلات")
            else LazyColumn { items(history) { HistoryRow(it) } }
        }
    }
}

@Composable
fun ReceivedFilesScreen(onBack: () -> Unit) {
    val folder by Settings.folder.collectAsState()
    var refresh by remember { mutableStateOf(0) }
    val files by produceState<List<File>?>(null, folder, refresh) {
        value = withContext(Dispatchers.IO) {
            folder.listFiles()?.filter { it.isFile && !it.name.endsWith(".part") }?.sortedByDescending { it.lastModified() }.orEmpty()
        }
    }
    Screen("الملفات المستلمة", onBack = onBack, actions = {
        TextButton(onClick = { folder.mkdirs(); openFile(folder) }) { Text("فتح الفولدر") }
    }) {
        val list = files
        when {
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            list.isEmpty() -> CenteredMessage("لسه مفيش ملفات مستلمة")
            else -> LazyColumn(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 4.dp)) {
                items(list, key = { it.absolutePath }) { f ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { openFile(f) }.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconBubble(Icons.Rounded.Description, 44.dp, shape = RoundedCornerShape(12.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${formatSize(f.length())} • ${relativeTime(f.lastModified())}", fontSize = 12.sp, color = C.Muted)
                        }
                    }
                }
            }
        }
    }
}


// ---------------------------------------------------------------- WebShare + Invite

@Composable
fun WebShareScreen(onPickFiles: () -> Unit, onExit: () -> Unit) {
    val state by WebShare.state.collectAsState()
    val files by WebShare.files.collectAsState()
    LaunchedEffect(Unit) {
        WebShare.start()
        while (true) { delay(3_000); WebShare.refreshUrl() }
    }
    Screen("WebShare", onBack = onExit) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("١. وصّل الجهاز الآخر بالشبكة", style = MaterialTheme.typography.titleMedium)
                Text(
                    "لازم الجهاز التاني يكون على نفس الواي فاي بتاع اللابتوب. لو مفيش واي فاي، شغّل «نقطة الاتصال» من إعدادات ويندوز ووصّل الجهاز التاني بيها.",
                    fontSize = 13.sp, color = C.Muted,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { runCatching { Runtime.getRuntime().exec(arrayOf("cmd", "/c", "start", "ms-settings:network-mobilehotspot")) } }, shape = CircleShape) {
                    Icon(Icons.Rounded.Wifi, null); Spacer(Modifier.width(6.dp)); Text("فتح إعدادات نقطة الاتصال")
                }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Text("٢. امسح الرمز أو افتح الرابط في متصفح الجهاز الآخر", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                val url = state.url
                if (url == null) {
                    Text("اللابتوب مش متصل بشبكة. اتصل بواي فاي أو شغّل نقطة الاتصال من الخطوة ١.", color = C.Muted)
                } else {
                    QrCode(url, Modifier.align(Alignment.CenterHorizontally))
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        SelectionContainer { Text(url, color = C.Primary, style = MaterialTheme.typography.titleSmall) }
                        IconButton(onClick = { copyToClipboard(url) }) { Icon(Icons.Rounded.ContentCopy, "نسخ", tint = C.Muted) }
                    }
                }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Text("الملفات المعروضة للتنزيل (${files.size})", style = MaterialTheme.typography.titleMedium)
                files.take(8).forEach { Text("• ${it.name}", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                if (files.size > 8) Text("…", color = C.Muted)
                Spacer(Modifier.height(8.dp))
                Button(onClick = onPickFiles, shape = CircleShape) { Text("اختيار الملفات") }
                Spacer(Modifier.height(8.dp))
                Text("ويقدر الجهاز التاني يرفع ملفات للابتوب من الصفحة، وبتتحفظ في ${Settings.folder.value.absolutePath}.", fontSize = 12.sp, color = C.Muted)
                if (state.uploads > 0) Text("ملفات مستلمة من المتصفح: ${state.uploads}", color = C.Online)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun InviteScreen(onOpenWebShare: () -> Unit, onExit: () -> Unit) {
    Screen("دعوة صديق", onBack = onExit) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("تطبيق الموبايل", style = MaterialTheme.typography.titleMedium)
                Text("خلّي صاحبك يمسح الرمز بكاميرا الموبايل عشان ينزّل Sharevo.", fontSize = 13.sp, color = C.Muted)
                Spacer(Modifier.height(12.dp))
                QrCode(APK_URL, Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    TextButton(onClick = { copyToClipboard(APK_URL) }) { Icon(Icons.Rounded.ContentCopy, null); Spacer(Modifier.width(6.dp)); Text("نسخ الرابط") }
                }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Text("نسخة الكمبيوتر (ويندوز)", style = MaterialTheme.typography.titleMedium)
                Text(MSI_URL, fontSize = 12.sp, color = C.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row {
                    TextButton(onClick = { copyToClipboard(MSI_URL) }) { Text("نسخ الرابط") }
                    TextButton(onClick = { openInBrowser(MSI_URL) }) { Icon(Icons.Rounded.Download, null); Spacer(Modifier.width(6.dp)); Text("تنزيل") }
                }
            }
            GlassCard(Modifier.fillMaxWidth()) {
                Text("مفيش إنترنت عند صاحبك؟", style = MaterialTheme.typography.titleMedium)
                Text(if (ApkCache.file.exists()) "افتح WebShare، وصاحبك يفتح الصفحة من المتصفح وينزّل التطبيق منها من غير إنترنت." else "افتح WebShare، وصاحبك يفتح الصفحة من المتصفح وينزّل التطبيق منها. (نسخة التطبيق بتتحفظ على اللابتوب أول ما يتصل بالإنترنت.)", fontSize = 13.sp, color = C.Muted)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onOpenWebShare, shape = CircleShape) { Icon(Icons.Rounded.Language, null); Spacer(Modifier.width(6.dp)); Text("فتح WebShare") }
            }
        }
    }
}
