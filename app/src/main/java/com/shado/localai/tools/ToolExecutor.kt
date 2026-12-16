package com.shado.localai.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.shado.localai.data.WebSearchProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicInteger

data class ToolCallRequest(
    val callId: String,
    val name: String,
    val argumentsJson: String,
    val thoughtSignature: String? = null
)

data class ToolExecutionResult(
    val outputText: String,
    val uiLabel: String,
    val uiDetail: String = "",
    val uiOutput: String = "",
    val uiIcon: String = "terminal",
    val imageBase64: String? = null,
    val isFinalMessage: Boolean = false,
    val finalText: String? = null
)

class ToolExecutor(context: Context) {
    init {
        WebViewController.init(context)
        com.shado.localai.tools.browser.BrowserAgentManager.init(context)
    }
    private val appContext = context.applicationContext

    init {
        ToolDaemon.ensureInit(appContext)
        AlpineSandbox.ensureInit(appContext)
    }

    private val taskCounter = AtomicInteger(1)
    private val activeTaskIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    // Original (unwrapped) command per task id, so `manage list` can show
    // what the model actually spawned instead of the raw proot wrapper
    // string the daemon stores.
    private val taskCommands = java.util.Collections.synchronizedMap(mutableMapOf<String, String>())
    private val sessionTaskIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private val taskFinishedAtMs = java.util.Collections.synchronizedMap(mutableMapOf<String, Long>())

    fun killActiveTasks() {
        val ids = synchronized(activeTaskIds) { activeTaskIds.toList() }
        ids.forEach { id ->
            runCatching { ToolDaemon.kill(id) }
            activeTaskIds.remove(id)
        }
    }

    fun activeTaskIdsSnapshot(): List<String> {
        val raw = runCatching { ToolDaemon.listTasks() }.getOrNull() ?: return synchronized(activeTaskIds) { activeTaskIds.toList() }
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return synchronized(activeTaskIds) { activeTaskIds.toList() }
        val live = mutableSetOf<String>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val st = o.optString("status")
            if (st == "running" || st == "waiting_for_input") {
                live.add(o.optString("id"))
            }
        }
        synchronized(activeTaskIds) {
            activeTaskIds.retainAll(live)
            return activeTaskIds.toList()
        }
    }

    fun removeActiveTask(id: String) {
        activeTaskIds.remove(id)
    }

    internal fun formatTtyOutput(raw: String): String {
        if (raw.isEmpty()) return ""
        // Experiment (branch `test`): faithful terminal-emulator rendering of
        // cursor-addressed output; fall back to regex stripping on failure.
        TerminalRender.render(raw)?.let { return it }
        val noAnsi = raw
            .replace(ANSI_OSC_REGEX, "")
            .replace(ANSI_CSI_REGEX, "")
            .replace("\r\n", "\n")
        val sb = StringBuilder()
        noAnsi.split('\n').forEachIndexed { idx, line ->
            if (idx > 0) sb.append('\n')
            val crIdx = line.lastIndexOf('\r')
            sb.append(if (crIdx >= 0) line.substring(crIdx + 1) else line)
        }
        return sb.toString().trimEnd()
    }

    fun resolvePath(
        rawPath: String?,
        enableSandbox: Boolean = false,
        mountAndroidDirs: Boolean = false,
        conversationId: Long = 0L
    ): File {
        if (enableSandbox) {
            return AlpineSandbox.resolveSandboxPath(rawPath, mountAndroidDirs, conversationId)
        }
        val home = ToolDaemon.homeDir
        val p = rawPath?.trim().orEmpty()
        if (p.isEmpty() || p == "~") return home
        if (p.startsWith("~/")) return File(home, p.removePrefix("~/"))
        val f = File(p)
        return if (f.isAbsolute) f else File(home, p)
    }

    fun execute(
        call: ToolCallRequest,
        webSearchProvider: WebSearchProvider? = null,
        webSearchApiKey: String = "",
        enableSandbox: Boolean = false,
        mountAndroidDirs: Boolean = false,
        enableSandboxNetworking: Boolean = true,
        conversationId: Long = 0L,
        onProgress: ((label: String, detail: String, output: String, icon: String) -> Unit)? = null
    ): ToolExecutionResult {
        val args = runCatching { JSONObject(call.argumentsJson) }.getOrElse { JSONObject() }
        return when (call.name) {
            "read_file" -> execReadFile(args, enableSandbox, mountAndroidDirs, conversationId)
            "write_file" -> execWriteFile(args, enableSandbox, mountAndroidDirs, conversationId)
            "run_command" -> execRunCommand(args, enableSandbox, mountAndroidDirs, enableSandboxNetworking, conversationId, onProgress)
            "manage" -> execManage(args)
            "wait", "sleep" -> execWait(args, onProgress)
            "web_search" -> execWebSearch(args, webSearchProvider, webSearchApiKey)
            "mcp_list" -> execMcpList(args)
            "mcp_call" -> execMcpCall(args)
            "final_message" -> {
                val msg = args.optString("message").ifBlank { args.optString("text") }
                ToolExecutionResult(
                    outputText = "{\"delivered\":true}",
                    uiLabel = "Finalized",
                    isFinalMessage = true,
                    finalText = msg
                )
            }
            else -> ToolExecutionResult(
                outputText = "{\"error\":\"Unknown tool: ${call.name}\"}",
                uiLabel = "Unknown tool ${call.name}"
            )
        }
    }

    private fun loadEnabledMcpServers(): List<McpServerConfig> {
        val raw = com.shado.localai.data.ChatStorage(appContext).getStringPref("mcp_servers")
        return McpClient.serversFromJson(raw).filter { it.enabled }
    }

    private fun execMcpList(args: JSONObject): ToolExecutionResult {
        val serverFilter = args.optString("server").trim()
        val servers = loadEnabledMcpServers().filter {
            serverFilter.isEmpty() || it.name.equals(serverFilter, ignoreCase = true)
        }
        if (servers.isEmpty()) {
            return ToolExecutionResult(
                "{\"servers\":[],\"note\":\"No enabled MCP servers configured in Settings -> Services\"}",
                "MCP list (0 servers)"
            )
        }
        val outArr = JSONArray()
        for (s in servers) {
            val resp = McpClient.listTools(s)
            outArr.put(
                JSONObject()
                    .put("server", s.name)
                    .put("transport", s.transport)
                    .put("response", resp)
            )
        }
        return ToolExecutionResult(
            JSONObject().put("servers", outArr).toString(),
            "Listed ${servers.size} MCP server(s)",
            "mcp_list",
            outArr.toString(2).take(4000)
        )
    }

    private fun execMcpCall(args: JSONObject): ToolExecutionResult {
        val serverName = args.optString("server").trim()
        val toolName = args.optString("tool").trim()
        val toolArgs = args.optJSONObject("arguments") ?: JSONObject()
        if (serverName.isEmpty() || toolName.isEmpty()) {
            return ToolExecutionResult(
                "{\"error\":\"Missing 'server' or 'tool'\"}",
                "MCP call failed"
            )
        }
        val server = loadEnabledMcpServers().firstOrNull {
            it.name.equals(serverName, ignoreCase = true)
        } ?: return ToolExecutionResult(
            "{\"error\":\"MCP server '$serverName' not found or disabled\"}",
            "MCP call failed"
        )
        val resp = McpClient.callTool(server, toolName, toolArgs)
        return ToolExecutionResult(
            resp.toString(),
            "MCP $serverName.$toolName",
            "mcp_call $serverName.$toolName",
            resp.toString(2).take(4000)
        )
    }

    private fun execReadFile(
        args: JSONObject,
        enableSandbox: Boolean,
        mountAndroidDirs: Boolean,
        conversationId: Long
    ): ToolExecutionResult {
        val rawPath = args.optString("path").ifBlank { args.optString("filename") }
        val file = resolvePath(rawPath, enableSandbox, mountAndroidDirs, conversationId)
        val displayPath = if (enableSandbox) AlpineSandbox.toGuestPath(file, conversationId) else file.absolutePath
        if (!file.exists() || !file.isFile) {
            return ToolExecutionResult(
                outputText = "{\"error\":\"File not found: $displayPath\"}",
                uiLabel = "Read failed: ${file.name}"
            )
        }

        val ext = file.extension.lowercase()
        if (ext in setOf("png", "jpg", "jpeg", "webp", "gif")) {
            val b64 = encodeImageFile(file)
            return if (b64 != null) {
                ToolExecutionResult(
                    outputText = "{\"path\":\"$displayPath\",\"type\":\"image\",\"note\":\"Image attached for visual inspection\"}",
                    uiLabel = "Read ${file.name}",
                    uiDetail = displayPath,
                    imageBase64 = b64
                )
            } else {
                ToolExecutionResult(
                    outputText = "{\"error\":\"Failed to decode image\"}",
                    uiLabel = "Read failed: ${file.name}"
                )
            }
        }

        val startLine = args.optInt("start_line", 1).coerceAtLeast(1)
        val endLine = args.optInt("end_line", startLine + 199).coerceAtLeast(startLine)
        val lines = runCatching { file.readLines() }.getOrElse {
            return ToolExecutionResult(
                outputText = "{\"error\":\"${it.message}\"}",
                uiLabel = "Read failed: ${file.name}"
            )
        }
        val fromIdx = (startLine - 1).coerceAtMost(lines.size)
        val toIdx = endLine.coerceAtMost(lines.size)
        val slice = buildString {
            for (i in fromIdx until toIdx) {
                append(i + 1).append(": ").appendLine(lines[i])
            }
        }
        val resultJson = JSONObject().apply {
            put("path", displayPath)
            put("total_lines", lines.size)
            put("start_line", startLine)
            put("end_line", toIdx)
            put("content", slice.take(16000))
        }.toString()

        return ToolExecutionResult(
            outputText = resultJson,
            uiLabel = "Read ${file.name}",
            uiDetail = displayPath,
            uiOutput = slice.take(2000)
        )
    }

    private fun execWriteFile(
        args: JSONObject,
        enableSandbox: Boolean,
        mountAndroidDirs: Boolean,
        conversationId: Long
    ): ToolExecutionResult {
        val rawPath = args.optString("path").ifBlank { args.optString("filename") }
        if (rawPath.isBlank()) {
            return ToolExecutionResult("{\"error\":\"Missing path\"}", "Write failed")
        }
        val file = resolvePath(rawPath, enableSandbox, mountAndroidDirs, conversationId)
        val displayPath = if (enableSandbox) AlpineSandbox.toGuestPath(file, conversationId) else file.absolutePath
        val content = args.optString("content")
        val append = args.optBoolean("append", false)
        return runCatching {
            file.parentFile?.mkdirs()
            if (append) file.appendText(content) else file.writeText(content)
            ToolExecutionResult(
                outputText = JSONObject().apply {
                    put("ok", true)
                    put("path", displayPath)
                    put("bytes", content.toByteArray().size)
                }.toString(),
                uiLabel = "Wrote ${file.name}",
                uiDetail = displayPath,
                uiOutput = content.take(2000)
            )
        }.getOrElse {
            ToolExecutionResult("{\"error\":\"${it.message}\"}", "Write failed: ${file.name}")
        }
    }

    private fun execRunCommand(
        args: JSONObject,
        enableSandbox: Boolean,
        mountAndroidDirs: Boolean,
        enableSandboxNetworking: Boolean,
        conversationId: Long,
        onProgress: ((String, String, String, String) -> Unit)? = null
    ): ToolExecutionResult {
        val cmd = args.optString("command")
        if (cmd.isBlank()) {
            return ToolExecutionResult("{\"error\":\"Missing command\"}", "Run failed")
        }
        val rawPath = args.optString("path")
        val id = args.optString("id").ifBlank { "task_${taskCounter.getAndIncrement()}" }
        val timeoutSec = args.optInt("timeout_seconds", 0).coerceAtLeast(0)
        val shortCmd = cmd.trim().replace("\n", " ").take(36)

        val (actualCmd, hostPath) = if (enableSandbox) {
            val installed = AlpineSandbox.ensureInstalled(appContext, enableSandboxNetworking)
            if (installed.isFailure) {
                val err = installed.exceptionOrNull()?.message ?: "Alpine setup failed"
                return ToolExecutionResult(
                    outputText = "{\"error\":\"$err\"}",
                    uiLabel = "Sandbox setup failed",
                    uiDetail = cmd.trim(),
                    uiOutput = err
                )
            }
            val guestDir = rawPath.trim().let {
                when {
                    it.isEmpty() || it == "~" -> "/root"
                    it.startsWith("~/") -> "/root/" + it.removePrefix("~/")
                    it.startsWith("/") -> it
                    else -> "/root/$it"
                }
            }
            AlpineSandbox.wrapCommand(cmd, guestDir, mountAndroidDirs, enableSandboxNetworking, conversationId) to ToolDaemon.homeDir.absolutePath
        } else {
            cmd to resolvePath(rawPath, false, false).absolutePath
        }

        activeTaskIds.add(id)
        sessionTaskIds.add(id)
        taskCommands[id] = cmd.trim().take(512)
        onProgress?.invoke("Running $shortCmd", cmd.trim(), "", "terminal")
        var jsonStr = ToolDaemon.runCommand(id = id, command = actualCmd, path = hostPath, waitMs = 1000, timeoutSec = timeoutSec)
        var parsed = runCatching { JSONObject(jsonStr) }.getOrNull()
        var rawStatus = parsed?.optString("status", "running") ?: "running"
        val terminalStates = setOf("ended", "timed_out", "not_found", "error")
        val pollDeadline = android.os.SystemClock.uptimeMillis() + 4000L
        while (rawStatus !in terminalStates && android.os.SystemClock.uptimeMillis() < pollDeadline) {
            val liveOut = formatTtyOutput(parsed?.optString("output", "").orEmpty()).takeLast(1200)
            onProgress?.invoke("Running $shortCmd", cmd.trim(), liveOut, "terminal")
            try {
                Thread.sleep(450L)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                break
            }
            jsonStr = ToolDaemon.inspect(id)
            parsed = runCatching { JSONObject(jsonStr) }.getOrNull()
            rawStatus = parsed?.optString("status", "running") ?: "running"
        }

        if (rawStatus in terminalStates) {
            activeTaskIds.remove(id)
            taskFinishedAtMs.putIfAbsent(id, System.currentTimeMillis())
        }
        val status = if (rawStatus == "waiting_for_input") {
            parsed?.put("status", "running_in_background")
            "running_in_background"
        } else {
            rawStatus
        }
        val outText = formatTtyOutput(parsed?.optString("output", "").orEmpty())
        val label = when (status) {
            "ended" -> "$shortCmd (finished)"
            "running_in_background", "running" -> "Running $shortCmd"
            "timed_out" -> "Timed out: $shortCmd"
            else -> "Running $shortCmd"
        }
        return ToolExecutionResult(
            outputText = parsed?.toString() ?: jsonStr,
            uiLabel = label,
            uiDetail = cmd.trim(),
            uiOutput = outText.take(4000)
        )
    }

    private fun execManage(args: JSONObject): ToolExecutionResult {
        val action = args.optString("action").lowercase()
        if (action == "list" || action == "ls") {
            val jsonStr = runCatching { ToolDaemon.listTasks() }.getOrDefault("[]")
            val arr = runCatching { JSONArray(jsonStr) }.getOrNull() ?: JSONArray()
            val filtered = JSONArray()
            var running = 0
            val summary = StringBuilder()
            val seenIds = mutableSetOf<String>()
            val nowMs = System.currentTimeMillis()
            val maxInactiveAgeMs = 5L * 60L * 1000L
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val tid = o.optString("id")
                seenIds.add(tid)
                val st = o.optString("status")
                val isActive = st == "running" || st == "waiting_for_input"
                if (!isActive) {
                    val finishedAt = taskFinishedAtMs.getOrPut(tid) { nowMs }
                    if (nowMs - finishedAt > maxInactiveAgeMs) continue
                }
                if (isActive) running++
                val inSession = sessionTaskIds.contains(tid)
                o.put("in_current_session", inSession)
                if (!inSession) {
                    o.put("session_note", "NOT in this session")
                }
                val cleanCmd = taskCommands[tid].orEmpty().ifBlank { o.optString("command") }
                o.put("command", cleanCmd)
                filtered.put(o)
                val sessionTag = if (inSession) "" else " [NOT in this session]"
                summary.append("$tid [$st]$sessionTag pid=${o.optInt("pid")} ${o.optInt("running_sec")}s $cleanCmd\n")
            }
            synchronized(taskCommands) { taskCommands.keys.retainAll(seenIds) }
            synchronized(taskFinishedAtMs) { taskFinishedAtMs.keys.retainAll(seenIds) }
            return ToolExecutionResult(
                filtered.toString(),
                "Listed ${filtered.length()} tasks ($running running)",
                "manage list",
                summary.toString().trim()
            )
        }
        val id = args.optString("id")
        if (id.isBlank()) {
            return ToolExecutionResult("{\"error\":\"Missing task id\"}", "Manage failed")
        }
        return when (action) {
            "inspect" -> {
                val jsonStr = ToolDaemon.inspect(id)
                val parsed = runCatching { JSONObject(jsonStr) }.getOrNull()
                val rawStatus = parsed?.optString("status", "unknown") ?: "unknown"
                val status = if (rawStatus == "waiting_for_input") {
                    parsed?.put("status", "running_in_background")
                    "running_in_background"
                } else {
                    rawStatus
                }
                val outText = parsed?.optString("output", "").orEmpty()
                ToolExecutionResult(parsed?.toString() ?: jsonStr, "Inspect $id: $status", "inspect $id", outText.take(4000))
            }
            "send_input" -> {
                val input = args.optString("input")
                val jsonStr = ToolDaemon.sendInput(id, input)
                val outText = runCatching { JSONObject(jsonStr).optString("output", "") }.getOrDefault("")
                ToolExecutionResult(jsonStr, "Sent input to $id", "send_input $id: $input", outText.take(4000))
            }
            "kill" -> {
                val jsonStr = ToolDaemon.kill(id)
                activeTaskIds.remove(id)
                ToolExecutionResult(jsonStr, "Killed $id", "kill $id", "terminated")
            }
            else -> ToolExecutionResult("{\"error\":\"Unknown action: $action\"}", "Manage failed")
        }
    }

    private fun execWait(
        args: JSONObject,
        onProgress: ((String, String, String, String) -> Unit)? = null
    ): ToolExecutionResult {
        val taskId = args.optString("id").trim()
        val waitForFinish = args.optBoolean("wait_for_finish", taskId.isNotBlank())
        val defaultSec = if (taskId.isBlank()) 5 else 30
        val seconds = args.optInt("seconds", defaultSec).coerceIn(1, 300)
        val deadlineMs = android.os.SystemClock.uptimeMillis() + seconds * 1000L
        val startMs = android.os.SystemClock.uptimeMillis()

        if (taskId.isBlank()) {
            while (android.os.SystemClock.uptimeMillis() < deadlineMs) {
                val elapsedNow = ((android.os.SystemClock.uptimeMillis() - startMs) / 1000L).toInt()
                onProgress?.invoke("Sleeping ${elapsedNow}s / ${seconds}s...", "sleep ${seconds}s", "", "clock")
                try {
                    Thread.sleep(450L.coerceAtMost((deadlineMs - android.os.SystemClock.uptimeMillis()).coerceAtLeast(1L)))
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    break
                }
            }
            val elapsed = ((android.os.SystemClock.uptimeMillis() - startMs + 500L) / 1000L).toInt().coerceAtLeast(1)
            return ToolExecutionResult(
                outputText = JSONObject().apply {
                    put("status", "done")
                    put("slept_seconds", elapsed)
                }.toString(),
                uiLabel = "Slept ${elapsed}s",
                uiDetail = "sleep ${seconds}s",
                uiIcon = "clock"
            )
        }

        val browserSession = com.shado.localai.tools.browser.BrowserAgentManager.sessions
            .firstOrNull { it.agentId == taskId }
        if (browserSession != null || taskId.startsWith("browser_agent_")) {
            val doneStates = setOf(
                com.shado.localai.tools.browser.BrowserAgentState.COMPLETED,
                com.shado.localai.tools.browser.BrowserAgentState.FAILED,
                com.shado.localai.tools.browser.BrowserAgentState.PAUSED
            )
            if (waitForFinish && browserSession != null) {
                while (browserSession.state !in doneStates && android.os.SystemClock.uptimeMillis() < deadlineMs) {
                    val elapsedNow = ((android.os.SystemClock.uptimeMillis() - startMs) / 1000L).toInt()
                    onProgress?.invoke(
                        "Running $taskId (${elapsedNow}s, ${browserSession.state.name})...",
                        "wait id=$taskId",
                        browserSession.currentGoal,
                        "globe"
                    )
                    try {
                        Thread.sleep(200L)
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                        break
                    }
                }
            }
            val elapsed = ((android.os.SystemClock.uptimeMillis() - startMs + 500L) / 1000L).toInt().coerceAtLeast(1)
            val lastMsg = browserSession?.messages?.lastOrNull { it.sender == taskId }?.text.orEmpty()
            val outJson = JSONObject().apply {
                put("agent_id", taskId)
                put("state", browserSession?.state?.name ?: "NOT_FOUND")
                put("current_goal", browserSession?.currentGoal.orEmpty())
                put("last_message", lastMsg)
                put("waited_seconds", elapsed)
            }
            if (browserSession != null && browserSession.state in doneStates) {
                com.shado.localai.tools.browser.BrowserAgentManager.pollMainNotifications()
            }
            return ToolExecutionResult(
                outputText = outJson.toString(),
                uiLabel = "Browser Agent ${browserSession?.state?.name ?: "NOT_FOUND"} (${elapsed}s)",
                uiDetail = "wait id=$taskId",
                uiOutput = lastMsg.take(600),
                uiIcon = "globe"
            )
        }

        var lastJson = ToolDaemon.inspect(taskId)
        var parsed = runCatching { JSONObject(lastJson) }.getOrNull()
        var rawStatus = parsed?.optString("status", "unknown") ?: "unknown"
        val terminalStates = setOf("ended", "timed_out", "not_found", "error")

        if (waitForFinish) {
            while (rawStatus !in terminalStates && android.os.SystemClock.uptimeMillis() < deadlineMs) {
                val elapsedNow = ((android.os.SystemClock.uptimeMillis() - startMs) / 1000L).toInt()
                val liveOut = formatTtyOutput(parsed?.optString("output", "").orEmpty()).takeLast(1200)
                onProgress?.invoke("Running $taskId (${elapsedNow}s)...", "wait id=$taskId", liveOut, "clock")
                try {
                    Thread.sleep(450L)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    break
                }
                lastJson = ToolDaemon.inspect(taskId)
                parsed = runCatching { JSONObject(lastJson) }.getOrNull()
                rawStatus = parsed?.optString("status", "unknown") ?: "unknown"
            }
        } else {
            while (android.os.SystemClock.uptimeMillis() < deadlineMs) {
                val elapsedNow = ((android.os.SystemClock.uptimeMillis() - startMs) / 1000L).toInt()
                onProgress?.invoke("Timer $taskId (${elapsedNow}s / ${seconds}s)...", "wait id=$taskId", "", "clock")
                try {
                    Thread.sleep(450L.coerceAtMost((deadlineMs - android.os.SystemClock.uptimeMillis()).coerceAtLeast(1L)))
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    break
                }
            }
            lastJson = ToolDaemon.inspect(taskId)
            parsed = runCatching { JSONObject(lastJson) }.getOrNull()
            rawStatus = parsed?.optString("status", "unknown") ?: "unknown"
        }

        if (rawStatus in terminalStates) activeTaskIds.remove(taskId)
        val elapsed = ((android.os.SystemClock.uptimeMillis() - startMs + 500L) / 1000L).toInt().coerceAtLeast(0)
        val status = if (rawStatus == "waiting_for_input") "running_in_background" else rawStatus
        val finished = rawStatus in terminalStates
        val outText = formatTtyOutput(parsed?.optString("output", "").orEmpty())
        val resultJson = (parsed ?: JSONObject()).apply {
            put("id", taskId)
            put("status", status)
            put("elapsed_seconds", elapsed)
            put("reason", if (finished) "task_finished" else "timer_expired")
        }.toString()

        val label = when {
            finished -> "$taskId (finished, ${elapsed}s)"
            else -> "Running $taskId (${elapsed}s, $status)"
        }
        return ToolExecutionResult(
            outputText = resultJson,
            uiLabel = label,
            uiDetail = "wait id=$taskId seconds=$seconds wait_for_finish=$waitForFinish",
            uiOutput = outText.take(4000),
            uiIcon = "clock"
        )
    }

    private fun execWebSearch(
        args: JSONObject,
        provider: WebSearchProvider?,
        apiKey: String
    ): ToolExecutionResult {
        val query = args.optString("query").ifBlank { args.optString("q") }.trim()
        if (query.isBlank()) {
            return ToolExecutionResult(
                outputText = "{\"error\":\"Missing search query\"}",
                uiLabel = "Search failed",
                uiIcon = "globe"
            )
        }
        if (provider == null) {
            return ToolExecutionResult(
                outputText = "{\"error\":\"Web search is disabled in Settings > Services > Web Search\"}",
                uiLabel = "Search disabled: $query",
                uiIcon = "globe"
            )
        }
        if (provider.requiresKey && apiKey.isBlank()) {
            return ToolExecutionResult(
                outputText = "{\"error\":\"Missing API key for ${provider.displayName}\"}",
                uiLabel = "Search key missing: $query",
                uiIcon = "globe"
            )
        }

        return runCatching {
            val encodedQ = URLEncoder.encode(query, "UTF-8")
            val rawResponse = when (provider) {
                WebSearchProvider.TINYFISH -> httpRequest(
                    url = "https://api.search.tinyfish.ai?query=$encodedQ",
                    method = "GET",
                    headers = mapOf("X-API-Key" to apiKey, "Accept" to "application/json")
                )
                WebSearchProvider.TAVILY -> httpRequest(
                    url = "https://api.tavily.com/search",
                    method = "POST",
                    headers = mapOf("Content-Type" to "application/json"),
                    body = JSONObject().apply {
                        put("api_key", apiKey)
                        put("query", query)
                        put("max_results", 5)
                    }.toString()
                )
                WebSearchProvider.BRAVE -> httpRequest(
                    url = "https://api.search.brave.com/res/v1/web/search?q=$encodedQ&count=5",
                    method = "GET",
                    headers = mapOf("X-Subscription-Token" to apiKey, "Accept" to "application/json")
                )
                WebSearchProvider.SERPER -> httpRequest(
                    url = "https://google.serper.dev/search",
                    method = "POST",
                    headers = mapOf("X-API-Key" to apiKey, "Content-Type" to "application/json"),
                    body = JSONObject().apply { put("q", query) }.toString()
                )
                WebSearchProvider.DUCKDUCKGO -> httpRequest(
                    url = "https://api.duckduckgo.com/?q=$encodedQ&format=json&no_html=1&skip_disambig=1",
                    method = "GET",
                    headers = mapOf("Accept" to "application/json")
                )
            }
            ToolExecutionResult(
                outputText = rawResponse.take(16000),
                uiLabel = "Searched $query",
                uiDetail = "${provider.displayName}: $query",
                uiOutput = rawResponse.take(2000),
                uiIcon = "globe"
            )
        }.getOrElse { e ->
            ToolExecutionResult(
                outputText = "{\"error\":\"${e.message ?: "Search request failed"}\"}",
                uiLabel = "Search failed: $query",
                uiDetail = "${provider.displayName}: $query",
                uiOutput = e.message.orEmpty(),
                uiIcon = "globe"
            )
        }
    }

    private fun httpRequest(
        url: String,
        method: String,
        headers: Map<String, String> = emptyMap(),
        body: String? = null
    ): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 20000
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
            throw IllegalStateException("HTTP $code: ${text.take(400)}")
        }
        return text
    }

    private fun encodeImageFile(file: File): String? = runCatching {
        val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        val maxDim = 1024
        val scale = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height, 1f)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt(), (raw.height * scale).toInt(), true)
        } else raw
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()

    companion object {
        private val ANSI_CSI_REGEX = Regex("\\u001B\\[[0-9;?]*[ -/]*[@-~]")
        private val ANSI_OSC_REGEX = Regex("\\u001B\\][^\\u0007\\u001B]*(?:\\u0007|\\u001B\\\\)")

        fun openAiToolsArray(includeWebSearch: Boolean = false, includeBaseTools: Boolean = true): JSONArray = JSONArray().apply {
            if (includeBaseTools) {
                put(tool("read_file", "Read a text or image file from the workspace (optional 1-based start_line/end_line).", obj(
                    "path" to prop("string", "File path"),
                    "start_line" to prop("integer", "Start line (optional)"),
                    "end_line" to prop("integer", "End line (optional)")
                ), listOf("path")))

                put(tool("write_file", "Create/overwrite/append a workspace file.", obj(
                    "path" to prop("string", "Target path"),
                    "content" to prop("string", "Content"),
                    "append" to prop("boolean", "Append (default false)")
                ), listOf("path", "content")))

                put(tool("run_command", "Run shell command in a PTY (/system/bin/sh). Waits 5s; still running returns background id.", obj(
                    "command" to prop("string", "Command to execute"),
                    "path" to prop("string", "Working dir (default home)"),
                    "id" to prop("string", "Optional task id"),
                    "timeout_seconds" to prop("integer", "Optional timeout (seconds); notifies on timeout")
                ), listOf("command")))

                put(tool("manage", "Background PTY tasks: list spawned processes, inspect output/status, send_input (<enter>, <ctrl+c>...), or kill.", obj(
                    "action" to prop("string", "list|inspect|send_input|kill"),
                    "id" to prop("string", "Task id (not needed for list)"),
                    "input" to prop("string", "Input/control key (send_input)")
                ), listOf("action")))

                put(tool("wait", "Sleep N seconds, or wait for a background task.", obj(
                    "seconds" to prop("integer", "Seconds (sleep, or max wait; task default 30)"),
                    "id" to prop("string", "Background task id"),
                    "wait_for_finish" to prop("boolean", "With id: return when task ends (default true)")
                ), emptyList()))

                put(tool("mcp_list", "List enabled MCP servers and their tools (use server='browser_agent' for browser automation).", obj(
                    "server" to prop("string", "Optional MCP server name to list tools for")
                ), emptyList()))

                put(tool("mcp_call", "Call a tool on an enabled MCP server (e.g. server='browser_agent', tool='open_url' or 'assign_agent').", obj(
                    "server" to prop("string", "MCP server name"),
                    "tool" to prop("string", "Tool name"),
                    "arguments" to JSONObject().apply {
                        put("type", "object")
                        put("description", "Tool arguments JSON object")
                    }
                ), listOf("server", "tool")))
            }

            if (includeWebSearch) {
                put(tool("web_search", "Search the web for current information.", obj(
                    "query" to prop("string", "Search query")
                ), listOf("query")))
            }

            put(tool("final_message", "Deliver final response and end tool execution.", obj(
                "message" to prop("string", "Final response text")
            ), listOf("message")))
        }

        fun geminiToolsArray(includeWebSearch: Boolean = false, includeBaseTools: Boolean = true): JSONArray {
            return geminiToolsFromOpenAi(openAiToolsArray(includeWebSearch, includeBaseTools))
        }

        fun geminiToolsFromOpenAi(openAi: JSONArray): JSONArray {
            val decls = JSONArray()
            for (i in 0 until openAi.length()) {
                decls.put(openAi.getJSONObject(i).getJSONObject("function"))
            }
            return JSONArray().put(JSONObject().put("functionDeclarations", decls))
        }

        fun anthropicToolsArray(includeWebSearch: Boolean = false, includeBaseTools: Boolean = true): JSONArray {
            return anthropicToolsFromOpenAi(openAiToolsArray(includeWebSearch, includeBaseTools))
        }

        fun anthropicToolsFromOpenAi(openAi: JSONArray): JSONArray {
            val arr = JSONArray()
            for (i in 0 until openAi.length()) {
                val fn = openAi.getJSONObject(i).getJSONObject("function")
                arr.put(JSONObject().apply {
                    put("name", fn.getString("name"))
                    put("description", fn.getString("description"))
                    put("input_schema", fn.getJSONObject("parameters"))
                })
            }
            return arr
        }

        private fun tool(name: String, desc: String, props: JSONObject, req: List<String>) = JSONObject().apply {
            put("type", "function")
            put("function", JSONObject().apply {
                put("name", name)
                put("description", desc)
                put("parameters", JSONObject().apply {
                    put("type", "object")
                    put("properties", props)
                    put("required", JSONArray(req))
                })
            })
        }

        private fun obj(vararg pairs: Pair<String, JSONObject>) = JSONObject().apply {
            pairs.forEach { (k, v) -> put(k, v) }
        }

        private fun prop(type: String, desc: String) = JSONObject().apply {
            put("type", type)
            put("description", desc)
        }
    }
}
