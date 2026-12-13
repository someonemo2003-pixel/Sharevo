package com.sharevo.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.Dimension
import javax.swing.JFileChooser

/** Full-screen flows shown on top of the tabs, like the phone app. */
enum class Overlay { None, Send, Receive, WebShare, WebSharePick, Invite, History, ReceivedFiles }

class AppState {
    var tab by mutableIntStateOf(0)
    var overlay by mutableStateOf(Overlay.None)
    var showAbout by mutableStateOf(false)
}

fun main() = application {
    val receiver = remember { Receiver { Settings.folder.value } }
    val discovery = remember { Discovery() }
    val sender = remember { Sender() }
    val selection = remember { Selection() }
    val app = remember { AppState() }
    DisposableEffect(Unit) {
        receiver.start()
        discovery.start()
        Updater.checkOnce()
        ApkCache.refresh()
        onDispose {
            receiver.stop()
            discovery.stop()
            WebShare.stop()
        }
    }
    Window(
        onCloseRequest = ::exitApplication,
        title = "Sharevo",
        icon = appIconPainter,
        state = rememberWindowState(size = DpSize(1040.dp, 760.dp)),
    ) {
        LaunchedEffect(Unit) { window.minimumSize = Dimension(720, 600) }
        SharevoTheme {
            SharevoApp(app, receiver, discovery, sender, selection, window)
        }
    }
}

@Composable
private fun SharevoApp(
    app: AppState,
    receiver: Receiver,
    discovery: Discovery,
    sender: Sender,
    selection: Selection,
    frame: java.awt.Frame,
) {
    // The PC always listens; when a phone starts sending, jump to the receive screen.
    val incoming by receiver.status.collectAsState()
    LaunchedEffect(incoming is Status.Running) {
        if (incoming is Status.Running && app.overlay != Overlay.Receive) app.overlay = Overlay.Receive
    }

    when (app.overlay) {
        Overlay.Send -> SendFlow(selection, discovery, sender, frame, onExit = { app.overlay = Overlay.None })
        Overlay.Receive -> ReceiveScreen(receiver, onExit = { receiver.clearStatus(); app.overlay = Overlay.None })
        Overlay.WebShare -> WebShareScreen(onPickFiles = { app.overlay = Overlay.WebSharePick }, onExit = { WebShare.stop(); app.overlay = Overlay.None })
        Overlay.WebSharePick -> PickerScreen(
            selection = selection,
            frame = frame,
            onBack = { app.overlay = Overlay.WebShare },
            onDone = {
                WebShare.files.value = selection.files.toList()
                app.overlay = Overlay.WebShare
            },
            actionLabel = "تم",
        )
        Overlay.Invite -> InviteScreen(onOpenWebShare = { app.overlay = Overlay.WebShare }, onExit = { app.overlay = Overlay.None })
        Overlay.History -> HistoryScreen(onOpenReceived = { app.overlay = Overlay.ReceivedFiles }, onBack = { app.overlay = Overlay.None })
        Overlay.ReceivedFiles -> ReceivedFilesScreen(onBack = { app.overlay = Overlay.None })
        Overlay.None -> AppBackground {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    if (app.tab == 0) {
                        HomeScreen(
                            onSend = { app.overlay = Overlay.Send },
                            onReceive = { app.overlay = Overlay.Receive },
                            onInvite = { app.overlay = Overlay.Invite },
                            onWebShare = { app.overlay = Overlay.WebShare },
                            onHistory = { app.overlay = Overlay.History },
                            onAbout = { app.showAbout = true },
                        )
                    } else {
                        SettingsScreen(receiver, onAbout = { app.showAbout = true })
                    }
                }
                BottomBar(app.tab) { app.tab = it }
            }
        }
    }
    if (app.showAbout) AboutDialog { app.showAbout = false }
}

@Composable
private fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .width(420.dp)
                .clip(shape)
                .background(C.BarFill)
                .border(1.dp, C.GlassBorder, shape)
                .padding(8.dp),
        ) {
            listOf(Icons.Rounded.Home to "الرئيسية", Icons.Rounded.Settings to "الإعدادات").forEachIndexed { i, (icon, label) ->
                val on = i == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).clickable { onSelect(i) }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(44.dp, 32.dp).clip(CircleShape).background(if (on) C.Primary.copy(alpha = 0.18f) else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) { Icon(icon, label, tint = if (on) C.Primary else C.Muted) }
                    Text(label, fontSize = 12.sp, color = if (on) C.Primary else C.Muted)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Home

@Composable
private fun HomeScreen(
    onSend: () -> Unit,
    onReceive: () -> Unit,
    onInvite: () -> Unit,
    onWebShare: () -> Unit,
    onHistory: () -> Unit,
    onAbout: () -> Unit,
) {
    val history by History.entries.collectAsState()
    Page {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Logo(72.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Wordmark(MaterialTheme.typography.headlineLarge)
                    Text("انقل ملفاتك بسرعة بدون إنترنت", color = C.Muted)
                }
                var menu by remember { mutableStateOf(false) }
                Box {
                    IconButton(
                        onClick = { menu = true },
                        modifier = Modifier.clip(CircleShape).background(C.GlassStrong).border(1.dp, C.GlassBorder, CircleShape),
                    ) { Icon(Icons.Rounded.Menu, "القائمة") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        MenuItem(Icons.Rounded.PersonAdd, "دعوة صديق") { menu = false; onInvite() }
                        MenuItem(Icons.Rounded.Language, "WebShare") { menu = false; onWebShare() }
                        MenuItem(Icons.Rounded.History, "السجل") { menu = false; onHistory() }
                        MenuItem(Icons.Rounded.Info, "حول التطبيق") { menu = false; onAbout() }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
            UpdateBanner()
            if (Updater.state !is UpdateState.None && Updater.state !is UpdateState.UpToDate && Updater.state !is UpdateState.Checking) {
                Spacer(Modifier.height(16.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ActionCard("إرسال", "ابعت ملفات لموبايل أو جهاز تاني", Icons.AutoMirrored.Rounded.Send, C.Primary, Modifier.weight(1f), onSend)
                ActionCard("استلام", "استقبل ملفات على اللابتوب", Icons.Rounded.Download, C.Violet, Modifier.weight(1f), onReceive)
            }
            Spacer(Modifier.height(28.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.History, null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text("آخر التحويلات", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onHistory) { Text("عرض الكل") }
            }
            if (history.isEmpty()) {
                Text("لسه مفيش تحويلات. اضغط إرسال أو استلام للبدء.", color = C.Muted, modifier = Modifier.padding(vertical = 12.dp))
            } else {
                history.take(3).forEach { HistoryRow(it) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MenuItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, onClick = onClick, leadingIcon = { Icon(icon, null, tint = Color.White) })
}

@Composable
private fun ActionCard(title: String, subtitle: String, icon: ImageVector, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier
            .height(230.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.35f), accent.copy(alpha = 0.08f))))
            .border(1.dp, accent.copy(alpha = 0.5f), shape)
            .clickable(onClick = onClick)
            .padding(22.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        IconBubble(icon, 64.dp, brush = Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.6f))), tint = Color.White)
        Column {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Text(subtitle, color = C.Muted)
        }
    }
}

@Composable
fun HistoryRow(e: History.Entry) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(18.dp)).background(C.GlassFill)
            .border(1.dp, C.GlassBorder, RoundedCornerShape(18.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(Icons.Rounded.InsertDriveFile, 44.dp, shape = RoundedCornerShape(12.dp), tint = if (e.sent) C.Primary else C.Violet)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            val extra = if (e.files.size > 1) " +${e.files.size - 1}" else ""
            Text(e.files.firstOrNull().orEmpty() + extra, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${if (e.sent) "إلى" else "من"} ${e.peer} • ${formatSize(e.bytes)} • ${relativeTime(e.time)}",
                fontSize = 12.sp, color = C.Muted, maxLines = 1,
            )
        }
        Icon(Icons.Rounded.CheckCircle, null, tint = C.Online)
    }
}

// ---------------------------------------------------------------- Update banner + About

@Composable
fun UpdateBanner() {
    val state = Updater.state
    if (state is UpdateState.None || state is UpdateState.UpToDate || state is UpdateState.Checking) return
    if (state is UpdateState.Failed && state.info == null) return
    GlassCard(Modifier.fillMaxWidth(), contentPadding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(Icons.Rounded.SystemUpdate, 44.dp, shape = RoundedCornerShape(12.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when (state) {
                        is UpdateState.Available -> "نسخة جديدة متاحة: ${state.info.versionName}"
                        is UpdateState.Downloading -> "جارٍ تنزيل التحديث…"
                        is UpdateState.Ready -> "التحديث جاهز للتثبيت"
                        is UpdateState.Failed -> "تعذّر تنزيل التحديث"
                        else -> ""
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                Text("الإصدار الحالي $appVersion", fontSize = 12.sp, color = C.Muted)
            }
        }
        when (state) {
            is UpdateState.Downloading -> {
                Spacer(Modifier.height(10.dp))
                val p = state.progress
                if (p != null) LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            is UpdateState.Ready -> {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(onClick = Updater::install, shape = CircleShape) { Text("تثبيت") }
                }
            }
            is UpdateState.Available, is UpdateState.Failed -> {
                if (state is UpdateState.Failed) Text(state.reason, fontSize = 12.sp, color = C.Muted)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    TextButton(onClick = Updater::dismiss) { Text("لاحقاً") }
                    Button(onClick = Updater::start, shape = CircleShape) { Text(if (state is UpdateState.Failed) "إعادة المحاولة" else "تحديث الآن") }
                }
            }
            else -> Unit
        }
    }
}

@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Logo(72.dp)
                Spacer(Modifier.height(12.dp))
                Wordmark(MaterialTheme.typography.headlineSmall)
                Text("الإصدار $appVersion", color = C.Muted)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Sharevo لنقل الملفات بسرعة بين الهواتف والكمبيوتر بدون إنترنت، عبر نفس الشبكة.",
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Text("لو قابلتك أي مشكلة كلّمنا على واتساب", color = C.Muted, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                var copied by remember { mutableStateOf(false) }
                Row(
                    Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF25D366))
                        .clickable {
                            // WhatsApp has no link that opens a chat by username: copy it and open WhatsApp.
                            copyToClipboard(WHATSAPP_USER)
                            copied = true
                            runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI("whatsapp://send")) }
                                .onFailure { openInBrowser("https://web.whatsapp.com/") }
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Chat, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(WHATSAPP_USER, color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                if (copied) Text("تم النسخ، ابحث عنه في محادثة جديدة على واتساب", fontSize = 12.sp, color = C.Muted)
                Spacer(Modifier.height(16.dp))
                Text("Powered by Fatma Ashraf", color = C.Muted, fontSize = 13.sp)
            }
        },
    )
}

// ---------------------------------------------------------------- Settings (+ profile)

@Composable
private fun SettingsScreen(receiver: Receiver, onAbout: () -> Unit) {
    val name by Settings.name.collectAsState()
    val folder by Settings.folder.collectAsState()
    var editing by remember { mutableStateOf(false) }

    Page(maxWidth = 760.dp) {
        TopBar("الإعدادات", onBack = null)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Rounded.Person, 60.dp, brush = C.Logo, tint = Color.White)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleLarge)
                        Text("ده الاسم اللي بيظهر للموبايلات", fontSize = 12.sp, color = C.Muted)
                    }
                    IconButton(onClick = { editing = true }) { Icon(Icons.Rounded.Edit, "تغيير الاسم", tint = C.Muted) }
                }
            }
            Spacer(Modifier.height(16.dp))
            UpdateBanner()
            Spacer(Modifier.height(16.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SettingRow(Icons.Rounded.FolderOpen, "مكان حفظ الملفات المستلمة", folder.absolutePath) {
                    chooseFolder(folder)?.let(Settings::setFolder)
                }
                if (folder != Settings.defaultFolder) {
                    TextButton(onClick = { Settings.setFolder(null) }, modifier = Modifier.padding(start = 48.dp)) {
                        Text("رجوع للمكان الافتراضي")
                    }
                }
                HorizontalDivider(color = C.GlassBorder, modifier = Modifier.padding(vertical = 4.dp))
                SettingRow(
                    Icons.Rounded.SystemUpdate,
                    "البحث عن تحديث",
                    when (val s = Updater.state) {
                        UpdateState.Checking -> "جارٍ البحث عن تحديث…"
                        UpdateState.UpToDate -> "أنت تستخدم أحدث نسخة"
                        is UpdateState.Failed -> if (s.info == null) "تعذّر الاتصال: ${s.reason}" else "الإصدار $appVersion"
                        else -> "الإصدار $appVersion"
                    },
                ) { Updater.checkNow() }
                HorizontalDivider(color = C.GlassBorder, modifier = Modifier.padding(vertical = 4.dp))
                SettingRow(Icons.Rounded.Info, "حول التطبيق", "Sharevo", onAbout)
            }
            Spacer(Modifier.height(20.dp))
            Text("Powered by Fatma Ashraf", color = C.Muted, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(24.dp))
        }
    }

    if (editing) {
        var text by remember { mutableStateOf(name) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("اسم الجهاز") },
            text = { OutlinedTextField(text, { text = it.take(60) }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    Settings.setName(text)
                    receiver.reannounce()
                    editing = false
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("إلغاء") } },
        )
    }
}

fun chooseFolder(current: java.io.File): java.io.File? {
    val chooser = JFileChooser(current.takeIf { it.exists() } ?: java.io.File(System.getProperty("user.home"))).apply {
        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        dialogTitle = "مكان حفظ الملفات المستلمة"
    }
    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
}

private const val WHATSAPP_USER = "@Someone.mo911"
