package com.shado.localai.tools

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicInteger

data class McpServerConfig(
    val id: Long = System.currentTimeMillis(),
    val name: String,
    val transport: String = "http", // "http" or "stdio"
    val endpoint: String,           // URL for http, command line for stdio
    val authHeader: String = "",
    val enabled: Boolean = true,
    val builtIn: Boolean = false
)

object McpClient {
    private val nextId = AtomicInteger(1)

    fun listTools(server: McpServerConfig): JSONObject {
        if (server.transport == "builtin") {
            BuiltinMcpRegistry.get(server.name)?.let { return it.listTools() }
        }
        val req = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", nextId.getAndIncrement())
            .put("method", "tools/list")
            .put("params", JSONObject())
        return send(server, req)
    }

    fun callTool(server: McpServerConfig, toolName: String, arguments: JSONObject): JSONObject {
        if (server.transport == "builtin") {
            BuiltinMcpRegistry.get(server.name)?.let { return it.callTool(toolName, arguments) }
        }
        val req = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", nextId.getAndIncrement())
            .put("method", "tools/call")
            .put(
                "params",
                JSONObject()
                    .put("name", toolName)
                    .put("arguments", arguments)
            )
        return send(server, req)
    }

    private fun send(server: McpServerConfig, payload: JSONObject): JSONObject {
        return if (server.transport.equals("stdio", ignoreCase = true)) {
            sendStdio(server.endpoint, payload)
        } else {
            sendHttp(server.endpoint, server.authHeader, payload)
        }
    }

    private fun sendHttp(url: String, authHeader: String, payload: JSONObject): JSONObject {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json, text/event-stream")
            if (authHeader.isNotBlank()) {
                setRequestProperty("Authorization", authHeader.trim())
            }
        }
        return try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
                it.write(payload.toString())
                it.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
            }.orEmpty()
            if (code !in 200..299) {
                return JSONObject().put("error", "HTTP $code: $body")
            }
            // Support both plain JSON-RPC and SSE-wrapped `data: {...}` responses
            val jsonLine = if (body.trimStart().startsWith("{")) {
                body
            } else {
                body.lineSequence()
                    .filter { it.startsWith("data:") }
                    .map { it.removePrefix("data:").trim() }
                    .lastOrNull { it.startsWith("{") }
                    ?: "{}"
            }
            runCatching { JSONObject(jsonLine) }.getOrElse {
                JSONObject().put("raw", body)
            }
        } catch (e: Exception) {
            JSONObject().put("error", e.message ?: "MCP HTTP error")
        } finally {
            conn.disconnect()
        }
    }

    private fun sendStdio(command: String, payload: JSONObject): JSONObject {
        val initReq = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", 0)
            .put("method", "initialize")
            .put(
                "params",
                JSONObject()
                    .put("protocolVersion", "2024-11-05")
                    .put("capabilities", JSONObject())
                    .put("clientInfo", JSONObject().put("name", "Mei").put("version", "1.0"))
            )
        return try {
            val proc = ProcessBuilder("/system/bin/sh", "-c", command)
                .redirectErrorStream(false)
                .start()
            OutputStreamWriter(proc.outputStream, Charsets.UTF_8).use { w ->
                w.write(initReq.toString() + "\n")
                w.write(payload.toString() + "\n")
                w.flush()
            }
            val targetId = payload.optInt("id", -1)
            val reader = BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8))
            var matched: JSONObject? = null
            val deadline = System.currentTimeMillis() + 20_000L
            while (System.currentTimeMillis() < deadline) {
                val line = reader.readLine() ?: break
                val trimmed = line.trim()
                if (!trimmed.startsWith("{")) continue
                val obj = runCatching { JSONObject(trimmed) }.getOrNull() ?: continue
                if (obj.optInt("id", -999) == targetId) {
                    matched = obj
                    break
                }
            }
            proc.destroy()
            matched ?: JSONObject().put("error", "No matching JSON-RPC response from stdio MCP")
        } catch (e: Exception) {
            JSONObject().put("error", e.message ?: "MCP stdio error")
        }
    }

    fun serversToJson(list: List<McpServerConfig>): String {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("name", s.name)
                    .put("transport", s.transport)
                    .put("endpoint", s.endpoint)
                    .put("authHeader", s.authHeader)
                    .put("enabled", s.enabled)
            )
        }
        return arr.toString()
    }

    fun serversFromJson(raw: String): List<McpServerConfig> {
        val out = mutableListOf<McpServerConfig>()
        var webviewEnabled = true
        if (raw.isNotBlank()) {
            val arr = runCatching { JSONArray(raw) }.getOrNull()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name").trim()
                    val endpoint = o.optString("endpoint").trim()
                    if ((name == "browser_agent" || name == "webview") && o.optString("transport") == "builtin") {
                        webviewEnabled = o.optBoolean("enabled", true)
                        continue
                    }
                    if (name.isEmpty() || endpoint.isEmpty()) continue
                    out.add(
                        McpServerConfig(
                            id = o.optLong("id", System.currentTimeMillis() + i),
                            name = name,
                            transport = o.optString("transport", "http"),
                            endpoint = endpoint,
                            authHeader = o.optString("authHeader", ""),
                            enabled = o.optBoolean("enabled", true)
                        )
                    )
                }
            }
        }
        out.add(
            0,
            McpServerConfig(
                id = -1L,
                name = "browser_agent",
                transport = "builtin",
                endpoint = "Browser Agent State Machine",
                enabled = webviewEnabled,
                builtIn = true
            )
        )
        return out
    }
}
