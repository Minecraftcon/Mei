package com.shado.localai.ui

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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.ArrowUp
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Square
import com.shado.localai.tools.browser.BrowserAgentSession
import com.shado.localai.tools.browser.BrowserAgentState
import org.json.JSONObject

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
    modifier: Modifier = Modifier
) {
    var dragOffset by remember { mutableStateOf(0f) }
    var msgInput by remember { mutableStateOf("") }
    val isRunning = session?.state == BrowserAgentState.EXECUTING ||
        session?.state == BrowserAgentState.PLANNING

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
            .then(if (isExpanded) Modifier.height(340.dp) else Modifier)
    ) {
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
                    if (session == null) {
                        if (!isExpanded) {
                            GeminiStarIcon(size = 18.dp)
                            Text(
                                text = "No agent assigned",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFE3E3E3)
                            )
                        }
                    } else {
                        Text(
                            text = session.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE3E3E3)
                        )
                    }
                    if (session != null && agentCount > 1) {
                        Text(
                            text = "↻ $agentCount",
                            fontSize = 11.sp,
                            color = Color(0xFF9FB4FF),
                            modifier = Modifier
                                .background(Color(0xFF1A1E2A), RoundedCornerShape(6.dp))
                                .clickable { onRotateAgent() }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (session != null) {
                        val sec = ((session.finishedAtMs ?: System.currentTimeMillis()) - session.createdAtMs) / 1000.0
                        val goalHint = if (isRunning && !isExpanded && session.currentGoal.isNotBlank()) {
                            " · ${session.currentGoal.take(24)}"
                        } else ""
                        Text(
                            text = "${session.toolCallCount}t · ${String.format("%.1fs", sec)}$goalHint",
                            fontSize = 11.sp,
                            color = if (isRunning) Color(0xFFA8C7FA) else Color(0xFF7A7E85),
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (isRunning && !isExpanded) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF3B1F22),
                            modifier = Modifier
                                .size(26.dp)
                                .clickable { onInterrupt() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Lucide.Square,
                                    contentDescription = "Stop",
                                    tint = Color(0xFFF28B82),
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                    }
                    val chevronRot by animateFloatAsState(
                        targetValue = if (isExpanded) 180f else 0f,
                        label = "agentPanelChevron"
                    )
                    Icon(
                        imageVector = Lucide.ChevronUp,
                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                        tint = Color(0xFF9AA0A6),
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer { rotationZ = chevronRot }
                    )
                }
            }

            if (isExpanded) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = Color(0xFF1D2026), thickness = 1.dp)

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
                                val task = msgInput.trim().ifEmpty { "Inspect this page and await instructions." }
                                msgInput = ""
                                onCreateAgent(task)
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
                androidx.compose.foundation.lazy.LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(session.messages.size) { idx ->
                        val entry = session.messages[idx]
                            val fromSubagent = entry.sender == session.agentId
                            if (!fromSubagent) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color(0xFF1E1F20),
                                        modifier = Modifier.widthIn(max = 260.dp)
                                    ) {
                                        Text(
                                            text = entry.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFE3E3E3),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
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
                                                color = Color(0xFF7A7E85)
                                            )
                                            Icon(
                                                imageVector = if (thoughtExpanded) Lucide.ChevronDown else Lucide.ChevronRight,
                                                contentDescription = null,
                                                tint = Color(0xFF7A7E85),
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
                                                            imageVector = Lucide.Globe,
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
                                                                color = Color(0xFF7A7E85),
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
                                }
                            }
                        }
                    }
                }

                if (session != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .imePadding()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFF1A1B1E),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 36.dp)
                        ) {
                            BasicTextField(
                                value = msgInput,
                                onValueChange = { msgInput = it },
                                singleLine = false,
                                maxLines = 4,
                                cursorBrush = SolidColor(Color(0xFFA8C7FA)),
                                textStyle = TextStyle(color = Color(0xFFE3E3E3), fontSize = 13.sp),
                                decorationBox = { inner ->
                                    Box(
                                        contentAlignment = Alignment.CenterStart,
                                        modifier = Modifier
                                            .heightIn(min = 36.dp)
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        if (msgInput.isEmpty()) {
                                            Text(
                                                "Message ${session.displayName}...",
                                                color = Color(0xFF6B7280),
                                                fontSize = 13.sp
                                            )
                                        }
                                        inner()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (isRunning) Color(0xFF3B1F22)
                            else if (msgInput.isNotBlank()) Color(0xFFA8C7FA)
                            else Color(0xFF1F2633),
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
                                Icon(
                                    imageVector = if (isRunning) Lucide.Square else Lucide.ArrowUp,
                                    contentDescription = if (isRunning) "Interrupt" else "Send",
                                    tint = if (isRunning) Color(0xFFF28B82)
                                    else if (msgInput.isNotBlank()) Color(0xFF062E6F)
                                    else Color(0xFFA8C7FA),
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

private fun formatCompactToolDetail(toolName: String, rawArgs: String): String {
    val obj = runCatching { JSONObject(rawArgs) }.getOrNull() ?: return rawArgs.take(40)
    return when (toolName) {
        "navigate", "open_tab" -> obj.optString("url")
        "click" -> obj.optString("ref")
        "type" -> "${obj.optString("ref")} \"${obj.optString("text").take(24)}\""
        "select" -> "${obj.optString("ref")} → ${obj.optString("value")}"
        "scroll" -> "${obj.optString("direction")} ${obj.optInt("amount")}px"
        "scroll_to" -> obj.optString("target")
        "read_text" -> "offset ${obj.optInt("offset")}"
        "batch_actions" -> "${obj.optJSONArray("actions")?.length() ?: 0} actions"
        "eval_js", "run_workflow" -> obj.optString("script").lineSequence().firstOrNull()?.take(36).orEmpty()
        "wait" -> "${obj.optInt("seconds")}s"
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
