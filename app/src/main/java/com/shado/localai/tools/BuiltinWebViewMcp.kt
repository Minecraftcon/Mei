package com.shado.localai.tools

import org.json.JSONArray
import org.json.JSONObject

object BuiltinWebViewMcp : BuiltinMcpServer {
    override val serverId: String = "webview"

    override fun listTools(): JSONObject {
        val tools = JSONArray()
            .put(tool("navigate", "Load a URL in the in-app WebView", listOf("url")))
            .put(tool("tabs", "Get current WebView tab URL, title, and navigation state", emptyList()))
            .put(tool("snapshot", "Get page title, URL, visible text, and interactive element refs", emptyList()))
            .put(tool("click", "Click an element by ref (e.g. r0) or CSS selector", listOf("ref")))
            .put(tool("type", "Type text into an input element by ref or CSS selector", listOf("ref", "text")))
            .put(tool("scroll", "Scroll the page up or down by pixels", listOf("direction", "amount")))
            .put(tool("eval_js", "Evaluate JavaScript in the WebView", listOf("script")))
            .put(tool("screenshot", "Capture a PNG screenshot of the WebView", emptyList()))
        return JSONObject().put("tools", tools)
    }

    override fun callTool(name: String, args: JSONObject): JSONObject {
        return when (name) {
            "navigate" -> WebViewController.navigate(args.optString("url"))
            "tabs" -> WebViewController.tabs()
            "snapshot" -> WebViewController.snapshot()
            "click" -> WebViewController.click(args.optString("ref"))
            "type" -> WebViewController.type(args.optString("ref"), args.optString("text"))
            "scroll" -> WebViewController.scroll(
                args.optString("direction", "down"),
                args.optInt("amount", 500)
            )
            "eval_js" -> WebViewController.evalJs(args.optString("script"))
            "screenshot" -> WebViewController.screenshot()
            else -> JSONObject().put("error", "Unknown webview tool: $name")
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
