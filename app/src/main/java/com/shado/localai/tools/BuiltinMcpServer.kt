package com.shado.localai.tools

import com.shado.localai.tools.browser.BrowserAgentMcp
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Unified interface for built-in (in-process) MCP servers.
 */
interface BuiltinMcpServer {
    val serverId: String
    fun listTools(): JSONObject
    fun callTool(name: String, args: JSONObject): JSONObject
}

/**
 * Central registry for built-in MCP servers, avoiding hardcoded per-server branches.
 */
object BuiltinMcpRegistry {
    private val servers = ConcurrentHashMap<String, BuiltinMcpServer>()

    init {
        register(BuiltinWebViewMcp)
        register(BrowserAgentMcp)
    }

    fun register(server: BuiltinMcpServer) {
        servers[server.serverId] = server
    }

    fun get(serverId: String): BuiltinMcpServer? = servers[serverId]

    fun all(): List<BuiltinMcpServer> = servers.values.toList()
}
