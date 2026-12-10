package com.shado.localai.ui

import android.app.Application
import android.os.Build
import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shado.localai.data.ApiConfig
import com.shado.localai.data.ApiMessage
import com.shado.localai.data.ChatMessage
import com.shado.localai.data.ChatStorage
import com.shado.localai.data.LocalAiClient
import com.shado.localai.data.ModelConfig
import com.shado.localai.data.ToolLogEntry
import com.shado.localai.data.WebSearchProvider
import com.shado.localai.tools.AlpineSandbox
import com.shado.localai.tools.ToolDaemon
import com.shado.localai.tools.ToolExecutor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

data class Conversation(
    val id: Long = System.nanoTime(),
    val title: String = "New chat",
    val messages: MutableList<ChatMessage> = mutableStateListOf(),
    val messagesLoaded: Boolean = true
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = ChatStorage(application)
    private val client = LocalAiClient()
    private val toolExecutor = ToolExecutor(application)

    val apis = mutableStateListOf<ApiConfig>()
    val models = mutableStateListOf<ModelConfig>()
    var activeModelId by mutableStateOf<Long?>(null)
        private set

    val conversations = mutableStateListOf<Conversation>()
    var activeConversationId by mutableStateOf(0L)
        private set

    val activeConversation: Conversation
        get() = conversations.firstOrNull { it.id == activeConversationId } ?: conversations.first()

    val messages: List<ChatMessage>
        get() = activeConversation.messages

    val activeModel: ModelConfig?
        get() = models.firstOrNull { it.id == activeModelId } ?: models.firstOrNull()

    val activeApi: ApiConfig?
        get() = activeModel?.let { m -> apis.firstOrNull { it.id == m.apiId } }

    var isGenerating by mutableStateOf(false)
        private set
    var streamingMessageId by mutableStateOf<Long?>(null)
        private set
    var enableReasoning by mutableStateOf(true)
    var reasoningEffort by mutableStateOf("medium")
    var enableTools by mutableStateOf(true)
    var enableSandbox by mutableStateOf(false)
        private set
    var mountAndroidDirs by mutableStateOf(false)
        private set
    var sandboxNetworking by mutableStateOf(true)
        private set
    var showSandboxSetup by mutableStateOf(false)
        private set

    fun setSandboxEnabled(enabled: Boolean) {
        enableSandbox = enabled
        storage.setBoolPref("enable_sandbox", enabled)
        if (enabled) {
            viewModelScope.launch(Dispatchers.IO) {
                AlpineSandbox.ensureInstalled(getApplication(), sandboxNetworking)
            }
        }
    }

    fun setMountAndroidDirsEnabled(enabled: Boolean) {
        mountAndroidDirs = enabled
        storage.setBoolPref("mount_android_dirs", enabled)
    }

    fun setSandboxNetworkingEnabled(enabled: Boolean) {
        sandboxNetworking = enabled
        storage.setBoolPref("sandbox_networking", enabled)
    }

    fun skipSandboxSetup() {
        storage.setBoolPref("sandbox_setup_shown", true)
        setSandboxEnabled(false)
        showSandboxSetup = false
    }

    fun completeSandboxSetup(networking: Boolean, storageAccess: Boolean, success: Boolean) {
        storage.setBoolPref("sandbox_setup_shown", true)
        setSandboxNetworkingEnabled(networking)
        setMountAndroidDirsEnabled(storageAccess)
        setSandboxEnabled(success)
        showSandboxSetup = false
    }

    var activeWebSearchProvider by mutableStateOf<WebSearchProvider?>(null)
        private set
    val webSearchKeys = mutableStateMapOf<WebSearchProvider, String>()

    fun toggleWebSearchProvider(provider: WebSearchProvider) {
        activeWebSearchProvider = if (activeWebSearchProvider == provider) null else provider
        storage.setActiveWebSearchProvider(activeWebSearchProvider)
    }

    fun saveWebSearchKey(provider: WebSearchProvider, apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) webSearchKeys.remove(provider) else webSearchKeys[provider] = trimmed
        storage.saveWebSearchKeys(webSearchKeys)
    }

    fun activeReasoningLevels(): List<String> {
        val model = activeModel ?: return emptyList()
        if (!model.reasoningControl) return emptyList()
        val parsed = model.customReasoningLevels
            .split(',', ' ', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return parsed.ifEmpty { listOf("low", "medium", "high") }
    }

    fun selectApi(apiId: Long) {
        val firstModel = models.firstOrNull { it.apiId == apiId }
        if (firstModel != null) {
            selectModel(firstModel.id)
        }
    }

    private var generationJob: Job? = null

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
        streamingMessageId = null
        isGenerating = false
        viewModelScope.launch(Dispatchers.IO) { toolExecutor.killActiveTasks() }
        val conv = activeConversation
        storage.upsertConversation(conv.id, conv.title)
        storage.replaceMessages(conv.id, conv.messages)
    }

    var fetchedModels by mutableStateOf<List<String>>(emptyList())
        private set
    var isFetchingModels by mutableStateOf(false)
        private set
    var fetchError by mutableStateOf<String?>(null)
        private set

    init {
        apis.addAll(storage.loadApis())
        models.addAll(storage.loadModels())
        activeModelId = storage.getActiveModelId() ?: models.firstOrNull()?.id
        activeWebSearchProvider = storage.getActiveWebSearchProvider()
        webSearchKeys.putAll(storage.loadWebSearchKeys())
        enableSandbox = storage.getBoolPref("enable_sandbox", false)
        mountAndroidDirs = storage.getBoolPref("mount_android_dirs", false)
        sandboxNetworking = storage.getBoolPref("sandbox_networking", true)
        showSandboxSetup = !storage.getBoolPref("sandbox_setup_shown", false)
        if (enableSandbox) {
            viewModelScope.launch(Dispatchers.IO) {
                AlpineSandbox.ensureInstalled(getApplication(), sandboxNetworking)
            }
        }

        val storedConvs = storage.loadConversations()
        if (storedConvs.isEmpty()) {
            val fresh = Conversation()
            conversations.add(fresh)
            activeConversationId = fresh.id
        } else {
            storedConvs.forEach { sc ->
                conversations.add(Conversation(sc.id, sc.title, mutableStateListOf(), messagesLoaded = false))
            }
            val fresh = Conversation()
            conversations.add(0, fresh)
            activeConversationId = fresh.id
        }
    }

    fun newChat() {
        if (isGenerating) return
        if (activeConversation.messages.isEmpty()) return
        val conv = Conversation()
        conversations.add(0, conv)
        activeConversationId = conv.id
    }

    fun selectConversation(id: Long) {
        if (isGenerating) return
        val idx = conversations.indexOfFirst { it.id == id }
        if (idx >= 0) {
            val conv = conversations[idx]
            if (!conv.messagesLoaded) {
                conv.messages.addAll(storage.loadMessages(id))
                conversations[idx] = conv.copy(messagesLoaded = true)
            }
            activeConversationId = id
        }
    }

    fun deleteConversation(id: Long) {
        if (isGenerating) return
        storage.deleteConversation(id)
        java.io.File(getApplication<Application>().filesDir, "Artifact/$id").deleteRecursively()
        conversations.removeAll { it.id == id }
        if (conversations.isEmpty()) {
            val fresh = Conversation()
            conversations.add(fresh)
            activeConversationId = fresh.id
        } else if (activeConversationId == id) {
            activeConversationId = conversations.first().id
        }
    }

    fun renameConversation(id: Long, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        val idx = conversations.indexOfFirst { it.id == id }
        if (idx >= 0) {
            val updated = conversations[idx].copy(title = trimmed.take(40))
            conversations[idx] = updated
            storage.upsertConversation(id, updated.title)
        }
    }

    fun forkConversation(id: Long) {
        if (isGenerating) return
        val source = conversations.firstOrNull { it.id == id } ?: return
        val sourceMsgs = if (source.messagesLoaded) source.messages else storage.loadMessages(id)
        val newId = System.nanoTime()
        val forkedTitle = "${source.title.take(32)} (Fork)"
        val copiedMessages = mutableStateListOf<ChatMessage>().apply {
            sourceMsgs.forEachIndexed { idx, msg ->
                add(msg.copy(id = newId + idx + 1))
            }
        }
        val forked = Conversation(id = newId, title = forkedTitle, messages = copiedMessages)
        conversations.add(0, forked)
        activeConversationId = newId
        storage.upsertConversation(newId, forkedTitle)
        storage.replaceMessages(newId, copiedMessages)
    }

    fun saveApi(api: ApiConfig) {
        storage.saveApi(api)
        val idx = apis.indexOfFirst { it.id == api.id }
        if (idx >= 0) apis[idx] = api else apis.add(api)
    }

    fun deleteApi(apiId: Long) {
        storage.deleteApi(apiId)
        apis.removeAll { it.id == apiId }
        models.removeAll { it.apiId == apiId }
        if (activeModelId != null && models.none { it.id == activeModelId }) {
            activeModelId = models.firstOrNull()?.id
            activeModelId?.let { storage.setActiveModelId(it) }
        }
    }

    fun saveModel(model: ModelConfig) {
        storage.saveModel(model)
        val idx = models.indexOfFirst { it.id == model.id }
        if (idx >= 0) models[idx] = model else models.add(model)
        if (activeModelId == null) {
            selectModel(model.id)
        }
    }

    fun deleteModel(modelId: Long) {
        storage.deleteModel(modelId)
        models.removeAll { it.id == modelId }
        if (activeModelId == modelId) {
            activeModelId = models.firstOrNull()?.id
            activeModelId?.let { storage.setActiveModelId(it) }
        }
    }

    fun selectModel(modelId: Long) {
        activeModelId = modelId
        storage.setActiveModelId(modelId)
        val levels = activeReasoningLevels()
        if (levels.isNotEmpty() && reasoningEffort !in levels) {
            reasoningEffort = levels.first()
        }
    }

    fun fetchModelsForApi(api: ApiConfig) {
        isFetchingModels = true
        fetchError = null
        fetchedModels = emptyList()
        viewModelScope.launch {
            try {
                fetchedModels = client.fetchModels(api)
            } catch (e: Exception) {
                fetchError = e.message ?: "Failed to fetch models"
            } finally {
                isFetchingModels = false
            }
        }
    }

    fun sendPrompt(prompt: String, imagesBase64: List<String> = emptyList()) {
        val trimmed = prompt.trim()
        if ((trimmed.isEmpty() && imagesBase64.isEmpty()) || isGenerating) return

        val model = activeModel
        val api = activeApi
        val conv = activeConversation

        val isFirstTurn = conv.messages.isEmpty()
        if (isFirstTurn) {
            val idx = conversations.indexOfFirst { it.id == conv.id }
            val shortTitle = (trimmed.ifEmpty { "Image prompt" }).replace("\n", " ").take(36)
            if (idx >= 0) {
                conversations[idx] = conv.copy(title = shortTitle)
            }
            storage.upsertConversation(conv.id, shortTitle)
        }

        conv.messages.add(ChatMessage(role = "user", content = trimmed, imagesBase64 = imagesBase64))
        storage.replaceMessages(conv.id, conv.messages)

        if (api == null || model == null) {
            conv.messages.add(
                ChatMessage(
                    role = "assistant",
                    content = "No API or model configured. Open the drawer → Settings to add an API and select a model.",
                    isError = true
                )
            )
            storage.replaceMessages(conv.id, conv.messages)
            return
        }

        isGenerating = true
        generationJob = viewModelScope.launch {
            val assistantId = System.nanoTime()
            try {
                compactIfNeeded(conv, api, model)
                val historyToSend = conv.messages.toList()
                conv.messages.add(ChatMessage(id = assistantId, role = "assistant", content = ""))
                streamingMessageId = assistantId

                streamIntoMessage(conv, assistantId, api, model, historyToSend)

                if (isFirstTurn) {
                    val replyText = conv.messages.firstOrNull { it.id == assistantId }?.content.orEmpty()
                    if (replyText.isNotBlank()) {
                        launch { generateChatTitle(conv.id, trimmed, replyText, api, model) }
                    }
                }
            } catch (_: CancellationException) {
                // Stopped by user; keep partial response
            } catch (e: Exception) {
                val idx = conv.messages.indexOfFirst { it.id == assistantId }
                val errMsg = ChatMessage(
                    id = assistantId,
                    role = "assistant",
                    content = "Error: ${e.message ?: "Request failed"}",
                    isError = true
                )
                if (idx >= 0) conv.messages[idx] = errMsg else conv.messages.add(errMsg)
            } finally {
                streamingMessageId = null
                val currentTitle = conversations.firstOrNull { it.id == conv.id }?.title ?: conv.title
                storage.upsertConversation(conv.id, currentTitle)
                storage.replaceMessages(conv.id, conv.messages)
                isGenerating = false
            }
        }
    }

    private suspend fun streamIntoMessage(
        conv: Conversation,
        assistantId: Long,
        api: ApiConfig,
        model: ModelConfig,
        history: List<ChatMessage>
    ) {
        val effort = if (model.reasoningControl && reasoningEffort.isNotBlank() && !reasoningEffort.equals("off", ignoreCase = true)) {
            reasoningEffort
        } else {
            null
        }
        val useTools = model.supportsTools && enableTools
        val apiHistory = history.filter { !it.isError }
            .map { ApiMessage(it.role, it.content, it.imagesBase64) }
            .toMutableList()

        val wsProvider = activeWebSearchProvider
        val wsKey = wsProvider?.let { webSearchKeys[it].orEmpty() }.orEmpty()
        val wsReady = useTools && wsProvider != null && (!wsProvider.requiresKey || wsKey.isNotBlank())
        val sandboxOn = useTools && enableSandbox
        val mountOn = sandboxOn && mountAndroidDirs
        val convArtifactDir = AlpineSandbox.artifactDir(getApplication(), conv.id)

        val basePrompt = buildString {
            appendLine("Running on Android ${Build.VERSION.RELEASE} (${Build.MANUFACTURER} ${Build.MODEL}, ${Build.SUPPORTED_ABIS.firstOrNull() ?: "aarch64"}). To display web or local images inline in chat, use Markdown image syntax: ![description](url_or_path).")
            if (sandboxOn) {
                appendLine("Sandbox mode is ON: tools run inside an unprivileged Alpine Linux 3.25 (proot, aarch64) userland with emulated root (uid=0), working directory /root (~), and networking/DNS preconfigured (apk add works).")
                appendLine("Alpine paths:")
                appendLine("- Alpine Home: /root (~)")
                appendLine("- App Workspace (persistent host bind): /root/home (maps to ${ToolDaemon.homeDir.absolutePath})")
                appendLine("- Conversation Artifacts (save or copy generated images/charts/files here FIRST before referencing them in Markdown): /artifacts (host: ${convArtifactDir.absolutePath})")
                if (mountOn) {
                    appendLine("- Android External Storage: /storage/emulated/0 (also /sdcard and /mnt/sdcard)")
                    appendLine("- Android Downloads: /mnt/downloads")
                    appendLine("- Android Pictures: /mnt/pictures")
                } else {
                    appendLine("- Android storage directories are NOT mounted in /mnt (Mount Android Dirs is OFF).")
                }
            } else {
                appendLine("Storage paths:")
                appendLine("- Home: ${ToolDaemon.homeDir.absolutePath}")
                appendLine("- Conversation Artifacts (save or copy generated images/charts/files here FIRST before referencing them in Markdown): ${convArtifactDir.absolutePath}")
                appendLine("- External Storage: ${Environment.getExternalStorageDirectory().absolutePath}")
                appendLine("- Downloads: ${Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath}")
                appendLine("- Pictures: ${Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES).absolutePath}")
            }
            val artExample = if (sandboxOn) "/artifacts/chart.png" else "${convArtifactDir.absolutePath}/chart.png"
            appendLine("IMPORTANT: Before displaying any local image in Markdown, save or copy it into the Conversation Artifacts directory and reference that exact path (e.g. ![Chart]($artExample)) so the app can load it.")
            if (useTools) {
                val wsNote = if (wsReady) " Also use web_search for live web lookups." else ""
                val envNote = if (sandboxOn) "inside Alpine Linux (/bin/sh, /root)" else "in ${ToolDaemon.homeDir.absolutePath} using /system/bin/sh"
                val apkNote = if (sandboxOn) " Prefer Alpine apk add (e.g. apk add py3-matplotlib py3-pillow) over pip3 install when installing Python/CLI packages." else ""
                append("You have shell/file tools $envNote. Use read_file, write_file, run_command (5s wait, then background), manage (inspect, send_input, kill), wait (sleep N seconds, set a timer on a task, or wait until a task finishes), and final_message.$apkNote$wsNote IMPORTANT: While using tools, do NOT generate normal user-facing text/content alongside tool calls — only emit tool calls (and reasoning if applicable). Output your normal response content only after all tool calls are finished (or via final_message).")
            }
            appendLine()
            append("At the very end of your final response, suggest up to 5 concise follow-up prompts (3-8 words each) for the user inside XML tags: <followups><followup>...</followup></followups>.")
        }.trim()

        val sysIdx = apiHistory.indexOfFirst { it.role == "system" }
        if (sysIdx >= 0) {
            apiHistory[sysIdx] = apiHistory[sysIdx].copy(content = "$basePrompt\n${apiHistory[sysIdx].content}")
        } else {
            apiHistory.add(0, ApiMessage(role = "system", content = basePrompt))
        }

        if (useTools) {
            val pendingNotes = ToolDaemon.pollNotifications()
            if (pendingNotes != "[]" && pendingNotes.isNotBlank()) {
                apiHistory.add(ApiMessage(role = "user", content = "[Task Notifications]\n$pendingNotes"))
            }
        }

        val logs = mutableListOf<ToolLogEntry>()
        val accumulatedContentSb = StringBuilder()
        val accumulatedThinkSb = StringBuilder()
        var thoughtStartMs = 0L
        var totalThoughtMs = 0L
        var emptyNudges = 0

        for (round in 0 until 50) {
            val prefixContent = accumulatedContentSb.toString()
            val prefixThink = accumulatedThinkSb.toString()
            val rawContentSb = StringBuilder()
            val explicitThinkSb = StringBuilder()
            var lastFlush = 0L

            fun splitThinkTags(): Pair<String, String> {
                val raw = rawContentSb.toString()
                val explicit = explicitThinkSb.toString()
                if (explicit.isNotEmpty() || !raw.startsWith("<think>")) {
                    return raw to explicit
                }
                val endIdx = raw.indexOf("</think>")
                return if (endIdx < 0) {
                    "" to raw.removePrefix("<think>")
                } else {
                    val thinkPart = raw.substring(7, endIdx).trim()
                    val ansPart = raw.substring(endIdx + 8).trimStart()
                    ansPart to thinkPart
                }
            }

            val toolCalls = client.streamWithTools(
                api = api,
                modelId = model.modelId,
                history = apiHistory,
                reasoningEffort = effort,
                enableTools = useTools && round < 49,
                includeWebSearch = wsReady
            ) { textChunk, thinkChunk ->
                if (thinkChunk.isNotEmpty() && thoughtStartMs == 0L) {
                    thoughtStartMs = android.os.SystemClock.uptimeMillis()
                }
                if (textChunk.isNotEmpty() && thoughtStartMs > 0L) {
                    totalThoughtMs += android.os.SystemClock.uptimeMillis() - thoughtStartMs
                    thoughtStartMs = 0L
                }
                if (textChunk.isNotEmpty()) rawContentSb.append(textChunk)
                if (thinkChunk.isNotEmpty()) explicitThinkSb.append(thinkChunk)
                val now = android.os.SystemClock.uptimeMillis()
                if (now - lastFlush >= 80L) {
                    lastFlush = now
                    val (cSnap, tSnap) = splitThinkTags()
                    val combinedC = if (prefixContent.isNotEmpty() && cSnap.isNotEmpty()) "$prefixContent\n\n$cSnap" else (prefixContent + cSnap)
                    val combinedT = if (prefixThink.isNotEmpty() && tSnap.isNotEmpty()) "$prefixThink\n\n$tSnap" else (prefixThink + tSnap)
                    val (cleanC, parsedFollowups) = parseFollowups(combinedC)
                    withContext(Dispatchers.Main) {
                        val idx = conv.messages.indexOfFirst { it.id == assistantId }
                        if (idx >= 0) {
                            conv.messages[idx] = conv.messages[idx].copy(
                                content = cleanC,
                                thinking = combinedT,
                                followups = parsedFollowups
                            )
                        }
                    }
                }
            }

            if (thoughtStartMs > 0L) {
                totalThoughtMs += android.os.SystemClock.uptimeMillis() - thoughtStartMs
                thoughtStartMs = 0L
            }
            val thoughtSec = if (totalThoughtMs > 0L) ((totalThoughtMs + 500L) / 1000L).toInt().coerceAtLeast(1) else 0

            val (roundContent, roundThinking) = splitThinkTags()
            if (roundContent.isNotBlank()) {
                if (accumulatedContentSb.isNotEmpty()) accumulatedContentSb.append("\n\n")
                accumulatedContentSb.append(roundContent.trim())
            }
            if (roundThinking.isNotBlank()) {
                if (accumulatedThinkSb.isNotEmpty()) accumulatedThinkSb.append("\n\n")
                accumulatedThinkSb.append(roundThinking.trim())
            }

            if (toolCalls.isEmpty()) {
                val finalContent = accumulatedContentSb.toString().trim()
                if (finalContent.isBlank() && emptyNudges < 2 && round < 48) {
                    emptyNudges++
                    apiHistory.add(
                        ApiMessage(
                            role = "user",
                            content = "Continue: call the next tool (use wait or manage if a background task is running) or provide your final response now."
                        )
                    )
                    continue
                }
                val (cleanC, parsedFollowups) = parseFollowups(finalContent)
                val idx = conv.messages.indexOfFirst { it.id == assistantId }
                if (idx >= 0) {
                    conv.messages[idx] = conv.messages[idx].copy(
                        content = cleanC,
                        thinking = accumulatedThinkSb.toString().trim(),
                        thoughtSeconds = thoughtSec,
                        toolLogs = logs.toList(),
                        followups = parsedFollowups
                    )
                }
                break
            }

            apiHistory.add(
                ApiMessage(
                    role = "assistant",
                    content = roundContent,
                    toolCalls = toolCalls
                )
            )

            var finishedByFinal = false
            for (call in toolCalls) {
                val thinkPos = accumulatedThinkSb.length
                var pendingIdx = when (call.name) {
                    "web_search" -> {
                        val q = runCatching {
                            val o = org.json.JSONObject(call.argumentsJson)
                            o.optString("query").ifBlank { o.optString("q") }.trim()
                        }.getOrDefault("")
                        logs.add(ToolLogEntry("Searching $q", thinkOffset = thinkPos, icon = "globe"))
                        logs.lastIndex
                    }
                    "wait", "sleep" -> {
                        val (idArg, secArg) = runCatching {
                            val o = org.json.JSONObject(call.argumentsJson)
                            o.optString("id").trim() to o.optInt("seconds", 5)
                        }.getOrDefault("" to 5)
                        val lbl = if (idArg.isNotBlank()) "Running $idArg..." else "Sleeping ${secArg}s..."
                        logs.add(ToolLogEntry(lbl, thinkOffset = thinkPos, icon = "clock"))
                        logs.lastIndex
                    }
                    "run_command" -> {
                        val cmdArg = runCatching {
                            org.json.JSONObject(call.argumentsJson).optString("command").trim().replace("\n", " ").take(36)
                        }.getOrDefault("command")
                        logs.add(ToolLogEntry("Running $cmdArg", thinkOffset = thinkPos, icon = "terminal"))
                        logs.lastIndex
                    }
                    else -> -1
                }
                if (pendingIdx >= 0) {
                    val idx = conv.messages.indexOfFirst { it.id == assistantId }
                    if (idx >= 0) {
                        conv.messages[idx] = conv.messages[idx].copy(
                            thinking = accumulatedThinkSb.toString().trim(),
                            toolLogs = logs.toList()
                        )
                    }
                }

                val res = runInterruptible(Dispatchers.IO) {
                    toolExecutor.execute(
                        call = call,
                        webSearchProvider = wsProvider,
                        webSearchApiKey = wsKey,
                        enableSandbox = sandboxOn,
                        mountAndroidDirs = mountOn,
                        enableSandboxNetworking = sandboxNetworking,
                        conversationId = conv.id
                    ) { pLabel, pDetail, pOutput, pIcon ->
                        if (pendingIdx >= 0) {
                            val updated = ToolLogEntry(pLabel, pDetail, pOutput, thinkOffset = thinkPos, icon = pIcon)
                            viewModelScope.launch(Dispatchers.Main) {
                                logs[pendingIdx] = updated
                                val idx = conv.messages.indexOfFirst { it.id == assistantId }
                                if (idx >= 0) {
                                    conv.messages[idx] = conv.messages[idx].copy(
                                        thinking = accumulatedThinkSb.toString().trim(),
                                        toolLogs = logs.toList()
                                    )
                                }
                            }
                        }
                    }
                }
                val finalEntry = ToolLogEntry(res.uiLabel, res.uiDetail, res.uiOutput, thinkOffset = thinkPos, icon = res.uiIcon)
                if (pendingIdx >= 0) logs[pendingIdx] = finalEntry else logs.add(finalEntry)
                if (res.isFinalMessage && !res.finalText.isNullOrBlank()) {
                    if (accumulatedContentSb.isNotEmpty()) accumulatedContentSb.append("\n\n")
                    accumulatedContentSb.append(res.finalText.trim())
                }
                val (cleanC, parsedFollowups) = parseFollowups(accumulatedContentSb.toString().trim())
                val idx = conv.messages.indexOfFirst { it.id == assistantId }
                if (idx >= 0) {
                    conv.messages[idx] = conv.messages[idx].copy(
                        content = cleanC,
                        thinking = accumulatedThinkSb.toString().trim(),
                        thoughtSeconds = thoughtSec,
                        toolLogs = logs.toList(),
                        followups = parsedFollowups
                    )
                }
                apiHistory.add(
                    ApiMessage(
                        role = "tool",
                        content = res.outputText,
                        toolCallId = call.callId,
                        toolName = call.name
                    )
                )
                if (res.imageBase64 != null && model.isMultimodal) {
                    apiHistory.add(
                        ApiMessage(
                            role = "user",
                            content = "Attached image from read_file:",
                            imagesBase64 = listOf(res.imageBase64)
                        )
                    )
                }
                if (res.isFinalMessage) {
                    finishedByFinal = true
                }
            }
            if (finishedByFinal) break

            val midNotes = ToolDaemon.pollNotifications()
            if (midNotes != "[]" && midNotes.isNotBlank()) {
                apiHistory.add(ApiMessage(role = "user", content = "[Task Notifications]\n$midNotes"))
            }
        }
    }

    private fun parseFollowups(raw: String): Pair<String, List<String>> {
        val openWrapIdx = raw.indexOf("<followups", ignoreCase = true)
        val openItemIdx = raw.indexOf("<followup", ignoreCase = true)
        val cutIdx = when {
            openWrapIdx >= 0 && openItemIdx >= 0 -> minOf(openWrapIdx, openItemIdx)
            openWrapIdx >= 0 -> openWrapIdx
            openItemIdx >= 0 -> openItemIdx
            else -> -1
        }
        if (cutIdx < 0) return raw to emptyList()

        val cleanContent = raw.substring(0, cutIdx).trimEnd()
        val xmlTail = raw.substring(cutIdx)
        val items = FOLLOWUP_ITEM_REGEX.findAll(xmlTail)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotEmpty() }
            .take(5)
            .toList()
        return cleanContent to items
    }

    companion object {
        private val FOLLOWUP_ITEM_REGEX = Regex("<followup>(.*?)</followup>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    }

    private suspend fun generateChatTitle(
        convId: Long,
        userPrompt: String,
        reply: String,
        api: ApiConfig,
        model: ModelConfig
    ) {
        val titlePrompt = "Reply with ONLY a 2-5 word title for this chat, no quotes or punctuation:\nUser: ${userPrompt.take(200)}\nAssistant: ${reply.take(200)}"
        val title = runCatching {
            client.sendMessage(
                api = api,
                modelId = model.modelId,
                history = listOf(ChatMessage(role = "user", content = titlePrompt))
            ).trim().replace("\"", "").take(40)
        }.getOrNull()
        if (!title.isNullOrBlank()) {
            val idx = conversations.indexOfFirst { it.id == convId }
            if (idx >= 0) {
                conversations[idx] = conversations[idx].copy(title = title)
            }
            storage.upsertConversation(convId, title)
        }
    }

    fun clearChat() {
        if (!isGenerating) {
            activeConversation.messages.clear()
            storage.replaceMessages(activeConversation.id, emptyList())
        }
    }

    fun editMessage(messageId: Long, newContent: String) {
        val trimmed = newContent.trim()
        if (trimmed.isEmpty() || isGenerating) return
        val conv = activeConversation
        val idx = conv.messages.indexOfFirst { it.id == messageId }
        if (idx >= 0) {
            conv.messages[idx] = conv.messages[idx].copy(content = trimmed, isError = false)
            storage.replaceMessages(conv.id, conv.messages)
        }
    }

    fun regenerateFromMessage(messageId: Long) {
        if (isGenerating) return
        val model = activeModel ?: return
        val api = activeApi ?: return
        val conv = activeConversation
        val idx = conv.messages.indexOfFirst { it.id == messageId }
        if (idx < 0) return

        val target = conv.messages[idx]
        val cutIndex = if (target.role == "user") idx + 1 else idx
        if (cutIndex <= 0) return

        while (conv.messages.size > cutIndex) {
            conv.messages.removeAt(conv.messages.lastIndex)
        }
        storage.replaceMessages(conv.id, conv.messages)

        isGenerating = true
        generationJob = viewModelScope.launch {
            val assistantId = System.nanoTime()
            try {
                compactIfNeeded(conv, api, model)
                val historyToSend = conv.messages.toList()
                conv.messages.add(ChatMessage(id = assistantId, role = "assistant", content = ""))
                streamingMessageId = assistantId
                streamIntoMessage(conv, assistantId, api, model, historyToSend)
            } catch (_: CancellationException) {
                // Stopped by user; keep partial response
            } catch (e: Exception) {
                val idx = conv.messages.indexOfFirst { it.id == assistantId }
                val errMsg = ChatMessage(
                    id = assistantId,
                    role = "assistant",
                    content = "Error: ${e.message ?: "Request failed"}",
                    isError = true
                )
                if (idx >= 0) conv.messages[idx] = errMsg else conv.messages.add(errMsg)
            } finally {
                streamingMessageId = null
                storage.upsertConversation(conv.id, conv.title)
                storage.replaceMessages(conv.id, conv.messages)
                isGenerating = false
            }
        }
    }

    private suspend fun compactIfNeeded(conv: Conversation, api: ApiConfig, model: ModelConfig) {
        val valid = conv.messages.filter { !it.isError }
        if (valid.size <= 6) return
        val estimatedTokens = valid.sumOf { it.content.length / 4 + 4 }
        val threshold = (model.contextLimit * 0.85).toInt()
        if (estimatedTokens < threshold) return

        val keepCount = 4
        val toCompact = valid.dropLast(keepCount)
        val kept = valid.takeLast(keepCount)
        val summaryPrompt = buildString {
            appendLine("Summarize the following conversation concisely, preserving key facts, decisions, and code/context:")
            toCompact.forEach { appendLine("${it.role}: ${it.content}") }
        }
        val summary = runCatching {
            client.sendMessage(
                api = api,
                modelId = model.modelId,
                history = listOf(ChatMessage(role = "user", content = summaryPrompt))
            )
        }.getOrElse {
            toCompact.joinToString("\n") { "${it.role}: ${it.content.take(200)}" }
        }

        conv.messages.clear()
        conv.messages.add(ChatMessage(role = "system", content = "Previous conversation summary:\n$summary"))
        conv.messages.addAll(kept)
    }
}
