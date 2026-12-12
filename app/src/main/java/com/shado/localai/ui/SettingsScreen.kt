package com.shado.localai.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ChevronRight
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
    API_MANAGEMENT,
    MODELS,
    API_EDITOR,
    SERVICES,
    WEB_SEARCH,
    WEB_SEARCH_KEYS,
    NEURAL_VOICE,
    TEXT_TO_SPEECH,
    APPEARANCES,
    STYLES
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
            SettingsPage.STYLES -> page = SettingsPage.APPEARANCES
            SettingsPage.WEB_SEARCH,
            SettingsPage.NEURAL_VOICE,
            SettingsPage.TEXT_TO_SPEECH -> page = SettingsPage.SERVICES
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
                            SettingsPage.WEB_SEARCH -> "Web Search"
                            SettingsPage.WEB_SEARCH_KEYS -> "Keys"
                            SettingsPage.NEURAL_VOICE -> "Neural Voice"
                            SettingsPage.TEXT_TO_SPEECH -> "Text To Speech"
                            SettingsPage.APPEARANCES -> "Appearances"
                            SettingsPage.STYLES -> "Styles"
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
                SettingsPage.TEXT_TO_SPEECH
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
                        icon = Lucide.Sparkles,
                        title = "Appearances",
                        subtitle = "Style: ${viewModel.uiStyle.displayName}",
                        onClick = { page = SettingsPage.APPEARANCES }
                    )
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
                                    color = if (isSelected) Color(0xFFA8C7FA) else Color(0xFFE3E3E3)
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
                                    tint = Color(0xFFA8C7FA),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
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
                            color = Color(0xFFA8C7FA)
                        )
                        Icon(Lucide.Plus, contentDescription = "Add API", tint = Color(0xFFA8C7FA), modifier = Modifier.size(20.dp))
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
                            Text("Define model", color = Color(0xFFA8C7FA), style = MaterialTheme.typography.titleMedium)
                            Icon(Lucide.Plus, contentDescription = "Define model", tint = Color(0xFFA8C7FA), modifier = Modifier.size(20.dp))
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
                                                color = if (isActive) Color(0xFFA8C7FA) else Color(0xFFE3E3E3),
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
                                            Icon(Lucide.Check, contentDescription = "Active", tint = Color(0xFFA8C7FA), modifier = Modifier.size(18.dp))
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
                                    CircularProgressIndicator(modifier = Modifier.padding(16.dp).size(22.dp), strokeWidth = 2.dp, color = Color(0xFFA8C7FA))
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
                                                val newModel = ModelConfig(
                                                    apiId = currentApi.id,
                                                    modelId = modelId,
                                                    displayName = modelId,
                                                    contextLimit = 64000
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
                                        checkedThumbColor = Color(0xFFA8C7FA),
                                        checkedTrackColor = Color(0xFF1B3A6B)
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
                                    checkedThumbColor = Color(0xFFA8C7FA),
                                    checkedTrackColor = Color(0xFF1B3A6B),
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
                                Text(String.format("%.2fx", viewModel.ttsRate), style = MaterialTheme.typography.bodySmall, color = Color(0xFFA8C7FA))
                            }
                            Slider(
                                value = viewModel.ttsRate,
                                onValueChange = { viewModel.setTtsRateValue(it) },
                                valueRange = 0.5f..2.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFFA8C7FA),
                                    activeTrackColor = Color(0xFFA8C7FA),
                                    inactiveTrackColor = Color(0xFF232426)
                                )
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Pitch", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE3E3E3))
                                Text(String.format("%.2fx", viewModel.ttsPitch), style = MaterialTheme.typography.bodySmall, color = Color(0xFFA8C7FA))
                            }
                            Slider(
                                value = viewModel.ttsPitch,
                                onValueChange = { viewModel.setTtsPitchValue(it) },
                                valueRange = 0.5f..1.5f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFFA8C7FA),
                                    activeTrackColor = Color(0xFFA8C7FA),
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
                                color = Color(0xFFA8C7FA)
                            )
                        }
                    }
                }
            }
            }
        }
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
                }) { Text("Save", color = Color(0xFFA8C7FA)) }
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
                        Text("Change", color = Color(0xFFA8C7FA))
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
                Text("Save", color = Color(0xFFA8C7FA), style = MaterialTheme.typography.titleMedium)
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
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFA8C7FA), checkedTrackColor = Color(0xFF1B3A6B))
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
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFA8C7FA), checkedTrackColor = Color(0xFF1B3A6B))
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
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFA8C7FA), checkedTrackColor = Color(0xFF1B3A6B))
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
            }) { Text("Save", color = Color(0xFFA8C7FA)) }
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
    focusedLabelColor = Color(0xFFA8C7FA),
    unfocusedLabelColor = Color(0xFF8E918F)
)
