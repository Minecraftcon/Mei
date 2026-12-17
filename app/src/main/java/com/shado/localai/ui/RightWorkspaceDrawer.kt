package com.shado.localai.ui

import android.annotation.SuppressLint
import android.os.ParcelFileDescriptor
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Settings
import com.composables.icons.lucide.LayoutGrid
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.SquarePlus
import com.composables.icons.lucide.X
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.key
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import com.composables.icons.lucide.Accessibility
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Bookmark
import com.composables.icons.lucide.Camera
import com.composables.icons.lucide.Clipboard
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.EllipsisVertical
import com.composables.icons.lucide.LayoutGrid
import com.composables.icons.lucide.MapPin
import com.composables.icons.lucide.Mic
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.SquarePlus
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.X
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.ViewSidebar
import com.composables.icons.lucide.ArrowUp
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Monitor
import com.composables.icons.lucide.PanelRightClose
import com.composables.icons.lucide.Square
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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

    data object AgentHistory : WorkspaceTab {
        override val key = "agent_history"
        override val label = "Agent History"
    }

    data class AgentView(val agentId: String) : WorkspaceTab {
        override val key = "agent:$agentId"
        override val label = agentId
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
    openBrowserTrigger: Int = 0,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val drawerCtx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        com.shado.localai.tools.browser.BrowserAgentManager.init(drawerCtx)
    }

    val tabs = remember { mutableStateListOf<WorkspaceTab>() }
    var activeKey by remember { mutableStateOf("home") }
    val finishedSeenAt = remember { mutableStateMapOf<String, Long>() }
    var recentTasks by remember { mutableStateOf<List<WorkspaceTaskItem>>(emptyList()) }
    var allTasks by remember { mutableStateOf<List<WorkspaceTaskItem>>(emptyList()) }

    val rootDir = remember(useAlpineSandbox) {
        if (useAlpineSandbox) {
            val alpineHome = File(AlpineSandbox.alpineRootDir, "root")
            if (alpineHome.exists()) alpineHome else AlpineSandbox.alpineRootDir
        } else {
            ToolDaemon.homeDir
        }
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

    LaunchedEffect(openBrowserTrigger) {
        if (openBrowserTrigger > 0) {
            openTab(WorkspaceTab.Browser("https://www.google.com"))
        }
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
        var ctrlActive by remember { mutableStateOf(false) }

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
                                        is WorkspaceTab.AgentHistory, is WorkspaceTab.AgentView ->
                                            appIcon(Lucide.Globe, Icons.Rounded.Language)
                                        else -> appIcon(Lucide.FileText, Icons.Rounded.Description)
                                    },
                                    contentDescription = null,
                                    tint = if (selected) Color(0xFFF5F5F7) else Color(0xFFA8ACB3),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) Color(0xFFF5F5F7) else Color(0xFF9AA0A6),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 120.dp)
                                )
                                Icon(
                                    imageVector = appIcon(Lucide.X, Icons.Rounded.Close),
                                    contentDescription = "Close tab",
                                    tint = Color(0xFFA8ACB3),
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
                        tint = if (activeKey == "home") Color(0xFFF5F5F7) else Color(0xFFF5F5F7),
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
                        tint = Color(0xFFA8ACB3),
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
                    onOpenHistory = { openTab(WorkspaceTab.TaskHistory) },
                    onOpenAgent = { agent ->
                        com.shado.localai.tools.WebViewController.switchTab(agent.tabId)
                        openTab(WorkspaceTab.Browser("https://www.google.com"))
                    },
                    onOpenAgentHistory = { openTab(WorkspaceTab.AgentHistory) }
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

                WorkspaceTab.AgentHistory -> WorkspaceAgentHistoryView(
                    onSelectAgent = { agent -> openTab(WorkspaceTab.AgentView(agent.agentId)) }
                )

                is WorkspaceTab.AgentView -> WorkspaceAgentDetailView(agentId = currentTab.agentId)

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
    onOpenHistory: () -> Unit,
    onOpenAgent: (com.shado.localai.tools.browser.BrowserAgentSession) -> Unit,
    onOpenAgentHistory: () -> Unit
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
                        tint = Color(0xFFA8ACB3),
                        modifier = Modifier.size(18.dp)
                    )
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        cursorBrush = SolidColor(Color(0xFFF5F5F7)),
                        textStyle = TextStyle(color = Color(0xFFF5F5F7), fontSize = 14.sp),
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
                                    color = Color(0xFFA8ACB3),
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
                            color = Color(0xFFF5F5F7),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = hit.preview,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA8ACB3),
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
                            tint = Color(0xFFA8ACB3),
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

            item {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Agents",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color(0xFF9AA0A6)
                    )
                    IconButton(onClick = onOpenAgentHistory, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = appIcon(Lucide.Clock, Icons.Rounded.Schedule),
                            contentDescription = "Agent history",
                            tint = Color(0xFFA8ACB3),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            val recentAgents = com.shado.localai.tools.browser.BrowserAgentManager.recentSessions()
            if (recentAgents.isEmpty()) {
                item {
                    Text(
                        text = "No active or recent agents",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF6E7175),
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            } else {
                items(recentAgents, key = { it.agentId }) { agent ->
                    WorkspaceAgentRow(agent = agent, onClick = { onOpenAgent(agent) })
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WorkspaceAgentRow(
    agent: com.shado.localai.tools.browser.BrowserAgentSession,
    onClick: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    Box {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { showMenu = true }
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            Icon(
                imageVector = appIcon(Lucide.Globe, Icons.Rounded.Language),
                contentDescription = null,
                tint = Color(0xFF9AA0A6),
                modifier = Modifier.size(16.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${agent.displayName} (${agent.tabId})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFF5F5F7),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${agent.state.name} • ${agent.currentGoal}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFA8ACB3),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text("Kill agent", color = Color(0xFFFF6B6B)) },
                onClick = {
                    showMenu = false
                    com.shado.localai.tools.browser.BrowserAgentManager.kill(agent.agentId)
                }
            )
        }
    }
}

@Composable
private fun WorkspaceAgentHistoryView(
    onSelectAgent: (com.shado.localai.tools.browser.BrowserAgentSession) -> Unit
) {
    val allAgents = com.shado.localai.tools.browser.BrowserAgentManager.allSessions()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (allAgents.isEmpty()) {
            item {
                Text(
                    text = "No agent history yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFA8ACB3)
                )
            }
        } else {
            items(allAgents, key = { it.agentId }) { agent ->
                WorkspaceAgentRow(agent = agent, onClick = { onSelectAgent(agent) })
            }
        }
    }
}

@Composable
private fun WorkspaceAgentDetailView(agentId: String) {
    val session = com.shado.localai.tools.browser.BrowserAgentManager.sessions
        .firstOrNull { it.agentId == agentId }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (session == null) {
            Text("Agent not found: $agentId", color = Color(0xFFA8ACB3))
        } else {
            Text(
                text = "${session.agentId} • ${session.state.name}",
                style = MaterialTheme.typography.titleSmall,
                color = Color(0xFFF5F5F7)
            )
            session.messages.forEach { entry ->
                val fromSubagent = entry.sender == session.agentId
                if (!fromSubagent) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1E1F20)
                    ) {
                        Text(
                            text = entry.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFF5F5F7),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                } else {
                    if (entry.thinking.isNotBlank()) {
                        ReasoningBuffer(
                            thinking = entry.thinking,
                            toolLogs = emptyList(),
                            autoScroll = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (entry.text.isNotBlank()) {
                        MarkdownLatexText(
                            markdown = entry.text,
                            isStreaming = false,
                            useGeminiStyle = true,
                            conversationId = 0L,
                            onOpenArtifact = { _, _ -> },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (entry.toolLogs.isNotEmpty()) {
                        ReasoningBuffer(
                            thinking = "",
                            toolLogs = entry.toolLogs,
                            autoScroll = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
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
            Icon(icon, contentDescription = label, tint = Color(0xFFF5F5F7), modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFF5F5F7))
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
                    color = Color(0xFFF5F5F7),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${task.id} • ${task.status} • ${task.runningSec}s",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFA8ACB3)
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
    var pathInput by remember(currentDir.absolutePath) { mutableStateOf(currentDir.absolutePath) }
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
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (currentDir.parentFile != null) {
                IconButton(
                    onClick = { currentDir = currentDir.parentFile!! },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = appIcon(Lucide.ArrowLeft, Icons.AutoMirrored.Rounded.ArrowBack),
                        contentDescription = "Up",
                        tint = Color(0xFFF5F5F7),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF1A1B1E),
                modifier = Modifier.weight(1f)
            ) {
                BasicTextField(
                    value = pathInput,
                    onValueChange = { pathInput = it },
                    singleLine = true,
                    cursorBrush = SolidColor(Color(0xFFF5F5F7)),
                    textStyle = TextStyle(color = Color(0xFFF5F5F7), fontSize = 13.sp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        val target = File(pathInput.trim())
                        if (target.isDirectory) {
                            currentDir = target
                        } else if (target.isFile) {
                            onOpenFile(target)
                        }
                    }),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
        }
        HorizontalDivider(color = Color(0xFF1D2026), thickness = 1.dp)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (currentDir.parentFile != null) {
                item(key = "..") {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { currentDir = currentDir.parentFile!! }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = appIcon(Lucide.Folder, Icons.Rounded.Folder),
                                contentDescription = null,
                                tint = Color(0xFFF5F5F7),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "..",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFF5F5F7)
                            )
                        }
                    }
                }
            }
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
                            tint = if (f.isDirectory) Color(0xFFF5F5F7) else Color(0xFF9AA0A6),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = f.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFF5F5F7),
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
            Text("Loading ${file.name}...", color = Color(0xFFA8ACB3))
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
                    setColor(EditorColorScheme.SELECTION_INSERT, android.graphics.Color.parseColor("#E3E3E3"))
                    setColor(EditorColorScheme.SELECTION_HANDLE, android.graphics.Color.parseColor("#E3E3E3"))
                }
                setText(content)
            }
        }
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BrowserWorkingOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(240)),
        exit = fadeOut(tween(180)),
        modifier = modifier
    ) {
        val infiniteTransition = rememberInfiniteTransition(label = "browserWorkingAura")
        val phase = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "auraPhase"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val angle = phase.value
                    val rad = Math.toRadians(angle.toDouble())
                    val edgeThickness = 22.dp.toPx()
                    val cornerRadiusPx = 54.dp.toPx()

                    val topAlpha = (0.42f + 0.28f * kotlin.math.sin(rad).toFloat()).coerceIn(0.2f, 0.72f)
                    val rightAlpha = (0.42f + 0.28f * kotlin.math.cos(rad).toFloat()).coerceIn(0.2f, 0.72f)
                    val bottomAlpha = (0.42f - 0.28f * kotlin.math.sin(rad).toFloat()).coerceIn(0.2f, 0.72f)
                    val leftAlpha = (0.42f - 0.28f * kotlin.math.cos(rad).toFloat()).coerceIn(0.2f, 0.72f)

                    val blueCore = Color(0xFF5A9BFF)
                    val blueSoft = Color(0xFFA8C7FA)

                    // Top edge inward aura
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(blueCore.copy(alpha = topAlpha), blueSoft.copy(alpha = topAlpha * 0.35f), Color.Transparent),
                            startY = 0f,
                            endY = edgeThickness
                        ),
                        size = androidx.compose.ui.geometry.Size(size.width, edgeThickness)
                    )
                    // Bottom edge inward aura
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, blueSoft.copy(alpha = bottomAlpha * 0.35f), blueCore.copy(alpha = bottomAlpha)),
                            startY = size.height - edgeThickness,
                            endY = size.height
                        ),
                        topLeft = Offset(0f, size.height - edgeThickness),
                        size = androidx.compose.ui.geometry.Size(size.width, edgeThickness)
                    )
                    // Left edge inward aura
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(blueCore.copy(alpha = leftAlpha), blueSoft.copy(alpha = leftAlpha * 0.35f), Color.Transparent),
                            startX = 0f,
                            endX = edgeThickness
                        ),
                        size = androidx.compose.ui.geometry.Size(edgeThickness, size.height)
                    )
                    // Right edge inward aura
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, blueSoft.copy(alpha = rightAlpha * 0.35f), blueCore.copy(alpha = rightAlpha)),
                            startX = size.width - edgeThickness,
                            endX = size.width
                        ),
                        topLeft = Offset(size.width - edgeThickness, 0f),
                        size = androidx.compose.ui.geometry.Size(edgeThickness, size.height)
                    )

                    // Moving corner blooms
                    val corners = listOf(
                        Offset(0f, 0f) to ((topAlpha + leftAlpha) * 0.55f),
                        Offset(size.width, 0f) to ((topAlpha + rightAlpha) * 0.55f),
                        Offset(size.width, size.height) to ((bottomAlpha + rightAlpha) * 0.55f),
                        Offset(0f, size.height) to ((bottomAlpha + leftAlpha) * 0.55f)
                    )
                    corners.forEach { (pt, cAlpha) ->
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(blueCore.copy(alpha = cAlpha.coerceIn(0.25f, 0.78f)), Color.Transparent),
                                center = pt,
                                radius = cornerRadiusPx
                            ),
                            radius = cornerRadiusPx,
                            center = pt
                        )
                    }

                    // Crisp moving perimeter highlight
                    val shader = android.graphics.SweepGradient(
                        center.x,
                        center.y,
                        intArrayOf(
                            0x335A9BFF,
                            0x99A8C7FA.toInt(),
                            0xFF5A9BFF.toInt(),
                            0x44A8C7FA,
                            0xCC5A9BFF.toInt(),
                            0x335A9BFF
                        ),
                        floatArrayOf(0.0f, 0.2f, 0.4f, 0.6f, 0.8f, 1.0f)
                    )
                    val matrix = android.graphics.Matrix()
                    matrix.setRotate(angle, center.x, center.y)
                    shader.setLocalMatrix(matrix)
                    val inset = 1.5.dp.toPx()
                    drawRoundRect(
                        brush = androidx.compose.ui.graphics.ShaderBrush(shader),
                        topLeft = Offset(inset, inset),
                        size = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = Stroke(width = 3.dp.toPx())
                    )
                }
        )
    }
}

@Composable
private fun WorkspaceBrowserView(initialUrl: String) {
    val activeTabId = com.shado.localai.tools.WebViewController.activeTabId
    val tabIds = com.shado.localai.tools.WebViewController.tabIds
    var urlInput by remember(initialUrl, activeTabId) {
        mutableStateOf(
            com.shado.localai.tools.WebViewController.currentUrl(activeTabId).ifBlank { initialUrl }
        )
    }
    val syncedUrl = com.shado.localai.tools.WebViewController.activeDisplayUrl
    LaunchedEffect(syncedUrl) {
        if (syncedUrl.isNotBlank()) {
            urlInput = syncedUrl
        }
    }

    var isPanelExpanded by remember { mutableStateOf(false) }
    var showTabSwitcher by remember { mutableStateOf(false) }
    var showBrowserSettings by remember { mutableStateOf(false) }
    var showDownloads by remember { mutableStateOf(false) }
    var showBookmarks by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    val activeSession = com.shado.localai.tools.browser.BrowserAgentManager.sessionForTab(activeTabId)
    val pendingAccess = com.shado.localai.tools.browser.BrowserAgentManager.pendingAccessRequest
    LaunchedEffect(pendingAccess?.requestId) {
        if (pendingAccess != null) isPanelExpanded = true
    }

    Column(modifier = Modifier.fillMaxSize()) {
        val tabInfos = remember(tabIds, activeTabId, urlInput) {
            com.shado.localai.tools.WebViewController.listTabs()
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tabInfos.forEach { tab ->
                val selected = tab.tabId == activeTabId
                val label = tab.title.trim()
                    .takeIf { it.isNotBlank() && it != "about:blank" }
                    ?.take(18)
                    ?: runCatching { android.net.Uri.parse(tab.url).host?.removePrefix("www.") }
                        .getOrNull()
                        ?.takeIf { !it.isNullOrBlank() }
                    ?: "New Tab"
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) Color(0xFF1F2633) else Color(0xFF13151A),
                    modifier = Modifier.clickable {
                        com.shado.localai.tools.WebViewController.switchTab(tab.tabId)
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color(0xFFF5F5F7) else Color(0xFF9AA0A6),
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                        if (tabInfos.size > 1) {
                            Text(
                                text = "×",
                                color = Color(0xFF9EA3AA),
                                fontSize = 12.sp,
                                modifier = Modifier.clickable {
                                    com.shado.localai.tools.WebViewController.closeTab(tab.tabId)
                                }
                            )
                        }
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF13151A),
                modifier = Modifier.clickable {
                    com.shado.localai.tools.WebViewController.openTab("https://www.google.com")
                }
            ) {
                Text(
                    text = "+",
                    color = Color(0xFF9AA0A6),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (showTabSwitcher) Color(0xFF2B2D31) else Color(0xFF1E1F22),
            modifier = Modifier.clickable {
                if (!showTabSwitcher) {
                    com.shado.localai.tools.WebViewController.captureTabPreview(activeTabId)
                }
                showBrowserSettings = false
                showTabSwitcher = !showTabSwitcher
            }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = appIcon(Lucide.LayoutGrid, Icons.Rounded.AddBox),
                    contentDescription = "Tabs",
                    tint = if (showTabSwitcher) Color(0xFFF5F5F7) else Color(0xFF9AA0A6),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF131314),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(onClick = { com.shado.localai.tools.WebViewController.goBack(activeTabId) }, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = appIcon(Lucide.ArrowLeft, Icons.AutoMirrored.Rounded.ArrowBack),
                    contentDescription = "Back",
                    tint = Color(0xFFF5F5F7),
                    modifier = Modifier.size(16.dp)
                )
            }
            Surface(
                shape = CircleShape,
                color = Color(0xFF1A1B1E),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (com.shado.localai.tools.WebViewController.onionModeEnabled) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xFF282A2C)
                        ) {
                            Text(
                                text = "ONION",
                                color = Color(0xFFF5F5F7),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    BasicTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        singleLine = true,
                        cursorBrush = SolidColor(Color(0xFFF5F5F7)),
                        textStyle = TextStyle(color = Color(0xFFF5F5F7), fontSize = 14.sp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { com.shado.localai.tools.WebViewController.navigate(urlInput.trim(), activeTabId) }),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            IconButton(onClick = { com.shado.localai.tools.WebViewController.reload(activeTabId) }, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = appIcon(Lucide.RotateCcw, Icons.Rounded.Refresh),
                    contentDescription = "Reload",
                    tint = Color(0xFFF5F5F7),
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(onClick = { showOverflowMenu = !showOverflowMenu }, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = appIcon(Lucide.EllipsisVertical, Icons.Rounded.MoreVert),
                    contentDescription = "Browser Menu",
                    tint = Color(0xFFF5F5F7),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        val loadProgress = com.shado.localai.tools.WebViewController.activeLoadProgress
        if (loadProgress in 1..99) {
            val animProgress by androidx.compose.animation.core.animateFloatAsState(
                targetValue = loadProgress / 100f,
                animationSpec = tween(140),
                label = "browserLoadProgress"
            )
            androidx.compose.material3.LinearProgressIndicator(
                progress = { animProgress },
                color = Color(0xFFF5F5F7),
                trackColor = Color(0xFF1E1F22),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
            )
        }
        val browserAreaMode = when {
            showDownloads -> 3
            showBookmarks -> 4
            showBrowserSettings -> 2
            showTabSwitcher -> 1
            else -> 0
        }
        val isAgentWorking = activeSession?.state == com.shado.localai.tools.browser.BrowserAgentState.EXECUTING ||
            activeSession?.state == com.shado.localai.tools.browser.BrowserAgentState.PLANNING
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
        key(activeTabId ?: "default") {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    com.shado.localai.tools.WebViewController.getOrCreateGeckoView(ctx, activeTabId).also {
                        val existingUrl = com.shado.localai.tools.WebViewController.currentUrl(activeTabId)
                        if (existingUrl.isBlank()) {
                            com.shado.localai.tools.WebViewController.navigate(initialUrl, activeTabId)
                        } else {
                            urlInput = existingUrl
                        }
                    }
                }
            )
        }
        BrowserWorkingOverlay(
            visible = isAgentWorking && browserAreaMode == 0,
            modifier = Modifier.fillMaxSize()
        )
        androidx.compose.animation.AnimatedVisibility(
            visible = browserAreaMode != 0,
            enter = scaleIn(initialScale = 0.96f, animationSpec = tween(160)) + fadeIn(tween(160)),
            exit = scaleOut(targetScale = 0.96f, animationSpec = tween(130)) + fadeOut(tween(130)),
            modifier = Modifier.fillMaxSize()
        ) {
        AnimatedContent(
            targetState = browserAreaMode,
            transitionSpec = {
                fadeIn(tween(140)).togetherWith(fadeOut(tween(120)))
            },
            label = "browserTabSwitcher",
            modifier = Modifier.fillMaxSize()
        ) { mode ->
            if (mode == 3) {
                val dlList = com.shado.localai.tools.WebViewController.downloads
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF131314))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = appIcon(Lucide.ArrowLeft, Icons.AutoMirrored.Rounded.ArrowBack),
                            contentDescription = "Back",
                            tint = Color(0xFFF5F5F7),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { showDownloads = false }
                        )
                        Text(
                            text = "Downloads (${dlList.size})",
                            color = Color(0xFFF5F5F7),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (dlList.isNotEmpty()) {
                            Icon(
                                imageVector = appIcon(Lucide.Trash2, Icons.Rounded.Delete),
                                contentDescription = "Clear Downloads",
                                tint = Color(0xFF9EA3AA),
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { com.shado.localai.tools.WebViewController.clearDownloads() }
                            )
                        }
                    }
                    if (dlList.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No downloads yet", color = Color(0xFF9EA3AA), fontSize = 12.sp)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(dlList, key = { it.id }) { dl ->
                                val sizeLabel = if (dl.contentLength > 0) {
                                    String.format("%.1f MB", dl.contentLength / (1024f * 1024f))
                                } else ""
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF1E1F22),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = appIcon(Lucide.Download, Icons.Rounded.Download),
                                            contentDescription = null,
                                            tint = Color(0xFF9AA0A6),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = dl.filename,
                                                color = Color(0xFFF5F5F7),
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = listOf(dl.host, sizeLabel, dl.status).filter { it.isNotBlank() }.joinToString(" · "),
                                                color = Color(0xFF9AA0A6),
                                                fontSize = 10.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (mode == 4) {
                val bmList = com.shado.localai.tools.WebViewController.bookmarks
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF131314))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = appIcon(Lucide.ArrowLeft, Icons.AutoMirrored.Rounded.ArrowBack),
                            contentDescription = "Back",
                            tint = Color(0xFFF5F5F7),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { showBookmarks = false }
                        )
                        Text(
                            text = "Bookmarks (${bmList.size})",
                            color = Color(0xFFF5F5F7),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (bmList.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No bookmarks yet", color = Color(0xFF9EA3AA), fontSize = 12.sp)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(bmList, key = { it.url }) { bm ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF1E1F22),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            com.shado.localai.tools.WebViewController.navigate(bm.url, activeTabId)
                                            urlInput = bm.url
                                            showBookmarks = false
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = appIcon(Lucide.Star, Icons.Rounded.Star),
                                            contentDescription = null,
                                            tint = Color(0xFF9AA0A6),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = bm.title,
                                                color = Color(0xFFF5F5F7),
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = bm.url,
                                                color = Color(0xFF9EA3AA),
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = appIcon(Lucide.X, Icons.Rounded.Close),
                                            contentDescription = "Remove Bookmark",
                                            tint = Color(0xFF9EA3AA),
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable { com.shado.localai.tools.WebViewController.removeBookmark(bm.url) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (mode == 2) {
                val jsEnabled = com.shado.localai.tools.WebViewController.jsEnabled
                val domEnabled = com.shado.localai.tools.WebViewController.domStorageEnabled
                val onionOn = com.shado.localai.tools.WebViewController.onionModeEnabled
                val strictTrackOn = com.shado.localai.tools.WebViewController.strictTrackingEnabled
                val cookiePolicy = com.shado.localai.tools.WebViewController.cookiePolicy
                val rfpOn = com.shado.localai.tools.WebViewController.fingerprintingProtectionEnabled
                val httpsOnlyOn = com.shado.localai.tools.WebViewController.httpsOnlyEnabled
                val downloadGuardOn = com.shado.localai.tools.WebViewController.downloadGuardEnabled
                val allowCam = com.shado.localai.tools.WebViewController.allowCamera
                val allowMic = com.shado.localai.tools.WebViewController.allowMicrophone
                val allowLoc = com.shado.localai.tools.WebViewController.allowLocation
                val allowNotif = com.shado.localai.tools.WebViewController.allowNotifications
                val allowClip = com.shado.localai.tools.WebViewController.allowClipboard
                val permHistory = com.shado.localai.tools.WebViewController.allowedPermissionHistory
                val blockedHosts = com.shado.localai.tools.WebViewController.blockedDownloadHostsList
                var settingsPage by remember { mutableStateOf("root") }
                var statusNote by remember { mutableStateOf<String?>(null) }
                val desktopOn = com.shado.localai.tools.WebViewController.desktopMode

                val stepBack: () -> Unit = {
                    when {
                        settingsPage.startsWith("perm_") -> settingsPage = "site_permissions"
                        settingsPage == "blocked_hosts" -> settingsPage = "content_controls"
                        settingsPage != "root" -> settingsPage = "root"
                        else -> showBrowserSettings = false
                    }
                }
                androidx.activity.compose.BackHandler(enabled = showBrowserSettings) {
                    stepBack()
                }

                val pageTitle = when {
                    settingsPage == "site_permissions" -> "Site permissions"
                    settingsPage.startsWith("perm_") -> settingsPage.removePrefix("perm_")
                    settingsPage == "privacy_security" -> "Privacy & security"
                    settingsPage == "content_controls" -> "Site controls"
                    settingsPage == "blocked_hosts" -> "Blocked downloads"
                    settingsPage == "clear_data" -> "Clear browsing data"
                    else -> "Browser settings"
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF131314))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = appIcon(Lucide.ArrowLeft, Icons.AutoMirrored.Rounded.ArrowBack),
                            contentDescription = "Back",
                            tint = Color(0xFFF5F5F7),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { stepBack() }
                        )
                        Text(
                            text = pageTitle,
                            color = Color(0xFFF5F5F7),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !statusNote.isNullOrBlank(),
                        enter = fadeIn(tween(150)) + androidx.compose.animation.expandVertically(tween(150)),
                        exit = fadeOut(tween(120)) + androidx.compose.animation.shrinkVertically(tween(120))
                    ) {
                        Text(
                            text = statusNote.orEmpty(),
                            color = Color(0xFF9AA0A6),
                            fontSize = 11.sp
                        )
                    }

                    fun settingsDepth(p: String): Int = when {
                        p == "root" -> 0
                        p.startsWith("perm_") || p == "blocked_hosts" -> 2
                        else -> 1
                    }
                    AnimatedContent(
                        targetState = settingsPage,
                        transitionSpec = {
                            val forward = settingsDepth(targetState) >= settingsDepth(initialState)
                            if (forward) {
                                (slideInHorizontally(tween(180)) { it / 4 } + fadeIn(tween(180)))
                                    .togetherWith(slideOutHorizontally(tween(150)) { -it / 4 } + fadeOut(tween(150)))
                            } else {
                                (slideInHorizontally(tween(180)) { -it / 4 } + fadeIn(tween(180)))
                                    .togetherWith(slideOutHorizontally(tween(150)) { it / 4 } + fadeOut(tween(150)))
                            }
                        },
                        label = "browserSettingsSubPage",
                        modifier = Modifier.fillMaxWidth()
                    ) { page ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                    when {
                        page == "root" -> {
                            BrowserSettingToggleRow(
                                label = "Desktop site",
                                checked = desktopOn,
                                onToggle = {
                                    com.shado.localai.tools.WebViewController.setDesktopMode(!desktopOn, activeTabId)
                                }
                            )
                            val siteCount = remember(permHistory.size, permHistory.toList()) {
                                permHistory.map { it.origin }.distinct().size
                            }
                            BrowserSettingNavRow(
                                label = "Site permissions",
                                subtitle = if (siteCount > 0) "$siteCount sites" else "Camera · Mic · Location",
                                onClick = { settingsPage = "site_permissions" }
                            )
                            BrowserSettingNavRow(
                                label = "Privacy & security",
                                subtitle = when {
                                    onionOn -> "Onion · Strict"
                                    strictTrackOn -> "Strict tracking"
                                    else -> "Standard"
                                },
                                onClick = { settingsPage = "privacy_security" }
                            )
                            BrowserSettingNavRow(
                                label = "Site controls",
                                subtitle = "JS ${if (jsEnabled) "On" else "Off"} · Downloads",
                                onClick = { settingsPage = "content_controls" }
                            )
                            BrowserSettingNavRow(
                                label = "Clear browsing data",
                                subtitle = "Cache · Cookies · History",
                                onClick = { settingsPage = "clear_data" }
                            )
                        }

                        page == "site_permissions" -> {
                            val distinctSites = remember(permHistory.size, permHistory.toList()) {
                                permHistory.map { it.origin }.distinct().size
                            }
                            BrowserSettingNavRow(
                                label = "Camera",
                                subtitle = if (allowCam) "Allowed" else "Blocked",
                                onClick = { settingsPage = "perm_Camera" }
                            )
                            BrowserSettingNavRow(
                                label = "Microphone",
                                subtitle = if (allowMic) "Allowed" else "Blocked",
                                onClick = { settingsPage = "perm_Microphone" }
                            )
                            BrowserSettingNavRow(
                                label = "Location",
                                subtitle = if (allowLoc) "Allowed" else "Blocked",
                                onClick = { settingsPage = "perm_Location" }
                            )
                            BrowserSettingNavRow(
                                label = "Notifications",
                                subtitle = if (allowNotif) "Allowed" else "Blocked",
                                onClick = { settingsPage = "perm_Notifications" }
                            )
                            if (distinctSites > 0) {
                                BrowserSettingNavRow(
                                    label = "All sites",
                                    subtitle = "$distinctSites sites",
                                    onClick = { settingsPage = "perm_All sites" }
                                )
                            }
                            BrowserSettingToggleRow(
                                label = "Clipboard access",
                                checked = allowClip,
                                onToggle = {
                                    com.shado.localai.tools.WebViewController.setPermissionEnabled("clipboard", !allowClip)
                                }
                            )
                        }

                        page == "perm_All sites" -> {
                            val groupedSites = remember(permHistory.size, permHistory.toList()) {
                                permHistory.groupBy { it.origin }
                            }
                            if (groupedSites.isEmpty()) {
                                Text(
                                    text = "No site permissions recorded yet.",
                                    color = Color(0xFF9AA0A6),
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                groupedSites.forEach { (siteName, entries) ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF1E1F22),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = siteName,
                                                color = Color(0xFFF5F5F7),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                            entries.forEach { grant ->
                                                SitePermissionAllowDenyRow(
                                                    label = grant.permission,
                                                    allowed = grant.allowed,
                                                    onSetAllowed = { allow ->
                                                        com.shado.localai.tools.WebViewController.setSitePermission(
                                                            siteName,
                                                            grant.permission,
                                                            allow
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        page.startsWith("perm_") -> {
                            val permName = page.removePrefix("perm_")
                            val (permKey, currentGlobalAllow) = when (permName) {
                                "Camera" -> "camera" to allowCam
                                "Microphone" -> "mic" to allowMic
                                "Location" -> "location" to allowLoc
                                else -> "notifications" to allowNotif
                            }
                            BrowserSettingToggleRow(
                                label = "Allow sites to use $permName",
                                checked = currentGlobalAllow,
                                onToggle = {
                                    com.shado.localai.tools.WebViewController.setPermissionEnabled(permKey, !currentGlobalAllow)
                                }
                            )
                            val matchingSites = remember(permName, permHistory.size, permHistory.toList()) {
                                permHistory.filter { it.permission == permName }
                            }
                            Text(
                                text = "Sites (${matchingSites.size})",
                                color = Color(0xFF9AA0A6),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            if (matchingSites.isEmpty()) {
                                Text(
                                    text = "No sites have requested $permName yet.",
                                    color = Color(0xFF9EA3AA),
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            } else {
                                matchingSites.forEach { grant ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF1E1F22),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                            SitePermissionAllowDenyRow(
                                                label = grant.origin,
                                                allowed = grant.allowed,
                                                onSetAllowed = { allow ->
                                                    com.shado.localai.tools.WebViewController.setSitePermission(
                                                        grant.origin,
                                                        permName,
                                                        allow
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        page == "privacy_security" -> {
                            BrowserSettingToggleRow(
                                label = "Onion browser (Tor)",
                                checked = onionOn,
                                onToggle = {
                                    com.shado.localai.tools.WebViewController.setOnionMode(!onionOn)
                                }
                            )
                            BrowserSettingOptionRow(
                                label = "Tracking protection",
                                value = if (onionOn || strictTrackOn) "Strict" else "Standard",
                                onClick = {
                                    com.shado.localai.tools.WebViewController.setStrictTrackingProtection(!strictTrackOn)
                                }
                            )
                            val cookieLabel = when {
                                onionOn || cookiePolicy == "first_party" -> "First-party"
                                cookiePolicy == "none" -> "Block all"
                                else -> "Block trackers"
                            }
                            BrowserSettingOptionRow(
                                label = "Cookies",
                                value = cookieLabel,
                                onClick = {
                                    val next = when (cookiePolicy) {
                                        "non_trackers" -> "first_party"
                                        "first_party" -> "none"
                                        else -> "non_trackers"
                                    }
                                    com.shado.localai.tools.WebViewController.updateCookiePolicy(next)
                                }
                            )
                            BrowserSettingToggleRow(
                                label = "HTTPS-Only mode",
                                checked = onionOn || httpsOnlyOn,
                                onToggle = {
                                    com.shado.localai.tools.WebViewController.setHttpsOnlyModeEnabled(!httpsOnlyOn)
                                }
                            )
                            BrowserSettingToggleRow(
                                label = "Fingerprinting resistance",
                                checked = onionOn || rfpOn,
                                onToggle = {
                                    com.shado.localai.tools.WebViewController.updateFingerprintingProtection(!rfpOn)
                                }
                            )
                        }

                        page == "content_controls" -> {
                            BrowserSettingToggleRow(
                                label = "JavaScript",
                                checked = jsEnabled,
                                onToggle = {
                                    com.shado.localai.tools.WebViewController.updateJavaScriptEnabled(!jsEnabled)
                                    com.shado.localai.tools.WebViewController.reload(activeTabId)
                                }
                            )
                            BrowserSettingToggleRow(
                                label = "DOM storage",
                                checked = domEnabled,
                                onToggle = {
                                    com.shado.localai.tools.WebViewController.updateDomStorageEnabled(!domEnabled)
                                }
                            )
                            BrowserSettingToggleRow(
                                label = "Download guard (>5 MB / repeat)",
                                checked = downloadGuardOn,
                                onToggle = {
                                    com.shado.localai.tools.WebViewController.updateDownloadGuardEnabled(!downloadGuardOn)
                                }
                            )
                            BrowserSettingNavRow(
                                label = "Blocked download hosts",
                                subtitle = if (blockedHosts.isEmpty()) "None" else "${blockedHosts.size} blocked",
                                onClick = { settingsPage = "blocked_hosts" }
                            )
                        }

                        page == "blocked_hosts" -> {
                            if (blockedHosts.isEmpty()) {
                                Text(
                                    text = "No download hosts are currently blocked.",
                                    color = Color(0xFF9AA0A6),
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                blockedHosts.forEach { host ->
                                    BrowserSettingOptionRow(
                                        label = host,
                                        value = "Unblock",
                                        onClick = {
                                            com.shado.localai.tools.WebViewController.unblockDownloadHost(host)
                                        }
                                    )
                                }
                            }
                        }

                        page == "clear_data" -> {
                            BrowserSettingActionRow(
                                label = "Clear cache",
                                onClick = {
                                    com.shado.localai.tools.WebViewController.clearCache()
                                    statusNote = "Cache cleared"
                                }
                            )
                            BrowserSettingActionRow(
                                label = "Clear cookies & site data",
                                onClick = {
                                    com.shado.localai.tools.WebViewController.clearCookies()
                                    statusNote = "Cookies & site data cleared"
                                }
                            )
                            BrowserSettingActionRow(
                                label = "Clear browsing history",
                                onClick = {
                                    com.shado.localai.tools.WebViewController.clearHistory()
                                    statusNote = "History cleared"
                                }
                            )
                            BrowserSettingActionRow(
                                label = "Clear site permissions",
                                onClick = {
                                    com.shado.localai.tools.WebViewController.clearPermissionHistory()
                                    statusNote = "Site permissions cleared"
                                }
                            )
                        }
                    }
                    }
                    }
                }
            } else if (mode == 1) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF131314))
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "${tabInfos.size} Tabs",
                            color = Color(0xFFF5F5F7),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.weight(1f))
                        Icon(
                            imageVector = appIcon(Lucide.Settings, Icons.Rounded.Settings),
                            contentDescription = "Browser Settings",
                            tint = Color(0xFF9AA0A6),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable {
                                    showTabSwitcher = false
                                    showBrowserSettings = true
                                }
                        )
                        Icon(
                            imageVector = appIcon(Lucide.SquarePlus, Icons.Rounded.AddBox),
                            contentDescription = "New Tab",
                            tint = Color(0xFF9AA0A6),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable {
                                    com.shado.localai.tools.WebViewController.openTab("https://www.google.com")
                                    showTabSwitcher = false
                                }
                        )
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(tabInfos, key = { it.tabId }) { tab ->
                            val isSelected = tab.tabId == activeTabId
                            val tileTitle = tab.title.trim()
                                .takeIf { it.isNotBlank() && it != "about:blank" }
                                ?: runCatching { android.net.Uri.parse(tab.url).host?.removePrefix("www.") }
                                    .getOrNull()
                                    ?.takeIf { !it.isNullOrBlank() }
                                ?: "New Tab"
                            val previewBmp = com.shado.localai.tools.WebViewController.tabPreviews[tab.tabId]
                            val faviconBmp = com.shado.localai.tools.WebViewController.tabFavicons[tab.tabId]
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) Color(0xFF2B2D31) else Color(0xFF1E1F22),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(155.dp)
                                    .clickable {
                                        com.shado.localai.tools.WebViewController.switchTab(tab.tabId)
                                        showTabSwitcher = false
                                    }
                            ) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isSelected) Color(0xFF2B2D31) else Color(0xFF1E1F22))
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (faviconBmp != null) {
                                            Image(
                                                bitmap = faviconBmp.asImageBitmap(),
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Lucide.Globe,
                                                contentDescription = null,
                                                tint = Color(0xFF9AA0A6),
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                        Text(
                                            text = tileTitle,
                                            color = Color(0xFFF5F5F7),
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (tabInfos.size > 1) {
                                            Icon(
                                                imageVector = Lucide.X,
                                                contentDescription = "Close Tab",
                                                tint = Color(0xFF9AA0A6),
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clickable {
                                                        com.shado.localai.tools.WebViewController.closeTab(tab.tabId)
                                                    }
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .background(Color(0xFF101216)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (previewBmp != null) {
                                            Image(
                                                bitmap = previewBmp.asImageBitmap(),
                                                contentDescription = tileTitle,
                                                contentScale = ContentScale.Crop,
                                                alignment = Alignment.TopCenter,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                text = runCatching { android.net.Uri.parse(tab.url).host }.getOrNull()
                                                    ?: tab.url.ifBlank { "Blank" },
                                                color = Color(0xFF5F6368),
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                modifier = Modifier.padding(8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize())
            }
        }
        }
        val pendingDownload = com.shado.localai.tools.WebViewController.pendingDownloadPrompt
        androidx.compose.animation.AnimatedVisibility(
            visible = pendingDownload != null,
            enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { -it },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            pendingDownload?.let { dlPrompt ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E1F22),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Download ${dlPrompt.filename}?",
                                color = Color(0xFFF5F5F7),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            Text(
                                text = dlPrompt.reason,
                                color = Color(0xFF9AA0A6),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF2B2D31),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        com.shado.localai.tools.WebViewController.resolveDownloadPrompt(
                                            allow = false,
                                            blockHost = dlPrompt.isRepeated
                                        )
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 6.dp)) {
                                    Text(
                                        text = if (dlPrompt.isRepeated) "Block" else "No",
                                        color = Color(0xFFF5F5F7),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF2B2D31),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        com.shado.localai.tools.WebViewController.resolveDownloadPrompt(allow = true)
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 6.dp)) {
                                    Text(
                                        text = "Allow",
                                        color = Color(0xFFF5F5F7),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = showOverflowMenu,
            enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.94f, animationSpec = tween(140)),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.94f, animationSpec = tween(120)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 6.dp, end = 8.dp)
        ) {
            val currentUrl = com.shado.localai.tools.WebViewController.currentUrl(activeTabId).ifBlank { urlInput }
            val isStarred = com.shado.localai.tools.WebViewController.isBookmarked(currentUrl)
            val desktopOn = com.shado.localai.tools.WebViewController.desktopMode
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF1E1F22),
                shadowElevation = 8.dp,
                modifier = Modifier.width(200.dp)
            ) {
                Column(
                    modifier = Modifier.padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                com.shado.localai.tools.WebViewController.goBack(activeTabId)
                                showOverflowMenu = false
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = appIcon(Lucide.ArrowLeft, Icons.AutoMirrored.Rounded.ArrowBack),
                                contentDescription = "Back",
                                tint = Color(0xFFF5F5F7),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                com.shado.localai.tools.WebViewController.goForward(activeTabId)
                                showOverflowMenu = false
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = appIcon(Lucide.ArrowRight, Icons.AutoMirrored.Rounded.ArrowForward),
                                contentDescription = "Forward",
                                tint = Color(0xFFF5F5F7),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                com.shado.localai.tools.WebViewController.toggleBookmark(
                                    url = currentUrl,
                                    title = com.shado.localai.tools.WebViewController.currentTitle(activeTabId)
                                )
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = appIcon(Lucide.Star, Icons.Rounded.Star),
                                contentDescription = "Bookmark",
                                tint = if (isStarred) Color(0xFFF5F5F7) else Color(0xFF9EA3AA),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = Color(0xFF2B2D31), thickness = 1.dp)
                    BrowserMenuOptionRow(
                        label = "Downloads",
                        icon = appIcon(Lucide.Download, Icons.Rounded.Download),
                        onClick = {
                            showOverflowMenu = false
                            showBookmarks = false
                            showBrowserSettings = false
                            showTabSwitcher = false
                            showDownloads = true
                        }
                    )
                    BrowserMenuOptionRow(
                        label = "Bookmarks",
                        icon = appIcon(Lucide.Bookmark, Icons.Rounded.Bookmark),
                        onClick = {
                            showOverflowMenu = false
                            showDownloads = false
                            showBrowserSettings = false
                            showTabSwitcher = false
                            showBookmarks = true
                        }
                    )
                    val onionOn = com.shado.localai.tools.WebViewController.onionModeEnabled
                    BrowserMenuOptionRow(
                        label = "Onion browser",
                        icon = appIcon(Lucide.Globe, Icons.Rounded.Language),
                        trailing = if (onionOn) "On" else "Off",
                        onClick = {
                            com.shado.localai.tools.WebViewController.setOnionMode(!onionOn)
                            showOverflowMenu = false
                        }
                    )
                    BrowserMenuOptionRow(
                        label = "Desktop site",
                        icon = appIcon(Lucide.Monitor, Icons.Rounded.DesktopWindows),
                        trailing = if (desktopOn) "On" else "Off",
                        onClick = {
                            com.shado.localai.tools.WebViewController.setDesktopMode(!desktopOn, activeTabId)
                            showOverflowMenu = false
                        }
                    )
                    BrowserMenuOptionRow(
                        label = "Settings",
                        icon = appIcon(Lucide.Settings, Icons.Rounded.Settings),
                        onClick = {
                            showOverflowMenu = false
                            showDownloads = false
                            showBookmarks = false
                            showTabSwitcher = false
                            showBrowserSettings = true
                        }
                    )
                }
            }
        }
        }
            }
        }

        val tabAgents = remember(activeTabId, com.shado.localai.tools.browser.BrowserAgentManager.sessions.size) {
            com.shado.localai.tools.browser.BrowserAgentManager.sessionsForTab(activeTabId)
        }
        BrowserAgentPanel(
            session = activeSession,
            isExpanded = isPanelExpanded,
            onToggleExpanded = { isPanelExpanded = it },
            onSendMessage = { msg ->
                if (activeSession != null) {
                    com.shado.localai.tools.browser.BrowserAgentManager.sendMessage(
                        agentId = activeSession.agentId,
                        sender = "user",
                        text = msg
                    )
                } else {
                    com.shado.localai.tools.browser.BrowserAgentManager.assignAgent(
                        tabId = activeTabId ?: "",
                        task = msg
                    )
                }
            },
            onInterrupt = {
                if (activeSession != null) {
                    com.shado.localai.tools.browser.BrowserAgentManager.kill(activeSession.agentId)
                }
            },
            agentCount = tabAgents.size,
            onRotateAgent = {
                com.shado.localai.tools.browser.BrowserAgentManager.rotateAgentForTab(activeTabId)
            },
            onCreateAgent = { task ->
                com.shado.localai.tools.browser.BrowserAgentManager.assignAgent(
                    tabId = activeTabId ?: "",
                    task = task
                )
            },
            userAgents = com.shado.localai.tools.browser.BrowserAgentManager.userAgents(),
            activeTabId = activeTabId,
            pendingAccessRequest = pendingAccess,
            onResolveAccess = { reqId, granted ->
                com.shado.localai.tools.browser.BrowserAgentManager.resolveAccessRequest(reqId, granted)
            },
            onSwitchTab = { tabId ->
                com.shado.localai.tools.WebViewController.switchTab(tabId)
            },
            onDeleteAgents = { ids ->
                ids.forEach { com.shado.localai.tools.browser.BrowserAgentManager.deleteAgent(it) }
            },
            onSelectAgent = { agentId ->
                com.shado.localai.tools.browser.BrowserAgentManager.selectAgentForTab(activeTabId, agentId)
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
    val context = LocalContext.current
    var terminalView by remember { mutableStateOf<TerminalView?>(null) }

    val externalFd = remember(taskId) {
        if (taskId != null) ToolDaemon.attachTaskPtyFd(taskId) else -1
    }
    if (taskId != null && externalFd < 0) {
        WorkspaceTaskOutputView(taskId = taskId)
        return
    }

    val session = remember(taskId, externalFd, useAlpineSandbox) {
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
            override fun setTerminalShellPid(session: TerminalSession, pid: Int) {}
            override fun getTerminalCursorStyle(): Int = 0
            override fun logError(tag: String, message: String) {}
            override fun logWarn(tag: String, message: String) {}
            override fun logInfo(tag: String, message: String) {}
            override fun logDebug(tag: String, message: String) {}
            override fun logVerbose(tag: String, message: String) {}
            override fun logStackTraceWithMessage(tag: String, message: String, e: Exception) {}
            override fun logStackTrace(tag: String, e: Exception) {}
        }
        if (externalFd >= 0) {
            TerminalSession.attachExternalFd(externalFd, 2000, client)
        } else if (useAlpineSandbox && AlpineSandbox.isInstalled(context)) {
            ToolDaemon.ensureInit(context)
            val interactiveCmd = AlpineSandbox.wrapCommand(
                rawCommand = "",
                guestWorkDir = "/root",
                mountAndroidDirs = mountAndroidDirs,
                enableNetworking = true,
                conversationId = conversationId,
                interactive = true
            )
            val env = arrayOf(
                "TERM=xterm-256color",
                "HOME=${ToolDaemon.homeDir.absolutePath}",
                "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:/system/bin"
            )
            TerminalSession(
                "/system/bin/sh",
                ToolDaemon.homeDir.absolutePath,
                arrayOf("/system/bin/sh", "-c", interactiveCmd),
                env,
                2000,
                client
            )
        } else {
            val env = arrayOf(
                "TERM=xterm-256color",
                "HOME=${ToolDaemon.homeDir.absolutePath}",
                "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:/system/bin"
            )
            TerminalSession(
                "/system/bin/sh",
                ToolDaemon.homeDir.absolutePath,
                arrayOf("/system/bin/sh", "-i"),
                env,
                2000,
                client
            )
        }
    }

    DisposableEffect(session) {
        onDispose { session.finishIfRunning() }
    }

    var ctrlActive by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            factory = { ctx ->
                TerminalView(ctx, null).apply {
                    terminalView = this
                    isFocusable = true
                    isFocusableInTouchMode = true
                    setTextSize(28)
                    attachSession(session)
                    setTerminalViewClient(object : TerminalViewClient {
                        override fun onScale(scale: Float): Float = 1f
                        override fun onSingleTapUp(e: android.view.MotionEvent) {
                            terminalView?.let { tv ->
                                tv.requestFocus()
                                val imm = ctx.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)
                                    as? android.view.inputmethod.InputMethodManager
                                imm?.showSoftInput(tv, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
                            }
                        }
                        override fun shouldBackButtonBeMappedToEscape(): Boolean = false
                        override fun shouldEnforceCharBasedInput(): Boolean = true
                        override fun shouldUseCtrlSpaceWorkaround(): Boolean = false
                        override fun isTerminalViewSelected(): Boolean = true
                        override fun copyModeChanged(copyMode: Boolean) {}
                        override fun onKeyDown(keyCode: Int, e: android.view.KeyEvent, session: TerminalSession): Boolean = false
                        override fun onKeyUp(keyCode: Int, e: android.view.KeyEvent): Boolean = false
                        override fun onLongPress(event: android.view.MotionEvent): Boolean = false
                        override fun readControlKey(): Boolean = ctrlActive
                        override fun readAltKey(): Boolean = false
                        override fun readShiftKey(): Boolean = false
                        override fun readFnKey(): Boolean = false
                        override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession): Boolean {
                            if (ctrlActive) ctrlActive = false
                            return false
                        }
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
        HorizontalDivider(color = Color(0xFF1D2026), thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (ctrlActive) Color(0xFF282A2C) else Color(0xFF1A1B1E),
                modifier = Modifier.clickable { ctrlActive = !ctrlActive }
            ) {
                Text(
                    text = "Ctrl",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (ctrlActive) Color(0xFFFFFFFF) else Color(0xFFF5F5F7),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            listOf(
                "Tab" to "\t",
                "Esc" to "\u001B",
                "←" to "\u001B[D",
                "↓" to "\u001B[B",
                "↑" to "\u001B[A",
                "→" to "\u001B[C"
            ).forEach { (label, seq) ->
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF1A1B1E),
                    modifier = Modifier.clickable { session.write(seq) }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFF5F5F7),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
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
        style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = Color(0xFFF5F5F7)),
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
                Text("No task history", color = Color(0xFFA8ACB3), style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            items(tasks, key = { it.id }) { task ->
                WorkspaceTaskRow(task = task, onClick = { onOpenTask(task) })
            }
        }
    }
}

@Composable
private fun BrowserSettingNavRow(
    label: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = Color(0xFFF5F5F7),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = Color(0xFFA8ACB3),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = appIcon(Lucide.ChevronRight, Icons.Rounded.ChevronRight),
            contentDescription = null,
            tint = Color(0xFF9AA0A6),
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun BrowserSettingOptionRow(
    label: String,
    value: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF1E1F22),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = Color(0xFFF5F5F7),
                fontSize = 14.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = value,
                color = Color(0xFFF5F5F7),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SitePermissionAllowDenyRow(
    label: String,
    allowed: Boolean,
    onSetAllowed: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color(0xFFF5F5F7),
            fontSize = 13.sp,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        val allowBg by animateColorAsState(
            targetValue = if (allowed) Color(0xFFF5F5F7) else Color(0xFF282A2C),
            animationSpec = tween(140),
            label = "permAllowBg"
        )
        val allowFg by animateColorAsState(
            targetValue = if (allowed) Color(0xFF000000) else Color(0xFF9AA0A6),
            animationSpec = tween(140),
            label = "permAllowFg"
        )
        val denyBg by animateColorAsState(
            targetValue = if (!allowed) Color(0xFFF5F5F7) else Color(0xFF282A2C),
            animationSpec = tween(140),
            label = "permDenyBg"
        )
        val denyFg by animateColorAsState(
            targetValue = if (!allowed) Color(0xFF000000) else Color(0xFF9AA0A6),
            animationSpec = tween(140),
            label = "permDenyFg"
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = allowBg,
                modifier = Modifier.clickable { onSetAllowed(true) }
            ) {
                Text(
                    text = "Allow",
                    color = allowFg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = denyBg,
                modifier = Modifier.clickable { onSetAllowed(false) }
            ) {
                Text(
                    text = "Deny",
                    color = denyFg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun BrowserSettingToggleRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF1E1F22),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = Color(0xFFF5F5F7),
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (checked) "On" else "Off",
                color = if (checked) Color(0xFFF5F5F7) else Color(0xFF9EA3AA),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun BrowserSettingActionRow(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF1E1F22),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = Color(0xFFF5F5F7),
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = appIcon(Lucide.ChevronRight, Icons.Rounded.ChevronRight),
                contentDescription = null,
                tint = Color(0xFF9EA3AA),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun BrowserMenuOptionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    trailing: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFF9AA0A6),
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            color = Color(0xFFF5F5F7),
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                color = Color(0xFF9EA3AA),
                fontSize = 11.sp
            )
        }
    }
}
