package com.shado.localai.data

import com.shado.localai.tools.ToolCallRequest
import com.shado.localai.tools.ToolExecutor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class ApiMessage(
    val role: String, // "system", "user", "assistant", "tool"
    val content: String = "",
    val imagesBase64: List<String> = emptyList(),
    val toolCalls: List<ToolCallRequest> = emptyList(),
    val toolCallId: String? = null,
    val toolName: String? = null
)

class LocalAiClient {

    suspend fun sendMessage(
        api: ApiConfig,
        modelId: String,
        history: List<ChatMessage>
    ): String = withContext(Dispatchers.IO) {
        val cleanBase = api.baseUrl.trimEnd('/')
        val valid = history.filter { !it.isError }.map { ApiMessage(it.role, it.content, it.imagesBase64) }

        when (api.provider.protocol) {
            ApiProtocol.OPENAI_COMPATIBLE -> sendOpenAiCompatible(cleanBase, api.apiKey, modelId, valid)
            ApiProtocol.GEMINI -> sendGemini(cleanBase, api.apiKey, modelId, valid)
            ApiProtocol.ANTHROPIC -> sendAnthropic(cleanBase, api.apiKey, modelId, valid)
            ApiProtocol.COHERE -> sendCohere(cleanBase, api.apiKey, modelId, valid)
        }
    }

    suspend fun streamWithTools(
        api: ApiConfig,
        modelId: String,
        history: List<ApiMessage>,
        reasoningEffort: String? = null,
        enableTools: Boolean = false,
        includeWebSearch: Boolean = false,
        customToolsOpenAi: JSONArray? = null,
        onChunk: suspend (text: String, thinking: String) -> Unit
    ): List<ToolCallRequest> = withContext(Dispatchers.IO) {
        val cleanBase = api.baseUrl.trimEnd('/')
        when (api.provider.protocol) {
            ApiProtocol.OPENAI_COMPATIBLE ->
                streamOpenAiCompatible(cleanBase, api.apiKey, modelId, history, reasoningEffort, enableTools, includeWebSearch, customToolsOpenAi, onChunk)
            ApiProtocol.GEMINI ->
                streamGemini(cleanBase, api.apiKey, modelId, history, reasoningEffort, enableTools, includeWebSearch, customToolsOpenAi, onChunk)
            ApiProtocol.ANTHROPIC ->
                streamAnthropic(cleanBase, api.apiKey, modelId, history, enableTools, includeWebSearch, customToolsOpenAi, onChunk)
            ApiProtocol.COHERE -> {
                streamCohere(cleanBase, api.apiKey, modelId, history, onChunk)
                emptyList()
            }
        }
    }

    suspend fun fetchModels(api: ApiConfig): List<String> = withContext(Dispatchers.IO) {
        val cleanBase = api.baseUrl.trimEnd('/')
        when (api.provider.protocol) {
            ApiProtocol.OPENAI_COMPATIBLE -> {
                val json = JSONObject(httpGet("$cleanBase/models", mapOf("Authorization" to "Bearer ${api.apiKey}")))
                val data = json.optJSONArray("data") ?: return@withContext emptyList()
                (0 until data.length()).mapNotNull { data.optJSONObject(it)?.optString("id")?.takeIf { s -> s.isNotEmpty() } }
            }
            ApiProtocol.GEMINI -> {
                val json = JSONObject(httpGet("$cleanBase/models?key=${api.apiKey}", emptyMap()))
                val models = json.optJSONArray("models") ?: return@withContext emptyList()
                (0 until models.length()).mapNotNull {
                    models.optJSONObject(it)?.optString("name")?.removePrefix("models/")?.takeIf { s -> s.isNotEmpty() }
                }
            }
            ApiProtocol.ANTHROPIC -> {
                val headers = mapOf("x-api-key" to api.apiKey, "anthropic-version" to "2023-06-01")
                val json = JSONObject(httpGet("$cleanBase/models", headers))
                val data = json.optJSONArray("data") ?: return@withContext emptyList()
                (0 until data.length()).mapNotNull { data.optJSONObject(it)?.optString("id")?.takeIf { s -> s.isNotEmpty() } }
            }
            ApiProtocol.COHERE -> {
                val json = JSONObject(httpGet("$cleanBase/models", mapOf("Authorization" to "Bearer ${api.apiKey}")))
                val models = json.optJSONArray("models") ?: return@withContext emptyList()
                (0 until models.length()).mapNotNull { models.optJSONObject(it)?.optString("name")?.takeIf { s -> s.isNotEmpty() } }
            }
        }
    }

    private fun buildOpenAiPayload(
        modelId: String,
        history: List<ApiMessage>,
        stream: Boolean,
        reasoningEffort: String? = null,
        enableTools: Boolean = false,
        includeWebSearch: Boolean = false,
        customToolsOpenAi: JSONArray? = null
    ): String {
        val messagesArray = JSONArray().apply {
            history.forEach { msg ->
                put(JSONObject().apply {
                    put("role", msg.role)
                    if (msg.role == "tool") {
                        put("tool_call_id", msg.toolCallId ?: "")
                        put("content", msg.content)
                    } else if (msg.toolCalls.isNotEmpty()) {
                        if (msg.content.isNotBlank()) put("content", msg.content) else put("content", JSONObject.NULL)
                        put("tool_calls", JSONArray().apply {
                            msg.toolCalls.forEach { tc ->
                                put(JSONObject().apply {
                                    put("id", tc.callId)
                                    put("type", "function")
                                    put("function", JSONObject().apply {
                                        put("name", tc.name)
                                        put("arguments", tc.argumentsJson)
                                    })
                                })
                            }
                        })
                    } else if (msg.imagesBase64.isEmpty()) {
                        put("content", msg.content)
                    } else {
                        val parts = JSONArray()
                        if (msg.content.isNotBlank()) {
                            parts.put(JSONObject().put("type", "text").put("text", msg.content))
                        }
                        msg.imagesBase64.forEach { b64 ->
                            parts.put(
                                JSONObject()
                                    .put("type", "image_url")
                                    .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$b64"))
                            )
                        }
                        put("content", parts)
                    }
                })
            }
        }
        return JSONObject().apply {
            put("model", modelId)
            put("messages", messagesArray)
            put("stream", stream)
            if (!reasoningEffort.isNullOrBlank()) {
                put("reasoning_effort", reasoningEffort)
            }
            if (customToolsOpenAi != null) {
                put("tools", customToolsOpenAi)
            } else if (enableTools || includeWebSearch) {
                put("tools", ToolExecutor.openAiToolsArray(includeWebSearch, includeBaseTools = enableTools))
            }
        }.toString()
    }

    private fun sendOpenAiCompatible(baseUrl: String, apiKey: String, modelId: String, history: List<ApiMessage>): String {
        val headers = buildMap {
            put("Content-Type", "application/json")
            if (apiKey.isNotBlank()) put("Authorization", "Bearer $apiKey")
        }
        val resp = httpPost("$baseUrl/chat/completions", buildOpenAiPayload(modelId, history, false), headers)
        return JSONObject(resp).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
    }

    private suspend fun streamOpenAiCompatible(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        history: List<ApiMessage>,
        reasoningEffort: String?,
        enableTools: Boolean,
        includeWebSearch: Boolean,
        customToolsOpenAi: JSONArray? = null,
        onChunk: suspend (String, String) -> Unit
    ): List<ToolCallRequest> {
        val headers = buildMap {
            put("Content-Type", "application/json")
            put("Accept", "text/event-stream")
            if (apiKey.isNotBlank()) put("Authorization", "Bearer $apiKey")
        }
        val callIds = mutableMapOf<Int, String>()
        val callNames = mutableMapOf<Int, String>()
        val callArgs = mutableMapOf<Int, StringBuilder>()

        httpStreamSse(
            "$baseUrl/chat/completions",
            buildOpenAiPayload(modelId, history, true, reasoningEffort, enableTools, includeWebSearch, customToolsOpenAi),
            headers
        ) { data ->
            if (data == "[DONE]") return@httpStreamSse
            val json = JSONObject(data)
            val delta = json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("delta") ?: return@httpStreamSse
            val reasoning = delta.optString("reasoning_content").ifEmpty { delta.optString("reasoning") }
            val content = delta.optString("content")
            if (reasoning.isNotEmpty() || content.isNotEmpty()) {
                onChunk(content, reasoning)
            }
            val tcArr = delta.optJSONArray("tool_calls")
            if (tcArr != null) {
                for (i in 0 until tcArr.length()) {
                    val tc = tcArr.optJSONObject(i) ?: continue
                    val idx = tc.optInt("index", i)
                    val id = tc.optString("id")
                    if (id.isNotEmpty()) callIds[idx] = id
                    val fn = tc.optJSONObject("function")
                    if (fn != null) {
                        val name = fn.optString("name")
                        if (name.isNotEmpty()) callNames[idx] = name
                        val argChunk = fn.optString("arguments")
                        if (argChunk.isNotEmpty()) {
                            callArgs.getOrPut(idx) { StringBuilder() }.append(argChunk)
                        }
                    }
                }
            }
        }

        return callNames.keys.sorted().map { idx ->
            ToolCallRequest(
                callId = callIds[idx] ?: "call_$idx",
                name = callNames[idx].orEmpty(),
                argumentsJson = callArgs[idx]?.toString().orEmpty().ifBlank { "{}" }
            )
        }
    }

    private fun buildGeminiPayload(
        history: List<ApiMessage>,
        reasoningEffort: String? = null,
        enableTools: Boolean = false,
        includeWebSearch: Boolean = false,
        customToolsOpenAi: JSONArray? = null
    ): String {
        val contents = JSONArray().apply {
            history.filter { it.role != "system" }.forEach { msg ->
                val parts = JSONArray()
                if (msg.role == "tool") {
                    parts.put(
                        JSONObject().put(
                            "functionResponse",
                            JSONObject().apply {
                                put("name", msg.toolName ?: "tool")
                                put("response", JSONObject().put("result", msg.content))
                            }
                        )
                    )
                } else if (msg.toolCalls.isNotEmpty()) {
                    msg.toolCalls.forEach { tc ->
                        parts.put(
                            JSONObject().apply {
                                put(
                                    "functionCall",
                                    JSONObject().apply {
                                        put("name", tc.name)
                                        put("args", runCatching { JSONObject(tc.argumentsJson) }.getOrElse { JSONObject() })
                                    }
                                )
                                if (!tc.thoughtSignature.isNullOrBlank()) {
                                    put("thoughtSignature", tc.thoughtSignature)
                                }
                            }
                        )
                    }
                } else {
                    if (msg.content.isNotBlank()) parts.put(JSONObject().put("text", msg.content))
                    msg.imagesBase64.forEach { b64 ->
                        parts.put(
                            JSONObject().put(
                                "inlineData",
                                JSONObject().put("mimeType", "image/jpeg").put("data", b64)
                            )
                        )
                    }
                }
                put(JSONObject().apply {
                    put("role", if (msg.role == "assistant") "model" else "user")
                    put("parts", parts)
                })
            }
        }
        return JSONObject().apply {
            put("contents", contents)
            val sys = history.firstOrNull { it.role == "system" }
            if (sys != null) {
                put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sys.content))))
            }
            if (customToolsOpenAi != null) {
                put("tools", ToolExecutor.geminiToolsFromOpenAi(customToolsOpenAi))
            } else if (enableTools || includeWebSearch) {
                put("tools", ToolExecutor.geminiToolsArray(includeWebSearch, includeBaseTools = enableTools))
            }
            if (reasoningEffort != null) {
                val tc = JSONObject().apply {
                    put("includeThoughts", true)
                    when (reasoningEffort.lowercase()) {
                        "low" -> put("thinkingBudget", 1024)
                        "medium" -> put("thinkingBudget", 4096)
                        "high" -> put("thinkingBudget", 8192)
                        else -> put("thinkingBudget", 4096)
                    }
                }
                put("generationConfig", JSONObject().put("thinkingConfig", tc))
            }
        }.toString()
    }

    private fun sendGemini(baseUrl: String, apiKey: String, modelId: String, history: List<ApiMessage>): String {
        val resp = httpPost(
            "$baseUrl/models/$modelId:generateContent?key=$apiKey",
            buildGeminiPayload(history),
            mapOf("Content-Type" to "application/json")
        )
        return JSONObject(resp).getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
    }

    private suspend fun streamGemini(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        history: List<ApiMessage>,
        reasoningEffort: String?,
        enableTools: Boolean,
        includeWebSearch: Boolean,
        customToolsOpenAi: JSONArray? = null,
        onChunk: suspend (String, String) -> Unit
    ): List<ToolCallRequest> {
        val calls = mutableListOf<ToolCallRequest>()
        var receivedAnyText = false
        var lastFinishReason: String? = null
        httpStreamSse(
            "$baseUrl/models/$modelId:streamGenerateContent?alt=sse&key=$apiKey",
            buildGeminiPayload(history, reasoningEffort, enableTools, includeWebSearch, customToolsOpenAi),
            mapOf("Content-Type" to "application/json")
        ) { data ->
            val json = JSONObject(data)
            val cand = json.optJSONArray("candidates")?.optJSONObject(0) ?: return@httpStreamSse
            val fr = cand.optString("finishReason")
            if (fr.isNotEmpty() && fr != "null") lastFinishReason = fr
            val parts = cand.optJSONObject("content")?.optJSONArray("parts") ?: return@httpStreamSse
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                val text = if (part.isNull("text")) "" else part.optString("text")
                if (text.isNotEmpty()) {
                    receivedAnyText = true
                    if (part.optBoolean("thought", false)) onChunk("", text) else onChunk(text, "")
                }
                val fc = part.optJSONObject("functionCall")
                if (fc != null) {
                    val name = fc.optString("name")
                    val args = fc.optJSONObject("args")?.toString() ?: "{}"
                    val sig = part.optString("thoughtSignature")
                        .ifBlank { part.optString("thought_signature") }
                        .ifBlank { null }
                    if (name.isNotEmpty()) {
                        calls.add(ToolCallRequest("gem_${calls.size}", name, args, sig))
                    }
                }
            }
        }
        if (!receivedAnyText && calls.isEmpty() && lastFinishReason != null && lastFinishReason != "STOP") {
            throw IllegalStateException("Gemini stopped with reason: $lastFinishReason")
        }
        return calls
    }

    private fun buildAnthropicPayload(
        modelId: String,
        history: List<ApiMessage>,
        stream: Boolean,
        enableTools: Boolean = false,
        includeWebSearch: Boolean = false,
        customToolsOpenAi: JSONArray? = null
    ): String {
        val messagesArray = JSONArray().apply {
            history.filter { it.role != "system" }.forEach { msg ->
                put(JSONObject().apply {
                    if (msg.role == "tool") {
                        put("role", "user")
                        put("content", JSONArray().put(JSONObject().apply {
                            put("type", "tool_result")
                            put("tool_use_id", msg.toolCallId ?: "")
                            put("content", msg.content)
                        }))
                    } else if (msg.toolCalls.isNotEmpty()) {
                        put("role", "assistant")
                        put("content", JSONArray().apply {
                            if (msg.content.isNotBlank()) {
                                put(JSONObject().put("type", "text").put("text", msg.content))
                            }
                            msg.toolCalls.forEach { tc ->
                                put(JSONObject().apply {
                                    put("type", "tool_use")
                                    put("id", tc.callId)
                                    put("name", tc.name)
                                    put("input", runCatching { JSONObject(tc.argumentsJson) }.getOrElse { JSONObject() })
                                })
                            }
                        })
                    } else {
                        put("role", msg.role)
                        if (msg.imagesBase64.isEmpty()) {
                            put("content", msg.content)
                        } else {
                            val parts = JSONArray()
                            msg.imagesBase64.forEach { b64 ->
                                parts.put(
                                    JSONObject()
                                        .put("type", "image")
                                        .put(
                                            "source",
                                            JSONObject()
                                                .put("type", "base64")
                                                .put("media_type", "image/jpeg")
                                                .put("data", b64)
                                        )
                                )
                            }
                            if (msg.content.isNotBlank()) {
                                parts.put(JSONObject().put("type", "text").put("text", msg.content))
                            }
                            put("content", parts)
                        }
                    }
                })
            }
        }
        return JSONObject().apply {
            put("model", modelId)
            put("max_tokens", 4096)
            put("stream", stream)
            put("messages", messagesArray)
            val sys = history.firstOrNull { it.role == "system" }
            if (sys != null) put("system", sys.content)
            if (customToolsOpenAi != null) {
                put("tools", ToolExecutor.anthropicToolsFromOpenAi(customToolsOpenAi))
            } else if (enableTools || includeWebSearch) {
                put("tools", ToolExecutor.anthropicToolsArray(includeWebSearch, includeBaseTools = enableTools))
            }
        }.toString()
    }

    private fun sendAnthropic(baseUrl: String, apiKey: String, modelId: String, history: List<ApiMessage>): String {
        val headers = mapOf(
            "Content-Type" to "application/json",
            "x-api-key" to apiKey,
            "anthropic-version" to "2023-06-01"
        )
        val resp = httpPost("$baseUrl/messages", buildAnthropicPayload(modelId, history, false), headers)
        return JSONObject(resp).getJSONArray("content").getJSONObject(0).getString("text")
    }

    private suspend fun streamAnthropic(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        history: List<ApiMessage>,
        enableTools: Boolean,
        includeWebSearch: Boolean,
        customToolsOpenAi: JSONArray? = null,
        onChunk: suspend (String, String) -> Unit
    ): List<ToolCallRequest> {
        val headers = mapOf(
            "Content-Type" to "application/json",
            "x-api-key" to apiKey,
            "anthropic-version" to "2023-06-01"
        )
        val toolIds = mutableMapOf<Int, String>()
        val toolNames = mutableMapOf<Int, String>()
        val toolJson = mutableMapOf<Int, StringBuilder>()

        httpStreamSse("$baseUrl/messages", buildAnthropicPayload(modelId, history, true, enableTools, includeWebSearch, customToolsOpenAi), headers) { data ->
            val json = JSONObject(data)
            when (json.optString("type")) {
                "content_block_start" -> {
                    val idx = json.optInt("index", 0)
                    val block = json.optJSONObject("content_block")
                    if (block?.optString("type") == "tool_use") {
                        toolIds[idx] = block.optString("id")
                        toolNames[idx] = block.optString("name")
                        toolJson[idx] = StringBuilder()
                    }
                }
                "content_block_delta" -> {
                    val idx = json.optInt("index", 0)
                    val delta = json.optJSONObject("delta") ?: return@httpStreamSse
                    when (delta.optString("type")) {
                        "thinking_delta" -> {
                            val t = delta.optString("thinking")
                            if (t.isNotEmpty()) onChunk("", t)
                        }
                        "input_json_delta" -> {
                            val p = delta.optString("partial_json")
                            if (p.isNotEmpty()) toolJson[idx]?.append(p)
                        }
                        else -> {
                            val t = delta.optString("text")
                            if (t.isNotEmpty()) onChunk(t, "")
                        }
                    }
                }
            }
        }
        return toolNames.keys.sorted().map { idx ->
            ToolCallRequest(
                callId = toolIds[idx] ?: "tool_$idx",
                name = toolNames[idx].orEmpty(),
                argumentsJson = toolJson[idx]?.toString().orEmpty().ifBlank { "{}" }
            )
        }
    }

    private fun buildCoherePayload(modelId: String, history: List<ApiMessage>, stream: Boolean): String {
        val messagesArray = JSONArray().apply {
            history.forEach { msg ->
                put(JSONObject().apply {
                    put("role", msg.role)
                    put("content", msg.content)
                })
            }
        }
        return JSONObject().apply {
            put("model", modelId)
            put("messages", messagesArray)
            put("stream", stream)
        }.toString()
    }

    private fun sendCohere(baseUrl: String, apiKey: String, modelId: String, history: List<ApiMessage>): String {
        val headers = mapOf("Content-Type" to "application/json", "Authorization" to "Bearer $apiKey")
        val resp = httpPost("$baseUrl/chat", buildCoherePayload(modelId, history, false), headers)
        return JSONObject(resp).getJSONObject("message").getJSONArray("content").getJSONObject(0).getString("text")
    }

    private suspend fun streamCohere(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        history: List<ApiMessage>,
        onChunk: suspend (String, String) -> Unit
    ) {
        val headers = mapOf("Content-Type" to "application/json", "Authorization" to "Bearer $apiKey")
        httpStreamSse("$baseUrl/chat", buildCoherePayload(modelId, history, true), headers) { data ->
            val json = JSONObject(data)
            if (json.optString("type") == "content-delta") {
                val text = json.optJSONObject("delta")?.optJSONObject("message")
                    ?.optJSONObject("content")?.optString("text")
                if (!text.isNullOrEmpty()) onChunk(text, "")
            }
        }
    }

    private fun httpGet(url: String, headers: Map<String, String>): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 60_000
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return readResponse(conn)
    }

    private fun httpPost(url: String, body: String, headers: Map<String, String>): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 180_000
            doOutput = true
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
            it.write(body)
            it.flush()
        }
        return readResponse(conn)
    }

    private suspend fun httpStreamSse(
        url: String,
        body: String,
        headers: Map<String, String>,
        onData: suspend (String) -> Unit
    ) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            // Socket read timeout = max gap between chunks. Slow/queued
            // providers (free tiers) can sit silent well past 90s before
            // the first token; 300s avoids spurious timeout errors there.
            readTimeout = 300_000
            doOutput = true
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
                it.write(body)
                it.flush()
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.let { stream ->
                    BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
                }.orEmpty()
                throw IllegalStateException("HTTP $code: $err")
            }
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                while (currentCoroutineContext().isActive) {
                    val line = reader.readLine() ?: break
                    if (line.startsWith("data:")) {
                        val payload = line.removePrefix("data:").trim()
                        if (payload.isNotEmpty()) {
                            try {
                                onData(payload)
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (_: Throwable) {
                            }
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun readResponse(conn: HttpURLConnection): String {
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader -> reader.readText() }
            }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("HTTP $code: $text")
            text
        } finally {
            conn.disconnect()
        }
    }
}
