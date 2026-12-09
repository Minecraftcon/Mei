package com.shado.localai.data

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

class LocalAiClient {

    suspend fun sendMessage(
        api: ApiConfig,
        modelId: String,
        history: List<ChatMessage>
    ): String = withContext(Dispatchers.IO) {
        val cleanBase = api.baseUrl.trimEnd('/')
        val validHistory = history.filter { !it.isError }

        when (api.provider.protocol) {
            ApiProtocol.OPENAI_COMPATIBLE -> sendOpenAiCompatible(cleanBase, api.apiKey, modelId, validHistory)
            ApiProtocol.GEMINI -> sendGemini(cleanBase, api.apiKey, modelId, validHistory)
            ApiProtocol.ANTHROPIC -> sendAnthropic(cleanBase, api.apiKey, modelId, validHistory)
            ApiProtocol.COHERE -> sendCohere(cleanBase, api.apiKey, modelId, validHistory)
        }
    }

    suspend fun streamMessage(
        api: ApiConfig,
        modelId: String,
        history: List<ChatMessage>,
        reasoningEffort: String? = null,
        onChunk: suspend (text: String, thinking: String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val cleanBase = api.baseUrl.trimEnd('/')
        val validHistory = history.filter { !it.isError }

        when (api.provider.protocol) {
            ApiProtocol.OPENAI_COMPATIBLE -> streamOpenAiCompatible(cleanBase, api.apiKey, modelId, validHistory, reasoningEffort, onChunk)
            ApiProtocol.GEMINI -> streamGemini(cleanBase, api.apiKey, modelId, validHistory, onChunk)
            ApiProtocol.ANTHROPIC -> streamAnthropic(cleanBase, api.apiKey, modelId, validHistory, onChunk)
            ApiProtocol.COHERE -> streamCohere(cleanBase, api.apiKey, modelId, validHistory, onChunk)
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
        history: List<ChatMessage>,
        stream: Boolean,
        reasoningEffort: String? = null
    ): String {
        val messagesArray = JSONArray().apply {
            history.forEach { msg ->
                put(JSONObject().apply {
                    put("role", msg.role)
                    if (msg.imagesBase64.isEmpty()) {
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
        }.toString()
    }

    private fun sendOpenAiCompatible(baseUrl: String, apiKey: String, modelId: String, history: List<ChatMessage>): String {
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
        history: List<ChatMessage>,
        reasoningEffort: String?,
        onChunk: suspend (String, String) -> Unit
    ) {
        val headers = buildMap {
            put("Content-Type", "application/json")
            put("Accept", "text/event-stream")
            if (apiKey.isNotBlank()) put("Authorization", "Bearer $apiKey")
        }
        httpStreamSse("$baseUrl/chat/completions", buildOpenAiPayload(modelId, history, true, reasoningEffort), headers) { data ->
            if (data == "[DONE]") return@httpStreamSse
            val json = JSONObject(data)
            val delta = json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("delta") ?: return@httpStreamSse
            val reasoning = delta.optString("reasoning_content").ifEmpty { delta.optString("reasoning") }
            val content = delta.optString("content")
            if (reasoning.isNotEmpty() || content.isNotEmpty()) {
                onChunk(content, reasoning)
            }
        }
    }

    private fun buildGeminiPayload(history: List<ChatMessage>): String {
        val contents = JSONArray().apply {
            history.filter { it.role != "system" }.forEach { msg ->
                val parts = JSONArray()
                if (msg.content.isNotBlank()) {
                    parts.put(JSONObject().put("text", msg.content))
                }
                msg.imagesBase64.forEach { b64 ->
                    parts.put(
                        JSONObject().put(
                            "inlineData",
                            JSONObject().put("mimeType", "image/jpeg").put("data", b64)
                        )
                    )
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
        }.toString()
    }

    private fun sendGemini(baseUrl: String, apiKey: String, modelId: String, history: List<ChatMessage>): String {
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
        history: List<ChatMessage>,
        onChunk: suspend (String, String) -> Unit
    ) {
        httpStreamSse(
            "$baseUrl/models/$modelId:streamGenerateContent?alt=sse&key=$apiKey",
            buildGeminiPayload(history),
            mapOf("Content-Type" to "application/json")
        ) { data ->
            val json = JSONObject(data)
            val parts = json.optJSONArray("candidates")?.optJSONObject(0)
                ?.optJSONObject("content")?.optJSONArray("parts") ?: return@httpStreamSse
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                val text = part.optString("text")
                if (text.isNotEmpty()) {
                    if (part.optBoolean("thought", false)) {
                        onChunk("", text)
                    } else {
                        onChunk(text, "")
                    }
                }
            }
        }
    }

    private fun buildAnthropicPayload(modelId: String, history: List<ChatMessage>, stream: Boolean): String {
        val messagesArray = JSONArray().apply {
            history.filter { it.role != "system" }.forEach { msg ->
                put(JSONObject().apply {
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
        }.toString()
    }

    private fun sendAnthropic(baseUrl: String, apiKey: String, modelId: String, history: List<ChatMessage>): String {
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
        history: List<ChatMessage>,
        onChunk: suspend (String, String) -> Unit
    ) {
        val headers = mapOf(
            "Content-Type" to "application/json",
            "x-api-key" to apiKey,
            "anthropic-version" to "2023-06-01"
        )
        httpStreamSse("$baseUrl/messages", buildAnthropicPayload(modelId, history, true), headers) { data ->
            val json = JSONObject(data)
            if (json.optString("type") == "content_block_delta") {
                val delta = json.optJSONObject("delta") ?: return@httpStreamSse
                when (delta.optString("type")) {
                    "thinking_delta" -> {
                        val t = delta.optString("thinking")
                        if (t.isNotEmpty()) onChunk("", t)
                    }
                    else -> {
                        val t = delta.optString("text")
                        if (t.isNotEmpty()) onChunk(t, "")
                    }
                }
            }
        }
    }

    private fun buildCoherePayload(modelId: String, history: List<ChatMessage>, stream: Boolean): String {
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

    private fun sendCohere(baseUrl: String, apiKey: String, modelId: String, history: List<ChatMessage>): String {
        val headers = mapOf("Content-Type" to "application/json", "Authorization" to "Bearer $apiKey")
        val resp = httpPost("$baseUrl/chat", buildCoherePayload(modelId, history, false), headers)
        return JSONObject(resp).getJSONObject("message").getJSONArray("content").getJSONObject(0).getString("text")
    }

    private suspend fun streamCohere(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        history: List<ChatMessage>,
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
            readTimeout = 20_000
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return readResponse(conn)
    }

    private fun httpPost(url: String, body: String, headers: Map<String, String>): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 90_000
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
            readTimeout = 90_000
            doOutput = true
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
            it.write(body)
            it.flush()
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = BufferedReader(InputStreamReader(conn.errorStream, Charsets.UTF_8)).use { it.readText() }
                throw IllegalStateException("HTTP $code: $err")
            }
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                while (currentCoroutineContext().isActive) {
                    val line = reader.readLine() ?: break
                    if (line.startsWith("data:")) {
                        val payload = line.removePrefix("data:").trim()
                        if (payload.isNotEmpty()) {
                            runCatching { onData(payload) }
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
            val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            if (code !in 200..299) throw IllegalStateException("HTTP $code: $text")
            text
        } finally {
            conn.disconnect()
        }
    }
}
