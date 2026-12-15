package com.shado.localai.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shado.localai.tools.browser.ActionButtonDef
import com.shado.localai.tools.browser.BrowserAgentManager
import com.shado.localai.tools.browser.TaskStep

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskTimelineCard(
    tasks: List<TaskStep>,
    buttons: List<ActionButtonDef>,
    showButtons: Boolean,
    onButtonClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Live-sync with the active/latest BrowserAgentSession steps when applicable
    val liveSession = BrowserAgentManager.sessions.lastOrNull()
    val effectiveTasks = if (tasks.isNotEmpty() && liveSession != null && liveSession.steps.isNotEmpty()) {
        tasks.map { step ->
            val liveMatch = liveSession.steps.firstOrNull {
                it.id == step.id || it.index == step.index
            }
            if (liveMatch != null) {
                step.copy(
                    done = step.done || liveMatch.done,
                    subtasks = if (liveMatch.subtasks.isNotEmpty()) liveMatch.subtasks else step.subtasks
                )
            } else {
                step
            }
        }
    } else {
        tasks
    }

    // Automatically provide a "Start task" button whenever tasks are defined and no explicit buttons exist
    val effectiveButtons = if (showButtons && effectiveTasks.isNotEmpty() && buttons.isEmpty()) {
        listOf(ActionButtonDef(label = "Start task", action = "Start the defined task"))
    } else {
        buttons
    }

    if (effectiveTasks.isEmpty() && (!showButtons || effectiveButtons.isEmpty())) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (effectiveTasks.isNotEmpty()) {
            // Borderless subtle grey card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF1A1C20),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    effectiveTasks.forEachIndexed { idx, step ->
                        val isLast = idx == effectiveTasks.lastIndex
                        TaskTimelineStepRow(
                            step = step,
                            showConnector = !isLast
                        )
                    }
                }
            }
        }

        if (showButtons && effectiveButtons.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                effectiveButtons.forEach { btn ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF23262C),
                        modifier = Modifier.clickable { onButtonClick(btn.action) }
                    ) {
                        Text(
                            text = btn.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFE3E3E3),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskTimelineStepRow(
    step: TaskStep,
    showConnector: Boolean
) {
    val circleColor = if (step.done) Color(0xFF81C995) else Color(0xFF9AA0A6)
    val lineColor = Color(0xFF3A3F4B)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(24.dp)
                .fillMaxHeight()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(22.dp)
            ) {
                Canvas(modifier = Modifier.size(22.dp)) {
                    val strokeW = 2.2f
                    val r = (size.minDimension - strokeW) / 2f
                    if (step.done) {
                        drawCircle(
                            color = circleColor.copy(alpha = 0.18f),
                            radius = r
                        )
                        drawCircle(
                            color = circleColor,
                            radius = r,
                            style = Stroke(width = strokeW)
                        )
                    } else {
                        drawCircle(
                            color = circleColor.copy(alpha = 0.85f),
                            radius = r,
                            style = Stroke(
                                width = strokeW,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f)
                            )
                        )
                    }
                }
                Text(
                    text = if (step.done) "✓" else step.index.toString(),
                    fontSize = 11.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (step.done) circleColor else Color(0xFFE3E3E3)
                )
            }

            if (showConnector) {
                Canvas(
                    modifier = Modifier
                        .width(24.dp)
                        .weight(1f)
                        .padding(vertical = 2.dp)
                ) {
                    val cx = size.width / 2f
                    drawLine(
                        color = lineColor,
                        start = Offset(cx, 0f),
                        end = Offset(cx, size.height),
                        strokeWidth = 2f
                    )
                }
            }
        }

        Spacer(Modifier.width(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (showConnector) 12.dp else 0.dp)
        ) {
            Text(
                text = step.title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (step.done) Color(0xFF9AA0A6) else Color(0xFFE3E3E3),
                textDecoration = if (step.done) TextDecoration.LineThrough else TextDecoration.None
            )
            if (step.subtasks.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    step.subtasks.forEach { sub ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (sub.done) "✓" else "•",
                                fontSize = 11.sp,
                                color = if (sub.done) Color(0xFF81C995) else Color(0xFF9AA0A6),
                                modifier = Modifier.padding(top = 1.dp)
                            )
                            Text(
                                text = sub.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF9AA0A6),
                                textDecoration = if (sub.done) TextDecoration.LineThrough else TextDecoration.None
                            )
                        }
                    }
                }
            }
        }
    }
}
