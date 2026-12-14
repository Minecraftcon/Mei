package com.shado.localai.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.compose.runtime.Immutable

enum class ApiProtocol {
    OPENAI_COMPATIBLE,
    GEMINI,
    ANTHROPIC,
    COHERE
}

enum class BuiltInProvider(
    val displayName: String,
    val defaultBaseUrl: String,
    val protocol: ApiProtocol,
    val isCustom: Boolean = false
) {
    NVIDIA_NIM("Nvidia NIM", "https://integrate.api.nvidia.com/v1", ApiProtocol.OPENAI_COMPATIBLE),
    GOOGLE_GEMINI("Google Gemini", "https://generativelanguage.googleapis.com/v1beta", ApiProtocol.GEMINI),
    GROQ("Groq", "https://api.groq.com/openai/v1", ApiProtocol.OPENAI_COMPATIBLE),
    HMS("HMS", "https://100milionseek.top/v1", ApiProtocol.OPENAI_COMPATIBLE),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1", ApiProtocol.OPENAI_COMPATIBLE),
    OPENAI("OpenAI", "https://api.openai.com/v1", ApiProtocol.OPENAI_COMPATIBLE),
    ANTHROPIC("Anthropic", "https://api.anthropic.com/v1", ApiProtocol.ANTHROPIC),
    DEEPSEEK("DeepSeek", "https://api.deepseek.com/v1", ApiProtocol.OPENAI_COMPATIBLE),
    COHERE("Cohere", "https://api.cohere.com/v2", ApiProtocol.COHERE),
    XAI("xAI", "https://api.x.ai/v1", ApiProtocol.OPENAI_COMPATIBLE),
    AI_HORDE("AI Horde", "https://oai.aihorde.net/v1", ApiProtocol.OPENAI_COMPATIBLE),
    KILO_AI("Kilo AI", "https://ai-gateway.kilo.ai/api/v1", ApiProtocol.OPENAI_COMPATIBLE),
    ZAI_GLM("ZAI (GLM)", "https://api.z.ai/api/paas/v4", ApiProtocol.OPENAI_COMPATIBLE),
    ORCA_ROUTER("Orca Router", "https://api.orcarouter.ai/v1", ApiProtocol.OPENAI_COMPATIBLE),
    MOONSHOT("Moonshot AI", "https://api.moonshot.ai/v1", ApiProtocol.OPENAI_COMPATIBLE),
    MISTRAL("Mistral AI", "https://api.mistral.ai/v1", ApiProtocol.OPENAI_COMPATIBLE),
    TOGETHER("Together AI", "https://api.together.xyz/v1", ApiProtocol.OPENAI_COMPATIBLE),
    FIREWORKS("Fireworks AI", "https://api.fireworks.ai/inference/v1", ApiProtocol.OPENAI_COMPATIBLE),
    CEREBRAS("Cerebras", "https://api.cerebras.ai/v1", ApiProtocol.OPENAI_COMPATIBLE),
    SAMBANOVA("SambaNova", "https://api.sambanova.ai/v1", ApiProtocol.OPENAI_COMPATIBLE),
    HYPERBOLIC("Hyperbolic", "https://api.hyperbolic.xyz/v1", ApiProtocol.OPENAI_COMPATIBLE),
    NOVITA("Novita AI", "https://api.novita.ai/openai/v1", ApiProtocol.OPENAI_COMPATIBLE),
    SILICONFLOW("SiliconFlow", "https://api.siliconflow.com/v1", ApiProtocol.OPENAI_COMPATIBLE),
    PERPLEXITY("Perplexity", "https://api.perplexity.ai", ApiProtocol.OPENAI_COMPATIBLE),
    GITHUB_MODELS("GitHub Models", "https://models.github.ai/inference", ApiProtocol.OPENAI_COMPATIBLE),
    HUGGINGFACE("Hugging Face", "https://router.huggingface.co/v1", ApiProtocol.OPENAI_COMPATIBLE),
    MINIMAX("MiniMax", "https://api.minimax.io/v1", ApiProtocol.OPENAI_COMPATIBLE),
    STEPFUN("StepFun", "https://api.stepfun.com/v1", ApiProtocol.OPENAI_COMPATIBLE),
    ZEROONE("01.AI", "https://api.lingyiwanwu.com/v1", ApiProtocol.OPENAI_COMPATIBLE),
    QWEN("Qwen (DashScope)", "https://dashscope-intl.aliyuncs.com/compatible-mode/v1", ApiProtocol.OPENAI_COMPATIBLE),
    QIANFAN("Qianfan (Baidu)", "https://qianfan.baidubce.com/v2", ApiProtocol.OPENAI_COMPATIBLE),
    HUNYUAN("Hunyuan (Tencent)", "https://api.hunyuan.cloud.tencent.com/v1", ApiProtocol.OPENAI_COMPATIBLE),
    FEATHERLESS("Featherless", "https://api.featherless.ai/v1", ApiProtocol.OPENAI_COMPATIBLE),
    OLLAMA("Ollama (local)", "http://localhost:11434/v1", ApiProtocol.OPENAI_COMPATIBLE),
    LMSTUDIO("LM Studio (local)", "http://localhost:1234/v1", ApiProtocol.OPENAI_COMPATIBLE),
    CUSTOM_OPENAI("Custom (OpenAI Compatible)", "http://10.0.2.2:11434/v1", ApiProtocol.OPENAI_COMPATIBLE, isCustom = true),
    CUSTOM_ANTHROPIC("Custom (Anthropic)", "https://api.anthropic.com/v1", ApiProtocol.ANTHROPIC, isCustom = true)
}

data class ApiConfig(
    val id: Long = System.nanoTime(),
    val name: String,
    val provider: BuiltInProvider,
    val baseUrl: String,
    val apiKey: String
)

data class ModelConfig(
    val id: Long = System.nanoTime(),
    val apiId: Long,
    val modelId: String,
    val displayName: String,
    val contextLimit: Int = 64000,
    val isMultimodal: Boolean = false,
    val supportsTools: Boolean = false,
    val reasoningControl: Boolean = false,
    val customReasoningLevels: String = ""
)

fun inferModelCapabilities(modelId: String): Pair<Boolean, Boolean> {
    val id = modelId.lowercase()
    val isSmallModel = Regex("""(^|[-_/:.])([0-8](\.\d+)?b|\d+m)($|[-_/:.])""").containsMatchIn(id)
    if (isSmallModel) return false to false

    val hasToolPattern = listOf(
        "minimax", "gemini", "nemotron", "claude", "gpt-4", "gpt-5",
        "o1", "o3", "o4", "deepseek", "qwen", "qwq", "glm-4", "glm-5",
        "kimi", "120b", "235b", "405b", "550b", "671b", "70b", "72b"
    ).any { id.contains(it) }

    if (!hasToolPattern) return false to false

    val hasReasoningPattern = listOf(
        "minimax", "gemini", "nemotron", "deepseek", "qwen3", "qwq",
        "o1", "o3", "o4", "claude", "gpt-5", "kimi", "glm-",
        "120b", "235b", "550b", "671b", "reason", "think"
    ).any { id.contains(it) }

    return true to hasReasoningPattern
}

enum class WebSearchProvider(
    val displayName: String,
    val requiresKey: Boolean,
    val hint: String
) {
    TINYFISH("TinyFish Web Search", true, "api.search.tinyfish.ai"),
    TAVILY("Tavily Search", true, "api.tavily.com"),
    BRAVE("Brave Search", true, "api.search.brave.com"),
    SERPER("Serper (Google)", true, "google.serper.dev"),
    DUCKDUCKGO("DuckDuckGo", false, "No API key required")
}

@Immutable
data class ToolLogEntry(
    val label: String,
    val detail: String = "",
    val output: String = "",
    val thinkOffset: Int = -1,
    val icon: String = "terminal"
)

@Immutable
data class ChatMessage(
    val id: Long = System.nanoTime(),
    val role: String, // "user", "assistant", or "system"
    val content: String,
    val isError: Boolean = false,
    val imagesBase64: List<String> = emptyList(),
    val thinking: String = "",
    val thoughtSeconds: Int = 0,
    val toolLogs: List<ToolLogEntry> = emptyList(),
    val followups: List<String> = emptyList()
)

data class StoredConversation(
    val id: Long,
    val title: String,
    val updatedAt: Long
)

class ChatStorage(context: Context) : SQLiteOpenHelper(context, "localai.db", null, 6) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE conversations (
                id INTEGER PRIMARY KEY,
                title TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE messages (
                id INTEGER PRIMARY KEY,
                conversation_id INTEGER NOT NULL,
                role TEXT NOT NULL,
                content TEXT NOT NULL,
                is_error INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                thinking TEXT NOT NULL DEFAULT '',
                thought_seconds INTEGER NOT NULL DEFAULT 0,
                tool_logs TEXT NOT NULL DEFAULT '[]',
                followups TEXT NOT NULL DEFAULT '[]'
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE apis (
                id INTEGER PRIMARY KEY,
                name TEXT NOT NULL,
                provider TEXT NOT NULL,
                base_url TEXT NOT NULL,
                api_key TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE models (
                id INTEGER PRIMARY KEY,
                api_id INTEGER NOT NULL,
                model_id TEXT NOT NULL,
                display_name TEXT NOT NULL,
                context_limit INTEGER NOT NULL DEFAULT 64000,
                is_multimodal INTEGER NOT NULL DEFAULT 0,
                supports_tools INTEGER NOT NULL DEFAULT 0,
                reasoning_control INTEGER NOT NULL DEFAULT 0,
                custom_reasoning_levels TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE prefs (
                k TEXT PRIMARY KEY,
                v TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE models ADD COLUMN is_multimodal INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE models ADD COLUMN supports_tools INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE messages ADD COLUMN thinking TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE models ADD COLUMN reasoning_control INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE models ADD COLUMN custom_reasoning_levels TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE messages ADD COLUMN thought_seconds INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE messages ADD COLUMN tool_logs TEXT NOT NULL DEFAULT '[]'")
        }
        if (oldVersion < 6) {
            db.execSQL("ALTER TABLE messages ADD COLUMN followups TEXT NOT NULL DEFAULT '[]'")
        }
    }

    fun getActiveModelId(): Long? {
        val c = readableDatabase.rawQuery("SELECT v FROM prefs WHERE k = 'active_model_id'", null)
        return c.use { if (it.moveToFirst()) it.getString(0).toLongOrNull() else null }
    }

    fun setActiveModelId(modelId: Long) {
        val cv = ContentValues().apply {
            put("k", "active_model_id")
            put("v", modelId.toString())
        }
        writableDatabase.insertWithOnConflict("prefs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getBoolPref(key: String, default: Boolean = false): Boolean =
        getStringPref(key, if (default) "1" else "0") == "1"

    fun setBoolPref(key: String, value: Boolean) {
        setStringPref(key, if (value) "1" else "0")
    }

    fun getStringPref(key: String, default: String = ""): String {
        val c = readableDatabase.rawQuery("SELECT v FROM prefs WHERE k = ?", arrayOf(key))
        return c.use { if (it.moveToFirst()) it.getString(0) else default }
    }

    fun setStringPref(key: String, value: String) {
        val cv = ContentValues().apply {
            put("k", key)
            put("v", value)
        }
        writableDatabase.insertWithOnConflict("prefs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getActiveWebSearchProvider(): WebSearchProvider? {
        val c = readableDatabase.rawQuery("SELECT v FROM prefs WHERE k = 'web_search_provider'", null)
        val raw = c.use { if (it.moveToFirst()) it.getString(0) else "" }
        if (raw.isBlank()) return null
        return runCatching { WebSearchProvider.valueOf(raw) }.getOrNull()
    }

    fun setActiveWebSearchProvider(provider: WebSearchProvider?) {
        val cv = ContentValues().apply {
            put("k", "web_search_provider")
            put("v", provider?.name ?: "")
        }
        writableDatabase.insertWithOnConflict("prefs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadWebSearchKeys(): Map<WebSearchProvider, String> {
        val c = readableDatabase.rawQuery("SELECT v FROM prefs WHERE k = 'web_search_keys'", null)
        val raw = c.use { if (it.moveToFirst()) it.getString(0) else "{}" }
        val out = mutableMapOf<WebSearchProvider, String>()
        runCatching {
            val obj = org.json.JSONObject(raw)
            WebSearchProvider.entries.forEach { p ->
                val k = obj.optString(p.name)
                if (k.isNotBlank()) out[p] = k
            }
        }
        return out
    }

    fun saveWebSearchKeys(keys: Map<WebSearchProvider, String>) {
        val obj = org.json.JSONObject().apply {
            keys.forEach { (p, k) ->
                if (k.isNotBlank()) put(p.name, k)
            }
        }
        val cv = ContentValues().apply {
            put("k", "web_search_keys")
            put("v", obj.toString())
        }
        writableDatabase.insertWithOnConflict("prefs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadApis(): List<ApiConfig> {
        val list = mutableListOf<ApiConfig>()
        val c = readableDatabase.rawQuery("SELECT id, name, provider, base_url, api_key FROM apis ORDER BY id ASC", null)
        c.use {
            while (it.moveToNext()) {
                val prov = runCatching { BuiltInProvider.valueOf(it.getString(2)) }
                    .getOrDefault(BuiltInProvider.CUSTOM_OPENAI)
                val storedUrl = it.getString(3)
                val resolvedUrl = if (prov == BuiltInProvider.HMS && storedUrl == "https://api.deepseek.com/v1") {
                    prov.defaultBaseUrl
                } else {
                    storedUrl
                }
                list.add(
                    ApiConfig(
                        id = it.getLong(0),
                        name = it.getString(1),
                        provider = prov,
                        baseUrl = resolvedUrl,
                        apiKey = it.getString(4)
                    )
                )
            }
        }
        return list
    }

    fun saveApi(api: ApiConfig) {
        val cv = ContentValues().apply {
            put("id", api.id)
            put("name", api.name)
            put("provider", api.provider.name)
            put("base_url", api.baseUrl)
            put("api_key", api.apiKey)
        }
        writableDatabase.insertWithOnConflict("apis", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteApi(apiId: Long) {
        writableDatabase.delete("apis", "id = ?", arrayOf(apiId.toString()))
        writableDatabase.delete("models", "api_id = ?", arrayOf(apiId.toString()))
    }

    fun loadModels(): List<ModelConfig> {
        val list = mutableListOf<ModelConfig>()
        val c = readableDatabase.rawQuery(
            "SELECT id, api_id, model_id, display_name, context_limit, is_multimodal, supports_tools, reasoning_control, custom_reasoning_levels FROM models ORDER BY id ASC",
            null
        )
        c.use {
            while (it.moveToNext()) {
                list.add(
                    ModelConfig(
                        id = it.getLong(0),
                        apiId = it.getLong(1),
                        modelId = it.getString(2),
                        displayName = it.getString(3),
                        contextLimit = it.getInt(4),
                        isMultimodal = it.getInt(5) == 1,
                        supportsTools = it.getInt(6) == 1,
                        reasoningControl = it.getInt(7) == 1,
                        customReasoningLevels = it.getString(8)
                    )
                )
            }
        }
        return list
    }

    fun saveModel(model: ModelConfig) {
        val cv = ContentValues().apply {
            put("id", model.id)
            put("api_id", model.apiId)
            put("model_id", model.modelId)
            put("display_name", model.displayName)
            put("context_limit", model.contextLimit)
            put("is_multimodal", if (model.isMultimodal) 1 else 0)
            put("supports_tools", if (model.supportsTools) 1 else 0)
            put("reasoning_control", if (model.reasoningControl) 1 else 0)
            put("custom_reasoning_levels", model.customReasoningLevels)
        }
        writableDatabase.insertWithOnConflict("models", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteModel(modelId: Long) {
        writableDatabase.delete("models", "id = ?", arrayOf(modelId.toString()))
    }

    fun loadConversations(): List<StoredConversation> {
        val list = mutableListOf<StoredConversation>()
        val c = readableDatabase.rawQuery("SELECT id, title, updated_at FROM conversations ORDER BY updated_at DESC", null)
        c.use {
            while (it.moveToNext()) {
                list.add(StoredConversation(it.getLong(0), it.getString(1), it.getLong(2)))
            }
        }
        return list
    }

    fun upsertConversation(id: Long, title: String, updatedAt: Long = System.currentTimeMillis()) {
        val cv = ContentValues().apply {
            put("id", id)
            put("title", title)
            put("updated_at", updatedAt)
        }
        writableDatabase.insertWithOnConflict("conversations", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteConversation(conversationId: Long) {
        writableDatabase.delete("messages", "conversation_id = ?", arrayOf(conversationId.toString()))
        writableDatabase.delete("conversations", "id = ?", arrayOf(conversationId.toString()))
    }

    fun loadMessages(conversationId: Long): List<ChatMessage> {
        val list = mutableListOf<ChatMessage>()
        val c = readableDatabase.rawQuery(
            "SELECT id, role, content, is_error, thinking, thought_seconds, tool_logs, followups FROM messages WHERE conversation_id = ? ORDER BY created_at ASC, id ASC",
            arrayOf(conversationId.toString())
        )
        c.use {
            while (it.moveToNext()) {
                val logsJson = it.getString(6)
                val parsedLogs = runCatching {
                    val arr = org.json.JSONArray(logsJson)
                    (0 until arr.length()).map { idx ->
                        val o = arr.getJSONObject(idx)
                        ToolLogEntry(
                            label = o.optString("label"),
                            detail = o.optString("detail"),
                            output = o.optString("output"),
                            thinkOffset = o.optInt("thinkOffset", -1),
                            icon = o.optString("icon", "terminal")
                        )
                    }
                }.getOrElse { emptyList() }
                val followupsJson = it.getString(7)
                val parsedFollowups = runCatching {
                    val arr = org.json.JSONArray(followupsJson)
                    (0 until arr.length()).mapNotNull { idx ->
                        arr.optString(idx).trim().takeIf { s -> s.isNotEmpty() }
                    }
                }.getOrElse { emptyList() }
                list.add(
                    ChatMessage(
                        id = it.getLong(0),
                        role = it.getString(1),
                        content = it.getString(2),
                        isError = it.getInt(3) == 1,
                        thinking = it.getString(4),
                        thoughtSeconds = it.getInt(5),
                        toolLogs = parsedLogs,
                        followups = parsedFollowups
                    )
                )
            }
        }
        return list
    }

    fun replaceMessages(conversationId: Long, messages: List<ChatMessage>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("messages", "conversation_id = ?", arrayOf(conversationId.toString()))
            val now = System.currentTimeMillis()
            messages.forEachIndexed { idx, msg ->
                val logsArr = org.json.JSONArray().apply {
                    msg.toolLogs.forEach { entry ->
                        put(org.json.JSONObject().apply {
                            put("label", entry.label)
                            put("detail", entry.detail)
                            put("output", entry.output)
                            put("thinkOffset", entry.thinkOffset)
                            put("icon", entry.icon)
                        })
                    }
                }
                val followupsArr = org.json.JSONArray().apply {
                    msg.followups.forEach { put(it) }
                }
                val cv = ContentValues().apply {
                    put("id", msg.id)
                    put("conversation_id", conversationId)
                    put("role", msg.role)
                    put("content", msg.content)
                    put("is_error", if (msg.isError) 1 else 0)
                    put("created_at", now + idx)
                    put("thinking", msg.thinking)
                    put("thought_seconds", msg.thoughtSeconds)
                    put("tool_logs", logsArr.toString())
                    put("followups", followupsArr.toString())
                }
                db.insert("messages", null, cv)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
