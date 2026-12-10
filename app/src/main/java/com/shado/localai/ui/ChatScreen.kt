package com.shado.localai.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.composables.icons.lucide.ArrowUp
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Clock
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.GitFork
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Menu
import com.composables.icons.lucide.MessageSquare
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Sparkles
import com.composables.icons.lucide.SquarePen
import com.composables.icons.lucide.Terminal
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.X
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shado.localai.data.ChatMessage
import com.shado.localai.data.ToolLogEntry

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(viewModel: ChatViewModel) {
    var inputText by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var showModelMenu by remember { mutableStateOf(false) }
    var expandedMessageId by remember { mutableStateOf<Long?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var menuForConvId by remember { mutableStateOf<Long?>(null) }
    var renamingConv by remember { mutableStateOf<Conversation?>(null) }
    val attachedImages = remember { mutableStateListOf<Pair<String, ImageBitmap>>() }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val drawerProgressState = animateFloatAsState(
        targetValue = if (drawerState.targetValue == DrawerValue.Open) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "drawerProgress"
    )
    val scope = rememberCoroutineScope()

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri -> encodeImageUri(context, uri) }
                }
                attachedImages.addAll(loaded)
            }
        }
    }

    var stickToBottom by remember { mutableStateOf(true) }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to listState.canScrollForward }
            .distinctUntilChanged()
            .collect { (scrolling, canFwd) ->
                if (scrolling && canFwd) {
                    stickToBottom = false
                } else if (!canFwd) {
                    stickToBottom = true
                }
            }
    }

    LaunchedEffect(viewModel.messages.size) {
        if (viewModel.messages.isNotEmpty()) {
            stickToBottom = true
            listState.animateScrollToItem(viewModel.messages.lastIndex, scrollOffset = 100_000)
        }
    }

    val lastMsg = viewModel.messages.lastOrNull()
    LaunchedEffect(lastMsg?.thinking?.length, lastMsg?.content?.length) {
        if (viewModel.messages.isNotEmpty() && viewModel.isGenerating && stickToBottom && !listState.isScrollInProgress) {
            listState.scrollToItem(viewModel.messages.lastIndex, scrollOffset = 100_000)
        }
    }

    BackHandler(enabled = drawerState.isOpen && !showSettings) {
        scope.launch { drawerState.close() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        scrimColor = Color(0xBF000000),
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.fillMaxWidth(0.84f),
                drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                drawerContainerColor = Color(0xFF0A0B0E),
                drawerContentColor = Color(0xFFE3E3E3)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .graphicsLayer {
                            val p = drawerProgressState.value
                            translationX = (1f - p) * -36f
                            alpha = 0.25f + 0.75f * p
                        }
                ) {
                    Surface(
                        onClick = {
                            viewModel.newChat()
                            scope.launch { drawerState.close() }
                        },
                        shape = CircleShape,
                        color = Color(0xFF17191E),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Lucide.SquarePen,
                                    contentDescription = "New chat",
                                    tint = Color(0xFFA8C7FA),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "New chat",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFFE3E3E3)
                                )
                            }
                            Icon(
                                Lucide.Plus,
                                contentDescription = null,
                                tint = Color(0xFF8E918F),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    val savedChats = viewModel.conversations.filter { !it.messagesLoaded || it.messages.isNotEmpty() }
                    if (savedChats.isNotEmpty()) {
                        Text(
                            text = "Recent",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF6E7175),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (savedChats.isEmpty()) {
                            item {
                                Text(
                                    text = "No conversations yet",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF5A5D63),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = savedChats,
                                key = { _, conv -> conv.id },
                                contentType = { _, _ -> "chat_row" }
                            ) { index, conv ->
                                val selected = conv.id == viewModel.activeConversationId
                                val shiftBase = -(18f + index.coerceAtMost(6) * 8f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            val p = drawerProgressState.value
                                            translationX = (1f - p) * shiftBase
                                            alpha = p
                                        }
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) Color(0xFF171A21) else Color.Transparent,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .combinedClickable(
                                                onClick = {
                                                    viewModel.selectConversation(conv.id)
                                                    scope.launch { drawerState.close() }
                                                },
                                                onLongClick = { menuForConvId = conv.id }
                                            )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                Lucide.MessageSquare,
                                                contentDescription = null,
                                                tint = if (selected) Color(0xFFA8C7FA) else Color(0xFF6E7175),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = conv.title,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = if (selected) Color(0xFFE3E3E3) else Color(0xFFBDC1C6),
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = menuForConvId == conv.id,
                                        onDismissRequest = { menuForConvId = null },
                                        containerColor = Color(0xFF14161B)
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Rename", color = Color(0xFFE3E3E3)) },
                                            leadingIcon = {
                                                Icon(Lucide.Pencil, contentDescription = null, tint = Color(0xFFE3E3E3), modifier = Modifier.size(16.dp))
                                            },
                                            onClick = {
                                                menuForConvId = null
                                                renamingConv = conv
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Fork", color = Color(0xFFE3E3E3)) },
                                            leadingIcon = {
                                                Icon(Lucide.GitFork, contentDescription = null, tint = Color(0xFFA8C7FA), modifier = Modifier.size(16.dp))
                                            },
                                            onClick = {
                                                menuForConvId = null
                                                viewModel.forkConversation(conv.id)
                                                scope.launch { drawerState.close() }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = {
                                                Icon(Lucide.Trash2, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                            },
                                            onClick = {
                                                menuForConvId = null
                                                viewModel.deleteConversation(conv.id)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        onClick = {
                            scope.launch { drawerState.close() }
                            showSettings = true
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF13151A),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Lucide.Settings,
                                    contentDescription = "Settings",
                                    tint = Color(0xFFE3E3E3),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Settings",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFFE3E3E3)
                                )
                            }
                            viewModel.activeApi?.let { api ->
                                Text(
                                    text = api.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF6E7175),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 110.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) {
    Scaffold(
        modifier = Modifier.graphicsLayer {
            val p = drawerProgressState.value
            translationX = p * 28f
            val s = 1f - p * 0.025f
            scaleX = s
            scaleY = s
        },
        containerColor = Color(0xFF000000),
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF000000),
                                Color(0xF2000000),
                                Color(0x99000000),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(bottom = 12.dp)
            ) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = Color(0xFFE3E3E3)
                    ),
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Lucide.Menu, contentDescription = "Menu", tint = Color(0xFFE3E3E3))
                        }
                    },
                    title = {
                        val activeApi = viewModel.activeApi
                        val shortModel = (viewModel.activeModel?.displayName ?: "No model")
                            .substringAfterLast('/')
                        val chevronRotationState = animateFloatAsState(
                            targetValue = if (showModelMenu) 180f else 0f,
                            label = "chevronRot"
                        )
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showModelMenu = !showModelMenu }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = shortModel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF8E918F),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 180.dp)
                                )
                                Icon(
                                    Lucide.ChevronDown,
                                    contentDescription = "Select model",
                                    tint = Color(0xFF8E918F),
                                    modifier = Modifier
                                        .size(14.dp)
                                        .graphicsLayer { rotationZ = chevronRotationState.value }
                                )
                            }

                            DropdownMenu(
                                expanded = showModelMenu,
                                onDismissRequest = { showModelMenu = false },
                                shape = RoundedCornerShape(24.dp),
                                containerColor = Color(0xFF1E1F20),
                                modifier = Modifier.widthIn(min = 240.dp, max = 290.dp)
                            ) {
                                var browsingApiId by remember(showModelMenu, activeApi?.id) {
                                    mutableStateOf(activeApi?.id ?: viewModel.apis.firstOrNull()?.id)
                                }
                                val providerModels = browsingApiId?.let { id ->
                                    viewModel.models.filter { it.apiId == id }
                                } ?: viewModel.models

                                if (viewModel.apis.isEmpty()) {
                                    Text(
                                        text = "No providers",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF8E918F),
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        viewModel.apis.forEach { api ->
                                            val isSelectedApi = api.id == browsingApiId
                                            Surface(
                                                onClick = {
                                                    browsingApiId = api.id
                                                    viewModel.selectApi(api.id)
                                                },
                                                shape = CircleShape,
                                                color = if (isSelectedApi) Color(0xFF2E323B) else Color(0xFF141518)
                                            ) {
                                                Text(
                                                    text = api.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isSelectedApi) Color(0xFFA8C7FA) else Color(0xFF9AA0A6),
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (providerModels.isEmpty()) {
                                    Text(
                                        text = "No models saved",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF6E7175),
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                    )
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 132.dp) // 3 models max visible, scrollable
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        providerModels.forEach { m ->
                                            val isSelected = m.id == viewModel.activeModelId
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        viewModel.selectModel(m.id)
                                                        showModelMenu = false
                                                    }
                                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = m.displayName.substringAfterLast('/'),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (isSelected) Color(0xFFA8C7FA) else Color(0xFFE3E3E3),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (isSelected) {
                                                    Icon(
                                                        Lucide.Check,
                                                        contentDescription = "Active",
                                                        tint = Color(0xFFA8C7FA),
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                val reasoningLevels = viewModel.activeReasoningLevels()
                                if (reasoningLevels.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Reasoning",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF9AA0A6)
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            reasoningLevels.forEach { level ->
                                                val isChosen = level.equals(viewModel.reasoningEffort, ignoreCase = true)
                                                Surface(
                                                    onClick = { viewModel.reasoningEffort = level },
                                                    shape = CircleShape,
                                                    color = if (isChosen) Color(0xFF1B3A6B) else Color(0xFF141518)
                                                ) {
                                                    Text(
                                                        text = level,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isChosen) Color(0xFFA8C7FA) else Color(0xFFBDC1C6),
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (viewModel.activeModel?.supportsTools == true) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.enableTools = !viewModel.enableTools }
                                            .padding(horizontal = 14.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Tools",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFE3E3E3)
                                        )
                                        Switch(
                                            checked = viewModel.enableTools,
                                            onCheckedChange = { viewModel.enableTools = it },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color(0xFFA8C7FA),
                                                checkedTrackColor = Color(0xFF1B3A6B),
                                                uncheckedThumbColor = Color(0xFF8E918F),
                                                uncheckedTrackColor = Color(0xFF232426)
                                            )
                                        )
                                    }

                                    if (viewModel.enableTools) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { viewModel.setSandboxEnabled(!viewModel.enableSandbox) }
                                                .padding(horizontal = 14.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(
                                                    text = "Sandbox",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color(0xFFE3E3E3)
                                                )
                                                Text(
                                                    text = if (viewModel.enableSandbox) "Alpine Linux (proot)" else "No Sandbox (/system/bin/sh)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF8E918F)
                                                )
                                            }
                                            Switch(
                                                checked = viewModel.enableSandbox,
                                                onCheckedChange = { viewModel.setSandboxEnabled(it) },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = Color(0xFFA8C7FA),
                                                    checkedTrackColor = Color(0xFF1B3A6B),
                                                    uncheckedThumbColor = Color(0xFF8E918F),
                                                    uncheckedTrackColor = Color(0xFF232426)
                                                )
                                            )
                                        }

                                        if (viewModel.enableSandbox) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { viewModel.setMountAndroidDirsEnabled(!viewModel.mountAndroidDirs) }
                                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                    Text(
                                                        text = "Mount Android Dirs",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = Color(0xFFE3E3E3)
                                                    )
                                                    Text(
                                                        text = if (viewModel.mountAndroidDirs) "Storage mounted in /mnt" else "Isolated (/mnt empty)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color(0xFF8E918F)
                                                    )
                                                }
                                                Switch(
                                                    checked = viewModel.mountAndroidDirs,
                                                    onCheckedChange = { viewModel.setMountAndroidDirsEnabled(it) },
                                                    colors = SwitchDefaults.colors(
                                                        checkedThumbColor = Color(0xFFA8C7FA),
                                                        checkedTrackColor = Color(0xFF1B3A6B),
                                                        uncheckedThumbColor = Color(0xFF8E918F),
                                                        uncheckedTrackColor = Color(0xFF232426)
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                )
            }
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0x66000000),
                                Color(0xD9000000),
                                Color(0xFF000000)
                            )
                        )
                    )
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(36.dp),
                    color = Color(0xFF1E1F20),
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.94f)
                        .heightIn(min = 64.dp, max = 260.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 8.dp)
                    ) {
                        if (attachedImages.isNotEmpty()) {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 6.dp, end = 6.dp, bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(attachedImages) { index, (_, thumb) ->
                                    Box(modifier = Modifier.size(58.dp)) {
                                        Image(
                                            bitmap = thumb,
                                            contentDescription = "Attached image",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(2.dp)
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xCC000000))
                                                .clickable { attachedImages.removeAt(index) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Lucide.X,
                                                contentDescription = "Remove image",
                                                tint = Color(0xFFE3E3E3),
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            if (viewModel.activeModel?.isMultimodal == true) {
                                IconButton(
                                    onClick = { imagePicker.launch("image/*") },
                                    modifier = Modifier
                                        .padding(bottom = 8.dp)
                                        .size(40.dp)
                                ) {
                                    Icon(
                                        Lucide.Plus,
                                        contentDescription = "Attach image",
                                        tint = Color(0xFFE3E3E3),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            TextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = {
                                    Text(
                                        "Ask LocalAI...",
                                        color = Color(0xFF8E918F)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp, max = 164.dp),
                                singleLine = false,
                                maxLines = 6,
                                colors = TextFieldDefaults.colors(
                                    focusedTextColor = Color(0xFFE3E3E3),
                                    unfocusedTextColor = Color(0xFFE3E3E3),
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    disabledContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    disabledIndicatorColor = Color.Transparent
                                )
                            )
                            FilledIconButton(
                                onClick = {
                                    if (viewModel.isGenerating) {
                                        viewModel.stopGeneration()
                                    } else {
                                        val imgs = attachedImages.map { it.first }
                                        viewModel.sendPrompt(inputText, imgs)
                                        inputText = ""
                                        attachedImages.clear()
                                    }
                                },
                                enabled = viewModel.isGenerating || inputText.isNotBlank() || attachedImages.isNotEmpty(),
                                colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
                                    containerColor = Color(0xFF1B3A6B),
                                    contentColor = Color(0xFFA8C7FA),
                                    disabledContainerColor = Color(0xFF2B2D30),
                                    disabledContentColor = Color(0xFF6E7175)
                                ),
                                modifier = Modifier
                                    .padding(bottom = 6.dp)
                                    .size(44.dp)
                            ) {
                                if (viewModel.isGenerating) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(Color(0xFFA8C7FA))
                                    )
                                } else {
                                    Icon(
                                        Lucide.ArrowUp,
                                        contentDescription = "Send",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            if (viewModel.messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Lucide.Sparkles,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "LocalAI Ready",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = viewModel.activeApi?.let { "Using ${it.name}" } ?: "Open drawer → Settings to add an API",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = innerPadding.calculateBottomPadding() + 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = viewModel.messages,
                        key = { it.id },
                        contentType = { msg -> "${msg.role}_${msg.isError}_${msg.id == viewModel.streamingMessageId}" }
                    ) { message ->
                        MessageBubble(
                            message = message,
                            conversationId = viewModel.activeConversationId,
                            isStreaming = message.id == viewModel.streamingMessageId,
                            isLastMessage = message.id == viewModel.messages.lastOrNull()?.id,
                            enableReasoning = viewModel.enableReasoning,
                            isExpanded = expandedMessageId == message.id,
                            onToggle = {
                                expandedMessageId = if (expandedMessageId == message.id) null else message.id
                            },
                            onCopy = {
                                clipboard.setText(AnnotatedString(message.content))
                                expandedMessageId = null
                            },
                            onEdit = {
                                editingMessage = message
                                expandedMessageId = null
                            },
                            onRegen = {
                                viewModel.regenerateFromMessage(message.id)
                                expandedMessageId = null
                            },
                            onFollowupClick = { prompt ->
                                expandedMessageId = null
                                viewModel.sendPrompt(prompt)
                            }
                        )
                    }
                }
            }
        }
    }
    }

    editingMessage?.let { msg ->
        var draft by remember(msg.id) { mutableStateOf(msg.content) }
        AlertDialog(
            containerColor = Color(0xFF121316),
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit Message", color = Color(0xFFE3E3E3)) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 10,
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFFE3E3E3),
                        unfocusedTextColor = Color(0xFFE3E3E3),
                        focusedBorderColor = Color(0xFF3A4254),
                        unfocusedBorderColor = Color(0xFF232426)
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.editMessage(msg.id, draft)
                        editingMessage = null
                    }
                ) {
                    Text("Save", color = Color(0xFFA8C7FA))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) {
                    Text("Cancel", color = Color(0xFF8E918F))
                }
            }
        )
    }

    renamingConv?.let { conv ->
        var titleDraft by remember(conv.id) { mutableStateOf(conv.title) }
        AlertDialog(
            containerColor = Color(0xFF121316),
            onDismissRequest = { renamingConv = null },
            title = { Text("Rename Chat", color = Color(0xFFE3E3E3)) },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFFE3E3E3),
                        unfocusedTextColor = Color(0xFFE3E3E3),
                        focusedBorderColor = Color(0xFF3A4254),
                        unfocusedBorderColor = Color(0xFF232426)
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameConversation(conv.id, titleDraft)
                        renamingConv = null
                    }
                ) {
                    Text("Save", color = Color(0xFFA8C7FA))
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingConv = null }) {
                    Text("Cancel", color = Color(0xFF8E918F))
                }
            }
        )
    }

    AnimatedVisibility(
        visible = showSettings,
        enter = slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(220)),
        exit = slideOutHorizontally(tween(220)) { it / 3 } + fadeOut(tween(180))
    ) {
        SettingsScreen(
            viewModel = viewModel,
            onBack = { showSettings = false }
        )
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MessageBubble(
    message: ChatMessage,
    conversationId: Long,
    isStreaming: Boolean,
    isLastMessage: Boolean,
    enableReasoning: Boolean,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onRegen: () -> Unit,
    onFollowupClick: (String) -> Unit
) {
    val isUser = message.role == "user"
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggle
            ),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            if (message.imagesBase64.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = message.imagesBase64,
                        contentType = { "sent_thumb" }
                    ) { b64 ->
                        val bmp = remember(b64) { ThumbnailCache.get(b64) }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = "Sent image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(88.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                    }
                }
            }
            if (message.content.isNotBlank()) {
                var isUserTextExpanded by remember(message.id) { mutableStateOf(false) }
                var isLongUserText by remember(message.id, message.content) { mutableStateOf(false) }
                val expandChevronRot = animateFloatAsState(
                    targetValue = if (isUserTextExpanded) 180f else 0f,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                    label = "userExpandRot"
                )

                Surface(
                    color = Color(0xFF1E1F20),
                    contentColor = Color(0xFFE3E3E3),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .widthIn(max = 310.dp)
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = 0.85f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                ) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = if (isUserTextExpanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { res ->
                                if (res.hasVisualOverflow) isLongUserText = true
                            },
                            modifier = Modifier.padding(
                                end = if (isLongUserText && !isUserTextExpanded) 34.dp else 0.dp,
                                bottom = if (isLongUserText && isUserTextExpanded) 28.dp else 0.dp
                            )
                        )
                        if (isLongUserText) {
                            Surface(
                                onClick = { isUserTextExpanded = !isUserTextExpanded },
                                shape = CircleShape,
                                color = Color(0xFF2B2D32),
                                modifier = Modifier.align(Alignment.BottomEnd)
                            ) {
                                Icon(
                                    Lucide.ChevronDown,
                                    contentDescription = if (isUserTextExpanded) "Collapse" else "Expand",
                                    tint = Color(0xFFA8C7FA),
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .size(14.dp)
                                        .graphicsLayer {
                                            rotationZ = expandChevronRot.value
                                        }
                                )
                            }
                        }
                    }
                }
            }
        } else if (message.isError) {
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            )
        } else if (isStreaming && message.content.isEmpty()) {
            if (enableReasoning) {
                ThinkingIndicator(
                    thinking = message.thinking,
                    toolLogs = message.toolLogs,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                )
            } else {
                ThreeDotsCrossingLoader(
                    modifier = Modifier
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .size(28.dp)
                )
                if (message.toolLogs.isNotEmpty()) {
                    ReasoningBuffer(
                        thinking = "",
                        toolLogs = message.toolLogs,
                        autoScroll = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
            }
        } else {
            val hasThinking = enableReasoning && message.thinking.isNotBlank()
            val hasTools = message.toolLogs.isNotEmpty()
            if (hasThinking || hasTools) {
                var showThought by remember(message.id) { mutableStateOf(false) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    val thoughtLabel = buildString {
                        if (hasThinking) {
                            append(if (showThought) "Hide thought" else "Thought")
                            if (message.thoughtSeconds > 0) append(" • ${message.thoughtSeconds}s")
                            if (hasTools) {
                                val n = message.toolLogs.size
                                append(" • $n ${if (n == 1) "tool" else "tools"}")
                            }
                        } else {
                            val n = message.toolLogs.size
                            append(if (showThought) "Hide tools" else "$n ${if (n == 1) "tool" else "tools"}")
                        }
                    }
                    Text(
                        text = thoughtLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF6E7175),
                        modifier = Modifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { showThought = !showThought }
                            .padding(vertical = 4.dp)
                    )
                    AnimatedVisibility(visible = showThought) {
                        ReasoningBuffer(
                            thinking = if (hasThinking) message.thinking else "",
                            toolLogs = message.toolLogs,
                            autoScroll = false,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                }
            }
            MarkdownLatexText(
                markdown = message.content,
                isStreaming = isStreaming,
                conversationId = conversationId,
                onTap = onToggle,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }

        AnimatedVisibility(visible = isExpanded) {
            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onCopy, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Lucide.Copy,
                        contentDescription = "Copy",
                        tint = Color(0xFF8E918F),
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Lucide.Pencil,
                        contentDescription = "Edit",
                        tint = Color(0xFF8E918F),
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = onRegen, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Lucide.RotateCcw,
                        contentDescription = "Regenerate",
                        tint = Color(0xFF8E918F),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (!isUser && isLastMessage && !isStreaming && !message.isError && message.followups.isNotEmpty()) {
            val followupFont = remember {
                androidx.compose.ui.text.font.FontFamily(
                    androidx.compose.ui.text.font.Font(
                        com.shado.localai.R.font.ubuntu_mono_nerd_bold,
                        androidx.compose.ui.text.font.FontWeight.Bold
                    )
                )
            }
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, start = 4.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                message.followups.forEach { prompt ->
                    Surface(
                        onClick = { onFollowupClick(prompt) },
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1E1F20)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Canvas(modifier = Modifier.size(13.dp)) {
                                val sw = 1.8.dp.toPx()
                                val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                val p = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(size.width * 0.2f, size.height * 0.16f)
                                    lineTo(size.width * 0.2f, size.height * 0.62f)
                                    lineTo(size.width * 0.82f, size.height * 0.62f)
                                    moveTo(size.width * 0.58f, size.height * 0.38f)
                                    lineTo(size.width * 0.82f, size.height * 0.62f)
                                    lineTo(size.width * 0.58f, size.height * 0.86f)
                                }
                                drawPath(p, color = Color(0xFF8E918F), style = stroke)
                            }
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = followupFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color(0xFFE3E3E3)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThinkingIndicator(
    thinking: String,
    toolLogs: List<ToolLogEntry>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThreeDotsCrossingLoader(modifier = Modifier.size(28.dp))
            ShimmerThinkingText()
        }
        if (thinking.isNotBlank() || toolLogs.isNotEmpty()) {
            ReasoningBuffer(thinking = thinking, toolLogs = toolLogs, autoScroll = true)
        }
    }
}

@Composable
private fun ShimmerThinkingText() {
    val transition = rememberInfiniteTransition(label = "thinkingShimmer")
    val shimmerXState = transition.animateFloat(
        initialValue = -180f,
        targetValue = 420f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerX"
    )

    Text(
        text = "Thinking",
        style = MaterialTheme.typography.titleSmall,
        color = Color(0xFF6E7175),
        modifier = Modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val x = shimmerXState.value
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFFFFFFF),
                            Color.Transparent
                        ),
                        start = Offset(x, 0f),
                        end = Offset(x + 140f, 0f)
                    ),
                    blendMode = BlendMode.SrcAtop
                )
            }
    )
}

private sealed interface ReasoningTimelineItem {
    data class TextPart(val text: String) : ReasoningTimelineItem
    data class ToolPart(val entry: ToolLogEntry) : ReasoningTimelineItem
}

@Composable
private fun ReasoningBuffer(
    thinking: String,
    toolLogs: List<ToolLogEntry>,
    autoScroll: Boolean,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val items = remember(thinking, toolLogs, autoScroll) {
        val trimStart = if (autoScroll && thinking.length > 4000) {
            val cut = thinking.indexOf('\n', thinking.length - 4000)
            if (cut > 0) cut + 1 else (thinking.length - 4000)
        } else {
            0
        }
        val visibleText = if (trimStart > 0) thinking.substring(trimStart) else thinking

        if (toolLogs.isEmpty()) {
            if (visibleText.isNotBlank()) listOf(ReasoningTimelineItem.TextPart(visibleText)) else emptyList()
        } else {
            val out = mutableListOf<ReasoningTimelineItem>()
            var cursor = 0
            for (entry in toolLogs) {
                if (entry.thinkOffset >= 0 && entry.thinkOffset < trimStart) continue
                val relOffset = if (entry.thinkOffset < 0) 0 else (entry.thinkOffset - trimStart).coerceIn(cursor, visibleText.length)
                if (relOffset > cursor) {
                    val slice = visibleText.substring(cursor, relOffset).trim()
                    if (slice.isNotEmpty()) out.add(ReasoningTimelineItem.TextPart(slice))
                }
                out.add(ReasoningTimelineItem.ToolPart(entry))
                cursor = relOffset
            }
            if (cursor < visibleText.length) {
                val tail = visibleText.substring(cursor).trim()
                if (tail.isNotEmpty()) out.add(ReasoningTimelineItem.TextPart(tail))
            }
            out
        }
    }

    if (autoScroll) {
        LaunchedEffect(scrollState.maxValue) {
            scrollState.animateScrollTo(
                value = scrollState.maxValue,
                animationSpec = tween(durationMillis = 120, easing = LinearEasing)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 266.dp) // ~14 lines
            .drawBehind {
                drawLine(
                    color = Color(0xFF3A4254),
                    start = Offset(7.dp.toPx(), 2.dp.toPx()),
                    end = Offset(7.dp.toPx(), size.height - 2.dp.toPx()),
                    strokeWidth = 2.dp.toPx()
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState, enabled = !autoScroll)
                .padding(vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.forEach { item ->
                when (item) {
                    is ReasoningTimelineItem.TextPart -> {
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF8E918F),
                            modifier = Modifier.padding(start = 20.dp)
                        )
                    }
                    is ReasoningTimelineItem.ToolPart -> {
                        val entry = item.entry
                        var expanded by remember(entry) { mutableStateOf(false) }
                        val hasBody = !autoScroll && (entry.detail.isNotBlank() || entry.output.isNotBlank())
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clickable(
                                        enabled = hasBody,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { expanded = !expanded }
                                    .padding(vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier.width(20.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Icon(
                                        when (entry.icon) {
                                            "globe" -> Lucide.Globe
                                            "clock" -> Lucide.Clock
                                            else -> Lucide.Terminal
                                        },
                                        contentDescription = null,
                                        tint = Color(0xFFA8C7FA),
                                        modifier = Modifier
                                            .offset(x = 0.5.dp)
                                            .background(Color.Black)
                                            .padding(vertical = 1.dp)
                                            .size(13.dp)
                                    )
                                }
                                Text(
                                    text = entry.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFC4C7C5),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (hasBody) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        Lucide.ChevronDown,
                                        contentDescription = if (expanded) "Collapse" else "Expand",
                                        tint = Color(0xFF6E7175),
                                        modifier = Modifier
                                            .size(12.dp)
                                            .graphicsLayer { rotationZ = if (expanded) 180f else 0f }
                                    )
                                }
                            }
                            val isLiveRunning = autoScroll && entry.label.startsWith("Running ") && entry.output.isNotBlank()
                            if (isLiveRunning) {
                                val tailLines = remember(entry.output) {
                                    entry.output.lines().takeLast(5).joinToString("\n")
                                }
                                Text(
                                    text = tailLines,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF8E918F),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp, top = 2.dp, bottom = 4.dp)
                                )
                            }
                            AnimatedVisibility(visible = expanded && hasBody) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp, top = 2.dp, bottom = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (entry.detail.isNotBlank()) {
                                        Text(
                                            text = entry.detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFE3E3E3)
                                        )
                                    }
                                    if (entry.output.isNotBlank()) {
                                        Text(
                                            text = entry.output,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF8E918F)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF000000),
                            Color(0xCC000000),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xCC000000),
                            Color(0xFF000000)
                        )
                    )
                )
        )
    }
}

@Composable
private fun ThreeDotsCrossingLoader(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "dotsLoader")
    val uState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "u"
    )
    val vx = remember { FloatArray(3) }
    val vy = remember { FloatArray(3) }
    val lx = remember { FloatArray(3) }

    fun easeInOut(t: Float): Float =
        if (t < 0.5f) 2f * t * t else 1f - (-2f * t + 2f) * (-2f * t + 2f) / 2f

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    Canvas(modifier = modifier) {
        val u = uState.value
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.27f
        val baseDotR = size.minDimension * 0.085f

        vx[0] = 0f; vx[1] = r * 0.866f; vx[2] = -r * 0.866f
        vy[0] = -r; vy[1] = r * 0.5f; vy[2] = r * 0.5f
        lx[0] = -r; lx[1] = 0f; lx[2] = r

        for (i in 0 until 3) {
            var x: Float
            var y: Float
            var scale = 1f
            var alpha = 1f

            if (u < 0.34f) {
                val p = (u / 0.34f) * 3f
                val step = p.toInt().coerceAtMost(2)
                val f = easeInOut(p - step)
                val fromIdx = (i + step) % 3
                val toIdx = (i + step + 1) % 3
                x = lerp(vx[fromIdx], vx[toIdx], f)
                y = lerp(vy[fromIdx], vy[toIdx], f)
                val s = kotlin.math.sin(Math.PI * f).toFloat()
                scale = 1f - 0.14f * s
                alpha = 0.78f + 0.22f * (1f - s)
            } else if (u < 0.64f) {
                val q = (u - 0.34f) / 0.30f
                val k = kotlin.math.cos(2.0 * Math.PI * q).toFloat()
                x = vx[i] * k
                y = vy[i] * k
                val dist = kotlin.math.abs(k)
                scale = 0.68f + 0.32f * dist
                alpha = 0.6f + 0.4f * dist
            } else {
                val w = (u - 0.64f) / 0.36f
                val blend = when {
                    w < 0.2f -> easeInOut(w / 0.2f)
                    w > 0.8f -> easeInOut((1f - w) / 0.2f)
                    else -> 1f
                }
                val baseX = lerp(vx[i], lx[i], blend)
                val baseY = lerp(vy[i], 0f, blend)
                val amp = r * 0.54f * blend
                val wave = kotlin.math.sin(w * Math.PI * 4.0 - i * 0.9).toFloat()
                x = baseX
                y = baseY + wave * amp
                scale = 0.9f + 0.12f * kotlin.math.abs(wave)
                alpha = 0.8f + 0.2f * (1f - kotlin.math.abs(wave) * 0.5f)
            }

            drawCircle(
                color = Color.White.copy(alpha = alpha.coerceIn(0f, 1f)),
                radius = baseDotR * scale,
                center = Offset(cx + x, cy + y)
            )
        }
    }
}

private object ThumbnailCache {
    private val cache = LruCache<String, ImageBitmap>(24)

    fun get(b64: String): ImageBitmap? {
        val key = b64.hashCode().toString() + "_" + b64.length
        cache.get(key)?.let { return it }
        return runCatching {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            var sample = 1
            while (opts.outWidth / sample > 256 || opts.outHeight / sample > 256) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)?.asImageBitmap()?.also {
                cache.put(key, it)
            }
        }.getOrNull()
    }
}

private fun encodeImageUri(context: android.content.Context, uri: Uri): Pair<String, ImageBitmap>? {
    return runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: return null
        val maxDim = 1024
        val scale = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height, 1f)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt(), (raw.height * scale).toInt(), true)
        } else {
            raw
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        b64 to scaled.asImageBitmap()
    }.getOrNull()
}


