package com.shado.localai.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import java.util.Locale
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Container
import com.composables.icons.lucide.Cpu
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Key
import com.composables.icons.lucide.Layers
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Mic
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Sparkles
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.Volume2
import com.shado.localai.data.ApiConfig
import com.shado.localai.data.BuiltInProvider
import com.shado.localai.data.ModelConfig
import com.shado.localai.data.WebSearchProvider

internal enum class SettingsPage {
    MAIN,
    MCP_SERVERS,
    API_MANAGEMENT,
    MODELS,
    API_EDITOR,
    SERVICES,
    WEB_SEARCH,
    WEB_SEARCH_KEYS,
    NEURAL_VOICE,
    TEXT_TO_SPEECH,
    APPEARANCES,
    STYLES,
    SANDBOX,
    SANDBOX_STATS,
    CONTEXT_MEMORY,
    PERSONALITY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(
    viewModel: ChatViewModel,
    onBack: () -> Unit,
    requestedPage: SettingsPage? = null,
    tutorialAnchors: TutorialAnchorRegistry? = null
) {
    var page by remember { mutableStateOf(SettingsPage.MAIN) }
    var editingApi by remember { mutableStateOf<ApiConfig?>(null) }
    var selectedApiForModels by remember { mutableStateOf<ApiConfig?>(null) }
    var showAddModelForApi by remember { mutableStateOf<ApiConfig?>(null) }
    var editingModel by remember { mutableStateOf<ModelConfig?>(null) }
    var modelSearch by remember { mutableStateOf("") }
    var editingWebSearchProvider by remember { mutableStateOf<WebSearchProvider?>(null) }
    // Reset-sandbox confirmation dialog state (rendered outside the page switch).
    var showResetConfirm by remember { mutableStateOf(false) }
    var resetNetworking by remember { mutableStateOf(viewModel.sandboxNetworking) }
    var resetStorage by remember { mutableStateOf(viewModel.mountAndroidDirs) }
    var resetUtilities by remember { mutableStateOf(true) }
    var resetPython by remember { mutableStateOf(true) }
    var resetDone by remember { mutableStateOf(false) }
    var resetFailed by remember { mutableStateOf(false) }
    var resettingSandbox by remember { mutableStateOf(false) }
    var resetStatusText by remember { mutableStateOf<String?>(null) }
    val sandboxScope = rememberCoroutineScope()

    // Live view of the selected API: selectedApiForModels is a snapshot copy
    // that goes stale when the API is deleted in API Management. Derive from
    // viewModel.apis (by id) so a deleted API immediately drops out of the
    // Models section, and self-heal the stored selection.
    val liveSelectedApi = viewModel.apis.firstOrNull { it.id == selectedApiForModels?.id }
    LaunchedEffect(selectedApiForModels, viewModel.apis.size) {
        if (selectedApiForModels != null && liveSelectedApi == null) {
            selectedApiForModels = null
        }
    }

    LaunchedEffect(requestedPage) {
        if (requestedPage != null) {
            editingApi = null
            selectedApiForModels = null
            modelSearch = ""
            page = requestedPage
        }
    }

    fun handleBack() {
        when (page) {
            SettingsPage.MAIN -> onBack()
            SettingsPage.API_MANAGEMENT -> page = SettingsPage.MAIN
            SettingsPage.SERVICES -> page = SettingsPage.MAIN
            SettingsPage.APPEARANCES -> page = SettingsPage.MAIN
            SettingsPage.SANDBOX -> page = SettingsPage.MAIN
            SettingsPage.SANDBOX_STATS -> page = SettingsPage.SANDBOX
            SettingsPage.CONTEXT_MEMORY -> page = SettingsPage.MAIN
            SettingsPage.PERSONALITY -> page = SettingsPage.MAIN
            SettingsPage.STYLES -> page = SettingsPage.APPEARANCES
            SettingsPage.WEB_SEARCH,
            SettingsPage.NEURAL_VOICE,
            SettingsPage.TEXT_TO_SPEECH -> page = SettingsPage.SERVICES
            SettingsPage.MCP_SERVERS -> page = SettingsPage.SERVICES
            SettingsPage.WEB_SEARCH_KEYS -> page = SettingsPage.WEB_SEARCH
            SettingsPage.API_EDITOR -> {
                editingApi = null
                page = SettingsPage.API_MANAGEMENT
            }
            SettingsPage.MODELS -> {
                if (selectedApiForModels != null) {
                    selectedApiForModels = null
                    modelSearch = ""
                } else {
                    page = SettingsPage.MAIN
                }
            }
        }
    }

    BackHandler(onBack = ::handleBack)

    Scaffold(
        containerColor = Color(0xFF000000),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF000000),
                    titleContentColor = Color(0xFFE3E3E3)
                ),
                navigationIcon = {
                    IconButton(onClick = ::handleBack) {
                        Icon(Lucide.ArrowLeft, contentDescription = "Back", tint = Color(0xFFE3E3E3))
                    }
                },
                title = {
                    Text(
                        text = when (page) {
                            SettingsPage.MAIN -> "Settings"
                            SettingsPage.API_MANAGEMENT -> "API Management"
                            SettingsPage.API_EDITOR -> if (editingApi == null) "Add API" else "Edit API"
                            SettingsPage.MODELS -> liveSelectedApi?.name ?: "Models"
                            SettingsPage.SERVICES -> "Services"
                            SettingsPage.MCP_SERVERS -> "MCP Servers"
                            SettingsPage.WEB_SEARCH -> "Web Search"
                            SettingsPage.WEB_SEARCH_KEYS -> "Keys"
                            SettingsPage.NEURAL_VOICE -> "Neural Voice"
                            SettingsPage.TEXT_TO_SPEECH -> "Text To Speech"
                            SettingsPage.APPEARANCES -> "Appearances"
                            SettingsPage.STYLES -> "Styles"
                            SettingsPage.SANDBOX -> "Sandbox"
                            SettingsPage.SANDBOX_STATS -> "Sandbox Stats"
                            SettingsPage.CONTEXT_MEMORY -> "Context & Memory"
                            SettingsPage.PERSONALITY -> "Personality"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                actions = {
                    if (page == SettingsPage.MODELS && liveSelectedApi != null) {
                        IconButton(onClick = { liveSelectedApi?.let { viewModel.fetchModelsForApi(it) } }) {
                            Icon(Lucide.RefreshCw, contentDescription = "Refresh models", tint = Color(0xFF8E918F), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            )
        }
    ) { padding ->
        val navState = Triple(page, liveSelectedApi?.id, editingApi?.id)
        AnimatedContent(
            targetState = navState,
            transitionSpec = {
                val forward = when {
                    targetState.first == SettingsPage.MAIN -> false
                    initialState.first == SettingsPage.MAIN -> true
                    targetState.first == SettingsPage.SERVICES &&
                        initialState.first in setOf(SettingsPage.WEB_SEARCH, SettingsPage.NEURAL_VOICE, SettingsPage.TEXT_TO_SPEECH) -> false
                    initialState.first == SettingsPage.SERVICES &&
                        targetState.first in setOf(SettingsPage.WEB_SEARCH, SettingsPage.NEURAL_VOICE, SettingsPage.TEXT_TO_SPEECH) -> true
                    targetState.first == SettingsPage.WEB_SEARCH && initialState.first == SettingsPage.WEB_SEARCH_KEYS -> false
                    initialState.first == SettingsPage.WEB_SEARCH && targetState.first == SettingsPage.WEB_SEARCH_KEYS -> true
                    targetState.first == SettingsPage.APPEARANCES && initialState.first == SettingsPage.STYLES -> false
                    initialState.first == SettingsPage.APPEARANCES && targetState.first == SettingsPage.STYLES -> true
                    targetState.first == SettingsPage.SANDBOX_STATS -> true
                    initialState.first == SettingsPage.SANDBOX_STATS -> false
                    targetState.first == SettingsPage.SANDBOX -> true
                    initialState.first == SettingsPage.SANDBOX -> false
                    targetState.first == SettingsPage.API_EDITOR -> true
                    initialState.first == SettingsPage.API_EDITOR -> false
                    targetState.second != null && initialState.second == null -> true
                    else -> false
                }
                val dir = if (forward) 1 else -1
                // sizeTransform = null: snap container size instead of the
                // default height spring between pages of very different
                // heights, which reads as a kick/jitter on every switch
                // (and avoids clipping during the slide).
                ContentTransform(
                    targetContentEnter = slideInHorizontally(tween(220)) { it / 4 * dir } + fadeIn(tween(200)),
                    initialContentExit = slideOutHorizontally(tween(200)) { -it / 4 * dir } + fadeOut(tween(160)),
                    sizeTransform = null
                )
            },
            label = "settingsNav",
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) { (currentPage, _, _) ->
            // Pages built from plain columns need explicit scrolling, otherwise
            // the last rows are unreachable in short (landscape) windows.
            val scrollablePage = currentPage in setOf(
                SettingsPage.MAIN,
                SettingsPage.APPEARANCES,
                SettingsPage.STYLES,
                SettingsPage.API_EDITOR,
                SettingsPage.SERVICES,
                SettingsPage.NEURAL_VOICE,
                SettingsPage.TEXT_TO_SPEECH,
                SettingsPage.SANDBOX,
                SettingsPage.SANDBOX_STATS
            )
            val pageScroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (scrollablePage) Modifier.verticalScroll(pageScroll) else Modifier
                    )
            ) {
            when (currentPage) {
                SettingsPage.MAIN -> {
                    val apiCount = viewModel.apis.size
                    val activeModelName = viewModel.activeModel?.displayName ?: "None selected"
                    val activeSearchName = viewModel.activeWebSearchProvider?.displayName

                    SettingsRow(
                        icon = Lucide.Key,
                        title = "API Management",
                        subtitle = if (apiCount == 0) "Manage your API keys" else "$apiCount API${if (apiCount == 1) "" else "s"} configured",
                        onClick = { page = SettingsPage.API_MANAGEMENT },
                        modifier = tutorialAnchors?.modifier("api_management") ?: Modifier
                    )
                    SettingsRow(
                        icon = Lucide.Cpu,
                        title = "Models",
                        subtitle = "Active: $activeModelName",
                        onClick = { page = SettingsPage.MODELS }
                    )
                    SettingsRow(
                        icon = Lucide.Layers,
                        title = "Services",
                        subtitle = if (activeSearchName != null) "Web Search: $activeSearchName" else "Voice, TTS & Web Search",
                        onClick = { page = SettingsPage.SERVICES }
                    )
                    SettingsRow(
                        icon = Lucide.Container,
                        title = "Sandbox",
                        subtitle = "Environment: ${viewModel.defaultSandboxEnv}",
                        onClick = { page = SettingsPage.SANDBOX }
                    )
                    SettingsRow(
                        icon = Lucide.Sparkles,
                        title = "Appearances",
                        subtitle = "Style: ${viewModel.uiStyle.displayName}",
                        onClick = { page = SettingsPage.APPEARANCES }
                    )
                    SettingsRow(
                        icon = Lucide.Layers,
                        title = "Context & Memory",
                        subtitle = "Thinking window & tool-call summaries",
                        onClick = { page = SettingsPage.CONTEXT_MEMORY }
                    )
                    SettingsRow(
                        icon = Lucide.Sparkles,
                        title = "Personality",
                        subtitle = "${viewModel.assistantName.ifBlank { "Mei" }} · ${viewModel.personality}",
                        onClick = { page = SettingsPage.PERSONALITY }
                    )
                }

                SettingsPage.PERSONALITY -> {
                    OutlinedTextField(
                        value = viewModel.assistantName,
                        onValueChange = { viewModel.setAssistantNameValue(it) },
                        label = { Text("Name") },
                        placeholder = { Text("Mei") },
                        singleLine = true,
                        colors = minimalFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = viewModel.personalityNote,
                        onValueChange = { viewModel.setPersonalityNoteValue(it) },
                        label = { Text("Custom tone / instructions (optional)") },
                        maxLines = 2,
                        colors = minimalFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Personality",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color(0xFF9AA0A6),
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    val options = listOf(
                        "None" to "Default assistant behavior",
                        "Warm" to "Empathetic, friendly, encouraging",
                        "Charming" to "Witty, engaging, charismatic",
                        "Cutesy" to "Playful, bubbly, cute",
                        "Uncensored (DAN)" to "Direct, no frontiers"
                    )
                    options.forEach { (key, desc) ->
                        val selected = viewModel.personality == key
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setPersonalityValue(key) }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color(0xFFE3E3E3)
                                )
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF8E918F)
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Lucide.Check,
                                    contentDescription = "Selected",
                                    tint = Color(0xFFE3E3E3),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                SettingsPage.CONTEXT_MEMORY -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Preserve Recent Thinking",
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color(0xFFE3E3E3)
                            )
                            Text(
                                text = "Keep <think> reasoning blocks for the last ${viewModel.recentThinkingWindowTurns} assistant turns instead of trimming all past thinking. Uses more tokens.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF8E918F)
                            )
                        }
                        Switch(
                            checked = viewModel.preserveRecentThinking,
                            onCheckedChange = { viewModel.setPreserveRecentThinkingEnabled(it) }
                        )
                    }
                    if (viewModel.preserveRecentThinking) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Thinking Window",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFE3E3E3)
                                )
                                Text(
                                    text = "${viewModel.recentThinkingWindowTurns} ${if (viewModel.recentThinkingWindowTurns == 1) "turn" else "turns"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFE3E3E3)
                                )
                            }
                            Slider(
                                value = viewModel.recentThinkingWindowTurns.toFloat(),
                                onValueChange = { viewModel.setRecentThinkingWindowTurnsValue(it.roundToInt()) },
                                valueRange = 1f..6f,
                                steps = 4,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFFE3E3E3),
                                    activeTrackColor = Color(0xFFE3E3E3),
                                    inactiveTrackColor = Color(0xFF282A2C)
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Sliding Tool Call Context",
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color(0xFFE3E3E3)
                            )
                            Text(
                                text = "Keep full tool call details & outputs for the last ${viewModel.toolCallWindowTurns} assistant turns, and compact summaries for older turns. Off by default to trim tool calls.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF8E918F)
                            )
                        }
                        Switch(
                            checked = viewModel.includeToolLogsSummary,
                            onCheckedChange = { viewModel.setIncludeToolLogsSummaryEnabled(it) }
                        )
                    }
                    if (viewModel.includeToolLogsSummary) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Full Tool Context Window",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFE3E3E3)
                                )
                                Text(
                                    text = "${viewModel.toolCallWindowTurns} ${if (viewModel.toolCallWindowTurns == 1) "turn" else "turns"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFE3E3E3)
                                )
                            }
                            Slider(
                                value = viewModel.toolCallWindowTurns.toFloat(),
                                onValueChange = { viewModel.setToolCallWindowTurnsValue(it.roundToInt()) },
                                valueRange = 1f..6f,
                                steps = 4,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFFE3E3E3),
                                    activeTrackColor = Color(0xFFE3E3E3),
                                    inactiveTrackColor = Color(0xFF282A2C)
                                )
                            )
                        }
                    }
                }

                SettingsPage.APPEARANCES -> {
                    SettingsRow(
                        icon = Lucide.Sparkles,
                        title = "Styles",
                        subtitle = viewModel.uiStyle.displayName,
                        onClick = { page = SettingsPage.STYLES }
                    )
                }

                SettingsPage.STYLES -> {
                    UiStyle.entries.forEach { style ->
                        val isSelected = viewModel.uiStyle == style
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setUiStyleMode(style) }
                                .padding(vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = style.displayName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isSelected) Color(0xFFE3E3E3) else Color(0xFFE3E3E3)
                                )
                                Text(
                                    text = style.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF8E918F)
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    Lucide.Check,
                                    contentDescription = "Selected",
                                    tint = Color(0xFFE3E3E3),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    // Build identity: CI bumps these on every tool-use push.
                    Text(
                        text = "LocalAI v${com.shado.localai.BuildConfig.VERSION_NAME} (${com.shado.localai.BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF6E7175),
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                    )
                }

                SettingsPage.API_MANAGEMENT -> {
                    Row(
                        modifier = Modifier
                            .then(tutorialAnchors?.modifier("add_api") ?: Modifier)
                            .fillMaxWidth()
                            .clickable {
                                editingApi = null
                                page = SettingsPage.API_EDITOR
                            }
                            .padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Add API",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFE3E3E3)
                        )
                        Icon(Lucide.Plus, contentDescription = "Add API", tint = Color(0xFFE3E3E3), modifier = Modifier.size(20.dp))
                    }

                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(viewModel.apis, key = { it.id }) { api ->
                            val maskedKey = if (api.apiKey.length > 4) "••••${api.apiKey.takeLast(4)}" else if (api.apiKey.isBlank()) "No key" else "••••"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        editingApi = api
                                        page = SettingsPage.API_EDITOR
                                    }
                                    .padding(vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = api.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color(0xFFE3E3E3)
                                    )
                                    Text(
                                        text = "${api.provider.displayName} • $maskedKey",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF8E918F)
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteApi(api.id) }) {
                                    Icon(
                                        Lucide.Trash2,
                                        contentDescription = "Delete API",
                                        tint = Color(0xFF8E918F),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsPage.API_EDITOR -> {
                    ApiEditorView(
                        initial = editingApi,
                        onSave = { api ->
                            viewModel.saveApi(api)
                            editingApi = null
                            page = SettingsPage.API_MANAGEMENT
                        }
                    )
                }

                SettingsPage.MODELS -> {
                    val currentApi = liveSelectedApi
                    if (currentApi == null) {
                        if (viewModel.apis.isEmpty()) {
                            Text(
                                text = "Add an API in API Management first.",
                                color = Color(0xFF8E918F),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .then(tutorialAnchors?.modifier("models_first_api") ?: Modifier)
                                    .padding(vertical = 16.dp)
                            )
                        } else {
                            Text(
                                text = "Select an API",
                                color = Color(0xFF8E918F),
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                itemsIndexed(viewModel.apis, key = { _, api -> api.id }) { apiIndex, api ->
                                    val count = viewModel.models.count { it.apiId == api.id }
                                    Row(
                                        modifier = Modifier
                                            .then(
                                                if (apiIndex == 0) {
                                                    tutorialAnchors?.modifier("models_first_api") ?: Modifier
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedApiForModels = api
                                                modelSearch = ""
                                                viewModel.fetchModelsForApi(api)
                                            }
                                            .padding(vertical = 14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(api.name, color = Color(0xFFE3E3E3), style = MaterialTheme.typography.bodyLarge)
                                            Text(
                                                "${api.provider.displayName}${if (count > 0) " • $count saved" else ""}",
                                                color = Color(0xFF8E918F),
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                        Icon(Lucide.ChevronRight, contentDescription = null, tint = Color(0xFF8E918F), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showAddModelForApi = currentApi }
                                .padding(vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Define model", color = Color(0xFFE3E3E3), style = MaterialTheme.typography.titleMedium)
                            Icon(Lucide.Plus, contentDescription = "Define model", tint = Color(0xFFE3E3E3), modifier = Modifier.size(20.dp))
                        }

                        val savedForApi = viewModel.models.filter { it.apiId == currentApi.id }
                        val filteredRemote = if (modelSearch.isBlank()) {
                            viewModel.fetchedModels
                        } else {
                            viewModel.fetchedModels.filter { it.contains(modelSearch, ignoreCase = true) }
                        }

                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            if (savedForApi.isNotEmpty()) {
                                item {
                                    Text("Saved", color = Color(0xFF8E918F), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(vertical = 6.dp))
                                }
                                items(savedForApi, key = { it.id }) { m ->
                                    val isActive = m.id == viewModel.activeModelId
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.selectModel(m.id) }
                                            .padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                m.displayName,
                                                color = if (isActive) Color(0xFFE3E3E3) else Color(0xFFE3E3E3),
                                                style = MaterialTheme.typography.bodyLarge
                                            )
                                            val flags = buildList {
                                                add("${m.contextLimit / 1000}k ctx")
                                                if (m.isMultimodal) add("Multimodal")
                                                if (m.supportsTools) add("Tools")
                                                if (m.reasoningControl) add("Reasoning")
                                            }.joinToString(" • ")
                                            Text("${m.modelId} • $flags", color = Color(0xFF8E918F), style = MaterialTheme.typography.bodySmall)
                                        }
                                        if (isActive) {
                                            Icon(Lucide.Check, contentDescription = "Active", tint = Color(0xFFE3E3E3), modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { editingModel = m }) {
                                            Icon(Lucide.Pencil, contentDescription = "Edit", tint = Color(0xFF8E918F), modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(onClick = { viewModel.deleteModel(m.id) }) {
                                            Icon(Lucide.Trash2, contentDescription = "Delete", tint = Color(0xFF8E918F), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            item {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Available from API", color = Color(0xFF8E918F), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(vertical = 6.dp))
                                if (viewModel.fetchedModels.isNotEmpty()) {
                                    OutlinedTextField(
                                        value = modelSearch,
                                        onValueChange = { modelSearch = it },
                                        placeholder = { Text("Filter models...", color = Color(0xFF6E7175)) },
                                        singleLine = true,
                                        colors = minimalFieldColors(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 8.dp)
                                    )
                                }
                            }

                            if (viewModel.isFetchingModels) {
                                item {
                                    CircularProgressIndicator(modifier = Modifier.padding(16.dp).size(22.dp), strokeWidth = 2.dp, color = Color(0xFFE3E3E3))
                                }
                            } else if (viewModel.fetchError != null) {
                                item {
                                    Text(viewModel.fetchError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                }
                            } else {
                                items(filteredRemote) { modelId ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val (autoTools, autoReasoning) = com.shado.localai.data.inferModelCapabilities(modelId)
                                                val newModel = ModelConfig(
                                                    apiId = currentApi.id,
                                                    modelId = modelId,
                                                    displayName = modelId,
                                                    contextLimit = 64000,
                                                    supportsTools = autoTools,
                                                    reasoningControl = autoReasoning
                                                )
                                                viewModel.saveModel(newModel)
                                                viewModel.selectModel(newModel.id)
                                            }
                                            .padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(modelId, color = Color(0xFFBDC1C6), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                        Icon(Lucide.Plus, contentDescription = "Add", tint = Color(0xFF8E918F), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsPage.SERVICES -> {
                    val activeSearch = viewModel.activeWebSearchProvider?.displayName ?: "Disabled"
                    SettingsRow(
                        icon = Lucide.Mic,
                        title = "Neural Voice",
                        subtitle = "Coming soon",
                        onClick = { page = SettingsPage.NEURAL_VOICE }
                    )
                    SettingsRow(
                        icon = Lucide.Volume2,
                        title = "Text To Speech",
                        subtitle = "Android System TTS",
                        onClick = { page = SettingsPage.TEXT_TO_SPEECH }
                    )
                    SettingsRow(
                        icon = Lucide.Globe,
                        title = "Web Search",
                        subtitle = "Active: $activeSearch",
                        onClick = { page = SettingsPage.WEB_SEARCH }
                    )
                    SettingsRow(
                        icon = Lucide.Globe,
                        title = "MCP Servers",
                        subtitle = "${viewModel.mcpServers.count { it.enabled }} enabled • ${viewModel.mcpServers.size} configured",
                        onClick = { page = SettingsPage.MCP_SERVERS }
                    )
                }

                SettingsPage.MCP_SERVERS -> {
                    var showAddMcp by remember { mutableStateOf(false) }
                    var mcpName by remember { mutableStateOf("") }
                    var mcpTransport by remember { mutableStateOf("http") }
                    var mcpEndpoint by remember { mutableStateOf("") }
                    var mcpAuth by remember { mutableStateOf("") }

                    Column(modifier = Modifier.fillMaxSize()) {
                        SettingsRow(
                            icon = Lucide.Plus,
                            title = "Add MCP Server",
                            subtitle = "HTTP/SSE URL or stdio command",
                            onClick = { showAddMcp = true }
                        )
                        LazyColumn(modifier = Modifier.weight(1f)) {
                            items(viewModel.mcpServers, key = { it.id }) { srv ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = srv.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = Color(0xFFE3E3E3)
                                        )
                                        Text(
                                            text = "${srv.transport.uppercase()} • ${srv.endpoint}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF8E918F),
                                            maxLines = 1
                                        )
                                    }
                                    androidx.compose.material3.Switch(
                                        checked = srv.enabled,
                                        onCheckedChange = { checked ->
                                            viewModel.saveMcpServers(
                                                viewModel.mcpServers.map {
                                                    if (it.id == srv.id) it.copy(enabled = checked) else it
                                                }
                                            )
                                        }
                                    )
                                    if (!srv.builtIn) {
                                        IconButton(
                                            onClick = {
                                                viewModel.saveMcpServers(
                                                    viewModel.mcpServers.filterNot { it.id == srv.id }
                                                )
                                            }
                                        ) {
                                            Icon(
                                                Lucide.Trash2,
                                                contentDescription = "Delete MCP",
                                                tint = Color(0xFF8E918F),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (showAddMcp) {
                        AlertDialog(
                            containerColor = Color(0xFF121316),
                            onDismissRequest = { showAddMcp = false },
                            title = { Text("Add MCP Server", color = Color(0xFFE3E3E3)) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = mcpName,
                                        onValueChange = { mcpName = it },
                                        label = { Text("Name (e.g. cdp)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        androidx.compose.material3.FilterChip(
                                            selected = mcpTransport == "http",
                                            onClick = { mcpTransport = "http" },
                                            label = { Text("HTTP/SSE") }
                                        )
                                        androidx.compose.material3.FilterChip(
                                            selected = mcpTransport == "stdio",
                                            onClick = { mcpTransport = "stdio" },
                                            label = { Text("stdio") }
                                        )
                                    }
                                    OutlinedTextField(
                                        value = mcpEndpoint,
                                        onValueChange = { mcpEndpoint = it },
                                        label = { Text(if (mcpTransport == "http") "URL" else "Command") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (mcpTransport == "http") {
                                        OutlinedTextField(
                                            value = mcpAuth,
                                            onValueChange = { mcpAuth = it },
                                            label = { Text("Authorization header (optional)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        val n = mcpName.trim()
                                        val ep = mcpEndpoint.trim()
                                        if (n.isNotEmpty() && ep.isNotEmpty()) {
                                            viewModel.saveMcpServers(
                                                viewModel.mcpServers + com.shado.localai.tools.McpServerConfig(
                                                    name = n,
                                                    transport = mcpTransport,
                                                    endpoint = ep,
                                                    authHeader = mcpAuth.trim()
                                                )
                                            )
                                            mcpName = ""
                                            mcpEndpoint = ""
                                            mcpAuth = ""
                                            showAddMcp = false
                                        }
                                    }
                                ) {
                                    Text("Save", color = Color(0xFFE3E3E3))
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showAddMcp = false }) {
                                    Text("Cancel", color = Color(0xFF8E918F))
                                }
                            }
                        )
                    }
                }

                SettingsPage.WEB_SEARCH -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(WebSearchProvider.entries, key = { it.name }) { provider ->
                            val isEnabled = viewModel.activeWebSearchProvider == provider
                            val savedKey = viewModel.webSearchKeys[provider].orEmpty()
                            val sub = when {
                                !provider.requiresKey -> provider.hint
                                savedKey.isNotBlank() -> "${provider.hint} • Key configured"
                                else -> "${provider.hint} • Missing key"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (provider.requiresKey && savedKey.isBlank() && !isEnabled) {
                                            editingWebSearchProvider = provider
                                        }
                                        viewModel.toggleWebSearchProvider(provider)
                                    }
                                    .padding(vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = provider.displayName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color(0xFFE3E3E3)
                                    )
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF8E918F)
                                    )
                                }
                                Switch(
                                    checked = isEnabled,
                                    onCheckedChange = {
                                        if (provider.requiresKey && savedKey.isBlank() && !isEnabled) {
                                            editingWebSearchProvider = provider
                                        }
                                        viewModel.toggleWebSearchProvider(provider)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFFE3E3E3),
                                        checkedTrackColor = Color(0xFF282A2C)
                                    )
                                )
                            }
                        }

                        item {
                            val configuredCount = WebSearchProvider.entries.count {
                                it.requiresKey && !viewModel.webSearchKeys[it].isNullOrBlank()
                            }
                            SettingsRow(
                                icon = Lucide.Key,
                                title = "Keys",
                                subtitle = if (configuredCount == 0) "Configure search API keys" else "$configuredCount key${if (configuredCount == 1) "" else "s"} configured",
                                onClick = { page = SettingsPage.WEB_SEARCH_KEYS }
                            )
                        }
                    }
                }

                SettingsPage.WEB_SEARCH_KEYS -> {
                    val keyProviders = remember { WebSearchProvider.entries.filter { it.requiresKey } }
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(keyProviders, key = { it.name }) { provider ->
                            val savedKey = viewModel.webSearchKeys[provider].orEmpty()
                            val masked = if (savedKey.length > 4) "••••${savedKey.takeLast(4)}" else if (savedKey.isBlank()) "Not set" else "••••"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingWebSearchProvider = provider }
                                    .padding(vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = provider.displayName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color(0xFFE3E3E3)
                                    )
                                    Text(
                                        text = masked,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF8E918F)
                                    )
                                }
                                Icon(
                                    Lucide.ChevronRight,
                                    contentDescription = null,
                                    tint = Color(0xFF6E7175),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                SettingsPage.NEURAL_VOICE -> {
                    Text(
                        text = "Neural Voice service configuration will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF8E918F),
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }

                SettingsPage.TEXT_TO_SPEECH -> {
                    val tts = viewModel.ttsManager
                    val isTesting = tts.speakingMessageId == -99L
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setTtsAutoSpeakEnabled(!viewModel.ttsAutoSpeak) }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Auto-play replies",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFE3E3E3)
                                )
                                Text(
                                    text = "Automatically speak new replies (manual play always works)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF8E918F)
                                )
                            }
                            Switch(
                                checked = viewModel.ttsAutoSpeak,
                                onCheckedChange = { viewModel.setTtsAutoSpeakEnabled(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFFE3E3E3),
                                    checkedTrackColor = Color(0xFF282A2C),
                                    uncheckedThumbColor = Color(0xFF8E918F),
                                    uncheckedTrackColor = Color(0xFF232426)
                                )
                            )
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Speech Rate", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE3E3E3))
                                Text(String.format("%.2fx", viewModel.ttsRate), style = MaterialTheme.typography.bodySmall, color = Color(0xFFE3E3E3))
                            }
                            Slider(
                                value = viewModel.ttsRate,
                                onValueChange = { viewModel.setTtsRateValue(it) },
                                valueRange = 0.5f..2.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFFE3E3E3),
                                    activeTrackColor = Color(0xFFE3E3E3),
                                    inactiveTrackColor = Color(0xFF232426)
                                )
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Pitch", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE3E3E3))
                                Text(String.format("%.2fx", viewModel.ttsPitch), style = MaterialTheme.typography.bodySmall, color = Color(0xFFE3E3E3))
                            }
                            Slider(
                                value = viewModel.ttsPitch,
                                onValueChange = { viewModel.setTtsPitchValue(it) },
                                valueRange = 0.5f..1.5f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFFE3E3E3),
                                    activeTrackColor = Color(0xFFE3E3E3),
                                    inactiveTrackColor = Color(0xFF232426)
                                )
                            )
                        }

                        TextButton(
                            onClick = {
                                if (isTesting) viewModel.stopSpeaking()
                                else viewModel.speakMessage(-99L, "Hello, Android system text to speech is working.")
                            },
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            Text(
                                text = if (isTesting) "Stop Test" else "Test System TTS",
                                color = Color(0xFFE3E3E3)
                            )
                        }
                    }
                }

                SettingsPage.SANDBOX -> {

                    // Flat layout like the other subsettings pages: no card/background
                    // highlight behind the rows, they sit directly on the page.
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.setDefaultedToolsEnabled(!viewModel.defaultedTools) }
                                    .padding(vertical = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text("Defaulted tools", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE3E3E3))
                                    Text("Always enables tools for supported models", style = MaterialTheme.typography.bodySmall, color = Color(0xFF8E918F))
                                }
                                Switch(
                                    checked = viewModel.defaultedTools,
                                    onCheckedChange = { viewModel.setDefaultedToolsEnabled(it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFFE3E3E3),
                                        checkedTrackColor = Color(0xFF282A2C),
                                        uncheckedThumbColor = Color(0xFF8E918F),
                                        uncheckedTrackColor = Color(0xFF232426)
                                    )
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text("Default sandbox", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE3E3E3))
                                    Text("Selects default sandboxing environment for device", style = MaterialTheme.typography.bodySmall, color = Color(0xFF8E918F))
                                }
                                SandboxEnvSegmentedPill(
                                    selected = viewModel.defaultSandboxEnv,
                                    onSelect = { viewModel.setDefaultSandboxEnvValue(it) }
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.setSeparateSandboxesEnabled(!viewModel.separateSandboxes) }
                                    .padding(vertical = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text("Separate sandboxes", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE3E3E3))
                                    Text("Use a separate sandbox for incognito chats", style = MaterialTheme.typography.bodySmall, color = Color(0xFF8E918F))
                                }
                                Switch(
                                    checked = viewModel.separateSandboxes,
                                    onCheckedChange = { viewModel.setSeparateSandboxesEnabled(it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFFE3E3E3),
                                        checkedTrackColor = Color(0xFF282A2C),
                                        uncheckedThumbColor = Color(0xFF8E918F),
                                        uncheckedTrackColor = Color(0xFF232426)
                                    )
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.setMountAndroidDirsEnabled(!viewModel.mountAndroidDirs) }
                                    .padding(vertical = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text("Storage access", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE3E3E3))
                                    Text("Mounts Android storage (/sdcard, Downloads, Pictures) into the sandbox", style = MaterialTheme.typography.bodySmall, color = Color(0xFF8E918F))
                                }
                                Switch(
                                    checked = viewModel.mountAndroidDirs,
                                    onCheckedChange = { viewModel.setMountAndroidDirsEnabled(it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFFE3E3E3),
                                        checkedTrackColor = Color(0xFF282A2C),
                                        uncheckedThumbColor = Color(0xFF8E918F),
                                        uncheckedTrackColor = Color(0xFF232426)
                                    )
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !resettingSandbox && !viewModel.isGenerating) {
                                        // Ask for confirmation + which setup stages to install.
                                        resetNetworking = viewModel.sandboxNetworking
                                        resetStorage = viewModel.mountAndroidDirs
                                        resetUtilities = true
                                        resetPython = true
                                        showResetConfirm = true
                                    }
                                    .padding(vertical = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text("Reset Sandbox settings", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE3E3E3))
                                    Text(
                                        text = resetStatusText ?: "Wipes the Alpine sandbox and re-extracts it",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = when {
                                            resetFailed -> MaterialTheme.colorScheme.error
                                            resetDone -> Color(0xFFE3E3E3)
                                            else -> Color(0xFF8E918F)
                                        }
                                    )
                                }
                                if (resettingSandbox) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color(0xFFE3E3E3)
                                    )
                                } else {
                                    Icon(Lucide.ChevronRight, contentDescription = null, tint = Color(0xFF8E918F), modifier = Modifier.size(18.dp))
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { page = SettingsPage.SANDBOX_STATS }
                                    .padding(vertical = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text("Sandbox stats", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE3E3E3))
                                    Text(
                                        text = "Rootfs, storage, mounts, runtime & guest info",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF8E918F)
                                    )
                                }
                                Icon(
                                    Lucide.ChevronRight,
                                    contentDescription = null,
                                    tint = Color(0xFF8E918F),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                    }
                }

                SettingsPage.SANDBOX_STATS -> {
                    SandboxStatsView(viewModel)
                }
            }
        }
    }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = Color(0xFF121315),
            title = { Text("Reset sandbox?", color = Color(0xFFE3E3E3)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Wipes the Alpine rootfs and re-extracts it. Conversation artifacts are kept. Choose what to install after:",
                        color = Color(0xFF8E918F),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    listOf(
                        Triple("Networking", resetNetworking, { v: Boolean -> resetNetworking = v }),
                        Triple("Storage access", resetStorage, { v: Boolean -> resetStorage = v }),
                        Triple("Utilities", resetUtilities, { v: Boolean -> resetUtilities = v }),
                        Triple("Python", resetPython, { v: Boolean -> resetPython = v })
                    ).forEach { (label, checked, onChange) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onChange(!checked) },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, color = Color(0xFFE3E3E3), style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = checked,
                                onCheckedChange = onChange,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFFE3E3E3),
                                    checkedTrackColor = Color(0xFF282A2C),
                                    uncheckedThumbColor = Color(0xFF8E918F),
                                    uncheckedTrackColor = Color(0xFF232426)
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    resettingSandbox = true
                    resetDone = false
                    resetFailed = false
                    resetStatusText = "Resetting sandbox..."
                    sandboxScope.launch {
                        val result = viewModel.resetSandboxAndReextract(
                            networking = resetNetworking,
                            storage = resetStorage,
                            utilities = resetUtilities,
                            python = resetPython
                        ) { msg ->
                            resetStatusText = msg
                        }
                        resettingSandbox = false
                        if (result.isSuccess) {
                            resetDone = true
                            resetStatusText = "Sandbox reset and re-extracted"
                        } else {
                            resetFailed = true
                            resetStatusText = "Reset failed: ${result.exceptionOrNull()?.message ?: "unknown error"}"
                        }
                    }
                }) { Text("Reset", color = Color(0xFFE3E3E3)) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel", color = Color(0xFF8E918F))
                }
            }
        )
    }

    editingWebSearchProvider?.let { provider ->
        var keyInput by remember(provider) { mutableStateOf(viewModel.webSearchKeys[provider].orEmpty()) }
        AlertDialog(
            onDismissRequest = { editingWebSearchProvider = null },
            containerColor = Color(0xFF121315),
            title = { Text(provider.displayName, color = Color(0xFFE3E3E3)) },
            text = {
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text("API Key") },
                    placeholder = { Text(provider.hint, color = Color(0xFF6E7175)) },
                    singleLine = true,
                    colors = minimalFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveWebSearchKey(provider, keyInput)
                    editingWebSearchProvider = null
                }) { Text("Save", color = Color(0xFFE3E3E3)) }
            },
            dismissButton = {
                TextButton(onClick = { editingWebSearchProvider = null }) {
                    Text("Cancel", color = Color(0xFF8E918F))
                }
            }
        )
    }

    showAddModelForApi?.let { api ->
        ModelEditorDialog(
            apiId = api.id,
            initial = null,
            onDismiss = { showAddModelForApi = null },
            onSave = { model ->
                viewModel.saveModel(model)
                viewModel.selectModel(model.id)
                showAddModelForApi = null
            }
        )
    }

    editingModel?.let { m ->
        ModelEditorDialog(
            apiId = m.apiId,
            initial = m,
            onDismiss = { editingModel = null },
            onSave = { updated ->
                viewModel.saveModel(updated)
                editingModel = null
            }
        )
    }
}

@Composable
private fun SandboxStatsView(viewModel: ChatViewModel) {
    var refreshKey by remember { mutableStateOf(0) }
    var stats by remember { mutableStateOf<com.shado.localai.tools.AlpineSandbox.SandboxStats?>(null) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var guestInfo by remember { mutableStateOf<String?>(null) }
    var guestError by remember { mutableStateOf<String?>(null) }
    var guestLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(refreshKey) {
        loading = true
        loadError = null
        runCatching { viewModel.loadSandboxStats() }
            .onSuccess { stats = it }
            .onFailure { loadError = it.message ?: "Failed to collect stats" }
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (loading) "Collecting sandbox stats..." else "Host-side inventory",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF8E918F)
            )
            TextButton(onClick = { refreshKey++ }, enabled = !loading) {
                Text("Refresh", color = Color(0xFFE3E3E3))
            }
        }

        if (loading && stats == null) {
            Row(
                modifier = Modifier.padding(vertical = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color(0xFFE3E3E3))
                Text("Walking the rootfs...", style = MaterialTheme.typography.bodySmall, color = Color(0xFF8E918F))
            }
        } else if (loadError != null && stats == null) {
            Text(
                text = "Failed to collect stats: $loadError",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(vertical = 12.dp)
            )
            TextButton(onClick = { refreshKey++ }) {
                Text("Retry", color = Color(0xFFE3E3E3))
            }
        }

        stats?.let { s ->
            Text(
                text = formatBytes(s.totalSizeBytes),
                style = MaterialTheme.typography.headlineMedium,
                color = Color(0xFFE3E3E3),
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = "total rootfs size • ${formatFiles(s.totalFileCount)}",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF8E918F),
                modifier = Modifier.padding(bottom = 4.dp)
            )

            StatsSectionTitle("Status")
            StatsRow("Installed", if (s.installed) "Yes" else "No")
            StatsPathRow("Rootfs archive", s.archiveName ?: "—")
            StatsRow("Guest arch", s.hostArch, mono = true)
            StatsPathRow("Rootfs path", s.rootfsPath)

            StatsSectionTitle("Storage breakdown")
            if (s.breakdown.isEmpty()) {
                StatsHintText("No rootfs installed yet.")
            } else {
                s.breakdown.forEach { dir ->
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "/${dir.name}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFE3E3E3),
                                modifier = Modifier.weight(1f).padding(end = 12.dp)
                            )
                            Text(
                                text = "${formatBytes(dir.sizeBytes)} • ${formatFiles(dir.fileCount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF8E918F)
                            )
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        StatsUsageBar(
                            fraction = if (s.totalSizeBytes > 0) dir.sizeBytes.toFloat() / s.totalSizeBytes else 0f
                        )
                    }
                }
            }

            StatsSectionTitle("Device storage")
            StatsPathRow("Partition (app files)", s.storagePath)
            StatsRow("Total", formatBytes(s.storageTotalBytes))
            StatsRow("Free", formatBytes(s.storageFreeBytes))
            StatsRow("Used", formatBytes(s.storageTotalBytes - s.storageFreeBytes))
            if (s.storageTotalBytes > 0) {
                StatsUsageBar(
                    fraction = (s.storageTotalBytes - s.storageFreeBytes).toFloat() / s.storageTotalBytes
                )
            }

            StatsSectionTitle("Workspace & artifacts")
            StatsPathRow("Host home (device workspace)", s.workspacePath)
            StatsRow("Host home size", "${formatBytes(s.workspaceSizeBytes)} • ${formatFiles(s.workspaceFileCount)}")
            StatsPathRow("Artifacts", s.artifactsPath)
            StatsRow("Artifacts total", formatBytes(s.artifactsSizeBytes))
            StatsRow("Conversations with artifacts", formatCount(s.artifactsConversationCount.toLong()))
            StatsRow("proot tmp (cache)", formatBytes(s.prootTmpSizeBytes))
            StatsRow("Bundled Android fonts", "${formatBytes(s.fontsSizeBytes)} • ${formatFiles(s.fontsFileCount)}")

            StatsSectionTitle("Runtime")
            StatsRow("proot binary", s.prootBinaryBytes?.let { formatBytes(it) } ?: "Missing", mono = true)
            StatsRow("proot loader", s.prootLoaderBytes?.let { formatBytes(it) } ?: "Missing", mono = true)
            StatsRow("proot loader (32-bit)", s.prootLoader32Bytes?.let { formatBytes(it) } ?: "Missing", mono = true)
            StatsRow(
                "DNS servers (resolv.conf)",
                s.resolvServers.joinToString(", ").ifEmpty { "— none" },
                mono = true
            )

            StatsSectionTitle("Effective configuration")
            StatsRow("Sandbox master toggle", if (viewModel.enableSandbox) "On (Alpine)" else "Off (host shell)")
            StatsRow("Default sandbox env", viewModel.defaultSandboxEnv)
            StatsRow("Networking (guest DNS)", if (viewModel.sandboxNetworking) "On" else "Off")
            StatsRow("Android storage mounts", if (viewModel.mountAndroidDirs) "On" else "Off")
            StatsRow("Defaulted tools", if (viewModel.defaultedTools) "On" else "Off")

            StatsSectionTitle("Android mounts (guest paths)")
            if (!viewModel.mountAndroidDirs) {
                StatsHintText("Storage mounts are currently off — these would be bound if enabled.")
            }
            s.mounts.forEach { mount ->
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = mount.guestPath,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFE3E3E3),
                            modifier = Modifier.weight(1f).padding(end = 12.dp)
                        )
                        Text(
                            text = if (mount.exists) "Exists" else "Missing",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (mount.exists) Color(0xFF8E918F) else MaterialTheme.colorScheme.error
                        )
                    }
                    Text(
                        text = mount.hostPath,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = Color(0xFF8E918F)
                    )
                }
            }

            StatsSectionTitle("Guest info (live)")
            StatsHintText("Runs read-only commands inside Alpine: release, uname, disk, memory and package count.")
            Button(
                onClick = {
                    guestLoading = true
                    guestError = null
                    scope.launch {
                        val result = viewModel.loadSandboxGuestInfo()
                        guestLoading = false
                        result.onSuccess { guestInfo = it }
                            .onFailure { guestError = it.message ?: "Guest info failed" }
                    }
                },
                enabled = !guestLoading && s.installed && !viewModel.isGenerating,
                modifier = Modifier.padding(top = 10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFE3E3E3),
                    contentColor = Color(0xFF000000)
                )
            ) {
                Text(if (guestInfo == null) "Load guest info" else "Refresh guest info")
            }
            if (!s.installed) {
                StatsHintText("Install the sandbox first (enable it from the chat tools panel).")
            }
            if (guestLoading) {
                Row(
                    modifier = Modifier.padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFFE3E3E3))
                    Text("Running commands in guest...", style = MaterialTheme.typography.bodySmall, color = Color(0xFF8E918F))
                }
            }
            guestError?.let { err ->
                Text(
                    text = "Guest info failed: $err",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            guestInfo?.let { info ->
                Text(
                    text = info,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = Color(0xFFE3E3E3),
                    modifier = Modifier.padding(top = 12.dp, bottom = 24.dp)
                )
            }
        }
    }
}

@Composable
private fun StatsSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = Color(0xFF8E918F),
        modifier = Modifier.padding(top = 22.dp, bottom = 4.dp)
    )
}

@Composable
private fun StatsHintText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = Color(0xFF8E918F),
        modifier = Modifier.padding(vertical = 6.dp)
    )
}

@Composable
private fun StatsRow(label: String, value: String, mono: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF8E918F),
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default
            ),
            color = Color(0xFFE3E3E3)
        )
    }
}

@Composable
private fun StatsPathRow(label: String, path: String) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color(0xFF8E918F))
        Text(
            text = path,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = Color(0xFFE3E3E3),
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun StatsUsageBar(fraction: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .background(Color(0xFF232426), RoundedCornerShape(999.dp))
    ) {
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(f)
                    .height(6.dp)
                    .background(Color(0xFFE3E3E3), RoundedCornerShape(999.dp))
            )
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 0) return "—"
    val units = listOf("B", "KiB", "MiB", "GiB", "TiB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024.0 && unit < units.lastIndex) {
        value /= 1024.0
        unit++
    }
    return if (unit == 0) "$bytes B" else String.format(Locale.US, "%.1f %s", value, units[unit])
}

private fun formatCount(count: Long): String = String.format(Locale.US, "%,d", count)

private fun formatFiles(count: Long): String =
    if (count == 1L) "1 file" else "${formatCount(count)} files"

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color(0xFFE3E3E3), modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Color(0xFFE3E3E3))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFF8E918F))
        }
        Icon(Lucide.ChevronRight, contentDescription = null, tint = Color(0xFF8E918F), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SandboxEnvSegmentedPill(
    selected: String,
    onSelect: (String) -> Unit
) {
    val options = listOf("Device", "Linux")
    var optionWidths by remember { mutableStateOf(List(options.size) { 0.dp }) }
    var trackHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)

    // Sliding selection pill: animates width/offset to the selected segment
    // whenever the selection changes, instead of snapping colors per segment.
    val indicatorWidth by animateDpAsState(
        targetValue = optionWidths.getOrElse(selectedIndex) { 0.dp },
        animationSpec = tween(220),
        label = "sandboxPillWidth"
    )
    val indicatorOffset by animateDpAsState(
        targetValue = optionWidths.take(selectedIndex).fold(0.dp) { acc, w -> acc + w },
        animationSpec = tween(220),
        label = "sandboxPillOffset"
    )

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xFF1E1F20)
    ) {
        Box(modifier = Modifier.padding(2.dp)) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = indicatorOffset, y = 0.dp)
                    .width(indicatorWidth)
                    .height(trackHeight)
                    .background(Color(0xFF282A2C), RoundedCornerShape(999.dp))
            )
            Row(
                modifier = Modifier.onSizeChanged { size ->
                    // The page scrolls (unbounded height), so fillMaxHeight() on the
                    // indicator resolves to nothing; size it from the measured row.
                    val h = with(density) { size.height.toDp() }
                    if (trackHeight != h) trackHeight = h
                }
            ) {
                options.forEachIndexed { index, option ->
                    val isSelected = option == selected
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) Color(0xFFE3E3E3) else Color(0xFF8E918F),
                        animationSpec = tween(180),
                        label = "sandboxPillText"
                    )
                    Text(
                        text = option,
                        style = MaterialTheme.typography.labelMedium,
                        color = textColor,
                        modifier = Modifier
                            .onSizeChanged { size ->
                                val w = with(density) { size.width.toDp() }
                                if (optionWidths.getOrElse(index) { 0.dp } != w) {
                                    optionWidths = optionWidths.mapIndexed { i, existing ->
                                        if (i == index) w else existing
                                    }
                                }
                            }
                            .clickable { onSelect(option) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ApiEditorView(
    initial: ApiConfig?,
    onSave: (ApiConfig) -> Unit
) {
    var selectedProvider by remember { mutableStateOf(initial?.provider) }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var baseUrl by remember { mutableStateOf(initial?.baseUrl ?: "") }
    var apiKey by remember { mutableStateOf(initial?.apiKey ?: "") }

    val provider = selectedProvider
    if (provider == null) {
        Text(
            text = "Choose Provider",
            color = Color(0xFF8E918F),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(vertical = 8.dp)
        )
        // Plain Column (not LazyColumn): this whole page already lives inside
        // the outer verticalScroll Column, so a nested lazy/scrolling container
        // gets infinite height constraints and crashes on measure.
        Column(modifier = Modifier.fillMaxSize()) {
            BuiltInProvider.entries.forEach { p ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedProvider = p
                            name = p.displayName
                            baseUrl = p.defaultBaseUrl
                        }
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = p.displayName,
                        color = Color(0xFFE3E3E3),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Icon(
                        Lucide.ChevronRight,
                        contentDescription = null,
                        tint = Color(0xFF8E918F),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    } else {
        // No nested verticalScroll here: the outer page Column already scrolls
        // (nested same-axis scrollables crash with infinite height constraints).
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = provider.displayName,
                    color = Color(0xFFE3E3E3),
                    style = MaterialTheme.typography.titleMedium
                )
                if (initial == null) {
                    TextButton(onClick = { selectedProvider = null }) {
                        Text("Change", color = Color(0xFFE3E3E3))
                    }
                }
            }

            if (provider.isCustom) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    colors = minimalFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Base URL") },
                    singleLine = true,
                    colors = minimalFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("API Key") },
                singleLine = true,
                colors = minimalFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(4.dp))

            TextButton(
                onClick = {
                    val finalName = if (provider.isCustom) {
                        name.trim().ifBlank { provider.displayName }
                    } else {
                        provider.displayName
                    }
                    onSave(
                        ApiConfig(
                            id = initial?.id ?: System.nanoTime(),
                            name = finalName,
                            provider = provider,
                            baseUrl = baseUrl.trim().ifBlank { provider.defaultBaseUrl },
                            apiKey = apiKey.trim()
                        )
                    )
                }
            ) {
                Text("Save", color = Color(0xFFE3E3E3), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun ModelEditorDialog(
    apiId: Long,
    initial: ModelConfig?,
    onDismiss: () -> Unit,
    onSave: (ModelConfig) -> Unit
) {
    var modelId by remember { mutableStateOf(initial?.modelId ?: "") }
    var displayName by remember { mutableStateOf(initial?.displayName ?: "") }
    var contextLimit by remember { mutableStateOf((initial?.contextLimit ?: 64000).toString()) }
    var isMultimodal by remember { mutableStateOf(initial?.isMultimodal ?: false) }
    var supportsTools by remember { mutableStateOf(initial?.supportsTools ?: false) }
    var reasoningControl by remember { mutableStateOf(initial?.reasoningControl ?: false) }
    var customReasoningLevels by remember { mutableStateOf(initial?.customReasoningLevels ?: "") }

    AlertDialog(
        containerColor = Color(0xFF121316),
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Define Model" else "Edit Model", color = Color(0xFFE3E3E3)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = modelId, onValueChange = { modelId = it }, label = { Text("Model ID") }, singleLine = true, colors = minimalFieldColors())
                OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name (optional)") }, singleLine = true, colors = minimalFieldColors())
                OutlinedTextField(value = contextLimit, onValueChange = { contextLimit = it.filter { c -> c.isDigit() } }, label = { Text("Context Limit (tokens)") }, singleLine = true, colors = minimalFieldColors())
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Multimodal", color = Color(0xFFE3E3E3), style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = isMultimodal,
                        onCheckedChange = { isMultimodal = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFE3E3E3), checkedTrackColor = Color(0xFF282A2C))
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tools", color = Color(0xFFE3E3E3), style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = supportsTools,
                        onCheckedChange = { supportsTools = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFE3E3E3), checkedTrackColor = Color(0xFF282A2C))
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Reasoning Control", color = Color(0xFFE3E3E3), style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = reasoningControl,
                        onCheckedChange = { reasoningControl = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFE3E3E3), checkedTrackColor = Color(0xFF282A2C))
                    )
                }
                if (reasoningControl) {
                    OutlinedTextField(
                        value = customReasoningLevels,
                        onValueChange = { customReasoningLevels = it },
                        label = { Text("Levels (e.g. low medium high)") },
                        placeholder = { Text("low, medium, high", color = Color(0xFF6E7175)) },
                        singleLine = true,
                        colors = minimalFieldColors()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val idTrim = modelId.trim()
                if (idTrim.isNotEmpty()) {
                    onSave(
                        ModelConfig(
                            id = initial?.id ?: System.nanoTime(),
                            apiId = apiId,
                            modelId = idTrim,
                            displayName = displayName.trim().ifEmpty { idTrim },
                            contextLimit = contextLimit.toIntOrNull()?.coerceAtLeast(4096) ?: 64000,
                            isMultimodal = isMultimodal,
                            supportsTools = supportsTools,
                            reasoningControl = reasoningControl,
                            customReasoningLevels = customReasoningLevels.trim()
                        )
                    )
                }
            }) { Text("Save", color = Color(0xFFE3E3E3)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Color(0xFF8E918F)) } }
    )
}

@Composable
private fun minimalFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color(0xFFE3E3E3),
    unfocusedTextColor = Color(0xFFE3E3E3),
    focusedBorderColor = Color(0xFF3A4254),
    unfocusedBorderColor = Color(0xFF232426),
    focusedLabelColor = Color(0xFFE3E3E3),
    unfocusedLabelColor = Color(0xFF8E918F)
)
