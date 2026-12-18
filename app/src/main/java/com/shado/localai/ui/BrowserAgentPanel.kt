package com.shado.localai.ui

import com.shado.localai.ui.theme.AppColors
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Stop
import com.shado.localai.ui.theme.appIcon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.ArrowUp
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Menu
import com.composables.icons.lucide.MessageCirclePlus
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.Square
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.X
import com.shado.localai.tools.browser.AgentChatEntry
import com.shado.localai.tools.browser.BrowserAgentManager
import com.shado.localai.tools.browser.BrowserAgentSession
import com.shado.localai.tools.browser.BrowserAgentState
import com.shado.localai.tools.browser.PendingAccessRequest
import com.shado.localai.tools.browser.PendingTabSwitch
import org.json.JSONObject

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BrowserAgentPanel(
    session: BrowserAgentSession?,
    isExpanded: Boolean,
    onToggleExpanded: (Boolean) -> Unit,
    onSendMessage: (String) -> Unit,
    onInterrupt: () -> Unit,
    agentCount: Int = 1,
    onRotateAgent: () -> Unit = {},
    onCreateAgent: (String) -> Unit = {},
    userAgents: List<BrowserAgentSession> = emptyList(),
    activeTabId: String? = null,
    pendingAccessRequest: PendingAccessRequest? = null,
    onResolveAccess: (String, Boolean) -> Unit = { _, _ -> },
    onSwitchTab: (String) -> Unit = {},
    onRebindAgentTab: (String, String) -> Unit = { _, _ -> },
    onDeleteAgents: (List<String>) -> Unit = {},
    onSelectAgent: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var dragOffset by remember { mutableStateOf(0f) }
    var msgInput by remember { mutableStateOf("") }
    var showAgentMenu by remember { mutableStateOf(false) }
    var expandedEntryId by remember(session?.agentId) { mutableStateOf<Long?>(null) }
    var editingEntry by remember(session?.agentId) { mutableStateOf<AgentChatEntry?>(null) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

    editingEntry?.let { entryToEdit ->
        if (session != null) {
            var editDraft by remember(entryToEdit.id) { mutableStateOf(entryToEdit.text) }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { editingEntry = null },
                containerColor = Color(0xFF14161B),
                title = { Text("Edit message", color = Color(0xFFF5F5F7), style = MaterialTheme.typography.titleMedium) },
                text = {
                    androidx.compose.material3.OutlinedTextField(
                        value = editDraft,
                        onValueChange = { editDraft = it },
                        minLines = 2,
                        maxLines = 6,
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color(0xFFF5F5F7),
                            unfocusedTextColor = Color(0xFFF5F5F7),
                            cursorColor = AppColors.accent,
                            focusedBorderColor = AppColors.accent,
                            unfocusedBorderColor = Color(0xFF2B2F3A)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            BrowserAgentManager.editAndRetryEntry(session.agentId, entryToEdit.id, editDraft)
                            editingEntry = null
                        },
                        enabled = editDraft.isNotBlank()
                    ) {
                        Text("Save", color = AppColors.accent, fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { editingEntry = null }) {
                        Text("Cancel", color = Color(0xFFA8ACB3))
                    }
                }
            )
        }
    }
    var pendingTabSwitch by remember { mutableStateOf<PendingTabSwitch?>(null) }
    LaunchedEffect(activeTabId, session?.agentId) {
        pendingTabSwitch = null
    }
    val selectedAgentIds = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    LaunchedEffect(isExpanded) {
        if (!isExpanded) {
            showAgentMenu = false
            selectedAgentIds.clear()
        }
    }
    val isRunning = session?.state == BrowserAgentState.EXECUTING ||
        session?.state == BrowserAgentState.PLANNING

    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val expandedHeight = if (imeOpen) 250.dp else 340.dp

    Surface(
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .then(if (isExpanded) Modifier.height(expandedHeight) else Modifier)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AnimatedVisibility(visible = isRunning) {
                LinearProgressIndicator(
                    color = Color(0xFF4C8DF6),
                    trackColor = Color(0xFF1A1D24),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // Drag handle + clean minimalist header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpanded(!isExpanded) }
                    .pointerInput(isExpanded) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragOffset < -24f) onToggleExpanded(true)
                                else if (dragOffset > 24f) onToggleExpanded(false)
                                dragOffset = 0f
                            },
                            onVerticalDrag = { _, delta -> dragOffset += delta }
                        )
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(32.dp)
                        .height(3.dp)
                        .background(Color(0xFF2B2F3A), CircleShape)
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isExpanded) {
                        IconButton(
                            onClick = { showAgentMenu = true },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = appIcon(Lucide.Menu, Icons.Rounded.Menu),
                                contentDescription = "Agents",
                                tint = Color(0xFFD0D4DC),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    if (session == null) {
                        if (!isExpanded) {
                            GeminiStarIcon(size = 18.dp)
                            Text(
                                text = "No agent assigned",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFF5F5F7)
                            )
                        } else {
                            Text(
                                text = "Browser Agent",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFF5F5F7)
                            )
                        }
                    } else if (isRunning && !isExpanded) {
                        val sec = ((session.finishedAtMs ?: System.currentTimeMillis()) - session.createdAtMs) / 1000.0
                        val goalHint = if (session.currentGoal.isNotBlank()) " · ${session.currentGoal}" else ""
                        val chatTitle = session.chatName.ifBlank { session.displayName }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = "${session.toolCallCount}t · ${String.format("%.1fs", sec)}$goalHint",
                                fontSize = 12.sp,
                                color = Color(0xFFF5F5F7),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color(0xFFF5F5F7))) {
                                        append(chatTitle)
                                    }
                                    append(" - ${session.displayName}")
                                },
                                fontSize = 10.sp,
                                color = Color(0xFFA8ACB3),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        val sec = ((session.finishedAtMs ?: System.currentTimeMillis()) - session.createdAtMs) / 1000.0
                        val chatTitle = session.chatName.ifBlank { session.displayName }
                        if (isExpanded) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = chatTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFF5F5F7),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (session.chatName.isNotBlank() && session.chatName != session.displayName) {
                                        session.displayName
                                    } else {
                                        session.currentGoal.ifBlank { session.tabId }
                                    },
                                    fontSize = 11.sp,
                                    color = Color(0xFFA8ACB3),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFF181A20)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    if (isRunning) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .background(AppColors.accent, CircleShape)
                                        )
                                    }
                                    Text(
                                        text = "${session.toolCallCount}t · ${String.format("%.1fs", sec)}",
                                        fontSize = 11.sp,
                                        color = if (isRunning) Color(0xFFF5F5F7) else Color(0xFFA8ACB3),
                                        maxLines = 1
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = chatTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFF5F5F7),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 170.dp)
                            )
                            Text(
                                text = "${session.toolCallCount}t · ${String.format("%.1fs", sec)}",
                                fontSize = 11.sp,
                                color = if (isRunning) Color(0xFFF5F5F7) else Color(0xFF9EA3AA),
                                maxLines = 1
                            )
                        }
                    }
                    if (!isRunning && !isExpanded) {
                        Spacer(Modifier.weight(1f))
                    }
                    if (isRunning && !isExpanded) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = AppColors.accent,
                            modifier = Modifier
                                .height(28.dp)
                                .clickable { onInterrupt() }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .background(Color(0xFFFFFFFF), RoundedCornerShape(2.dp))
                                )
                                Text(
                                    text = "Stop",
                                    color = Color(0xFF061326),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            if (isExpanded) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(0xFF1A1D24))
                )
                Spacer(Modifier.height(6.dp))

                val listState = androidx.compose.foundation.lazy.rememberLazyListState()
                val lastEntry = session?.messages?.lastOrNull()
                LaunchedEffect(
                    session?.messages?.size,
                    lastEntry?.text?.length,
                    lastEntry?.toolLogs?.size,
                    lastEntry?.thinking?.length
                ) {
                    val count = session?.messages?.size ?: 0
                    if (count > 0 && (isRunning || (listState.firstVisibleItemIndex >= count - 3))) {
                        listState.animateScrollToItem(count - 1)
                    }
                }

                if (session == null) {
                    var starCentered by remember { mutableStateOf(false) }
                    LaunchedEffect(isExpanded) {
                        starCentered = isExpanded
                    }
                    val starOffsetX by animateDpAsState(
                        targetValue = if (starCentered) 0.dp else (-120).dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "starOffsetX"
                    )
                    val starOffsetY by animateDpAsState(
                        targetValue = if (starCentered) 0.dp else (-90).dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "starOffsetY"
                    )
                    val starScale by animateFloatAsState(
                        targetValue = if (starCentered) 1f else 0.45f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "starScale"
                    )
                    val assignAlpha by animateFloatAsState(
                        targetValue = if (starCentered) 1f else 0f,
                        animationSpec = tween(durationMillis = 280, delayMillis = 240),
                        label = "assignLabelAlpha"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.clickable {
                                msgInput = ""
                                onCreateAgent("")
                            }
                        ) {
                            GeminiStarIcon(
                                size = 44.dp,
                                modifier = Modifier
                                    .offset(x = starOffsetX, y = starOffsetY)
                                    .graphicsLayer {
                                        scaleX = starScale
                                        scaleY = starScale
                                    }
                            )
                            Text(
                                text = "Assign agent",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFA8C7FA),
                                modifier = Modifier.alpha(assignAlpha)
                            )
                        }
                    }
                } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (session.messages.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.Center)
                                .padding(bottom = 52.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "What's next?",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFF5F5F7)
                            )
                        }
                    } else {
                        androidx.compose.foundation.lazy.LazyColumn(
                            state = listState,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                top = 14.dp,
                                bottom = 72.dp
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                    items(session.messages.size) { idx ->
                        val entry = session.messages[idx]
                        val fromSubagent = entry.sender == session.agentId
                        val isEntryExpanded = expandedEntryId == entry.id
                        if (!fromSubagent) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.End
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color(0xFF1E1F20),
                                    modifier = Modifier
                                        .widthIn(max = 260.dp)
                                        .clickable {
                                            expandedEntryId = if (isEntryExpanded) null else entry.id
                                        }
                                ) {
                                    Text(
                                        text = entry.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFF5F5F7),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                                AnimatedVisibility(visible = isEntryExpanded) {
                                    Row(
                                        modifier = Modifier.padding(top = 2.dp),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(entry.text))
                                                expandedEntryId = null
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Lucide.Copy, contentDescription = "Copy", tint = Color(0xFFA8ACB3), modifier = Modifier.size(15.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                editingEntry = entry
                                                expandedEntryId = null
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Lucide.Pencil, contentDescription = "Edit", tint = Color(0xFFA8ACB3), modifier = Modifier.size(15.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                BrowserAgentManager.retryEntry(session.agentId, entry.id)
                                                expandedEntryId = null
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Lucide.RotateCcw, contentDescription = "Retry", tint = Color(0xFFA8ACB3), modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedEntryId = if (isEntryExpanded) null else entry.id
                                    },
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                    if (entry.thinking.isNotBlank() || (entry.isStreaming && entry.text.isBlank() && entry.toolLogs.isEmpty())) {
                                        var thoughtExpanded by remember(entry.id) { mutableStateOf(false) }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.clickable { thoughtExpanded = !thoughtExpanded }
                                        ) {
                                            Text(
                                                text = if (entry.isStreaming && entry.text.isBlank()) {
                                                    "Thinking..."
                                                } else if (entry.thoughtSeconds > 0) {
                                                    "Thought for ${entry.thoughtSeconds}s"
                                                } else {
                                                    "Thought"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF9EA3AA)
                                            )
                                            Icon(
                                                imageVector = if (thoughtExpanded) appIcon(Lucide.ChevronDown, Icons.Rounded.ExpandMore) else appIcon(Lucide.ChevronRight, Icons.Rounded.ChevronRight),
                                                contentDescription = null,
                                                tint = Color(0xFF9EA3AA),
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                        if (thoughtExpanded && entry.thinking.isNotBlank()) {
                                            Text(
                                                text = entry.thinking.trim(),
                                                color = Color(0xFF9AA0A6),
                                                fontSize = 11.sp,
                                                lineHeight = 15.sp,
                                                modifier = Modifier.padding(start = 8.dp, bottom = 2.dp)
                                            )
                                        }
                                    }

                                    if (entry.text.isNotBlank()) {
                                        MarkdownLatexText(
                                            markdown = entry.text,
                                            isStreaming = entry.isStreaming,
                                            useGeminiStyle = true,
                                            conversationId = 0L,
                                            onOpenArtifact = { _, _ -> },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    if (entry.toolLogs.isNotEmpty()) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 2.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            entry.toolLogs.forEach { tlog ->
                                                var expanded by remember(tlog.label, tlog.detail) { mutableStateOf(false) }
                                                val toolName = tlog.label.removePrefix("Browser ")
                                                val cleanDetail = remember(toolName, tlog.detail) {
                                                    formatCompactToolDetail(toolName, tlog.detail)
                                                }
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { expanded = !expanded }
                                                        .padding(vertical = 1.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = appIcon(Lucide.Globe, Icons.Rounded.Language),
                                                            contentDescription = null,
                                                            tint = Color(0xFF8AB4F8),
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                        Text(
                                                            text = toolName,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color(0xFFD2E3FC)
                                                        )
                                                        if (cleanDetail.isNotBlank()) {
                                                            Text(
                                                                text = cleanDetail,
                                                                color = Color(0xFF9EA3AA),
                                                                fontSize = 11.sp,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                        }
                                                    }
                                                    if (expanded && tlog.output.isNotBlank()) {
                                                        Text(
                                                            text = tlog.output,
                                                            color = Color(0xFF9AA0A6),
                                                            fontSize = 10.sp,
                                                            lineHeight = 14.sp,
                                                            modifier = Modifier.padding(start = 18.dp, top = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    AnimatedVisibility(visible = isEntryExpanded && !entry.isStreaming) {
                                        Row(
                                            modifier = Modifier.padding(top = 2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            IconButton(
                                                onClick = {
                                                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(entry.text))
                                                    expandedEntryId = null
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Lucide.Copy, contentDescription = "Copy", tint = Color(0xFFA8ACB3), modifier = Modifier.size(15.dp))
                                            }
                                            IconButton(
                                                onClick = {
                                                    editingEntry = entry
                                                    expandedEntryId = null
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Lucide.Pencil, contentDescription = "Edit", tint = Color(0xFFA8ACB3), modifier = Modifier.size(15.dp))
                                            }
                                            IconButton(
                                                onClick = {
                                                    BrowserAgentManager.retryEntry(session.agentId, entry.id)
                                                    expandedEntryId = null
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Lucide.RotateCcw, contentDescription = "Retry", tint = Color(0xFFA8ACB3), modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(18.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF0A0B0E), Color.Transparent)
                                    )
                                )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(80.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color(0xFF0A0B0E).copy(alpha = 0.88f),
                                        Color(0xFF0A0B0E)
                                    )
                                )
                            )
                    )
                    val mismatchBoundTabId = if (
                        session != null &&
                        activeTabId != null &&
                        session.tabId.isNotBlank() &&
                        session.tabId != activeTabId
                    ) {
                        session.tabId
                    } else {
                        null
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (pendingAccessRequest != null) {
                            AgentInlinePromptCard(
                                title = "Let ${pendingAccessRequest.requesterChatName} access this agent?",
                                subtitle = pendingAccessRequest.agentName,
                                onNo = { onResolveAccess(pendingAccessRequest.requestId, false) },
                                onYes = { onResolveAccess(pendingAccessRequest.requestId, true) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (pendingTabSwitch != null || mismatchBoundTabId != null) {
                            val req = pendingTabSwitch
                            val boundId = req?.targetTabId ?: mismatchBoundTabId.orEmpty()
                            val boundLabel = (req?.targetTabTitle?.ifBlank { req.targetTabUrl }
                                ?: session.tabTitle.ifBlank { session.tabUrl })
                                .ifBlank { boundId }
                            AgentInlinePromptCard(
                                title = "Bind ${session.displayName} to this tab?",
                                subtitle = "Currently on $boundLabel",
                                noLabel = "No · Open tab",
                                yesLabel = "Yes · Bind here",
                                onNo = {
                                    onSwitchTab(boundId)
                                    pendingTabSwitch = null
                                },
                                onYes = {
                                    if (activeTabId != null) {
                                        onRebindAgentTab(session.agentId, activeTabId)
                                    }
                                    pendingTabSwitch = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFF181A20),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                        ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            val agentInputStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = Color(0xFFF5F5F7),
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
                            )
                            BasicTextField(
                                value = msgInput,
                                onValueChange = { msgInput = it },
                                singleLine = false,
                                maxLines = 6,
                                cursorBrush = SolidColor(Color(0xFFA8C7FA)),
                                textStyle = agentInputStyle,
                                decorationBox = { inner ->
                                    Box(
                                        contentAlignment = Alignment.CenterStart,
                                        modifier = Modifier
                                            .heightIn(min = 40.dp)
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        if (msgInput.isEmpty()) {
                                            Text(
                                                "Message ${session.displayName}...",
                                                style = agentInputStyle,
                                                color = Color(0xFFA8ACB3)
                                            )
                                        }
                                        inner()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .padding(end = 2.dp)
                                    .height(40.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isRunning) AppColors.accent
                                    else if (msgInput.isNotBlank()) AppColors.accent
                                    else Color(0xFF2B2D31),
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clickable {
                                            if (isRunning) {
                                                onInterrupt()
                                            } else {
                                                val msg = msgInput.trim()
                                                if (msg.isNotEmpty()) {
                                                    onSendMessage(msg)
                                                    msgInput = ""
                                                }
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isRunning) {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .background(Color(0xFFFFFFFF), RoundedCornerShape(2.dp))
                                            )
                                        } else {
                                            Icon(
                                                imageVector = appIcon(Lucide.ArrowUp, Icons.Rounded.ArrowUpward),
                                                contentDescription = "Send",
                                                tint = if (msgInput.isNotBlank()) Color(0xFF131314)
                                                else Color(0xFFA8ACB3),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
                }
            }
        }
        }
        if (pendingAccessRequest != null && (!isExpanded || session == null)) {
            AgentInlinePromptCard(
                title = "Let ${pendingAccessRequest.requesterChatName} access this agent?",
                subtitle = pendingAccessRequest.agentName,
                onNo = { onResolveAccess(pendingAccessRequest.requestId, false) },
                onYes = { onResolveAccess(pendingAccessRequest.requestId, true) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        } else if (!isExpanded && session != null && activeTabId != null &&
            session.tabId.isNotBlank() && session.tabId != activeTabId
        ) {
            val boundId = session.tabId
            val boundLabel = session.tabTitle.ifBlank { session.tabUrl }.ifBlank { boundId }
            AgentInlinePromptCard(
                title = "Bind ${session.displayName} to this tab?",
                subtitle = "Currently on $boundLabel",
                noLabel = "No · Open tab",
                yesLabel = "Yes · Bind here",
                onNo = {
                    onSwitchTab(boundId)
                    pendingTabSwitch = null
                },
                onYes = {
                    onRebindAgentTab(session.agentId, activeTabId)
                    pendingTabSwitch = null
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
        if (isExpanded && showAgentMenu) {
            Column(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color(0xFF0A0B0E))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                val selectionMode = selectedAgentIds.isNotEmpty()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (selectionMode) selectedAgentIds.clear()
                            else showAgentMenu = false
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = appIcon(Lucide.X, Icons.Rounded.Close),
                            contentDescription = if (selectionMode) "Cancel Selection" else "Close",
                            tint = Color(0xFFD0D4DC),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = if (selectionMode) "${selectedAgentIds.size} selected" else "Agents",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF5F5F7)
                    )
                    Spacer(Modifier.weight(1f))
                    if (selectionMode) {
                        IconButton(
                            onClick = {
                                onDeleteAgents(selectedAgentIds.toList())
                                selectedAgentIds.clear()
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = appIcon(Lucide.Trash2, Icons.Rounded.Delete),
                                contentDescription = "Delete Selected",
                                tint = Color(0xFFF28B82),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                showAgentMenu = false
                                msgInput = ""
                                onCreateAgent("")
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = appIcon(Lucide.MessageCirclePlus, Icons.Rounded.AddComment),
                                contentDescription = "New Chat",
                                tint = Color(0xFFD0D4DC),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (userAgents.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No agent chats yet",
                            fontSize = 12.sp,
                            color = Color(0xFF9EA3AA)
                        )
                    }
                } else {
                    androidx.compose.foundation.lazy.LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(userAgents.size, key = { userAgents[it].agentId }) { idx ->
                            val item = userAgents[idx]
                            val selected = item.agentId == session?.agentId
                            val isChecked = selectedAgentIds.contains(item.agentId)
                            val title = item.chatName.ifBlank {
                                item.currentGoal.takeIf { it.isNotBlank() && it != "Assigned task" }
                                    ?: item.displayName
                            }
                            val rightTag = if (item.tabTitle.isNotBlank()) {
                                "${item.tabTitle.take(12)} · ${item.displayName}"
                            } else {
                                item.displayName
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        when {
                                            isChecked -> Color(0xFF282026)
                                            selected -> Color(0xFF191D26)
                                            else -> Color.Transparent
                                        },
                                        RoundedCornerShape(8.dp)
                                    )
                                    .combinedClickable(
                                        onClick = {
                                            if (selectionMode) {
                                                if (isChecked) selectedAgentIds.remove(item.agentId)
                                                else selectedAgentIds.add(item.agentId)
                                            } else {
                                                onSelectAgent(item.agentId)
                                                showAgentMenu = false
                                                if (item.tabId.isNotBlank() && item.tabId != activeTabId) {
                                                    pendingTabSwitch = PendingTabSwitch(
                                                        targetTabId = item.tabId,
                                                        targetTabTitle = item.tabTitle,
                                                        targetTabUrl = item.tabUrl
                                                    )
                                                }
                                            }
                                        },
                                        onLongClick = {
                                            if (isChecked) selectedAgentIds.remove(item.agentId)
                                            else selectedAgentIds.add(item.agentId)
                                        }
                                    )
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GeminiStarIcon(size = 13.dp)
                                Text(
                                    text = title,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected || isChecked) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isChecked) Color(0xFFF28B82) else Color(0xFFF5F5F7),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = rightTag,
                                    fontSize = 11.sp,
                                    color = Color(0xFF9EA3AA),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

private fun formatCompactToolDetail(toolName: String, rawArgs: String): String {
    val obj = runCatching { JSONObject(rawArgs) }.getOrNull() ?: return rawArgs.take(40)
    return when (toolName) {
        "navigate" -> {
            val u = obj.optString("url")
            if (obj.optBoolean("new_tab", false)) "+tab $u" else u
        }
        "read_page" -> {
            val mode = obj.optString("mode", "snapshot")
            val sel = obj.optString("selector")
            if (mode == "query" && sel.isNotBlank()) "query $sel" else mode
        }
        "batched_workflow" -> {
            val script = obj.optString("script").trim()
            val actions = obj.optJSONArray("actions")
            when {
                script.isNotEmpty() -> script.lineSequence().firstOrNull()?.take(36).orEmpty()
                actions != null -> "${actions.length()} actions"
                else -> "workflow"
            }
        }
        "click" -> obj.optString("ref")
        "type" -> "${obj.optString("ref")} \"${obj.optString("text").take(24)}\""
        "select" -> "${obj.optString("ref")} → ${obj.optString("value")}"
        "scroll" -> {
            val target = obj.optString("target").ifBlank { obj.optString("direction") }
            val amt = obj.optInt("amount", 0)
            if (amt > 0 && (target == "up" || target == "down")) "$target ${amt}px" else target
        }
        "wait" -> {
            val sel = obj.optString("selector")
            val txt = obj.optString("text")
            when {
                sel.isNotBlank() -> "wait $sel"
                txt.isNotBlank() -> "wait \"$txt\""
                else -> "${obj.optInt("seconds")}s"
            }
        }
        else -> rawArgs.take(40)
    }
}

@Composable
private fun GeminiStarIcon(
    size: Dp,
    modifier: Modifier = Modifier
) {
    val pulse by rememberInfiniteTransition(label = "geminiStarGlow").animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "geminiStarPulse"
    )
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF7CACF8).copy(alpha = 0.42f * pulse),
                    Color(0xFF4C8DF6).copy(alpha = 0.16f * pulse),
                    Color.Transparent
                ),
                center = androidx.compose.ui.geometry.Offset(cx, cy),
                radius = w * 0.7f
            ),
            radius = w * 0.7f,
            center = androidx.compose.ui.geometry.Offset(cx, cy)
        )
        val r = w * 0.44f
        val path = Path().apply {
            moveTo(cx, cy - r)
            quadraticTo(cx, cy, cx + r, cy)
            quadraticTo(cx, cy, cx, cy + r)
            quadraticTo(cx, cy, cx - r, cy)
            quadraticTo(cx, cy, cx, cy - r)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFD3E3FD),
                    Color(0xFF8AB4F8),
                    Color(0xFF4C8DF6)
                )
            )
        )
    }
}

@Composable
private fun AgentInlinePromptCard(
    title: String,
    subtitle: String? = null,
    noLabel: String = "No",
    yesLabel: String = "Yes",
    onNo: () -> Unit,
    onYes: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF16181D),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = Color(0xFFF5F5F7),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = Color(0xFFA8ACB3),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF23262E),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onNo() }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = noLabel,
                            color = Color(0xFFF5F5F7),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AppColors.accent,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onYes() }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = yesLabel,
                            color = Color(0xFF061326),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
