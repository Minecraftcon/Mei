package com.shado.localai.tools

import com.shado.localai.tools.browser.BrowserAgentManager
import org.json.JSONObject

/**
 * Contract for browser tab & DOM automation.
 */
interface WebBrowserController {
    fun openTab(url: String): JSONObject
    fun tabs(): JSONObject
    fun switchTab(tabId: String): JSONObject
}

/**
 * Contract for the Browser Agent state-machine runtime.
 */
interface BrowserAgentService {
    fun listAgentsJson(): JSONObject
    fun assignAgent(tabId: String, task: String, name: String? = null): JSONObject
    fun sendMessage(agentId: String, sender: String, text: String): JSONObject
    fun kill(agentId: String): JSONObject
}

/**
 * Contract for the Linux/Alpine sandbox runtime.
 */
interface SandboxRuntime

/**
 * Contract for the background native tool daemon.
 */
interface ProcessDaemon

/**
 * Service locator for stateful runtime services, allowing test overrides and decoupling.
 */
object AppServices {
    var webBrowser: WebBrowserController = WebViewController
    var browserAgent: BrowserAgentService = BrowserAgentManager
    var sandbox: SandboxRuntime = AlpineSandbox
    var daemon: ProcessDaemon = ToolDaemon
}
