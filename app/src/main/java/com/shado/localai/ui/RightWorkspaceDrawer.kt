package com.shado.localai.ui

import android.annotation.SuppressLint
import android.os.ParcelFileDescriptor
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.ViewSidebar
import com.composables.icons.lucide.PanelRightClose
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Clock
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.Folder
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Terminal
import com.composables.icons.lucide.X
import com.shado.localai.tools.AlpineSandbox
import com.shado.localai.tools.ToolDaemon
import com.shado.localai.ui.theme.appIcon
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private sealed interface WorkspaceTab {
    val key: String
    val label: String

    data object Home : WorkspaceTab {
        override val key = "home"
        override val label = "Home"
    }

    data class Files(val dirPath: String) : WorkspaceTab {
        override val key = "files"
        override val label = "Files"
    }

    data class Editor(val file: File) : WorkspaceTab {
        override val key = "editor:${file.absolutePath}"
        override val label = file.name
    }

    data class Browser(val initialUrl: String) : WorkspaceTab {
        override val key = "browser:$initialUrl"
        override val label = "Browser"
    }

    data class TaskTerminal(val taskId: String) : WorkspaceTab {
        override val key = "term:$taskId"
        override val label = "$taskId-terminal"
    }

    data class TaskView(val taskId: String) : WorkspaceTab {
        override val key = "view:$taskId"
        override val label = "$taskId-view"
    }

    data object NewTerminal : WorkspaceTab {
        override val key = "term:interactive"
        override val label = "Terminal"
    }

    data object TaskHistory : WorkspaceTab {
        override val key = "history"
        override val label = "History"
    }

    data object Artifacts : WorkspaceTab {
        override val key = "artifacts"
        override val label = "Artifacts"
    }
}

private data class WorkspaceTaskItem(
    val id: String,
    val status: String,
    val command: String,
    val runningSec: Int,
    val isActive: Boolean
)

private data class SearchHit(
    val file: File,
    val lineNumber: Int?,
    val preview: String
)

@Composable
fun RightWorkspaceDrawer(
    useAlpineSandbox: Boolean,
    conversationId: Long,
    mountAndroidDirs: Boolean,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val tabs = remember { mutableStateListOf<WorkspaceTab>() }
    var activeKey by remember { mutableStateOf("home") }
    val finishedSeenAt = remember { mutableStateMapOf<String, Long>() }
    var recentTasks by remember { mutableStateOf<List<WorkspaceTaskItem>>(emptyList()) }
    var allTasks by remember { mutableStateOf<List<WorkspaceTaskItem>>(emptyList()) }

    val rootDir = remember(useAlpineSandbox) {
        if (useAlpineSandbox) AlpineSandbox.alpineRootDir else ToolDaemon.homeDir
    }

    fun openTab(tab: WorkspaceTab) {
        if (tab is WorkspaceTab.Home) {
            activeKey = "home"
            return
        }
        if (tabs.none { it.key == tab.key }) {
            tabs.add(tab)
        }
        activeKey = tab.key
    }

    fun closeTab(key: String) {
        val idx = tabs.indexOfFirst { it.key == key }
        if (idx >= 0) {
            tabs.removeAt(idx)
            if (activeKey == key) {
                activeKey = tabs.lastOrNull()?.key ?: "home"
            }
        }
    }

    // Poll tasks in real time while drawer is open
    LaunchedEffect(Unit) {
        while (true) {
            val parsed = withContext(Dispatchers.IO) {
                val raw = runCatching { ToolDaemon.listTasks() }.getOrDefault("[]")
                val arr = runCatching { JSONArray(raw) }.getOrNull() ?: JSONArray()
                val list = mutableListOf<WorkspaceTaskItem>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val st = o.optString("status")
                    val active = st == "running" || st == "waiting_for_input"
                    list.add(
                        WorkspaceTaskItem(
                            id = o.optString("id"),
                            status = st,
                            command = o.optString("command"),
                            runningSec = o.optInt("running_sec"),
                            isActive = active
                        )
                    )
                }
                list
            }
            val now = System.currentTimeMillis()
            val maxAge = 5L * 60L * 1000L
            allTasks = parsed
            recentTasks = parsed.filter { item ->
                if (item.isActive) {
                    true
                } else {
                    val ts = finishedSeenAt.getOrPut(item.id) { now }
                    now - ts <= maxAge
                }
            }
            delay(1500)
        }
    }

    Surface(
        color = Color(0xFF0A0B0E),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top tab bar: open tabs + Home (+) + Close drawer (X)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(tabs, key = { it.key }) { tab ->
                        val selected = activeKey == tab.key
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) Color(0xFF1E222B) else Color(0xFF13151A),
                            modifier = Modifier.clickable { activeKey = tab.key }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = when (tab) {
                                        is WorkspaceTab.Editor -> appIcon(Lucide.FileText, Icons.Rounded.Description)
                                        is WorkspaceTab.Files -> appIcon(Lucide.Folder, Icons.Rounded.Folder)
                                        is WorkspaceTab.Browser -> appIcon(Lucide.Globe, Icons.Rounded.Language)
                                        is WorkspaceTab.TaskTerminal, is WorkspaceTab.NewTerminal ->
                                            appIcon(Lucide.Terminal, Icons.Rounded.Terminal)
                                        is WorkspaceTab.TaskHistory -> appIcon(Lucide.Clock, Icons.Rounded.Schedule)
                                        else -> appIcon(Lucide.FileText, Icons.Rounded.Description)
                                    },
                                    contentDescription = null,
                                    tint = if (selected) Color(0xFFA8C7FA) else Color(0xFF8E918F),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) Color(0xFFE3E3E3) else Color(0xFF9AA0A6),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 120.dp)
                                )
                                Icon(
                                    imageVector = appIcon(Lucide.X, Icons.Rounded.Close),
                                    contentDescription = "Close tab",
                                    tint = Color(0xFF8E918F),
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable { closeTab(tab.key) }
                                )
                            }
                        }
                    }
                }
                IconButton(
                    onClick = { activeKey = "home" },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = appIcon(Lucide.Plus, Icons.Rounded.Add),
                        contentDescription = "Workspace Home",
                        tint = if (activeKey == "home") Color(0xFFA8C7FA) else Color(0xFFE3E3E3),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = appIcon(Lucide.PanelRightClose, Icons.Rounded.ViewSidebar),
                        contentDescription = "Close workspace",
                        tint = Color(0xFF8E918F),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            HorizontalDivider(color = Color(0xFF1D2026), thickness = 1.dp)

            val currentTab = tabs.firstOrNull { it.key == activeKey } ?: WorkspaceTab.Home
            when (currentTab) {
                WorkspaceTab.Home -> WorkspaceHomeView(
                    rootDir = rootDir,
                    recentTasks = recentTasks,
                    onOpenFiles = { openTab(WorkspaceTab.Files(rootDir.absolutePath)) },
                    onOpenArtifacts = { openTab(WorkspaceTab.Artifacts) },
                    onOpenBrowser = { url -> openTab(WorkspaceTab.Browser(url)) },
                    onOpenTerminal = { openTab(WorkspaceTab.NewTerminal) },
                    onOpenFile = { file -> openTab(WorkspaceTab.Editor(file)) },
                    onOpenTask = { item ->
                        if (item.isActive) openTab(WorkspaceTab.TaskTerminal(item.id))
                        else openTab(WorkspaceTab.TaskView(item.id))
                    },
                    onOpenHistory = { openTab(WorkspaceTab.TaskHistory) }
                )

                is WorkspaceTab.Files -> WorkspaceFilesView(
                    initialDir = File(currentTab.dirPath),
                    rootDir = rootDir,
                    onOpenFile = { file -> openTab(WorkspaceTab.Editor(file)) }
                )

                is WorkspaceTab.Editor -> WorkspaceSoraEditorView(file = currentTab.file)

                is WorkspaceTab.Browser -> WorkspaceBrowserView(initialUrl = currentTab.initialUrl)

                is WorkspaceTab.TaskTerminal -> WorkspaceTaskTerminalView(
                    taskId = currentTab.taskId,
                    useAlpineSandbox = useAlpineSandbox,
                    conversationId = conversationId,
                    mountAndroidDirs = mountAndroidDirs
                )

                is WorkspaceTab.TaskView -> WorkspaceTaskOutputView(taskId = currentTab.taskId)

                WorkspaceTab.NewTerminal -> WorkspaceTaskTerminalView(
                    taskId = null,
                    useAlpineSandbox = useAlpineSandbox,
                    conversationId = conversationId,
                    mountAndroidDirs = mountAndroidDirs
                )

                WorkspaceTab.TaskHistory -> WorkspaceTaskHistoryView(
                    tasks = allTasks,
                    onOpenTask = { item ->
                        if (item.isActive) openTab(WorkspaceTab.TaskTerminal(item.id))
                        else openTab(WorkspaceTab.TaskView(item.id))
                    }
                )

                WorkspaceTab.Artifacts -> {
                    val artifactDir = AlpineSandbox.artifactDir(LocalContext.current, conversationId)
                    WorkspaceFilesView(
                        initialDir = artifactDir,
                        rootDir = artifactDir,
                        onOpenFile = { file -> openTab(WorkspaceTab.Editor(file)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkspaceHomeView(
    rootDir: File,
    recentTasks: List<WorkspaceTaskItem>,
    onOpenFiles: () -> Unit,
    onOpenArtifacts: () -> Unit,
    onOpenBrowser: (String) -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenFile: (File) -> Unit,
    onOpenTask: (WorkspaceTaskItem) -> Unit,
    onOpenHistory: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<SearchHit>>(emptyList()) }

    LaunchedEffect(query, rootDir) {
        val q = query.trim()
        if (q.isEmpty() || q.startsWith("http://") || q.startsWith("https://")) {
            hits = emptyList()
            return@LaunchedEffect
        }
        delay(180)
        hits = withContext(Dispatchers.IO) {
            val results = mutableListOf<SearchHit>()
            // 1. Filename matches
            runCatching {
                rootDir.walkTopDown()
                    .maxDepth(4)
                    .filter { it.isFile && it.name.contains(q, ignoreCase = true) }
                    .take(15)
                    .forEach { f ->
                        results.add(SearchHit(f, null, f.relativeToOrSelf(rootDir).path))
                    }
            }
            // 2. Code/content matches via grep
            runCatching {
                val proc = ProcessBuilder(
                    "grep", "-rnI", "-m", "2", "--max-count=20", q, rootDir.absolutePath
                ).redirectErrorStream(true).start()
                val out = proc.inputStream.bufferedReader().readText()
                proc.waitFor()
                out.lineSequence().take(20).forEach { line ->
                    val parts = line.split(":", limit = 3)
                    if (parts.size == 3) {
                        val f = File(parts[0])
                        val ln = parts[1].toIntOrNull()
                        if (f.isFile) {
                            results.add(SearchHit(f, ln, parts[2].trim().take(80)))
                        }
                    }
                }
            }
            results.distinctBy { "${it.file.absolutePath}:${it.lineNumber}" }.take(25)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        item {
            Surface(
                shape = CircleShape,
                color = Color(0xFF1A1B1E),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = appIcon(Lucide.Search, Icons.Rounded.Search),
                        contentDescription = "Search",
                        tint = Color(0xFF8E918F),
                        modifier = Modifier.size(18.dp)
                    )
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        cursorBrush = SolidColor(Color(0xFFA8C7FA)),
                        textStyle = TextStyle(color = Color(0xFFE3E3E3), fontSize = 14.sp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = {
                            val q = query.trim()
                            if (q.startsWith("http://") || q.startsWith("https://")) {
                                onOpenBrowser(q)
                            }
                        }),
                        decorationBox = { inner ->
                            if (query.isEmpty()) {
                                Text(
                                    "Search files or URL",
                                    color = Color(0xFF8E918F),
                                    fontSize = 14.sp
                                )
                            }
                            inner()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (query.trim().startsWith("http://") || query.trim().startsWith("https://")) {
            val url = query.trim()
            item {
                WorkspaceMenuRow(
                    icon = appIcon(Lucide.Globe, Icons.Rounded.Language),
                    label = "Open $url",
                    onClick = { onOpenBrowser(url) }
                )
            }
        } else if (hits.isNotEmpty()) {
            items(hits) { hit ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenFile(hit.file) }
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(
                            text = hit.file.name + (hit.lineNumber?.let { ":$it" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFA8C7FA),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = hit.preview,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF8E918F),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                WorkspaceMenuRow(
                    icon = appIcon(Lucide.Folder, Icons.Rounded.Folder),
                    label = "Files",
                    onClick = onOpenFiles
                )
            }
            item {
                WorkspaceMenuRow(
                    icon = appIcon(Lucide.FileText, Icons.Rounded.Description),
                    label = "Artifacts",
                    onClick = onOpenArtifacts
                )
            }
            item {
                WorkspaceMenuRow(
                    icon = appIcon(Lucide.Globe, Icons.Rounded.Language),
                    label = "Browser",
                    onClick = { onOpenBrowser("https://www.google.com") }
                )
            }
            item {
                WorkspaceMenuRow(
                    icon = appIcon(Lucide.Terminal, Icons.Rounded.Terminal),
                    label = "Terminal",
                    onClick = onOpenTerminal
                )
            }
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tasks",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color(0xFF9AA0A6)
                    )
                    IconButton(onClick = onOpenHistory, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = appIcon(Lucide.Clock, Icons.Rounded.Schedule),
                            contentDescription = "Task history",
                            tint = Color(0xFF8E918F),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            if (recentTasks.isEmpty()) {
                item {
                    Text(
                        text = "No active or recent tasks",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF6E7175),
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            } else {
                items(recentTasks, key = { it.id }) { task ->
                    WorkspaceTaskRow(task = task, onClick = { onOpenTask(task) })
                }
            }
        }
    }
}

@Composable
private fun WorkspaceMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = label, tint = Color(0xFFE3E3E3), modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE3E3E3))
        }
    }
}

@Composable
private fun WorkspaceTaskRow(task: WorkspaceTaskItem, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (task.isActive) Color(0xFF81C995) else Color(0xFF6E7175))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.command.ifBlank { task.id },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE3E3E3),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${task.id} • ${task.status} • ${task.runningSec}s",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF8E918F)
                )
            }
        }
    }
}

@Composable
private fun WorkspaceFilesView(
    initialDir: File,
    rootDir: File,
    onOpenFile: (File) -> Unit
) {
    var currentDir by remember(initialDir.absolutePath) { mutableStateOf(initialDir) }
    var entries by remember { mutableStateOf<List<File>>(emptyList()) }

    LaunchedEffect(currentDir.absolutePath) {
        while (true) {
            entries = withContext(Dispatchers.IO) {
                currentDir.listFiles()
                    ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
                    ?: emptyList()
            }
            delay(2000)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (currentDir.absolutePath != rootDir.absolutePath && currentDir.parentFile != null) {
                IconButton(
                    onClick = { currentDir = currentDir.parentFile!! },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = appIcon(Lucide.ArrowLeft, Icons.AutoMirrored.Rounded.ArrowBack),
                        contentDescription = "Up",
                        tint = Color(0xFFE3E3E3),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = currentDir.absolutePath,
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF8E918F),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        HorizontalDivider(color = Color(0xFF1D2026), thickness = 1.dp)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(entries, key = { it.absolutePath }) { f ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (f.isDirectory) currentDir = f else onOpenFile(f)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (f.isDirectory) {
                                appIcon(Lucide.Folder, Icons.Rounded.Folder)
                            } else {
                                appIcon(Lucide.FileText, Icons.Rounded.Description)
                            },
                            contentDescription = null,
                            tint = if (f.isDirectory) Color(0xFFA8C7FA) else Color(0xFF9AA0A6),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = f.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFE3E3E3),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceSoraEditorView(file: File) {
    var content by remember(file.absolutePath) { mutableStateOf("") }
    var loaded by remember(file.absolutePath) { mutableStateOf(false) }

    LaunchedEffect(file.absolutePath) {
        content = withContext(Dispatchers.IO) {
            runCatching { file.readText() }.getOrDefault("")
        }
        loaded = true
    }

    if (!loaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Loading ${file.name}...", color = Color(0xFF8E918F))
        }
        return
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            CodeEditor(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                isLineNumberEnabled = false
                setDividerWidth(0f)
                setLineNumberMarginLeft(0f)
                setDividerMargin(0f, 0f)
                isWordwrap = true
                setTextSize(14f)
                colorScheme = EditorColorScheme().apply {
                    setColor(EditorColorScheme.WHOLE_BACKGROUND, android.graphics.Color.parseColor("#0A0B0E"))
                    setColor(EditorColorScheme.TEXT_NORMAL, android.graphics.Color.parseColor("#E3E3E3"))
                    setColor(EditorColorScheme.CURRENT_LINE, android.graphics.Color.parseColor("#111318"))
                    setColor(EditorColorScheme.SELECTION_INSERT, android.graphics.Color.parseColor("#A8C7FA"))
                    setColor(EditorColorScheme.SELECTION_HANDLE, android.graphics.Color.parseColor("#A8C7FA"))
                }
                setText(content)
            }
        }
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WorkspaceBrowserView(initialUrl: String) {
    var urlInput by remember(initialUrl) { mutableStateOf(initialUrl) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(onClick = { webView?.goBack() }, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = appIcon(Lucide.ArrowLeft, Icons.AutoMirrored.Rounded.ArrowBack),
                    contentDescription = "Back",
                    tint = Color(0xFFE3E3E3),
                    modifier = Modifier.size(16.dp)
                )
            }
            Surface(
                shape = CircleShape,
                color = Color(0xFF1A1B1E),
                modifier = Modifier.weight(1f)
            ) {
                BasicTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    singleLine = true,
                    cursorBrush = SolidColor(Color(0xFFA8C7FA)),
                    textStyle = TextStyle(color = Color(0xFFE3E3E3), fontSize = 13.sp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { webView?.loadUrl(urlInput.trim()) }),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            IconButton(onClick = { webView?.reload() }, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = appIcon(Lucide.RotateCcw, Icons.Rounded.Refresh),
                    contentDescription = "Reload",
                    tint = Color(0xFFE3E3E3),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        HorizontalDivider(color = Color(0xFF1D2026), thickness = 1.dp)
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            factory = { ctx ->
                WebView(ctx).apply {
                    webView = this
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (url != null) urlInput = url
                        }
                    }
                    webChromeClient = WebChromeClient()
                    loadUrl(initialUrl)
                }
            }
        )
    }
}

@Composable
private fun WorkspaceTaskTerminalView(
    taskId: String?,
    useAlpineSandbox: Boolean,
    conversationId: Long,
    mountAndroidDirs: Boolean
) {
    if (taskId != null) {
        var output by remember(taskId) { mutableStateOf("") }
        var status by remember(taskId) { mutableStateOf("running") }
        var inputCmd by remember(taskId) { mutableStateOf("") }
        val scrollState = rememberScrollState()

        LaunchedEffect(taskId) {
            while (true) {
                val (st, out) = withContext(Dispatchers.IO) {
                    val raw = runCatching { ToolDaemon.inspect(taskId) }.getOrDefault("{}")
                    val obj = runCatching { JSONObject(raw) }.getOrNull()
                    (obj?.optString("status", "unknown") ?: "unknown") to
                        (obj?.optString("output", raw) ?: raw)
                }
                status = st
                if (out != output) {
                    output = out
                }
                delay(500)
            }
        }

        LaunchedEffect(output.length) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = output.ifBlank { "(waiting for output...)" },
                style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = Color(0xFFE3E3E3)),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(12.dp)
            )
            if (status == "running" || status == "waiting_for_input" || status == "running_in_background") {
                HorizontalDivider(color = Color(0xFF1D2026), thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "Ctrl+C" to "\u0003",
                        "Ctrl+D" to "\u0004",
                        "Tab" to "\t"
                    ).forEach { (label, seq) ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF1A1B1E),
                            modifier = Modifier.clickable {
                                kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                                    runCatching { ToolDaemon.sendInput(taskId, seq) }
                                }
                            }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA8C7FA),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "$",
                        style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp, color = Color(0xFFA8C7FA))
                    )
                    BasicTextField(
                        value = inputCmd,
                        onValueChange = { inputCmd = it },
                        singleLine = true,
                        cursorBrush = SolidColor(Color(0xFFA8C7FA)),
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, color = Color(0xFFE3E3E3), fontSize = 14.sp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            val cmd = inputCmd
                            if (cmd.isNotEmpty()) {
                                inputCmd = ""
                                kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                                    runCatching { ToolDaemon.sendInput(taskId, "$cmd\n") }
                                }
                            }
                        }),
                        decorationBox = { inner ->
                            if (inputCmd.isEmpty()) {
                                Text("Send input to $taskId...", color = Color(0xFF6E7175), fontSize = 13.sp)
                            }
                            inner()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        return
    }

    val context = LocalContext.current
    var terminalView by remember { mutableStateOf<TerminalView?>(null) }

    val session = remember(taskId, useAlpineSandbox) {
        if (taskId != null) {
            val fd = ToolDaemon.attachTaskPtyFd(taskId)
            if (fd >= 0) {
                // Interactive shell attached to task's working directory/PTY
                ParcelFileDescriptor.adoptFd(fd).close()
            }
        }
        val (exec, args, cwd) = if (useAlpineSandbox && AlpineSandbox.isInstalled(context)) {
            Triple("/system/bin/sh", arrayOf("-i"), AlpineSandbox.alpineRootDir.absolutePath)
        } else {
            Triple("/system/bin/sh", arrayOf("-i"), ToolDaemon.homeDir.absolutePath)
        }
        val env = arrayOf(
            "TERM=xterm-256color",
            "HOME=${ToolDaemon.homeDir.absolutePath}",
            "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:/system/bin"
        )
        val client = object : TerminalSessionClient {
            override fun onTextChanged(changedSession: TerminalSession) {
                terminalView?.onScreenUpdated()
            }
            override fun onTitleChanged(changedSession: TerminalSession) {}
            override fun onSessionFinished(finishedSession: TerminalSession) {}
            override fun onCopyTextToClipboard(session: TerminalSession, text: String) {}
            override fun onPasteTextFromClipboard(session: TerminalSession?) {}
            override fun onBell(session: TerminalSession) {}
            override fun onColorsChanged(session: TerminalSession) {}
            override fun onTerminalCursorStateChange(state: Boolean) {}
            override fun getTerminalCursorStyle(): Int = 0
            override fun logError(tag: String, message: String) {}
            override fun logWarn(tag: String, message: String) {}
            override fun logInfo(tag: String, message: String) {}
            override fun logDebug(tag: String, message: String) {}
            override fun logVerbose(tag: String, message: String) {}
            override fun logStackTraceWithMessage(tag: String, message: String, e: Exception) {}
            override fun logStackTrace(tag: String, e: Exception) {}
        }
        TerminalSession(exec, cwd, args, env, 2000, client)
    }

    DisposableEffect(session) {
        onDispose { session.finishIfRunning() }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            TerminalView(ctx, null).apply {
                terminalView = this
                setTextSize(28)
                attachSession(session)
                setTerminalViewClient(object : TerminalViewClient {
                    override fun onScale(scale: Float): Float = 1f
                    override fun onSingleTapUp(e: android.view.MotionEvent) {
                        requestFocus()
                    }
                    override fun shouldBackButtonBeMappedToEscape(): Boolean = false
                    override fun shouldEnforceCharBasedInput(): Boolean = true
                    override fun shouldUseCtrlSpaceWorkaround(): Boolean = false
                    override fun isTerminalViewSelected(): Boolean = true
                    override fun copyModeChanged(copyMode: Boolean) {}
                    override fun onKeyDown(keyCode: Int, e: android.view.KeyEvent, session: TerminalSession): Boolean = false
                    override fun onKeyUp(keyCode: Int, e: android.view.KeyEvent): Boolean = false
                    override fun onLongPress(event: android.view.MotionEvent): Boolean = false
                    override fun readControlKey(): Boolean = false
                    override fun readAltKey(): Boolean = false
                    override fun readShiftKey(): Boolean = false
                    override fun readFnKey(): Boolean = false
                    override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession): Boolean = false
                    override fun onEmulatorSet() {}
                    override fun logError(tag: String, message: String) {}
                    override fun logWarn(tag: String, message: String) {}
                    override fun logInfo(tag: String, message: String) {}
                    override fun logDebug(tag: String, message: String) {}
                    override fun logVerbose(tag: String, message: String) {}
                    override fun logStackTraceWithMessage(tag: String, message: String, e: Exception) {}
                    override fun logStackTrace(tag: String, e: Exception) {}
                })
            }
        }
    )
}

@Composable
private fun WorkspaceTaskOutputView(taskId: String) {
    var output by remember(taskId) { mutableStateOf("Loading...") }
    LaunchedEffect(taskId) {
        output = withContext(Dispatchers.IO) {
            val raw = runCatching { ToolDaemon.inspect(taskId) }.getOrDefault("{}")
            runCatching { JSONObject(raw).optString("output", raw) }.getOrDefault(raw)
        }
    }
    Text(
        text = output.ifBlank { "(no output)" },
        style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = Color(0xFFE3E3E3)),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
    )
}

@Composable
private fun WorkspaceTaskHistoryView(
    tasks: List<WorkspaceTaskItem>,
    onOpenTask: (WorkspaceTaskItem) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (tasks.isEmpty()) {
            item {
                Text("No task history", color = Color(0xFF8E918F), style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            items(tasks, key = { it.id }) { task ->
                WorkspaceTaskRow(task = task, onClick = { onOpenTask(task) })
            }
        }
    }
}
