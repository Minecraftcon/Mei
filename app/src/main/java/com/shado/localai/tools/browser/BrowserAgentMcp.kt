package com.shado.localai.tools.browser

import com.shado.localai.tools.BuiltinMcpServer
import com.shado.localai.tools.WebViewController
import org.json.JSONArray
import org.json.JSONObject

object BrowserAgentMcp : BuiltinMcpServer {
    override val serverId: String = "browser_agent"

    override fun listTools(): JSONObject {
        val tools = JSONArray()
            .put(tool("open_url", "Open a URL in a new browser tab and return tab_id", listOf("url")))
            .put(tool("list_tabs", "List all open browser tabs and their URLs/titles", emptyList()))
            .put(tool("list_agents", "List active/completed Browser Agents, their tab_id, state, and goal", emptyList()))
            .put(tool("assign_agent", "Assign a Browser Agent state machine to a tab (or pass url to open a tab and assign in one call). Runs asynchronously in background: finish your turn with final_message and you will be notified via <browser-agent-message> when it finishes (do not poll list_agents). For file uploads, place files in browser_uploads/<filename> inside your workspace or tell the agent the filename.", listOf("task")))
            .put(tool("send_message", "Send a message/instruction to a Browser Agent anytime", listOf("agent_id", "message")))
            .put(tool("kill", "Stop/kill a running Browser Agent by agent_id", listOf("agent_id")))
            .put(tool("set_desktop_mode", "Toggle desktop site mode (desktop UA + wide viewport) on browser tabs", listOf("enabled")))
            .put(tool("stats", "Get Browser Agent execution stats (rounds, tool calls, elapsed time, desktop mode)", emptyList()))
            .put(tool("screencapture", "Capture a PNG screenshot of a browser tab", emptyList()))
        return JSONObject().put("tools", tools)
    }

    override fun callTool(name: String, args: JSONObject): JSONObject {
        return when (name) {
            "open_url", "openurl" -> WebViewController.openTab(args.optString("url"))
            "list_tabs" -> WebViewController.tabs()
            "list_agents" -> BrowserAgentManager.listAgentsJson()
            "assign_agent" -> {
                val url = args.optString("url").trim()
                var tabId = args.optString("tab_id", args.optString("tab")).trim()
                if (tabId.isEmpty() && url.isNotEmpty()) {
                    tabId = WebViewController.openTab(url).optString("tab_id")
                }
                BrowserAgentManager.assignAgent(
                    tabId = tabId,
                    task = args.optString("task"),
                    name = args.optString("name").ifBlank { null }
                )
            }
            "send_message" -> {
                val aid = args.optString("agent_id")
                BrowserAgentManager.ensureMainAccess(aid)?.let { return it }
                BrowserAgentManager.sendMessage(
                    agentId = aid,
                    sender = "main",
                    text = args.optString("message")
                )
            }
            "kill" -> {
                val aid = args.optString("agent_id")
                BrowserAgentManager.ensureMainAccess(aid)?.let { return it }
                BrowserAgentManager.kill(aid)
            }
            "set_desktop_mode" -> WebViewController.setDesktopMode(
                enabled = args.optBoolean("enabled", true),
                tabId = args.optString("tab_id").ifBlank { null }
            )
            "stats" -> BrowserAgentManager.listAgentsJson()
            "screencapture", "screenshot" -> WebViewController.screenshot(
                tabId = args.optString("tab_id").ifBlank { null }
            )
            else -> JSONObject().put("error", "Unknown browser_agent tool: $name")
        }
    }

    private fun tool(name: String, desc: String, required: List<String>): JSONObject {
        val reqArr = JSONArray()
        required.forEach { reqArr.put(it) }
        return JSONObject()
            .put("name", name)
            .put("description", desc)
            .put("required", reqArr)
    }
}
