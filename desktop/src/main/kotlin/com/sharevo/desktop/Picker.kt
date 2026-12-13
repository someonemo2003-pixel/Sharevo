package com.sharevo.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

/** Files chosen to send (or to share in WebShare). */
class Selection {
    val files = mutableStateListOf<File>()
    private val keys = HashSet<String>()

    /** Total size of the selection, kept up to date on every change (cheap to read). */
    var bytes by mutableLongStateOf(0L)
        private set

    fun isSelected(f: File) = f.absolutePath in keys
    fun toggle(f: File) {
        if (keys.remove(f.absolutePath)) {
            files.removeAll { it.absolutePath == f.absolutePath }
            bytes -= f.length()
        } else {
            keys += f.absolutePath
            files += f
            bytes += f.length()
        }
    }

    /** Selects all of [list], or clears them when all are already selected. */
    fun toggleAll(list: List<File>) {
        if (list.isNotEmpty() && list.all { isSelected(it) }) list.forEach { if (isSelected(it)) toggle(it) }
        else list.forEach { if (!isSelected(it)) toggle(it) }
    }

    fun clear() { files.clear(); keys.clear(); bytes = 0L }
}

enum class PickerTab(val label: String, val icon: ImageVector) {
    Photos("الصور", Icons.Rounded.Image),
    Videos("الفيديو", Icons.Rounded.Videocam),
    Music("الموسيقى", Icons.Rounded.MusicNote),
    Docs("المستندات", Icons.Rounded.Description),
    Apk("ملفات APK", Icons.Rounded.Android),
    Files("الملفات", Icons.Rounded.Folder),
}

/**
 * Send picker, like the phone: category chips on top, sub-tabs (All / Folders), search,
 * content grid or list, and a selection bar with the action button at the bottom.
 */
@Composable
fun PickerScreen(selection: Selection, frame: Frame, onBack: () -> Unit, onDone: () -> Unit, actionLabel: String = "إرسال") {
    var tab by remember { mutableStateOf(PickerTab.Photos) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val library by MediaLibrary.items.collectAsState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { MediaLibrary.load() }
    fun matches(name: String) = query.isBlank() || name.contains(query.trim(), ignoreCase = true)

    Screen(
        "إرسال",
        onBack = onBack,
        actions = {
            IconButton(onClick = { scope.launch { MediaLibrary.load(force = true) } }) { Icon(Icons.Rounded.Refresh, "تحديث") }
            IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                Icon(if (searching) Icons.Rounded.SearchOff else Icons.Rounded.Search, "بحث")
            }
        },
    ) {
        if (searching) {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp).focusRequester(focus),
                placeholder = { Text("ابحث بالاسم…") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "مسح البحث") } },
                singleLine = true,
                shape = CircleShape,
            )
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PickerTab.entries.forEach { t -> Chip(t.icon, t.label, tab == t) { tab = t } }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().weight(1f)) {
            val kind = when (tab) {
                PickerTab.Photos -> Kind.Photos
                PickerTab.Videos -> Kind.Videos
                PickerTab.Music -> Kind.Music
                PickerTab.Docs -> Kind.Docs
                PickerTab.Apk -> Kind.Apk
                PickerTab.Files -> null
            }
            if (kind == null) {
                StorageBrowser(selection, frame, ::matches)
            } else {
                val all = library?.get(kind)
                when {
                    all == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(12.dp))
                            Text("بندوّر على ملفاتك…", color = C.Muted)
                        }
                    }
                    else -> {
                        val items = remember(all, query) { all.filter { matches(it.name) } }
                        if (items.isEmpty()) CenteredMessage(if (query.isBlank()) "لا يوجد شيء هنا" else "لا توجد نتائج")
                        else MediaSection(kind, items, selection)
                    }
                }
            }
        }
        SelectionBar(selection, actionLabel, onDone)
    }
}

@Composable
private fun Chip(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.clip(CircleShape)
            .background(if (selected) C.Primary else C.GlassStrong)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, modifier = Modifier.size(18.dp), tint = Color.White)
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 14.sp)
    }
}

@Composable
private fun SubTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        labels.forEachIndexed { i, l ->
            Column(Modifier.clickable { onSelect(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(l, color = if (i == selected) Color.White else C.Muted, fontSize = 14.sp)
                Box(Modifier.padding(top = 4.dp).size(24.dp, 3.dp).clip(CircleShape).background(if (i == selected) C.Primary else Color.Transparent))
            }
        }
    }
}

@Composable
private fun MediaSection(kind: Kind, items: List<MediaFile>, selection: Selection) {
    var sub by remember(kind) { mutableIntStateOf(0) }
    var openFolder by remember(kind) { mutableStateOf<String?>(null) }
    val folders = remember(items) { items.groupIntoFolders() }
    Column(Modifier.fillMaxSize()) {
        if (kind != Kind.Apk && kind != Kind.Docs) {
            SubTabs(listOf("الكل", if (kind == Kind.Photos) "الألبومات" else "الفولدرات"), sub) { sub = it; openFolder = null }
        }
        val open = folders.firstOrNull { it.path == openFolder }
        when {
            sub == 0 || kind == Kind.Apk || kind == Kind.Docs -> ItemsView(kind, items, selection)
            open != null -> {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { openFolder = null }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "رجوع") }
                    Text(open.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { selection.toggleAll(open.items.map { it.file }) }) { Text("تحديد الكل") }
                }
                ItemsView(kind, open.items, selection)
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(170.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(folders, key = { it.path }) { folder ->
                    val files = folder.items.map { it.file }
                    val all = files.all { selection.isSelected(it) }
                    Column(Modifier.clip(RoundedCornerShape(16.dp)).background(C.GlassFill).clickable { openFolder = folder.path }) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1.2f)) {
                            if (kind == Kind.Photos) Thumb(folder.items.first().file, Modifier.fillMaxSize())
                            else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(if (kind == Kind.Videos) Icons.Rounded.Videocam else Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(48.dp))
                            }
                            SelectMark(all, Modifier.align(Alignment.TopEnd).padding(8.dp).clickable { selection.toggleAll(files) }, size = 28.dp)
                        }
                        Column(Modifier.padding(10.dp)) {
                            Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${folder.items.size} ملف", fontSize = 12.sp, color = C.Muted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemsView(kind: Kind, items: List<MediaFile>, selection: Selection) {
    when (kind) {
        Kind.Photos, Kind.Videos -> LazyVerticalGrid(
            columns = GridCells.Adaptive(130.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(items, key = { it.file.absolutePath }) { item ->
                val selected = selection.isSelected(item.file)
                Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp)).background(C.GlassFill).clickable { selection.toggle(item.file) }) {
                    if (kind == Kind.Photos) {
                        Thumb(item.file, Modifier.fillMaxSize())
                    } else {
                        Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(36.dp))
                            Text(item.name, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        }
                    }
                    if (selected) Box(Modifier.fillMaxSize().background(C.Primary.copy(alpha = 0.25f)))
                    SelectMark(selected, Modifier.align(Alignment.TopEnd).padding(6.dp), size = 22.dp)
                }
            }
        }
        Kind.Apk -> LazyVerticalGrid(
            columns = GridCells.Adaptive(96.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(items, key = { it.file.absolutePath }) { item ->
                val selected = selection.isSelected(item.file)
                val shape = RoundedCornerShape(14.dp)
                Column(
                    Modifier.clip(shape)
                        .background(if (selected) C.Primary.copy(alpha = 0.22f) else Color.Transparent)
                        .border(1.dp, if (selected) C.Primary.copy(alpha = 0.7f) else Color.Transparent, shape)
                        .clickable { selection.toggle(item.file) }
                        .padding(vertical = 8.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    IconBubble(Icons.Rounded.Android, 48.dp, tint = Color(0xFF3DBE55), shape = RoundedCornerShape(14.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(item.name.substringBeforeLast('.'), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
        else -> LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
            items(items, key = { it.file.absolutePath }) { item ->
                FileRow(
                    icon = if (kind == Kind.Music) Icons.Rounded.MusicNote else Icons.Rounded.Description,
                    title = item.name,
                    subtitle = "${formatSize(item.size)} • ${item.folder}",
                    selected = selection.isSelected(item.file),
                    onClick = { selection.toggle(item.file) },
                )
            }
        }
    }
}

@Composable
fun Thumb(file: File, modifier: Modifier) {
    val bmp by produceState<ImageBitmap?>(Thumbnails.cached(file), file) { value = Thumbnails.load(file) }
    val b = bmp
    if (b != null) Image(b, file.name, modifier, contentScale = ContentScale.Crop)
    else Box(modifier, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Image, null, tint = C.Muted) }
}

@Composable
fun FileRow(icon: ImageVector, title: String, subtitle: String, selected: Boolean, onClick: () -> Unit, onSelect: () -> Unit = onClick, tint: Color = C.Primary) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (selected) C.Primary.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onClick).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(icon, 44.dp, shape = RoundedCornerShape(12.dp), tint = tint)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotEmpty()) Text(subtitle, fontSize = 12.sp, color = C.Muted, maxLines = 1)
        }
        Box(Modifier.clickable(onClick = onSelect).padding(6.dp)) { SelectMark(selected) }
    }
}

/** Browse drives and folders; tap a folder to open it, its check mark selects everything inside. */
@Composable
private fun StorageBrowser(selection: Selection, frame: Frame, matches: (String) -> Boolean) {
    var dir by remember { mutableStateOf<File?>(null) }
    val entries by produceState<List<File>?>(null, dir) {
        value = null
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val d = dir
            if (d == null) {
                (listOf(File(System.getProperty("user.home"))) + File.listRoots().toList())
            } else {
                (d.listFiles()?.toList().orEmpty())
                    .filterNot { it.isHidden || it.name.startsWith(".") }
                    .sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
            }
        }
    }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (dir != null) IconButton(onClick = { dir = dir?.parentFile }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "رجوع") }
            Text(dir?.absolutePath ?: "هذا الكمبيوتر", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(8.dp))
            TextButton(onClick = {
                val dialog = FileDialog(frame, "اختيار ملفات", FileDialog.LOAD).apply { isMultipleMode = true; isVisible = true }
                dialog.files?.filter { it.isFile }?.forEach { if (!selection.isSelected(it)) selection.toggle(it) }
            }) { Text("اختيار من نافذة ويندوز") }
        }
        val list = entries?.filter { matches(it.name) || dir == null }
        when {
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            list.isEmpty() -> CenteredMessage("الفولدر فاضي")
            else -> LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                items(list, key = { it.absolutePath }) { f ->
                    if (f.isDirectory) {
                        val label = if (dir == null) (if (f.absolutePath == System.getProperty("user.home")) "المجلد الشخصي" else f.absolutePath) else f.name
                        FileRow(
                            icon = if (dir == null) Icons.Rounded.Storage else Icons.Rounded.Folder,
                            title = label,
                            subtitle = "",
                            selected = false,
                            onClick = { dir = f },
                            onSelect = {
                                scope.launch {
                                    val all = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        f.walkTopDown().maxDepth(12).filter { it.isFile && !it.isHidden }.take(10_000).toList()
                                    }
                                    selection.toggleAll(all)
                                }
                            },
                            tint = Color(0xFFF5B324),
                        )
                    } else {
                        FileRow(
                            icon = Icons.Rounded.Description,
                            title = f.name,
                            subtitle = formatSize(f.length()),
                            selected = selection.isSelected(f),
                            onClick = { selection.toggle(f) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionBar(selection: Selection, label: String, onAction: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth().clip(shape)
            .background(C.BarFill).border(1.dp, C.GlassBorder, shape).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selection.files.isNotEmpty()) IconButton(onClick = selection::clear) { Icon(Icons.Rounded.Close, "مسح التحديد", tint = C.Muted) }
        else Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("${selection.files.size} محدد", style = MaterialTheme.typography.titleSmall)
            if (selection.files.isNotEmpty()) Text(formatSize(selection.bytes), fontSize = 12.sp, color = C.Muted)
        }
        Button(onClick = onAction, enabled = selection.files.isNotEmpty(), shape = CircleShape) {
            Icon(Icons.AutoMirrored.Rounded.Send, null, Modifier.padding(end = 6.dp))
            Text(label)
        }
    }
}
