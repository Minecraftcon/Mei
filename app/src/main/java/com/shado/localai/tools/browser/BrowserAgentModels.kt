package com.shado.localai.tools.browser

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.shado.localai.data.ToolLogEntry
import kotlinx.coroutines.Job

enum class BrowserAgentState {
    IDLE,
    PLANNING,
    EXECUTING,
    WAITING_MESSAGE,
    PAUSED,
    COMPLETED,
    FAILED
}

data class TaskSubStep(
    val id: String,
    val title: String,
    val done: Boolean = false
)

data class TaskStep(
    val id: String,
    val index: Int,
    val title: String,
    val done: Boolean = false,
    val subtasks: List<TaskSubStep> = emptyList()
)

data class ActionButtonDef(
    val label: String,
    val action: String
)

data class AgentChatEntry(
    val id: Long = System.nanoTime(),
    val sender: String,
    val text: String = "",
    val thinking: String = "",
    val thoughtSeconds: Int = 0,
    val toolLogs: List<ToolLogEntry> = emptyList(),
    val isStreaming: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

data class PendingTabSwitch(
    val targetTabId: String,
    val targetTabTitle: String,
    val targetTabUrl: String
)

data class PendingAccessRequest(
    val requestId: String,
    val agentId: String,
    val agentName: String,
    val requesterChatName: String
)

class BrowserAgentSession(
    val agentId: String,
    initialTabId: String,
    initialTaskText: String,
    initialName: String = agentId,
    val origin: String = "main",
    val createdAtMs: Long = System.currentTimeMillis()
) {
    var tabId by mutableStateOf(initialTabId)
    var displayName by mutableStateOf(initialName)
    var chatName by mutableStateOf("")
    var tabTitle by mutableStateOf("")
    var tabUrl by mutableStateOf("")
    var userInteracted by mutableStateOf(false)
    val grantedConversationIds = mutableSetOf<Long>()
    var state by mutableStateOf(BrowserAgentState.IDLE)
    var finishedAtMs by mutableStateOf<Long?>(null)
    var toolCallCount by mutableStateOf(0)
    var roundCount by mutableStateOf(0)
    var lastSender by mutableStateOf("main")
    var currentGoal by mutableStateOf(initialTaskText.lineSequence().firstOrNull()?.take(80) ?: "Assigned task")
    var reasoningText by mutableStateOf("")
    val steps = mutableStateListOf<TaskStep>()
    val logs = mutableStateListOf<String>()
    val toolLogs = mutableStateListOf<ToolLogEntry>()
    val messages = mutableStateListOf<AgentChatEntry>()
    val apiHistory = mutableListOf<com.shado.localai.data.ApiMessage>()
    var job: Job? = null
}
