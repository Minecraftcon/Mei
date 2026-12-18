package com.shado.localai.tools.browser

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import com.shado.localai.data.ApiMessage
import com.shado.localai.data.ToolLogEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * SQLite persistence for user-interacted browser agent sessions and their chat history.
 */
internal object BrowserAgentStore {
    private const val DB_NAME = "mei_browser_agents.db"
    private const val DB_VERSION = 3
    private const val TABLE_AGENTS = "browser_agents"
    private const val MAX_API_HISTORY_ITEMS = 40

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var dbHelper: AgentDbHelper? = null

    fun init(context: Context) {
        if (dbHelper != null) return
        synchronized(this) {
            if (dbHelper == null) {
                dbHelper = AgentDbHelper(context.applicationContext)
            }
        }
    }

    fun loadAll(): List<BrowserAgentSession> {
        val helper = dbHelper ?: return emptyList()
        val out = mutableListOf<BrowserAgentSession>()
        try {
            val db = helper.readableDatabase
            db.query(
                TABLE_AGENTS,
                null,
                null,
                null,
                null,
                null,
                "created_at_ms ASC"
            ).use { cursor ->
                val idxId = cursor.getColumnIndexOrThrow("agent_id")
                val idxTab = cursor.getColumnIndexOrThrow("tab_id")
                val idxName = cursor.getColumnIndexOrThrow("display_name")
                val idxChatName = cursor.getColumnIndex("chat_name")
                val idxOrigin = cursor.getColumnIndex("origin")
                val idxGranted = cursor.getColumnIndex("granted_conv_ids_json")
                val idxTabTitle = cursor.getColumnIndex("tab_title")
                val idxTabUrl = cursor.getColumnIndex("tab_url")
                val idxState = cursor.getColumnIndexOrThrow("state")
                val idxCreated = cursor.getColumnIndexOrThrow("created_at_ms")
                val idxFinished = cursor.getColumnIndexOrThrow("finished_at_ms")
                val idxToolCount = cursor.getColumnIndexOrThrow("tool_call_count")
                val idxRoundCount = cursor.getColumnIndexOrThrow("round_count")
                val idxGoal = cursor.getColumnIndexOrThrow("current_goal")
                val idxMsgs = cursor.getColumnIndexOrThrow("messages_json")
                val idxHistory = cursor.getColumnIndexOrThrow("api_history_json")

                while (cursor.moveToNext()) {
                    val agentId = cursor.getString(idxId)
                    val tabId = cursor.getString(idxTab)
                    val displayName = cursor.getString(idxName)
                    val rawState = runCatching {
                        BrowserAgentState.valueOf(cursor.getString(idxState))
                    }.getOrDefault(BrowserAgentState.IDLE)
                    val restoredState = if (rawState == BrowserAgentState.PLANNING ||
                        rawState == BrowserAgentState.EXECUTING
                    ) {
                        BrowserAgentState.PAUSED
                    } else {
                        rawState
                    }
                    val createdAt = cursor.getLong(idxCreated)
                    val finishedAt = if (cursor.isNull(idxFinished)) null else cursor.getLong(idxFinished)
                    val goal = cursor.getString(idxGoal)
                    val originVal = if (idxOrigin >= 0) cursor.getString(idxOrigin).orEmpty().ifBlank { "main" } else "main"

                    val session = BrowserAgentSession(
                        agentId = agentId,
                        initialTabId = tabId,
                        initialTaskText = goal,
                        initialName = displayName,
                        origin = originVal,
                        createdAtMs = createdAt
                    ).apply {
                        chatName = if (idxChatName >= 0) cursor.getString(idxChatName).orEmpty() else ""
                        tabTitle = if (idxTabTitle >= 0) cursor.getString(idxTabTitle).orEmpty() else ""
                        tabUrl = if (idxTabUrl >= 0) cursor.getString(idxTabUrl).orEmpty() else ""
                        if (idxGranted >= 0) {
                            val gArr = runCatching { JSONArray(cursor.getString(idxGranted)) }.getOrNull()
                            if (gArr != null) {
                                for (k in 0 until gArr.length()) {
                                    grantedConversationIds.add(gArr.optLong(k))
                                }
                            }
                        }
                        userInteracted = true
                        state = restoredState
                        finishedAtMs = finishedAt
                        toolCallCount = cursor.getInt(idxToolCount)
                        roundCount = cursor.getInt(idxRoundCount)
                        currentGoal = goal
                    }
                    session.messages.addAll(decodeMessages(cursor.getString(idxMsgs)))
                    session.apiHistory.addAll(decodeApiHistory(cursor.getString(idxHistory)))
                    out.add(session)
                }
            }
        } catch (e: Exception) {
            Log.e("BrowserAgentStore", "Failed to load saved browser agents", e)
        }
        return out
    }

    fun saveSession(session: BrowserAgentSession) {
        if (!session.userInteracted) return
        if (session.messages.isEmpty()) {
            deleteSession(session.agentId)
            return
        }
        val helper = dbHelper ?: return

        val snapshotId = session.agentId
        val snapshotTab = session.tabId
        val snapshotName = session.displayName
        val snapshotChatName = session.chatName
        val snapshotOrigin = session.origin
        val snapshotTabTitle = session.tabTitle
        val snapshotTabUrl = session.tabUrl
        val grantedJson = JSONArray(session.grantedConversationIds.toList()).toString()
        val snapshotState = session.state.name
        val snapshotCreated = session.createdAtMs
        val snapshotFinished = session.finishedAtMs
        val snapshotToolCount = session.toolCallCount
        val snapshotRoundCount = session.roundCount
        val snapshotGoal = session.currentGoal
        val msgsJson = encodeMessages(session.messages.toList())
        val historyJson = encodeApiHistory(session.apiHistory.toList())

        ioScope.launch {
            try {
                val values = ContentValues().apply {
                    put("agent_id", snapshotId)
                    put("tab_id", snapshotTab)
                    put("display_name", snapshotName)
                    put("chat_name", snapshotChatName)
                    put("origin", snapshotOrigin)
                    put("granted_conv_ids_json", grantedJson)
                    put("tab_title", snapshotTabTitle)
                    put("tab_url", snapshotTabUrl)
                    put("state", snapshotState)
                    put("created_at_ms", snapshotCreated)
                    if (snapshotFinished != null) put("finished_at_ms", snapshotFinished)
                    else putNull("finished_at_ms")
                    put("tool_call_count", snapshotToolCount)
                    put("round_count", snapshotRoundCount)
                    put("current_goal", snapshotGoal)
                    put("messages_json", msgsJson)
                    put("api_history_json", historyJson)
                }
                helper.writableDatabase.insertWithOnConflict(
                    TABLE_AGENTS,
                    null,
                    values,
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            } catch (e: Exception) {
                Log.e("BrowserAgentStore", "Failed to save browser agent $snapshotId", e)
            }
        }
    }

    fun deleteSession(agentId: String) {
        val helper = dbHelper ?: return
        ioScope.launch {
            runCatching {
                helper.writableDatabase.delete(TABLE_AGENTS, "agent_id = ?", arrayOf(agentId))
            }.onFailure {
                Log.e("BrowserAgentStore", "Failed to delete browser agent $agentId", it)
            }
        }
    }

    private fun encodeMessages(entries: List<AgentChatEntry>): String {
        val arr = JSONArray()
        for (e in entries) {
            val logsArr = JSONArray()
            for (log in e.toolLogs) {
                logsArr.put(
                    JSONObject()
                        .put("label", log.label)
                        .put("detail", log.detail)
                        .put("output", log.output)
                        .put("thinkOffset", log.thinkOffset)
                        .put("icon", log.icon)
                )
            }
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("sender", e.sender)
                    .put("text", e.text)
                    .put("thinking", e.thinking)
                    .put("thoughtSeconds", e.thoughtSeconds)
                    .put("toolLogs", logsArr)
                    .put("timestampMs", e.timestampMs)
            )
        }
        return arr.toString()
    }

    private fun decodeMessages(raw: String): List<AgentChatEntry> {
        val out = mutableListOf<AgentChatEntry>()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return out
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val logs = mutableListOf<ToolLogEntry>()
            val logsArr = obj.optJSONArray("toolLogs")
            if (logsArr != null) {
                for (j in 0 until logsArr.length()) {
                    val lo = logsArr.optJSONObject(j) ?: continue
                    logs.add(
                        ToolLogEntry(
                            label = lo.optString("label"),
                            detail = lo.optString("detail"),
                            output = lo.optString("output"),
                            thinkOffset = lo.optInt("thinkOffset", -1),
                            icon = lo.optString("icon", "terminal")
                        )
                    )
                }
            }
            out.add(
                AgentChatEntry(
                    id = obj.optLong("id", System.nanoTime()),
                    sender = obj.optString("sender", "user"),
                    text = obj.optString("text"),
                    thinking = obj.optString("thinking"),
                    thoughtSeconds = obj.optInt("thoughtSeconds", 0),
                    toolLogs = logs,
                    isStreaming = false,
                    timestampMs = obj.optLong("timestampMs", System.currentTimeMillis())
                )
            )
        }
        return out
    }

    private fun encodeApiHistory(history: List<ApiMessage>): String {
        val trimmed = if (history.size > MAX_API_HISTORY_ITEMS) {
            listOfNotNull(history.firstOrNull { it.role == "system" }) +
                history.takeLast(MAX_API_HISTORY_ITEMS - 1)
        } else {
            history
        }
        val arr = JSONArray()
        for (m in trimmed) {
            arr.put(
                JSONObject()
                    .put("role", m.role)
                    .put("content", m.content.take(4000))
                    .put("toolName", m.toolName ?: "")
                    .put("toolCallId", m.toolCallId ?: "")
            )
        }
        return arr.toString()
    }

    private fun decodeApiHistory(raw: String): List<ApiMessage> {
        val out = mutableListOf<ApiMessage>()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return out
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            out.add(
                ApiMessage(
                    role = obj.optString("role", "user"),
                    content = obj.optString("content"),
                    toolName = obj.optString("toolName").ifEmpty { null },
                    toolCallId = obj.optString("toolCallId").ifEmpty { null }
                )
            )
        }
        return out
    }

    private class AgentDbHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS $TABLE_AGENTS (
                    agent_id TEXT PRIMARY KEY,
                    tab_id TEXT NOT NULL,
                    display_name TEXT NOT NULL,
                    chat_name TEXT NOT NULL DEFAULT '',
                    origin TEXT NOT NULL DEFAULT 'main',
                    granted_conv_ids_json TEXT NOT NULL DEFAULT '[]',
                    tab_title TEXT NOT NULL DEFAULT '',
                    tab_url TEXT NOT NULL DEFAULT '',
                    state TEXT NOT NULL,
                    created_at_ms INTEGER NOT NULL,
                    finished_at_ms INTEGER,
                    tool_call_count INTEGER NOT NULL,
                    round_count INTEGER NOT NULL,
                    current_goal TEXT NOT NULL,
                    messages_json TEXT NOT NULL,
                    api_history_json TEXT NOT NULL
                )
                """.trimIndent()
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 2) {
                runCatching {
                    db.execSQL("ALTER TABLE $TABLE_AGENTS ADD COLUMN chat_name TEXT NOT NULL DEFAULT ''")
                }
            }
            if (oldVersion < 3) {
                runCatching { db.execSQL("ALTER TABLE $TABLE_AGENTS ADD COLUMN origin TEXT NOT NULL DEFAULT 'main'") }
                runCatching { db.execSQL("ALTER TABLE $TABLE_AGENTS ADD COLUMN granted_conv_ids_json TEXT NOT NULL DEFAULT '[]'") }
                runCatching { db.execSQL("ALTER TABLE $TABLE_AGENTS ADD COLUMN tab_title TEXT NOT NULL DEFAULT ''") }
                runCatching { db.execSQL("ALTER TABLE $TABLE_AGENTS ADD COLUMN tab_url TEXT NOT NULL DEFAULT ''") }
            }
        }
    }
}
